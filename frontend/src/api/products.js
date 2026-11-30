import { request } from './client.js';

export const CATEGORIES = ['전공서적', '조리·실습복', '제도·자격증', '노트북·디지털'];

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

// PUT은 전체 수정이므로, 화면에서 편집하지 않는 사진·구입가도 보존한다.
export function productInput(form, existing = {}) {
  return {
    name: form.name.trim(),
    category: form.category,
    oprice: Number(form.oprice),
    location: form.location.trim(),
    detail: form.detail.trim(),
    photo1: existing.photo1 ?? null,
    photo2: existing.photo2 ?? null,
    photo3: existing.photo3 ?? null,
    buyprice: existing.buyprice ?? null,
    wishprice: existing.wishprice ?? null,
  };
}

export function ownsProduct(product, session) {
  if (!session.authenticated || session.member.role !== 'STUDENT') return false;
  return product.sellerMemberId != null
    ? Number(product.sellerMemberId) === Number(session.member.id)
    : product.seller === session.actorKey;
}
