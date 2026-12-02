import { request } from './client.js';

export const SHOP_REVIEW_TAGS = [
  '가성비',
  '양많음',
  '혼밥추천',
  '친절함',
  '청결함',
  '학생할인',
  '웨이팅있음',
  '재방문의사',
];

export function getShops() {
  return request('/api/shops');
}

export function getBusinessCategories() {
  return request('/api/business-categories');
}

export function getCampus() {
  return request('/api/campus');
}

export function searchAddress(address) {
  return request(`/api/location/search?address=${encodeURIComponent(address)}`);
}

export function getShopReviews(shopId) {
  return request(`/api/shops/${encodeURIComponent(shopId)}/reviews`);
}

export function saveShopReview(shopId, input) {
  return request(`/api/shops/${encodeURIComponent(shopId)}/reviews`, {
    method: 'POST',
    body: {
      rating: Number(input.rating),
      tags: Array.isArray(input.tags) ? input.tags : [],
      content: String(input.content || '').trim(),
    },
  });
}

export function deleteShopReview(shopId, reviewId) {
  return request(
    `/api/shops/${encodeURIComponent(shopId)}/reviews/${encodeURIComponent(reviewId)}`,
    { method: 'DELETE' },
  );
}

export function refreshShopReviewSummary(shopId) {
  return request(`/api/shops/${encodeURIComponent(shopId)}/reviews/summary/refresh`, {
    method: 'POST',
  });
}
