import { request } from './client.js';

export function getSchools() {
  return request('/api/members/schools');
}

export function sendEmailCode(schoolId, email) {
  return request('/api/members/email/code', {
    method: 'POST',
    body: { schoolId: schoolId ? Number(schoolId) : null, email: email.trim() },
  });
}

export function verifyEmailCode(email, code) {
  return request('/api/members/email/verify', {
    method: 'POST',
    body: { email: email.trim(), code: code.trim() },
  });
}

export function signupStudent(input) {
  return request('/api/members/signup', { method: 'POST', body: input });
}

export function signupOwnerMultipart(formData) {
  return request('/api/members/signup/owner', { method: 'POST', body: formData });
}

export function login(credentials) {
  return request('/api/members/login', { method: 'POST', body: credentials });
}

export function getMe() {
  return request('/api/members/me');
}

export function updatePhone(phone) {
  return request('/api/members/me', { method: 'PUT', body: { phone } });
}

export function updateName(name) {
  return request('/api/members/me/name', { method: 'PUT', body: { name } });
}

export function updateStudentStatus(studentStatus) {
  return request('/api/members/me/status', { method: 'PUT', body: { studentStatus } });
}

export function withdrawAccount(password) {
  return request('/api/members/me/withdraw', { method: 'POST', body: { password } });
}

export function getManagers() {
  return request('/api/members/managers');
}

export function addManager(input) {
  return request('/api/members/managers', { method: 'POST', body: input });
}

export function deleteManager(id) {
  return request(`/api/members/managers/${encodeURIComponent(id)}`, { method: 'DELETE' });
}

export function getAccountStatus() {
  return request('/api/account/status');
}

export function sendRecoveryCode(email, purpose) {
  return request('/api/account/code', { method: 'POST', body: { email, purpose } });
}

export function verifyRecoveryCode(input) {
  return request('/api/account/verify', { method: 'POST', body: input });
}

export function changePassword(oldPassword, password) {
  return request('/api/account/password', { method: 'POST', body: { oldPassword, password } });
}
