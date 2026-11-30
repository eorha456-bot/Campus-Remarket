import { request } from './client.js';

export const REVIEW_TAGS = ['시간엄수', '친절매너', '빠른응답', '상품상태좋음'];

export function getTrades() {
  return request('/api/trades');
}

export function createTrade(input, idempotencyKey) {
  const key = idempotencyKey
    || (typeof crypto !== 'undefined' && crypto.randomUUID ? crypto.randomUUID() : `res-${Date.now()}-${Math.random().toString(36).slice(2)}`);
  return request('/api/trades', {
    method: 'POST',
    headers: { 'Idempotency-Key': key },
    body: input,
  });
}

export function cancelTrade(orderId) {
  return request(`/api/trades/${encodeURIComponent(orderId)}/cancel`, { method: 'POST' });
}

export function completeTrade(orderId) {
  return request(`/api/trades/${encodeURIComponent(orderId)}/complete`, { method: 'POST' });
}

export function updateTradeMeeting(orderId, input) {
  return request(`/api/trades/${encodeURIComponent(orderId)}/meeting`, {
    method: 'PUT',
    body: input,
  });
}

export function getTradeRating(orderId) {
  return request(`/api/trades/${encodeURIComponent(orderId)}/rating`);
}

export function submitReview(input, csrfToken) {
  return request('/api/reviews', {
    method: 'POST',
    headers: csrfToken ? { 'X-CSRF-Token': csrfToken } : undefined,
    body: input,
  });
}

export function getUserReviews(userId) {
  return request(`/api/reviews/user/${encodeURIComponent(userId)}`);
}
