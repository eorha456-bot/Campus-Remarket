import { useEffect } from 'react';
import { Link, NavLink, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { getSession, logout } from './api/client.js';
import { ErrorMessage, Loading } from './components/Feedback.jsx';
import ProductList from './pages/ProductList.jsx';
import ProductDetail from './pages/ProductDetail.jsx';
import ProductForm from './pages/ProductForm.jsx';
import CalendarPage from './pages/CalendarPage.jsx';

export default function App() {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const location = useLocation();
  const sessionQuery = useQuery({ queryKey: ['session'], queryFn: getSession });
  const session = sessionQuery.data;
  const signOut = useMutation({
    mutationFn: logout,
    onSuccess: () => {
      queryClient.cancelQueries();
      queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== 'session' });
      queryClient.setQueryData(['session'], { authenticated: false });
      navigate('/');
    },
  });

  useEffect(() => {
    window.scrollTo(0, 0);
  }, [location.pathname]);

  const loginNext = location.pathname.startsWith('/calendar') ? 'react-calendar' : 'react';

  return (
    <>
      <a className="skip-link" href="#main-content" onClick={(event) => {
        event.preventDefault();
        document.getElementById('main-content').focus();
      }}>본문으로 건너뛰기</a>
      <div className="notice">한 학기의 끝이, 누군가의 시작이 되도록.</div>
      <header className="site-header">
        <div className="header-row container">
          <Link className="brand" to="/" aria-label="캠퍼스 리마켓 홈">
            <b>R:</b><span>campus re:market<small>캠퍼스 리마켓</small></span>
          </Link>
          <div className="account-menu">
            {session?.authenticated ? (
              <>
                <span>{session.member.name}님</span>
                <a href="/mypage.html">계정 설정</a>
                <button className="button small" disabled={signOut.isPending} onClick={() => signOut.mutate()}>
                  {signOut.isPending ? '로그아웃 중…' : '로그아웃'}
                </button>
              </>
            ) : session && <a className="button small" href={`/login.html?next=${loginNext}`}>로그인 / 회원가입</a>}
          </div>
        </div>
        <nav className="main-nav container" aria-label="주요 서비스">
          <NavLink to="/" end>중고거래</NavLink>
          <NavLink to="/calendar">학교 일정</NavLink>
          <a href="/sales/selectAll#community">커뮤니티</a>
          <a href="/sales/selectAll#life">주변 가게</a>
          <a className="original-link" href="/sales/selectAll">전체 서비스 ↗</a>
        </nav>
      </header>
      <main id="main-content" className="container main-content" tabIndex={-1}>
        {signOut.isError && <ErrorMessage error={signOut.error} />}
        {sessionQuery.isPending ? <Loading /> : sessionQuery.isError ? (
          <ErrorMessage error={sessionQuery.error} retry={() => sessionQuery.refetch()} />
        ) : (
          <Routes key={`${session.member?.id ?? 'guest'}:${session.member?.schoolName ?? ''}`}>
            <Route path="/" element={<ProductList session={session} />} />
            <Route path="/products/new" element={<ProductForm session={session} />} />
            <Route path="/products/:id" element={<ProductDetail session={session} />} />
            <Route path="/products/:id/edit" element={<ProductForm session={session} />} />
            <Route path="/calendar" element={<CalendarPage session={session} />} />
            <Route path="*" element={<div className="panel feedback"><h1>페이지를 찾을 수 없어요</h1><Link to="/">상품 목록으로 돌아가기</Link></div>} />
          </Routes>
        )}
      </main>
      <footer className="site-footer container">
        <b>campus re:market</b><span>다시 쓰는 우리의 캠퍼스</span>
        <a href="/sales/selectAll">전체 서비스 보기 ↗</a>
      </footer>
    </>
  );
}
