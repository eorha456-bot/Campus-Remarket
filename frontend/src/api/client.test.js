import test from 'node:test';
import assert from 'node:assert/strict';
import { ApiError, logout, request } from './client.js';
import { createEvent } from './events.js';
import { ownsProduct, productInput, uploadProductPhoto } from './products.js';
import { deleteShopReview, refreshShopReviewSummary, saveShopReview } from './shops.js';
import { submitReview } from './trades.js';

test('DELETE의 빈 성공 응답을 JSON 오류 없이 처리하고 CSRF 토큰을 자동 첨부한다', async (context) => {
  const calls = [];
  context.mock.method(globalThis, 'fetch', async (path, options) => {
    calls.push({ path, options });
    return path.endsWith('/csrf')
      ? Response.json({ headerName: 'X-Account-CSRF', token: 'delete-csrf-token' })
      : new Response(null, { status: 204 });
  });
  assert.equal(await request('/api/products/10', { method: 'DELETE' }), null);
  assert.deepEqual(calls.map((call) => call.path), ['/api/security/csrf', '/api/products/10']);
  assert.equal(calls[1].options.headers.get('X-Account-CSRF'), 'delete-csrf-token');
});

test('서버의 권한 오류 상태와 한국어 설명을 보존한다', async (context) => {
  context.mock.method(globalThis, 'fetch', async () => new Response(JSON.stringify({ message: '본인 상품만 수정할 수 있습니다.' }), { status: 403 }));
  await assert.rejects(request('/api/products/10'), (error) => {
    assert.ok(error instanceof ApiError);
    assert.equal(error.status, 403);
    assert.match(error.message, /본인 상품/);
    return true;
  });
});

test('API 주소가 잘못되어 HTML이 오면 성공 데이터로 취급하지 않는다', async (context) => {
  context.mock.method(globalThis, 'fetch', async () => new Response('<html>login</html>'));
  await assert.rejects(request('/api/products'), /서버 응답/);
});

test('네트워크 오류는 입력 폼에 표시할 한국어 오류로 전달한다', async (context) => {
  context.mock.method(globalThis, 'fetch', async () => { throw new TypeError('offline'); });
  await assert.rejects(request('/api/products'), (error) => error.status === 0 && error.message.includes('연결'));
});

test('로그아웃 직전에 새 계정 CSRF 토큰을 받아 세션과 함께 보낸다', async (context) => {
  const calls = [];
  context.mock.method(globalThis, 'fetch', async (path, options) => {
    calls.push({ path, options });
    return path.endsWith('/csrf')
      ? Response.json({ headerName: 'X-Account-CSRF', token: 'fresh-account-token' })
      : new Response(null, { status: 204 });
  });
  await logout();
  assert.deepEqual(calls.map((call) => call.path), ['/api/security/csrf', '/api/members/logout']);
  assert.equal(calls[1].options.headers.get('X-Account-CSRF'), 'fresh-account-token');
  assert.equal(calls[1].options.credentials, 'same-origin');
});

test('학교 행사 등록은 계정 토큰과 구분된 행사 토큰을 전달한다', async (context) => {
  let sent;
  context.mock.method(globalThis, 'fetch', async (path, options) => {
    sent = { path, options };
    return Response.json({ title: '학과 MT' }, { status: 201 });
  });
  const input = { title: '학과 MT', start: '2026-12-11', category: '행사', location: '정문', audience: '학과 학생' };
  await createEvent(input, 'event-token');
  assert.equal(sent.path, '/api/campus/events');
  assert.equal(sent.options.headers.get('X-CSRF-Token'), 'event-token');
  assert.equal(sent.options.headers.has('X-Account-CSRF'), false);
  assert.deepEqual(JSON.parse(sent.options.body), input);
});

