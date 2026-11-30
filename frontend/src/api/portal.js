import { request } from './client.js';

export const SHOP_STATUSES = ['영업중', '혼잡', '영업종료', '휴무'];

export function getOwnerDashboard() {
  return request('/api/owner/dashboard');
}

export function getOwnerHistory() {
  return request('/api/owner/shop/history');
}

export function createOwnerShop(input) {
  return request('/api/owner/shop', { method: 'POST', body: input });
}

export function updateOwnerShop(input) {
  return request('/api/owner/shop', { method: 'PUT', body: input });
}

export function updateOwnerOperations(input) {
  return request('/api/owner/shop/operations', { method: 'PUT', body: input });
}

export function updateOwnerStatus(status, version) {
  return request('/api/owner/shop/status', { method: 'PUT', body: { status, version } });
}

export function saveOwnerLocation(input) {
  return request('/api/owner/shop/location', { method: 'PUT', body: input });
}

export function getAdminDashboard() {
  return request('/api/admin/dashboard');
}

export function getAdminHistory() {
  return request('/api/admin/history');
}

export function approveShop(id, input) {
  return request(`/api/admin/shops/${encodeURIComponent(id)}/approval`, { method: 'PUT', body: input });
}

export function assignShopOwner(id, input) {
  return request(`/api/admin/shops/${encodeURIComponent(id)}/owner`, { method: 'PUT', body: input });
}

export function getAdminSchools() {
  return request('/api/admin/catalog/schools');
}

export function createAdminSchool(input) {
  return request('/api/admin/catalog/schools', { method: 'POST', body: input });
}

export function updateAdminSchool(id, input) {
  return request(`/api/admin/catalog/schools/${encodeURIComponent(id)}`, { method: 'PUT', body: input });
}

export function deleteAdminSchool(id, version) {
  return request(`/api/admin/catalog/schools/${encodeURIComponent(id)}?version=${encodeURIComponent(version ?? 0)}`, {
    method: 'DELETE',
  });
}

export function getAdminCategories() {
  return request('/api/admin/catalog/categories');
}

export function createAdminCategory(input) {
  return request('/api/admin/catalog/categories', { method: 'POST', body: input });
}

export function updateAdminCategory(id, input) {
  return request(`/api/admin/catalog/categories/${encodeURIComponent(id)}`, { method: 'PUT', body: input });
}

export function deleteAdminCategory(id, version) {
  return request(`/api/admin/catalog/categories/${encodeURIComponent(id)}?version=${encodeURIComponent(version ?? 0)}`, {
    method: 'DELETE',
  });
}

export function uploadSchoolImage(file) {
  const formData = new FormData();
  formData.append('file', file);
  return request('/api/admin/catalog/images', { method: 'POST', body: formData });
}
