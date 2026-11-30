export function Loading({ children = '불러오는 중이에요…' }) {
  return <div className="panel feedback" role="status">{children}</div>;
}

export function ErrorMessage({ error, retry }) {
  return (
    <div className="error-message" role="alert">
      <p>{error?.message || '내용을 불러오지 못했어요.'}</p>
      {error?.status === 401 && <a href="/login.html?next=react">다시 로그인하기</a>}
      {retry && <button className="button" onClick={retry}>다시 시도</button>}
    </div>
  );
}

export function StudentRequired({ session, next = 'react-create' }) {
  return (
    <div className="panel feedback">
      <h2>학생 계정으로 이용해 주세요</h2>
      <p className="muted">상품과 학교 행사는 로그인한 학생이 등록할 수 있어요.</p>
      {!session.authenticated && (
        <a className="button primary" href={`/login.html?next=${next}`}>로그인 / 회원가입</a>
      )}
    </div>
  );
}
