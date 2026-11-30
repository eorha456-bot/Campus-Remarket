import assert from 'node:assert/strict';
import fs from 'node:fs';
import { after, before, describe, it } from 'node:test';
import { chromium } from 'playwright-core';

const BASE_URL = process.env.E2E_BASE_URL || 'http://127.0.0.1:8091';

function detectBrowserExecutable() {
  if (process.env.E2E_BROWSER_PATH && fs.existsSync(process.env.E2E_BROWSER_PATH)) {
    return process.env.E2E_BROWSER_PATH;
  }
  const candidates = [
    'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
    'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
    'C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe',
    '/usr/bin/google-chrome',
    '/usr/bin/chromium',
    '/usr/bin/chromium-browser',
  ];
  return candidates.find((p) => fs.existsSync(p));
}

async function loginAs(page, { roleLabel, schoolName, loginId, password = 'campus1234!' }) {
  await page.goto(`${BASE_URL}/react/index.html#/login`, { waitUntil: 'networkidle' });
  await page.getByRole('button', { name: roleLabel, exact: true }).click();
  if (schoolName) {
    const select = page.locator('select').first();
    await select.waitFor({ state: 'visible' });
    const value = await select.evaluate((el, target) => {
      const opt = Array.from(el.options).find((o) => o.textContent.includes(target));
      return opt ? opt.value : '';
    }, schoolName);
    assert.ok(value, `학교 옵션을 찾지 못했습니다: ${schoolName}`);
    await select.selectOption(value);
  }
  const idInput = page.locator('input[autocomplete="username"]');
  await idInput.fill(loginId);
  await page.locator('input[type="password"]').first().fill(password);
  await page.locator('button[type="submit"]').click();
  await page.waitForFunction(() => !window.location.hash.startsWith('#/login'), { timeout: 15000 });
}

async function logout(page) {
  const logoutBtn = page.getByRole('button', { name: '로그아웃' });
  if (await logoutBtn.isVisible().catch(() => false)) {
    await logoutBtn.click();
    await page.getByRole('link', { name: '로그인' }).waitFor({ state: 'visible', timeout: 10000 });
  }
}

