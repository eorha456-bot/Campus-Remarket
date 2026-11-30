import { request } from './client.js';

export function getEvents() {
  return request('/api/campus/events');
}

export function createEvent(input, csrfToken) {
  return request('/api/campus/events', {
    method: 'POST',
    headers: { 'X-CSRF-Token': csrfToken },
    body: input,
  });
}

export function getOfficialEvents() {
  return request('/preview/campus-events.json');
}