test('상품 수정에서 미편집 사진과 구입가를 잃지 않고 작성자 값은 보내지 않는다', () => {
  const input = productInput({ name: ' 책 ', category: '전공서적', oprice: '1000', location: '', detail: ' 깨끗함 ' }, {
    photo1: '/photo1.jpg', photo2: '/photo2.jpg', photo3: '/photo3.jpg',
    buyprice: 20000, wishprice: 900, sellerMemberId: 100, schoolId: 2,
  });
  assert.equal(input.photo2, '/photo2.jpg');
  assert.equal(input.buyprice, 20000);
  assert.equal(input.wishprice, 900);
  assert.equal(input.name, '책');
  assert.equal(input.oprice, 1000);
  assert.equal(input.freetimeBookingEnabled, true);
  assert.equal(Object.hasOwn(input, 'schoolId'), false);
  assert.equal(Object.hasOwn(input, 'sellerMemberId'), false);

  const disabledInput = productInput(
    { name: '책', category: '전공서적', oprice: '1000', location: '', detail: '', freetimeBookingEnabled: false },
    { freetimeBookingEnabled: true },
  );
  assert.equal(disabledInput.freetimeBookingEnabled, false);

  const preservedDisabled = productInput(
    { name: '책', category: '전공서적', oprice: '1000', location: '', detail: '' },
    { freetimeBookingEnabled: false },
  );
  assert.equal(preservedDisabled.freetimeBookingEnabled, false);
});

test('본인 학생 상품에만 편집 버튼을 표시한다', () => {
  const session = { authenticated: true, member: { id: 12, role: 'STUDENT' }, actorKey: 'student:12' };
  assert.equal(ownsProduct({ sellerMemberId: 12 }, session), true);
  assert.equal(ownsProduct({ sellerMemberId: 13 }, session), false);
  assert.equal(ownsProduct({ seller: 'student:12' }, session), true);
  assert.equal(ownsProduct({ sellerMemberId: 12 }, { authenticated: false }), false);
  assert.equal(ownsProduct({ sellerMemberId: 12 }, { authenticated: true, member: { id: 12, role: 'ADMIN' } }), false);
});

test('자동 CSRF 발급 시 X-Account-CSRF와 X-CSRF-Token 헤더를 함께 첨부한다', async (context) => {
  const calls = [];
  context.mock.method(globalThis, 'fetch', async (path, options) => {
    calls.push({ path, options });
    return path.endsWith('/csrf')
      ? Response.json({ headerName: 'X-Account-CSRF', token: 'shared-csrf-token' })
      : Response.json({ ok: true });
  });
  await request('/api/owner/shop/status', { method: 'PUT', body: { status: '영업중', version: 1 } });
  assert.equal(calls[1].options.headers.get('X-Account-CSRF'), 'shared-csrf-token');
  assert.equal(calls[1].options.headers.get('X-CSRF-Token'), 'shared-csrf-token');
  assert.equal(calls[1].options.headers.get('Content-Type'), 'application/json');
});

test('FormData 업로드 요청에서는 JSON Content-Type을 강제하지 않고 원본 FormData를 전송한다', async (context) => {
  const calls = [];
  context.mock.method(globalThis, 'fetch', async (path, options) => {
    calls.push({ path, options });
    return path.endsWith('/csrf')
      ? Response.json({ headerName: 'X-Account-CSRF', token: 'upload-csrf' })
      : Response.json({ name: 'school.png' });
  });
  const formData = new FormData();
  formData.append('file', new Blob(['png'], { type: 'image/png' }), 'school.png');
  const result = await request('/api/admin/catalog/images', { method: 'POST', body: formData });
  assert.equal(result.name, 'school.png');
  assert.equal(calls[1].options.headers.has('Content-Type'), false);
  assert.equal(calls[1].options.body, formData);
});

test('백엔드 미실행 등으로 빈 500 응답이 오면 서버 실행 안내 오류를 전달한다', async (context) => {
  context.mock.method(globalThis, 'fetch', async () => new Response(null, { status: 500 }));
  await assert.rejects(request('/api/session'), (error) => {
    assert.ok(error instanceof ApiError);
    assert.equal(error.status, 500);
    assert.match(error.message, /Spring Boot/);
    return true;
  });
});

test('거래 후기 제출은 평가 전용 X-CSRF-Token을 전달하고 계정 CSRF로 덮어쓰지 않는다', async (context) => {
  const calls = [];
  context.mock.method(globalThis, 'fetch', async (path, options) => {
    calls.push({ path, options });
    return Response.json({ orderId: 'ord-1', score: 5 });
  });
  await submitReview({ orderId: 'ord-1', score: 5, attitude: '친절매너', content: '좋아요' }, 'rating-csrf-123');
  assert.equal(calls.length, 1);
  assert.equal(calls[0].path, '/api/reviews');
  assert.equal(calls[0].options.headers.get('X-CSRF-Token'), 'rating-csrf-123');
});

