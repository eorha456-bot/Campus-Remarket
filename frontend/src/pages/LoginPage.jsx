import { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  getAccountStatus,
  getSchools,
  login,
  sendRecoveryCode,
  verifyRecoveryCode,
} from '../api/auth.js';
import { ErrorMessage, roleLabel } from '../components/Feedback.jsx';

const ROLES = [
  { value: 'STUDENT', label: '학생' },
  { value: 'OWNER', label: '사장님' },
  { value: 'MANAGER', label: '매니저' },
  { value: 'ADMIN', label: '관리자' },
];

function checkImageExists(url) {
  return new Promise((resolve) => {
    const img = new Image();
    img.onload = () => resolve(true);
    img.onerror = () => resolve(false);
    img.src = url;
  });
}

function SchoolCampusBanner({ school }) {
  const [banner, setBanner] = useState({ photoUrl: '', mapUrl: '', showingMap: false });

  useEffect(() => {
    if (!school?.name) {
      setBanner({ photoUrl: '', mapUrl: '', showingMap: false });
      return undefined;
    }
    let cancelled = false;
    const photoCandidate = school.photo
      ? `/api/school-images/${encodeURIComponent(school.photo)}`
      : `/school-photos/${encodeURIComponent(school.name)}.jpg`;
    const mapCandidate = school.mapImage
      ? `/api/school-images/${encodeURIComponent(school.mapImage)}`
      : `/school-photos/${encodeURIComponent(`${school.name}-약도`)}.jpg`;

    Promise.all([checkImageExists(photoCandidate), checkImageExists(mapCandidate)]).then(
      ([hasPhoto, hasMap]) => {
        if (cancelled) return;
        if (!hasPhoto && !hasMap) {
          setBanner({ photoUrl: '', mapUrl: '', showingMap: false });
          return;
        }
        setBanner({
          photoUrl: hasPhoto ? photoCandidate : mapCandidate,
          mapUrl: hasPhoto && hasMap ? mapCandidate : '',
          showingMap: !hasPhoto,
        });
      },
    );

    return () => {
      cancelled = true;
    };
  }, [school?.id, school?.name, school?.photo, school?.mapImage]);

  if (!banner.photoUrl) return null;

  const isMap = banner.showingMap && banner.mapUrl;
  const activeSrc = isMap ? banner.mapUrl : banner.photoUrl;

  return (
    <div className={`school-banner ${isMap ? 'map-mode' : ''}`}>
      {isMap ? (
        <a href={activeSrc} target="_blank" rel="noreferrer" title="새 탭에서 약도 크게 보기">
          <img src={activeSrc} alt={`${school.name} 캠퍼스 약도`} />
        </a>
      ) : (
        <img src={activeSrc} alt={`${school.name} 캠퍼스 사진`} />
      )}
      <span className="school-banner-caption">{school.name}</span>
      {banner.mapUrl && (
        <button
          type="button"
          className="school-banner-toggle"
          onClick={() => setBanner((prev) => ({ ...prev, showingMap: !prev.showingMap }))}
        >
          {isMap ? '학교 사진 보기' : '캠퍼스 약도 보기'}
        </button>
      )}
    </div>
  );
}

function EyeIcon({ open }) {
  if (open) {
    return (
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
        <path d="M1 12s4-7 11-7 11 7 11 7-4 7-11 7-11-7-11-7z" />
        <circle cx="12" cy="12" r="3" />
      </svg>
    );
  }
  return (
    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M17.94 17.94A10.94 10.94 0 0 1 12 19c-7 0-11-7-11-7a21.77 21.77 0 0 1 5.06-5.94" />
      <path d="M9.9 4.24A10.94 10.94 0 0 1 12 5c7 0 11 7 11 7a21.8 21.8 0 0 1-3.17 4.35" />
      <path d="M14.12 14.12a3 3 0 1 1-4.24-4.24" />
      <line x1="1" y1="1" x2="23" y2="23" />
    </svg>
  );
}

