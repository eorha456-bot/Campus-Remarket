import { request } from './client.js';

export function getMyProfile() {
  return request('/api/profiles/me');
}

export function getEngagementState(targets) {
  if (!targets || targets.length === 0) return Promise.resolve([]);
  return request(`/api/engagement/state?targets=${encodeURIComponent(targets.join(','))}`);
}

export function toggleEngagement(type, id, kind, active) {
  return request(
    `/api/engagement/${encodeURIComponent(type)}/${encodeURIComponent(id)}/${encodeURIComponent(kind)}`,
    { method: 'PUT', body: { active: Boolean(active) } },
  );
}

export function getMyLikes(type = 'ALL', page = 0) {
  return request(`/api/engagement/likes?type=${encodeURIComponent(type)}&page=${encodeURIComponent(page)}`);
}

export function getMyBookmarks(type = 'ALL', page = 0) {
  return request(`/api/engagement/bookmarks?type=${encodeURIComponent(type)}&page=${encodeURIComponent(page)}`);
}

export function getNotifications() {
  return request('/api/notifications');
}

export function getNotificationSettings() {
  return request('/api/notifications/settings');
}

export function updateNotificationSettings(input) {
  return request('/api/notifications/settings', { method: 'PUT', body: input });
}

export function markNotificationRead(id) {
  return request(`/api/notifications/${encodeURIComponent(id)}/read`, { method: 'POST' });
}

export function retryNotification(id) {
  return request(`/api/notifications/${encodeURIComponent(id)}/retry`, { method: 'POST' });
}
