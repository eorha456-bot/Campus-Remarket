export class ApiError extends Error {
  constructor(message, status) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
  }
}

const SAFE_METHODS = new Set(['GET', 'HEAD', 'OPTIONS', 'TRACE']);

// 화면에서는 이 함수에 주소와 입력값을 주고, 응답 데이터만 받는다.
export async function request(path, options = {}) {
  const headers = new Headers(options.headers);
  const method = (options.method || 'GET').toUpperCase();
  if (!SAFE_METHODS.has(method) && !headers.has('X-Account-CSRF') && !headers.has('X-CSRF-Token')) {
    const csrf = await request('/api/security/csrf');
    headers.set(csrf.headerName, csrf.token);
    if (csrf.headerName !== 'X-CSRF-Token') {
      headers.set('X-CSRF-Token', csrf.token);
    }
  }
  const hasBody = options.body !== undefined;
  const isFormData = typeof FormData !== 'undefined' && options.body instanceof FormData;
  if (hasBody && !isFormData) headers.set('Content-Type', 'application/json');

  let response;
  try {
    response = await fetch(path, {
      ...options,
      credentials: 'same-origin',
      cache: 'no-store',
      headers,
      body: hasBody ? (isFormData ? options.body : JSON.stringify(options.body)) : undefined,
    });
  } catch (error) {
    if (error.name === 'AbortError') throw error;
    throw new ApiError('서버에 연결하지 못했어요. 연결을 확인한 뒤 다시 시도해 주세요.', 0);
  }

  const text = await response.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      throw new ApiError('서버 응답을 읽지 못했어요. 다시 시도해 주세요.', response.status);
    }
  }

  if (!response.ok) {
    const fallback = response.status === 401
      ? '로그인이 필요해요. 다시 로그인해 주세요.'
      : response.status >= 500
        ? '백엔드 서버와 통신하지 못했어요. Spring Boot 서버가 실행 중인지 확인한 뒤 다시 시도해 주세요.'
        : '요청을 처리하지 못했어요. 다시 확인해 주세요.';
    throw new ApiError(data?.message || fallback, response.status);
  }
  // DELETE 등 본문이 없는 정상 응답도 처리한다.
  return data;
}

export function getSession() {
  return request('/api/session');
}

export async function logout() {
  const csrf = await request('/api/security/csrf');
  return request('/api/members/logout', {
    method: 'POST',
    headers: { [csrf.headerName]: csrf.token },
  });
}