test('가게 리뷰 저장·삭제·AI 요약 새로고침은 CSRF 토큰과 정리된 페이로드를 전송한다', async (context) => {
  const calls = [];
  context.mock.method(globalThis, 'fetch', async (path, options) => {
    calls.push({ path, options });
    if (path.endsWith('/csrf')) {
      return Response.json({ headerName: 'X-Account-CSRF', token: 'shop-review-csrf' });
    }
    return Response.json({ ok: true });
  });

  await saveShopReview(7, { rating: '5', tags: ['가성비', '양많음'], content: '  양이 정말 푸짐해요!  ' });
  await deleteShopReview(7, 42);
  await refreshShopReviewSummary(7);

  const mutations = calls.filter((c) => !c.path.endsWith('/csrf'));
  assert.deepEqual(
    mutations.map((c) => `${c.options.method} ${c.path}`),
    [
      'POST /api/shops/7/reviews',
      'DELETE /api/shops/7/reviews/42',
      'POST /api/shops/7/reviews/summary/refresh',
    ],
  );
  assert.deepEqual(JSON.parse(mutations[0].options.body), {
    rating: 5,
    tags: ['가성비', '양많음'],
    content: '양이 정말 푸짐해요!',
  });
  assert.equal(mutations[0].options.headers.get('X-Account-CSRF'), 'shop-review-csrf');
});

test('상품 사진 업로드는 FormData(photo)와 CSRF 토큰을 전송하고 JSON Content-Type을 강제하지 않는다', async (context) => {
  const calls = [];
  context.mock.method(globalThis, 'fetch', async (path, options = {}) => {
    calls.push({ path, options });
    if (path.endsWith('/csrf')) {
      return Response.json({ headerName: 'X-Account-CSRF', token: 'photo-csrf' });
    }
    return Response.json({ name: 'sample.png', url: '/api/products/photo/sample.png' }, { status: 201 });
  });

  const blob = new Blob(['fake-png'], { type: 'image/png' });
  const result = await uploadProductPhoto(blob);

  assert.equal(result.url, '/api/products/photo/sample.png');
  const upload = calls.find((c) => c.path === '/api/products/photos');
  assert.ok(upload);
  assert.equal(upload.options.method, 'POST');
  assert.ok(upload.options.body instanceof FormData);
  assert.ok(upload.options.body.get('photo'));
  assert.equal(upload.options.headers.get('Content-Type'), null);
  assert.equal(upload.options.headers.get('X-Account-CSRF'), 'photo-csrf');
});

test('공강 시간표 저장과 상품별 공강 매칭 API는 CSRF와 올바른 경로·페이로드를 사용한다', async (context) => {
  const { getMatchingProductIds, getProductFreeTimeMatch, saveMyFreeTime } = await import('./freetime.js');
  const calls = [];
  context.mock.method(globalThis, 'fetch', async (path, options = {}) => {
    calls.push({ path, options });
    if (path.endsWith('/csrf')) {
      return Response.json({ headerName: 'X-Account-CSRF', token: 'freetime-csrf' });
    }
    if (path === '/api/freetime/me') {
      return Response.json({ slots: [{ dayOfWeek: 2, hourSlot: 13 }], windows: [] });
    }
    if (path === '/api/freetime/matches/products') {
      return Response.json({ mySlotCount: 1, matchingSaleIds: [101, 102] });
    }
    return Response.json({ saleId: 101, mySlotCount: 1, sellerSlotCount: 2, sellerWindows: [], overlaps: [] });
  });

  await saveMyFreeTime([{ dayOfWeek: 2, hourSlot: 13 }]);
  const listMatch = await getMatchingProductIds();
  const detailMatch = await getProductFreeTimeMatch(101);

  const putCall = calls.find((c) => c.path === '/api/freetime/me' && c.options.method === 'PUT');
  assert.ok(putCall);
  assert.equal(putCall.options.headers.get('X-Account-CSRF'), 'freetime-csrf');
  assert.deepEqual(JSON.parse(putCall.options.body), { slots: [{ dayOfWeek: 2, hourSlot: 13 }] });
  assert.deepEqual(listMatch.matchingSaleIds, [101, 102]);
  assert.equal(detailMatch.saleId, 101);
});


