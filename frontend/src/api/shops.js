import { request } from './client.js';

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
