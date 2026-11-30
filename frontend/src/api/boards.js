import { request } from './client.js';

export const BOARD_CATEGORIES = [
  { id: 1, name: '학교' },
  { id: 2, name: '주변' },
  { id: 3, name: '취업팁' },
  { id: 4, name: '고민상담' },
  { id: 5, name: '제안' },
  { id: 6, name: '맛집 추천' },
  { id: 7, name: '술집 추천' },
  { id: 8, name: '가성비' },
  { id: 9, name: '공지' },
  { id: 10, name: '자유게시판' },
];

export function getBoards(categoryId) {
  const query = categoryId ? `?categoryId=${encodeURIComponent(categoryId)}` : '';
  return request(`/api/boards${query}`);
}

export function getBoard(id) {
  return request(`/api/boards/${encodeURIComponent(id)}`);
}

export function createBoard(input) {
  return request('/api/boards', { method: 'POST', body: input });
}

export function updateBoard(id, input) {
  return request(`/api/boards/${encodeURIComponent(id)}`, { method: 'PUT', body: input });
}

export function deleteBoard(id) {
  return request(`/api/boards/${encodeURIComponent(id)}`, { method: 'DELETE' });
}

export function getComments(postId) {
  return request(`/api/boards/${encodeURIComponent(postId)}/comments`);
}

export function createComment(postId, content) {
  return request(`/api/boards/${encodeURIComponent(postId)}/comments`, {
    method: 'POST',
    body: { content },
  });
}

export function deleteComment(postId, commentId) {
  return request(
    `/api/boards/${encodeURIComponent(postId)}/comments/${encodeURIComponent(commentId)}`,
    { method: 'DELETE' },
  );
}
