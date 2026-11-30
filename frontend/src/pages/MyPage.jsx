import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  changePassword,
  getMe,
  updateName,
  updatePhone,
  updateStudentStatus,
  withdrawAccount,
} from '../api/auth.js';
import { getNotificationSettings, updateNotificationSettings } from '../api/social.js';
import { ErrorMessage, Loading, roleLabel } from '../components/Feedback.jsx';

export default function MyPage({ session }) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const meQuery = useQuery({ queryKey: ['me'], queryFn: getMe, enabled: Boolean(session?.authenticated) });
  const isStudent = session?.authenticated && session.member?.role === 'STUDENT';
  const notifQuery = useQuery({
    queryKey: ['notification-settings'],
    queryFn: getNotificationSettings,
    enabled: isStudent,
  });

  const [name, setName] = useState('');
  const [phone, setPhone] = useState('');
  const [studentStatus, setStudentStatus] = useState('ENROLLED');
  const [oldPassword, setOldPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [pwError, setPwError] = useState('');
  const [withdrawPw, setWithdrawPw] = useState('');
  const [withdrawConsent, setWithdrawConsent] = useState(false);
  const [notif, setNotif] = useState({ email: '', phone: '', smsEnabled: true, emailEnabled: true, kakaoEnabled: true });
  const [notice, setNotice] = useState('');

  useEffect(() => {
    if (meQuery.data) {
      setName(meQuery.data.name || '');
      setPhone(meQuery.data.phone || '');
      setStudentStatus(meQuery.data.studentStatus || 'ENROLLED');
    }
  }, [meQuery.data]);

  useEffect(() => {
    if (notifQuery.data) {
      setNotif({
        email: notifQuery.data.email || '',
        phone: notifQuery.data.phone || '',
        smsEnabled: Boolean(notifQuery.data.smsEnabled),
        emailEnabled: Boolean(notifQuery.data.emailEnabled),
        kakaoEnabled: Boolean(notifQuery.data.kakaoEnabled),
      });
    }
  }, [notifQuery.data]);

  const saveName = useMutation({
    mutationFn: () => updateName(name.trim()),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['me'] });
      queryClient.invalidateQueries({ queryKey: ['session'] });
      setNotice('표시 이름을 변경했어요.');
    },
  });

  const savePhone = useMutation({
    mutationFn: () => updatePhone(phone.trim()),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['me'] });
      queryClient.invalidateQueries({ queryKey: ['session'] });
      setNotice('전화번호를 변경했어요.');
    },
  });

  const saveStatus = useMutation({
    mutationFn: () => updateStudentStatus(studentStatus),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['me'] });
      queryClient.invalidateQueries({ queryKey: ['session'] });
      setNotice('재학 상태를 변경했어요.');
    },
  });

  const savePw = useMutation({
    mutationFn: () => changePassword(oldPassword, newPassword),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['session'] });
      navigate('/login', { replace: true });
    },
  });

  const saveNotif = useMutation({
    mutationFn: () => updateNotificationSettings(notif),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['notification-settings'] });
      setNotice('알림 수신 설정을 저장했어요.');
    },
  });

  const doWithdraw = useMutation({
    mutationFn: () => withdrawAccount(withdrawPw),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['session'] });
      navigate('/', { replace: true });
    },
  });

  function submitPasswordChange(e) {
    e.preventDefault();
    setPwError('');
    if (newPassword.length < 8) {
      setPwError('새 비밀번호는 8자 이상 입력해 주세요.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setPwError('새 비밀번호와 비밀번호 확인이 일치하지 않아요.');
      return;
    }
    savePw.mutate();
  }

  function submitWithdraw() {
    if (!withdrawConsent || !withdrawPw) return;
    if (!window.confirm('정말 탈퇴할까요? 탈퇴 후에는 계정을 복구할 수 없어요.')) return;
    doWithdraw.mutate();
  }

  if (!session?.authenticated) {
    return (
      <div className="panel feedback">
        <h2>로그인이 필요해요</h2>
        <p className="muted">계정 설정을 확인하려면 로그인해 주세요.</p>
        <Link className="button primary" to="/login">로그인하기</Link>
      </div>
    );
  }
  if (meQuery.isPending) return <Loading />;
  if (meQuery.isError) return <ErrorMessage error={meQuery.error} retry={() => meQuery.refetch()} />;

  const me = meQuery.data;

  return (
    <div className="form-page stack-gap">
      <div className="page-heading">
        <div>
          <span className="eyebrow">ACCOUNT SETTINGS</span>
          <h1>계정 설정</h1>
          <p className="muted">{me.name}님 ({roleLabel(me.role)}{me.schoolName ? ` · ${me.schoolName}` : ''})</p>
        </div>
        {isStudent && <Link className="button" to="/profile">내 프로필 보기 ↗</Link>}
      </div>

      {notice && <p className="success-message" role="status">{notice}</p>}

      <section className="panel stack-gap">
        <h2>기본 정보</h2>
        <dl className="product-facts">
          <div><dt>아이디</dt><dd>{me.loginId}</dd></div>
          <div><dt>역할</dt><dd>{roleLabel(me.role)}</dd></div>
          {!isStudent && <div><dt>이름</dt><dd>{me.name || '-'}</dd></div>}
          <div><dt>이메일</dt><dd>{me.email || '-'}</dd></div>
          {me.businessNo && <div><dt>사업자번호</dt><dd>{me.businessNo}</dd></div>}
        </dl>
        {isStudent && (
          <div className="inline-form-row">
            <label className="field" style={{ flex: 1 }}>
              이름
              <input value={name} minLength={2} maxLength={20} onChange={(e) => setName(e.target.value)} />
            </label>
            <button type="button" className="button" disabled={name.trim().length < 2 || saveName.isPending} onClick={() => saveName.mutate()}>
              이름 저장
            </button>
          </div>
        )}
        <div className="inline-form-row">
          <label className="field" style={{ flex: 1 }}>
            연락처
            <input value={phone} maxLength={20} onChange={(e) => setPhone(e.target.value)} placeholder="010-1234-5678" />
          </label>
          <button type="button" className="button" disabled={!phone.trim() || savePhone.isPending} onClick={() => savePhone.mutate()}>
            연락처 저장
          </button>
        </div>
        {isStudent && (
          <div className="inline-form-row">
            <label className="field" style={{ flex: 1 }}>
              재학 상태
              <select value={studentStatus} onChange={(e) => setStudentStatus(e.target.value)}>
                <option value="ENROLLED">재학생</option>
                <option value="GRADUATED">졸업생</option>
              </select>
            </label>
            <button type="button" className="button" disabled={saveStatus.isPending} onClick={() => saveStatus.mutate()}>상태 저장</button>
          </div>
        )}
        {!isStudent && (
          <p className="muted" style={{ fontSize: 13 }}>
            사장님·매니저·관리자 계정의 이름 변경 및 탈퇴 처리는 운영 관리자 문의를 통해 진행해요.
          </p>
        )}
        {saveName.isError && <ErrorMessage error={saveName.error} />}
        {savePhone.isError && <ErrorMessage error={savePhone.error} />}
        {saveStatus.isError && <ErrorMessage error={saveStatus.error} />}
      </section>

      {isStudent && (
        <section className="panel stack-gap">
          <h2>거래 예약 알림 설정</h2>
          <p className="muted">예약이 잡히면 선택한 채널로 알림을 준비합니다.</p>
          {notifQuery.data && notifQuery.data.deliveryEnabled === false && (
            <div className="info-box">
              현재 서버에 외부 문자·카카오 발송 연동이 비활성화되어 있어 알림 이력은 앱 내 <strong>거래·알림</strong> 화면에서 확인할 수 있어요.
            </div>
          )}
          <div className="form-grid">
            <label className="field">알림 이메일<input type="email" value={notif.email} onChange={(e) => setNotif({ ...notif, email: e.target.value })} /></label>
            <label className="field">알림 전화번호<input maxLength={20} value={notif.phone} onChange={(e) => setNotif({ ...notif, phone: e.target.value })} /></label>
          </div>
          <div className="checkbox-group">
            <label><input type="checkbox" checked={notif.emailEnabled} onChange={(e) => setNotif({ ...notif, emailEnabled: e.target.checked })} /> 이메일</label>
            <label><input type="checkbox" checked={notif.smsEnabled} onChange={(e) => setNotif({ ...notif, smsEnabled: e.target.checked })} /> 문자(SMS)</label>
            <label><input type="checkbox" checked={notif.kakaoEnabled} onChange={(e) => setNotif({ ...notif, kakaoEnabled: e.target.checked })} /> 카카오 알림톡</label>
          </div>
          <div className="form-actions">
            <button type="button" className="button primary" disabled={saveNotif.isPending} onClick={() => saveNotif.mutate()}>알림 설정 저장</button>
          </div>
          {saveNotif.isError && <ErrorMessage error={saveNotif.error} />}
        </section>
      )}

      <form className="panel stack-gap" onSubmit={submitPasswordChange}>
        <h2>비밀번호 변경</h2>
        <p className="muted">비밀번호를 변경하면 보안을 위해 모든 기존 로그인 세션이 즉시 로그아웃됩니다.</p>
        <label className="field">
          현재 비밀번호
          <input type="password" required value={oldPassword} onChange={(e) => setOldPassword(e.target.value)} />
        </label>
        <div className="form-grid">
          <label className="field">
            새 비밀번호
            <input
              type="password"
              required
              minLength={8}
              maxLength={64}
              value={newPassword}
              onChange={(e) => { setNewPassword(e.target.value); setPwError(''); }}
              placeholder="영문·숫자 포함 8자 이상"
            />
          </label>
          <label className="field">
            새 비밀번호 확인
            <input
              type="password"
              required
              minLength={8}
              maxLength={64}
              value={confirmPassword}
              onChange={(e) => { setConfirmPassword(e.target.value); setPwError(''); }}
              placeholder="새 비밀번호를 한 번 더 입력"
            />
          </label>
        </div>
        <div className="form-actions">
          <button type="submit" className="button primary" disabled={!oldPassword || !newPassword || !confirmPassword || savePw.isPending}>
            {savePw.isPending ? '변경 중…' : '비밀번호 변경'}
          </button>
        </div>
        {pwError && <p className="error-message" role="alert">{pwError}</p>}
        {savePw.isError && <ErrorMessage error={savePw.error} />}
      </form>

      {isStudent && (
        <section className="panel stack-gap">
          <h2>회원 탈퇴</h2>
          <p className="muted">탈퇴하면 계정이 비활성화되며 다시 로그인할 수 없어요.</p>
          <label className="checkbox-group">
            <span>
              <input type="checkbox" checked={withdrawConsent} onChange={(e) => setWithdrawConsent(e.target.checked)} />{' '}
              탈퇴 후 계정 복구가 불가능함을 확인했어요.
            </span>
          </label>
          <div className="inline-form-row">
            <label className="field" style={{ flex: 1 }}>
              비밀번호 확인
              <input type="password" value={withdrawPw} onChange={(e) => setWithdrawPw(e.target.value)} placeholder="현재 비밀번호 입력" />
            </label>
            <button
              type="button"
              className="button danger"
              disabled={!withdrawConsent || !withdrawPw || doWithdraw.isPending}
              onClick={submitWithdraw}
            >
              {doWithdraw.isPending ? '처리 중…' : '회원 탈퇴'}
            </button>
          </div>
          {doWithdraw.isError && <ErrorMessage error={doWithdraw.error} />}
        </section>
      )}
    </div>
  );
}
