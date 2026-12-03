import { request } from './client.js';

export const CATEGORIES = ['전공서적', '조리·실습복', '제도·자격증', '노트북·디지털'];
export const MAX_PRODUCT_PHOTO_BYTES = 10 * 1024 * 1024;
export const ALLOWED_PRODUCT_PHOTO_TYPES = new Set([
  'image/jpeg',
  'image/jpg',
  'image/png',
  'image/webp',
  'image/gif',
]);

export function uploadProductPhoto(file) {
  const form = new FormData();
  form.append('photo', file);
  return request('/api/products/photos', { method: 'POST', body: form });
}

export function getProducts() {
  return request('/api/products');
}

export function getProduct(id) {
  return request(`/api/products/${encodeURIComponent(id)}`);
}

export function createProduct(input) {
  return request('/api/products', { method: 'POST', body: input });
}

export function updateProduct(id, input) {
  return request(`/api/products/${encodeURIComponent(id)}`, { method: 'PUT', body: input });
}

export function deleteProduct(id) {
  return request(`/api/products/${encodeURIComponent(id)}`, { method: 'DELETE' });
}

export function startDiscount(id, rate) {
  return request(`/api/products/${encodeURIComponent(id)}/discount`, {
    method: 'POST',
    body: { rate: Number(rate) },
  });
}

export function endDiscount(id) {
  return request(`/api/products/${encodeURIComponent(id)}/discount-end`, { method: 'POST' });
}

export function bumpProduct(id) {
  return request(`/api/products/${encodeURIComponent(id)}/bump`, { method: 'POST' });
}

export function getSellerProfile(saleId) {
  return request(`/api/products/${encodeURIComponent(saleId)}/seller-profile`);
}

function optionalPrice(value, fallback) {
  if (value === undefined) return fallback ?? null;
  if (value === '' || value === null) return null;
  return Number(value);
}

function optionalText(value, fallback) {
  if (value === undefined) return fallback ?? null;
  const trimmed = String(value ?? '').trim();
  return trimmed || null;
}

// PUT은 전체 수정이므로, 화면에서 편집하지 않는 사진·구입가도 보존한다.
export function productInput(form, existing = {}) {
  return {
    name: form.name.trim(),
    category: form.category,
    oprice: Number(form.oprice),
    location: form.location.trim(),
    detail: form.detail.trim(),
    photo1: optionalText(form.photo1, existing.photo1),
    photo2: optionalText(form.photo2, existing.photo2),
    photo3: optionalText(form.photo3, existing.photo3),
    buyprice: optionalPrice(form.buyprice, existing.buyprice),
    wishprice: optionalPrice(form.wishprice, existing.wishprice),
    freetimeBookingEnabled: form.freetimeBookingEnabled !== undefined
      ? Boolean(form.freetimeBookingEnabled)
      : (existing.freetimeBookingEnabled ?? true),
  };
}

export function ownsProduct(product, session) {
  if (!session.authenticated || session.member.role !== 'STUDENT') return false;
  return product.sellerMemberId != null
    ? Number(product.sellerMemberId) === Number(session.member.id)
    : product.seller === session.actorKey;
}
