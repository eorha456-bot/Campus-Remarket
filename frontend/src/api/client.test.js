import test from 'node:test';
import assert from 'node:assert/strict';
import { ApiError, logout, request } from './client.js';
import { createEvent } from './events.js';
import { ownsProduct, productInput } from './products.js';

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
  assert.equal(Object.hasOwn(input, 'schoolId'), false);
  assert.equal(Object.hasOwn(input, 'sellerMemberId'), false);
});

test('본인 학생 상품에만 편집 버튼을 표시한다', () => {
  const session = { authenticated: true, member: { id: 12, role: 'STUDENT' }, actorKey: 'student:12' };
  assert.equal(ownsProduct({ sellerMemberId: 12 }, session), true);
  assert.equal(ownsProduct({ sellerMemberId: 13 }, session), false);
  assert.equal(ownsProduct({ seller: 'student:12' }, session), true);
  assert.equal(ownsProduct({ sellerMemberId: 12 }, { authenticated: false }), false);
  assert.equal(ownsProduct({ sellerMemberId: 12 }, { authenticated: true, member: { id: 12, role: 'ADMIN' } }), false);
});