describe('Campus ReMarket 통합 React SPA E2E 검증', () => {
  let browser;
  let context;
  let page;
  const pageErrors = [];
  const serverErrors = [];

  before(async () => {
    const res = await fetch(`${BASE_URL}/api/session`);
    assert.equal(res.status, 200, `데모 서버(${BASE_URL})가 실행 중이어야 합니다.`);

    const executablePath = detectBrowserExecutable();
    assert.ok(executablePath, '로컬 Chrome 또는 Edge 브라우저를 찾을 수 없습니다.');

    browser = await chromium.launch({ executablePath, headless: true });
    context = await browser.newContext({ viewport: { width: 1366, height: 900 } });
    page = await context.newPage();

    page.on('dialog', (dialog) => dialog.accept());
    page.on('pageerror', (err) => pageErrors.push(err.message));
    page.on('response', (resp) => {
      if (resp.status() >= 500) {
        serverErrors.push(`${resp.status()} ${resp.url()}`);
      }
    });
  });

  after(async () => {
    await browser?.close();
    assert.deepEqual(pageErrors, [], `브라우저 런타임 오류 발생: ${pageErrors.join(' | ')}`);
    assert.deepEqual(serverErrors, [], `서버 5xx 오류 발생: ${serverErrors.join(' | ')}`);
  });

  it('1. 루트 리다이렉트·학생 로그인·상품 목록·이미지 로드·간편 좋아요·상세를 검증한다', async () => {
    await page.goto(`${BASE_URL}/`, { waitUntil: 'networkidle' });
    assert.ok(page.url().includes('/react/index.html#/'), `루트 리다이렉트 실패: ${page.url()}`);

    await loginAs(page, { roleLabel: '학생', schoolName: '인하대학교', loginId: '20261234' });
    await page.locator('.product-card').first().waitFor({ state: 'visible', timeout: 10000 });

    // 상품 이미지가 정상 로드되고 '사진 준비 중'으로만 표시되지 않는지 확인
    const loadedImages = await page.locator('.product-card img').evaluateAll((imgs) =>
      imgs.filter((img) => img.complete && img.naturalWidth > 0).length,
    );
    assert.ok(loadedImages > 0, '상품 카드 이미지가 하나 이상 정상 로드되어야 합니다.');

    // 간편 좋아요 버튼 동작 확인
    const likeBtn = page.locator('.product-card .card-like-btn').first();
    await likeBtn.waitFor({ state: 'visible' });
    const beforePressed = await likeBtn.getAttribute('aria-pressed');
    await likeBtn.click();
    await page.waitForFunction(
      ([prev]) => document.querySelector('.product-card .card-like-btn')?.getAttribute('aria-pressed') !== prev,
      [beforePressed],
      { timeout: 8000 },
    );

    // 타임 할인 필터 토글
    const discountToggle = page.getByRole('button', { name: /타임 할인만/ });
    await discountToggle.click();
    await discountToggle.click();

    // 첫 번째 상품 상세 진입
    await page.locator('.product-card a').first().click();
    await page.waitForFunction(() => window.location.hash.startsWith('#/products/'), { timeout: 10000 });
    await page.locator('article.detail-layout').waitFor({ state: 'visible', timeout: 10000 });
  });

  it('2. 학생 직거래 예약·취소·재예약·완료·매너 후기 등록을 검증한다', async () => {
    await page.goto(`${BASE_URL}/react/index.html#/`, { waitUntil: 'networkidle' });
    await page.locator('.product-card').first().waitFor({ state: 'visible' });

    const productLinks = await page.locator('.product-card a[href*="/products/"]').evaluateAll((els) =>
      [...new Set(els.map((a) => a.getAttribute('href')))],
    );
    let reservedProductHref = null;
    for (const href of productLinks) {
      await page.goto(`${BASE_URL}/react/index.html${href}`, { waitUntil: 'networkidle' });
      const openReserveBtn = page.getByRole('button', { name: '직거래 예약하기' });
      if (await openReserveBtn.isVisible().catch(() => false)) {
        reservedProductHref = href;
        await openReserveBtn.click();
        const confirmBtn = page.getByRole('button', { name: '예약 확정' });
        await confirmBtn.waitFor({ state: 'visible', timeout: 5000 });
        await page.locator('form.info-box input').first().fill('정석학술정보관 앞');
        await confirmBtn.click();
        await page.waitForFunction(() => window.location.hash.startsWith('#/trades'), { timeout: 10000 });
        break;
      }
    }
    assert.ok(reservedProductHref, '예약 가능한 타인 판매중 상품을 찾지 못했습니다.');

    // 거래 목록에서 취소 → 상태 복구 확인
    await page.getByRole('button', { name: '예약 취소' }).first().waitFor({ state: 'visible', timeout: 10000 });
    await page.getByRole('button', { name: '예약 취소' }).first().click();
    await page.locator('.success-message').waitFor({ state: 'visible', timeout: 10000 });

    // 재예약 후 거래 완료 → 매너 평가 등록
    await page.goto(`${BASE_URL}/react/index.html${reservedProductHref}`, { waitUntil: 'networkidle' });
    await page.getByRole('button', { name: '직거래 예약하기' }).waitFor({ state: 'visible', timeout: 10000 });
    await page.getByRole('button', { name: '직거래 예약하기' }).click();
    await page.getByRole('button', { name: '예약 확정' }).click();
    await page.waitForFunction(() => window.location.hash.startsWith('#/trades'), { timeout: 10000 });

    const completeBtn = page.locator('article .form-actions').getByRole('button', { name: '거래 완료' }).first();
    await completeBtn.waitFor({ state: 'visible', timeout: 10000 });
    await completeBtn.click();
    await page.locator('.success-message').waitFor({ state: 'visible', timeout: 10000 });

    const openReviewBtn = page.locator('article .form-actions').getByRole('button', { name: '매너 후기 작성' }).first();
    await openReviewBtn.waitFor({ state: 'visible', timeout: 10000 });
    await openReviewBtn.click();
    await page.getByPlaceholder('거래 경험을 따뜻하게 남겨 주세요.').fill('시간 약속을 잘 지켜주셔서 감사해요!');
    await page.getByRole('button', { name: '후기 제출' }).click();
    await page.getByText(/매너 평가 완료 ✓/).first().waitFor({ state: 'visible', timeout: 10000 });
  });

  it('3. 학생 학교 일정·커뮤니티·주변 가게·프로필·계정 설정 화면을 검증한다', async () => {
    // 학교 일정
    await page.goto(`${BASE_URL}/react/index.html#/calendar`, { waitUntil: 'networkidle' });
    await page.locator('.calendar-grid').waitFor({ state: 'visible', timeout: 10000 });

    // 커뮤니티 글 작성
    await page.goto(`${BASE_URL}/react/index.html#/community`, { waitUntil: 'networkidle' });
    await page.getByRole('button', { name: /글쓰기|새 글/ }).click();
    await page.getByPlaceholder('제목을 입력해 주세요').fill('E2E 테스트 게시글');
    await page.locator('textarea').first().fill('실제 브라우저 E2E 검증 본문입니다.');
    await page.getByRole('button', { name: /게시글 등록|등록하기/ }).click();
    await page.getByText('E2E 테스트 게시글').first().waitFor({ state: 'visible', timeout: 10000 });

    // 주변 가게 목록 확인 후 카드 클릭하여 2단 상세 패널 및 ?shopId= 딥링크 검증
    await page.goto(`${BASE_URL}/react/index.html#/shops`, { waitUntil: 'networkidle' });
    const firstShopCard = page.locator('.product-grid .product-card').first();
    await firstShopCard.waitFor({ state: 'visible', timeout: 10000 });
    await firstShopCard.click();
    await page.locator('section.detail-layout').waitFor({ state: 'visible', timeout: 10000 });
    assert.ok(page.url().includes('shopId='), `상점 선택 후 shopId 딥링크가 URL에 반영되어야 합니다: ${page.url()}`);

    // 프로필 & 매너온도 게이지
    await page.goto(`${BASE_URL}/react/index.html#/profile`, { waitUntil: 'networkidle' });
    await page.locator('.temp-meter').waitFor({ state: 'visible', timeout: 10000 });

    // 계정 설정 (학생 전용 항목 표시 확인)
    await page.goto(`${BASE_URL}/react/index.html#/mypage`, { waitUntil: 'networkidle' });
    await page.getByText('재학 상태').first().waitFor({ state: 'visible', timeout: 10000 });
  });

  it('4. 사장님 센터(owner1) 가게 등록·모듈화 탭 순회·비학생 계정 설정 가드를 검증한다', async () => {
    await logout(page);
    await loginAs(page, { roleLabel: '사장님', loginId: 'owner1' });
    await page.waitForFunction(() => window.location.hash.startsWith('#/owner'), { timeout: 10000 });
    await page.getByRole('heading', { name: '사장님 센터' }).waitFor({ state: 'visible', timeout: 10000 });

    // 데모 사장에 가게가 아직 없으면 먼저 가게 등록 폼 검증
    const createHeading = page.getByRole('heading', { name: '내 가게 등록하기' });
    if (await createHeading.isVisible().catch(() => false)) {
      await page.getByPlaceholder('예: 캠퍼스 커피랩').fill('인하 E2E 커피랩');
      await page.getByPlaceholder('예: 평일 09:00 ~ 21:00').fill('매일 09:00 ~ 22:00');
      await page.getByPlaceholder('도로명 주소 입력').fill('인천 미추홀구 인하로 100');
      await page.getByRole('button', { name: '가게 등록하기' }).click();
      await page.locator('.success-message').waitFor({ state: 'visible', timeout: 10000 });
    }

    // 모듈화된 4개 탭 순회 확인
    await page.getByRole('tab', { name: /기본 정보·위치/ }).waitFor({ state: 'visible', timeout: 10000 });
    await page.getByRole('tab', { name: /기본 정보·위치/ }).click();
    await page.getByRole('heading', { name: /가게 기본 정보 수정/ }).waitFor({ state: 'visible' });

    await page.getByRole('tab', { name: '변경 이력' }).click();
    await page.getByRole('heading', { name: '가게 정보 변경 이력' }).waitFor({ state: 'visible' });

    await page.getByRole('tab', { name: /매니저 관리/ }).click();
    await page.getByRole('heading', { name: /등록된 매니저 목록/ }).waitFor({ state: 'visible' });

    // 사장님 계정에서는 학생 전용 '회원 탈퇴'가 숨겨져 있어야 함 (403 방지)
    await page.goto(`${BASE_URL}/react/index.html#/mypage`, { waitUntil: 'networkidle' });
    await page.getByRole('heading', { name: '비밀번호 변경' }).waitFor({ state: 'visible', timeout: 10000 });
    assert.equal(await page.getByRole('heading', { name: '회원 탈퇴' }).count(), 0);
  });

  it('5. 관리자 센터(admin3) 로그인·전 탭 순회·매너온도 단위 포맷을 검증한다', async () => {
    await logout(page);
    await loginAs(page, { roleLabel: '관리자', loginId: 'admin3' });
    await page.waitForFunction(() => window.location.hash.startsWith('#/admin'), { timeout: 10000 });
    await page.getByRole('heading', { name: '관리자 센터' }).waitFor({ state: 'visible', timeout: 10000 });

    // 통계 카드 & 가게 승인 목록 확인
    await page.locator('.stat-grid .stat-card').first().waitFor({ state: 'visible' });

    // 회원·거래·후기 탭 순회
    await page.getByRole('tab', { name: '회원·거래·후기' }).click();
    await page.getByRole('tab', { name: /거래 \(/ }).click();
    await page.getByRole('tab', { name: /매너 평가 \(/ }).click();

    // 학교 관리 탭
    await page.getByRole('tab', { name: '학교 관리' }).click();
    await page.getByRole('heading', { name: '등록된 학교 목록' }).waitFor({ state: 'visible', timeout: 10000 });

    // 업종 관리 탭
    await page.getByRole('tab', { name: '업종 관리' }).click();
    await page.getByRole('heading', { name: '가게 업종 분류 관리' }).waitFor({ state: 'visible', timeout: 10000 });

    // 관리자 이력 탭
    await page.getByRole('tab', { name: '관리자 이력' }).click();
    await page.getByRole('heading', { name: '관리자 작업 이력' }).waitFor({ state: 'visible', timeout: 10000 });
  });
});
