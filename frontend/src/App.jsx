import { lazy, Suspense, useEffect } from 'react';
import { Link, NavLink, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { getSession, logout } from './api/client.js';
import { getNotifications } from './api/social.js';
import ErrorBoundary from './components/ErrorBoundary.jsx';
import { ErrorMessage, Loading, roleLabel } from './components/Feedback.jsx';
import ProductList from './pages/ProductList.jsx';

const ProductDetail = lazy(() => import('./pages/ProductDetail.jsx'));
const ProductForm = lazy(() => import('./pages/ProductForm.jsx'));
const CalendarPage = lazy(() => import('./pages/CalendarPage.jsx'));
const LoginPage = lazy(() => import('./pages/LoginPage.jsx'));
const SignupPage = lazy(() => import('./pages/SignupPage.jsx'));
const MyPage = lazy(() => import('./pages/MyPage.jsx'));
const TradesPage = lazy(() => import('./pages/TradesPage.jsx'));
const CommunityPage = lazy(() => import('./pages/CommunityPage.jsx'));
const ShopsPage = lazy(() => import('./pages/ShopsPage.jsx'));
const ProfilePage = lazy(() => import('./pages/ProfilePage.jsx'));
const OwnerPortalPage = lazy(() => import('./pages/OwnerPortalPage.jsx'));
const AdminPortalPage = lazy(() => import('./pages/AdminPortalPage.jsx'));

export default function App() {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const location = useLocation();
  const sessionQuery = useQuery({ queryKey: ['session'], queryFn: getSession });
  const session = sessionQuery.data;
  const role = session?.authenticated ? session.member?.role : null;

  const notifQuery = useQuery({
    queryKey: ['notifications', session?.member?.id],
    queryFn: getNotifications,
    enabled: role === 'STUDENT',
    refetchInterval: 15000,
  });
  const unreadNotifCount = (notifQuery.data || []).filter((n) => !n.readAt).length;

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

  const loginLink = location.pathname && location.pathname !== '/login' && location.pathname !== '/signup'
    ? `/login?next=${encodeURIComponent(location.pathname)}`
    : '/login';

  return (
    <>
      <a className="skip-link" href="#main-content" onClick={(event) => {
        event.preventDefault();
        document.getElementById('main-content')?.focus();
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
                <span className="badge">{roleLabel(role)}</span>
                <span>{session.member.name}님</span>
                <Link className="text-link" to="/mypage">계정 설정</Link>
                <button className="button small" disabled={signOut.isPending} onClick={() => signOut.mutate()}>
                  {signOut.isPending ? '로그아웃 중…' : '로그아웃'}
                </button>
              </>
            ) : session && (
              <>
                <Link className="button small" to={loginLink}>로그인</Link>
                <Link className="button small primary" to="/signup">회원가입</Link>
              </>
            )}
          </div>
        </div>
        <nav className="main-nav container" aria-label="주요 서비스">
          <NavLink to="/" end>중고거래</NavLink>
          <NavLink to="/calendar">학교 일정</NavLink>
          <NavLink to="/community">커뮤니티</NavLink>
          <NavLink to="/shops">주변 가게</NavLink>
          {role === 'STUDENT' && (
            <NavLink to="/trades">
              거래·알림
              {unreadNotifCount > 0 && (
                <span className="nav-badge" aria-label={`읽지 않은 알림 ${unreadNotifCount}건`}>
                  {unreadNotifCount > 99 ? '99+' : unreadNotifCount}
                </span>
              )}
            </NavLink>
          )}
          {role === 'STUDENT' && <NavLink to="/profile">프로필</NavLink>}
          {(role === 'OWNER' || role === 'MANAGER') && <NavLink to="/owner">사장님 센터</NavLink>}
          {role === 'ADMIN' && <NavLink to="/admin">관리자 센터</NavLink>}
        </nav>
      </header>
      <main id="main-content" className="container main-content" tabIndex={-1}>
        {signOut.isError && <ErrorMessage error={signOut.error} />}
        {sessionQuery.isPending ? <Loading /> : sessionQuery.isError ? (
          <ErrorMessage error={sessionQuery.error} retry={() => sessionQuery.refetch()} />
        ) : (
          <ErrorBoundary resetKey={`${location.pathname}${location.search}`}>
            <Suspense fallback={<Loading label="화면을 불러오는 중이에요…" />}>
              <Routes key={`${session.member?.id ?? 'guest'}:${session.member?.schoolName ?? ''}:${role ?? ''}`}>
                <Route path="/" element={<ProductList session={session} />} />
                <Route path="/products/new" element={<ProductForm session={session} />} />
                <Route path="/products/:id" element={<ProductDetail session={session} />} />
                <Route path="/products/:id/edit" element={<ProductForm session={session} />} />
                <Route path="/calendar" element={<CalendarPage session={session} />} />
                <Route path="/community" element={<CommunityPage session={session} />} />
                <Route path="/community/:id" element={<CommunityPage session={session} />} />
                <Route path="/shops" element={<ShopsPage session={session} />} />
                <Route path="/trades" element={<TradesPage session={session} />} />
                <Route path="/profile" element={<ProfilePage session={session} />} />
                <Route path="/profile/sale/:saleId" element={<ProfilePage session={session} />} />
                <Route path="/mypage" element={<MyPage session={session} />} />
                <Route path="/login" element={<LoginPage session={session} />} />
                <Route path="/signup" element={<SignupPage session={session} />} />
                <Route path="/owner" element={<OwnerPortalPage session={session} />} />
                <Route path="/admin" element={<AdminPortalPage session={session} />} />
                <Route path="*" element={
                  <div className="panel feedback">
                    <h1>페이지를 찾을 수 없어요</h1>
                    <Link className="button primary" to="/">상품 목록으로 돌아가기</Link>
                  </div>
                } />
              </Routes>
            </Suspense>
          </ErrorBoundary>
        )}
      </main>
      <footer className="site-footer container">
        <b>campus re:market</b>
        <span>다시 쓰는 우리의 캠퍼스</span>
        <a href="/sales/selectAll">기존 HTML 화면 ↗</a>
      </footer>
    </>
  );
}
