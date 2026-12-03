import { request } from './client.js';

export const FREE_TIME_DAYS = [
  { day: 1, label: '월' },
  { day: 2, label: '화' },
  { day: 3, label: '수' },
  { day: 4, label: '목' },
  { day: 5, label: '금' },
];

export const FREE_TIME_HOURS = [9, 10, 11, 12, 13, 14, 15, 16, 17];

export function slotKey(dayOfWeek, hourSlot) {
  return `${dayOfWeek}-${hourSlot}`;
}

export function getMyFreeTime() {
  return request('/api/freetime/me');
}

export function saveMyFreeTime(slots) {
  return request('/api/freetime/me', {
    method: 'PUT',
    body: { slots },
  });
}

export function getMatchingProductIds() {
  return request('/api/freetime/matches/products');
}

export function getProductFreeTimeMatch(saleId) {
  return request(`/api/freetime/matches/products/${saleId}`);
}
