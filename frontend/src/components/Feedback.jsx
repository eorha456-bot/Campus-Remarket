import { Link } from 'react-router-dom';

export const ROLE_LABELS = {
  STUDENT: '학생',
  OWNER: '사장님',
  MANAGER: '매니저',
  ADMIN: '관리자',
};

export const STUDENT_STATUS_LABELS = {
  ENROLLED: '재학생',
  GRADUATED: '졸업생',
};

export const TARGET_TYPE_LABELS = {
  SALE: '중고상품',
  POST: '게시글',
  COMMENT: '댓글',
  SHOP: '주변 가게',
};

export const TRADE_STATUS_LABELS = {
  RESERVED: '예약 중',
  COMPLETED: '거래 완료',
  CANCELED: '취소',
};

export const SENTIMENT_LABELS = {
  GOOD: '좋아요',
  BAD: '아쉬워요',
  NEUTRAL: '보통',
};

export const ADMIN_ACTION_LABELS = {
  APPROVAL: '공개 상태 변경',
  ASSIGNMENT: '사장 배정 변경',
};

export const NOTIF_CHANNEL_LABELS = {
  SMS: '문자',
  EMAIL: '이메일',
  KAKAO: '카카오톡',
};

export const NOTIF_STATUS_LABELS = {
  SENT: '발송 완료',
  DELIVERED: '발송 완료',
  PENDING: '대기 중',
  FAILED: '발송 실패',
  SETUP_REQUIRED: '서비스 설정 필요',
  DISABLED: '수신 꺼짐',
  SKIPPED: '건너뜀',
};

export function roleLabel(role) {
  return ROLE_LABELS[role] || role || '-';
}

export function studentStatusLabel(status) {
  return STUDENT_STATUS_LABELS[status] || status || '-';
}

export function targetTypeLabel(type) {
  return TARGET_TYPE_LABELS[type] || type || '-';
}

export function tradeStatusLabel(status) {
  return TRADE_STATUS_LABELS[status] || status || '-';
}

export function sentimentLabel(sentiment) {
  return SENTIMENT_LABELS[sentiment] || sentiment || '-';
}

export function adminActionLabel(action) {
  return ADMIN_ACTION_LABELS[action] || action || '-';
}

export function notifChannelLabel(channel) {
  return NOTIF_CHANNEL_LABELS[channel] || channel || '-';
}

export function notifStatusLabel(status) {
  return NOTIF_STATUS_LABELS[status] || status || '-';
}

export function formatTempDelta(delta) {
  const num = Number(delta || 0) / 10;
  return `${num > 0 ? '+' : ''}${num.toFixed(1)}°C`;
}

export function Loading({ children = '불러오는 중이에요…' }) {
  return <div className="panel feedback" role="status">{children}</div>;
}

export function ErrorMessage({ error, retry }) {
  return (
    <div className="error-message" role="alert">
      <p>{error?.message || '내용을 불러오지 못했어요.'}</p>
      {error?.status === 401 && <Link to="/login">다시 로그인하기</Link>}
      {retry && <button className="button small" type="button" onClick={retry}>다시 시도</button>}
    </div>
  );
}

export function StudentRequired({ session }) {
  return (
    <div className="panel feedback">
      <h2>학생 계정으로 이용해 주세요</h2>
      <p className="muted">이 기능은 로그인한 학생 회원이 이용할 수 있어요.</p>
      {!session?.authenticated && (
        <Link className="button primary" to="/login">로그인 / 회원가입</Link>
      )}
    </div>
  );
}

export function RoleRequired({ session, roles, title, description }) {
  const allowed = session?.authenticated && roles.includes(session.member?.role);
  if (allowed) return null;
  return (
    <div className="panel feedback">
      <h2>{title || '접근 권한이 필요해요'}</h2>
      <p className="muted">{description || '해당 역할 계정으로 로그인한 뒤 이용해 주세요.'}</p>
      {!session?.authenticated ? (
        <Link className="button primary" to="/login">로그인하기</Link>
      ) : (
        <Link className="button" to="/">홈으로 돌아가기</Link>
      )}
    </div>
  );
}

export function formatDateTime(value) {
  if (!value) return '-';
  const text = String(value).replace('T', ' ');
  return text.length > 16 ? text.slice(0, 16) : text;
}