function PasswordInput({ visible, onToggle, ...inputProps }) {
  return (
    <div className="password-input-wrap">
      <input type={visible ? 'text' : 'password'} {...inputProps} />
      <button
        type="button"
        className="password-toggle"
        onClick={onToggle}
        aria-label={visible ? '비밀번호 숨기기' : '비밀번호 보기'}
        aria-pressed={visible}
        title={visible ? '비밀번호 숨기기' : '비밀번호 보기'}
      >
        <EyeIcon open={visible} />
      </button>
    </div>
  );
}

export default function LoginPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const queryClient = useQueryClient();
  const [mode, setMode] = useState('login'); // 'login' | 'findId' | 'resetPw'
  const [role, setRole] = useState('STUDENT');
  const [schoolId, setSchoolId] = useState('');
  const [loginId, setLoginId] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);

  // Recovery form state
  const [recEmail, setRecEmail] = useState('');
  const [recCode, setRecCode] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [recMessage, setRecMessage] = useState('');
  const [foundAccount, setFoundAccount] = useState(null);

  const schoolsQuery = useQuery({ queryKey: ['schools'], queryFn: getSchools });
  const statusQuery = useQuery({ queryKey: ['account-status'], queryFn: getAccountStatus });
  const schools = schoolsQuery.data || [];
  const effectiveSchoolId = schoolId || (schools[0]?.id ? String(schools[0].id) : '');
  const selectedSchool = schools.find((s) => String(s.id) === String(effectiveSchoolId)) || null;
  const recoveryEnabled = Boolean(statusQuery.data?.emailRecoveryAvailable || statusQuery.data?.localDemo);
  const registeredType = searchParams.get('registered');

  const signIn = useMutation({
    mutationFn: (payload) => login(payload),
    onSuccess: async (member) => {
      await queryClient.invalidateQueries({ queryKey: ['session'] });
      queryClient.invalidateQueries();
      const next = searchParams.get('next');
      if (next && next.startsWith('/')) {
        navigate(next, { replace: true });
        return;
      }
      if (member.role === 'OWNER' || member.role === 'MANAGER') {
        navigate('/owner', { replace: true });
      } else if (member.role === 'ADMIN') {
        navigate('/admin', { replace: true });
      } else {
        navigate('/', { replace: true });
      }
    },
  });

  const sendCode = useMutation({
    mutationFn: () => sendRecoveryCode(recEmail.trim(), mode === 'findId' ? 'ID' : 'RESET'),
    onSuccess: (res) => {
      setFoundAccount(null);
      setRecMessage(res?.message || '인증번호를 보냈어요.');
    },
  });

  const verifyCode = useMutation({
    mutationFn: () =>
      verifyRecoveryCode(
        mode === 'findId'
          ? { code: recCode.trim(), purpose: 'ID' }
          : { code: recCode.trim(), purpose: 'RESET', password: newPassword },
      ),
    onSuccess: (res) => {
      if (mode === 'findId') {
        setFoundAccount(res);
        setRecMessage('계정 정보를 찾았어요.');
      } else {
        setRecMessage(res?.message || '비밀번호를 재설정했어요. 새 비밀번호로 로그인해 주세요.');
        setRecCode('');
        setNewPassword('');
      }
    },
  });

  function switchMode(nextMode) {
    setMode(nextMode);
    setRecMessage('');
    setFoundAccount(null);
    setShowPassword(false);
    setShowNewPassword(false);
  }

  function fillDemoAccount(demoRole, demoId) {
    setRole(demoRole);
    setLoginId(demoId);
    setPassword('campus1234!');
    if (demoRole === 'STUDENT' && schools[0]?.id) {
      setSchoolId(String(schools[0].id));
    }
  }

  function submitLogin(event) {
    event.preventDefault();
    const payload = { loginId: loginId.trim(), password, role };
    if (role === 'STUDENT' && effectiveSchoolId) {
      payload.schoolId = Number(effectiveSchoolId);
    }
    signIn.mutate(payload);
  }

  return (
    <div className="auth-page auth-card-wrap">
      {mode === 'login' ? (
        <section className="panel auth-card">
          <span className="eyebrow">WELCOME BACK</span>
          <h1 className="auth-title">우리 캠퍼스로 로그인</h1>
          <p className="muted auth-subtitle">
            학생은 학교와 학번으로, 사장님·매니저·관리자는 역할을 선택하고 아이디로 로그인해요.
          </p>

          {registeredType === 'student' && (
            <p className="success-message" role="status">
              학생 회원가입이 완료되었어요. 학교와 학번으로 로그인해 주세요.
            </p>
          )}
          {registeredType === 'owner' && (
            <p className="success-message" role="status">
              사장님 회원가입이 완료되었어요. 로그인 후 가게 정보를 관리할 수 있으며, 관리자 승인 후 학생 화면에 공개돼요.
            </p>
          )}

          <div className="role-pills auth-role-pills" role="group" aria-label="로그인 유형 선택">
            {ROLES.map((item) => (
              <button
                key={item.value}
                type="button"
                aria-pressed={role === item.value}
                className={role === item.value ? 'selected' : ''}
                onClick={() => setRole(item.value)}
              >
                {item.label}
              </button>
            ))}
          </div>

          {role === 'STUDENT' && <SchoolCampusBanner school={selectedSchool} />}

          <form onSubmit={submitLogin}>
            <fieldset disabled={signIn.isPending}>
              {role === 'STUDENT' && (
                <label className="field">
                  소속 학교
                  <select value={effectiveSchoolId} onChange={(e) => setSchoolId(e.target.value)} required>
                    {schools.map((s) => (
                      <option key={s.id} value={s.id}>{s.name}{s.region ? ` · ${s.region}` : ''}</option>
                    ))}
                  </select>
                </label>
              )}
              <label className="field">
                {role === 'STUDENT' ? '학번' : '아이디'}
                <input
                  value={loginId}
                  onChange={(e) => setLoginId(e.target.value)}
                  placeholder={role === 'STUDENT' ? '예: 20261234' : '예: owner1 / manager1 / admin3'}
                  autoComplete="username"
                  required
                />
              </label>
              <div className="field">
                <label htmlFor="login-password">비밀번호</label>
                <PasswordInput
                  id="login-password"
                  visible={showPassword}
                  onToggle={() => setShowPassword((prev) => !prev)}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="비밀번호를 입력해 주세요"
                  autoComplete="current-password"
                  required
                />
              </div>
              <button className="button primary wide" type="submit" disabled={signIn.isPending}>
                {signIn.isPending ? '로그인 중…' : '로그인'}
              </button>
            </fieldset>
          </form>

          {signIn.isError && <ErrorMessage error={signIn.error} />}

          <div className="auth-helper-links">
            <button type="button" className="link-button" onClick={() => switchMode('findId')}>
              아이디 찾기
            </button>
            <span aria-hidden="true">·</span>
            <button type="button" className="link-button" onClick={() => switchMode('resetPw')}>
              비밀번호 재설정
            </button>
          </div>

          <p className="muted auth-signup-prompt">
            아직 회원이 아니신가요? <Link className="text-link" to="/signup">회원가입 →</Link>
          </p>

          {statusQuery.data?.localDemo && (
            <div className="info-box auth-demo-box">
              <div className="card-header-row">
                <strong>로컬 시연 계정 빠른 입력</strong>
                <a className="text-link" href="/local-demo/inbox" target="_blank" rel="noreferrer">
                  로컬 메일함 ↗
                </a>
              </div>
              <p className="muted" style={{ fontSize: 12, margin: '6px 0 10px' }}>
                클릭하면 시연 계정과 비밀번호(<code>campus1234!</code>)가 바로 입력돼요.
              </p>
              <div className="demo-quick-buttons">
                <button type="button" className="button small" onClick={() => fillDemoAccount('STUDENT', '20261234')}>학생 (20261234)</button>
                <button type="button" className="button small" onClick={() => fillDemoAccount('OWNER', 'owner1')}>사장님 (owner1)</button>
                <button type="button" className="button small" onClick={() => fillDemoAccount('MANAGER', 'manager1')}>매니저 (manager1)</button>
                <button type="button" className="button small" onClick={() => fillDemoAccount('ADMIN', 'admin3')}>관리자 (admin3)</button>
              </div>
            </div>
          )}
        </section>
      ) : (
        <section className="panel auth-card">
          <span className="eyebrow">ACCOUNT RECOVERY</span>
          <h1 className="auth-title">{mode === 'findId' ? '아이디 찾기' : '비밀번호 재설정'}</h1>
          <p className="muted auth-subtitle">
            가입할 때 사용한 이메일로 6자리 인증번호를 받아 계정을 안전하게 확인할 수 있어요.
          </p>

          <div className="tab-strip" role="tablist">
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'findId'}
              className={mode === 'findId' ? 'selected' : ''}
              onClick={() => switchMode('findId')}
            >
              아이디 찾기
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'resetPw'}
              className={mode === 'resetPw' ? 'selected' : ''}
              onClick={() => switchMode('resetPw')}
            >
              비밀번호 재설정
            </button>
          </div>

          {!statusQuery.isPending && !recoveryEnabled && (
            <p className="error-message">현재 서버에 메일 발송이 설정되어 있지 않아 이메일 복구를 이용할 수 없어요.</p>
          )}
          {statusQuery.data?.localDemo && (
            <div className="info-box" style={{ marginBottom: 14 }}>
              로컬 시연 모드에서는 발송된 인증번호를{' '}
              <a className="text-link" href="/local-demo/inbox" target="_blank" rel="noreferrer">
                로컬 메일함 ↗
              </a>
              에서 바로 확인할 수 있어요.
            </div>
          )}

          <div className="field">
            <span>가입 이메일</span>
            <div className="inline-form-row">
              <input
                type="email"
                value={recEmail}
                onChange={(e) => setRecEmail(e.target.value)}
                placeholder="name@inha.edu"
              />
              <button
                type="button"
                className="button small"
                disabled={!recoveryEnabled || !recEmail.trim() || sendCode.isPending}
                onClick={() => sendCode.mutate()}
              >
                {sendCode.isPending ? '발송 중…' : '인증번호 받기'}
              </button>
            </div>
          </div>

          <label className="field">
            인증번호 (6자리)
            <input
              value={recCode}
              onChange={(e) => setRecCode(e.target.value)}
              placeholder="이메일로 받은 6자리 숫자"
              maxLength={6}
            />
          </label>

          {mode === 'resetPw' && (
            <div className="field">
              <label htmlFor="reset-new-password">새 비밀번호</label>
              <PasswordInput
                id="reset-new-password"
                visible={showNewPassword}
                onToggle={() => setShowNewPassword((prev) => !prev)}
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                placeholder="영문·숫자 포함 8자 이상"
                autoComplete="new-password"
                minLength={8}
                maxLength={64}
              />
            </div>
          )}

          <button
            type="button"
            className="button primary wide"
            disabled={!recoveryEnabled || !recCode.trim() || (mode === 'resetPw' && newPassword.length < 8) || verifyCode.isPending}
            onClick={() => verifyCode.mutate()}
          >
            {verifyCode.isPending ? '확인 중…' : mode === 'findId' ? '아이디 확인' : '비밀번호 변경'}
          </button>

          {recMessage && <p className="success-message" style={{ marginTop: 16 }}>{recMessage}</p>}
          {foundAccount && (
            <div className="info-box" style={{ marginTop: 14 }}>
              <strong>역할:</strong> {roleLabel(foundAccount.role)} · <strong>아이디:</strong> {foundAccount.loginId}
              {foundAccount.school ? ` · 학교: ${foundAccount.school}` : ''}
            </div>
          )}
          {sendCode.isError && <ErrorMessage error={sendCode.error} />}
          {verifyCode.isError && <ErrorMessage error={verifyCode.error} />}

          <div className="auth-helper-links">
            <button type="button" className="link-button" onClick={() => switchMode('login')}>
              ← 로그인으로 돌아가기
            </button>
          </div>
        </section>
      )}
    </div>
  );
}
