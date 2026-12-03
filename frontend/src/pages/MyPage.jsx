import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  changePassword,
  getMe,
  updateName,
  updatePhone,
  updateStudentStatus,
  withdrawAccount,
} from '../api/auth.js';
import {
  FREE_TIME_DAYS,
  FREE_TIME_HOURS,
  getMyFreeTime,
  saveMyFreeTime,
  slotKey,
} from '../api/freetime.js';
import { getNotificationSettings, updateNotificationSettings } from '../api/social.js';
import { ErrorMessage, Loading, roleLabel } from '../components/Feedback.jsx';

export default function MyPage({ session }) {
  const navigate = useNavigate();
  const location = useLocation();
  const queryClient = useQueryClient();
  const meQuery = useQuery({ queryKey: ['me'], queryFn: getMe, enabled: Boolean(session?.authenticated) });
  const isStudent = session?.authenticated && session.member?.role === 'STUDENT';
  const notifQuery = useQuery({
    queryKey: ['notification-settings'],
    queryFn: getNotificationSettings,
    enabled: isStudent,
  });
  const freeTimeQuery = useQuery({
    queryKey: ['my-freetime', session?.member?.id],
    queryFn: getMyFreeTime,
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
  const [selectedSlots, setSelectedSlots] = useState(() => new Set());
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

  useEffect(() => {
    if (freeTimeQuery.data?.slots) {
      setSelectedSlots(
        new Set(freeTimeQuery.data.slots.map((s) => slotKey(s.dayOfWeek, s.hourSlot))),
      );
    }
  }, [freeTimeQuery.data]);

  useEffect(() => {
    if (location.hash === '#freetime') {
      document.getElementById('freetime')?.scrollIntoView({ behavior: 'smooth', block: 'center' });
    }
  }, [location.hash, meQuery.data]);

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

  const saveFreeTime = useMutation({
    mutationFn: () => {
      const slots = Array.from(selectedSlots).map((key) => {
        const [dayOfWeek, hourSlot] = key.split('-').map(Number);
        return { dayOfWeek, hourSlot };
      });
      return saveMyFreeTime(slots);
    },
    onSuccess: (updated) => {
      queryClient.setQueryData(['my-freetime', session?.member?.id], updated);
      queryClient.invalidateQueries({ queryKey: ['freetime-matches'] });
      queryClient.invalidateQueries({ queryKey: ['freetime-sale-match'] });
      setNotice(`공강 시간표를 저장했어요. (${updated.slots?.length ?? 0}시간 선택)`);
    },
  });

  function toggleFreeSlot(day, hour) {
    const key = slotKey(day, hour);
    setSelectedSlots((prev) => {
      const next = new Set(prev);
      if (next.has(key)) next.delete(key);
      else next.add(key);
      return next;
    });
  }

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
  const emailFullSpan = isStudent || Boolean(me.businessNo);

  return (
    <div className="settings-page">
      <div className="settings-header">
        <div>
          <span className="eyebrow">ACCOUNT SETTINGS</span>
          <h1>계정 설정</h1>
          <p className="muted">{me.name}님 · {roleLabel(me.role)}{me.schoolName ? ` · ${me.schoolName}` : ''}</p>
        </div>
        {isStudent && <Link className="button small" to="/profile">내 프로필 보기 ↗</Link>}
      </div>

      {notice && <p className="success-message settings-notice" role="status">{notice}</p>}

      <div className="settings-grid">
        <section className="panel settings-card">
          <div className="settings-card-head">
            <h2>기본 정보</h2>
          </div>
          <dl className="settings-facts">
            <div><dt>아이디</dt><dd>{me.loginId}</dd></div>
            <div><dt>역할</dt><dd>{roleLabel(me.role)}</dd></div>
            {!isStudent && <div><dt>이름</dt><dd>{me.name || '-'}</dd></div>}
            {me.businessNo && <div><dt>사업자번호</dt><dd>{me.businessNo}</dd></div>}
            <div className={emailFullSpan ? 'full' : ''}>
              <dt>이메일</dt>
              <dd>{me.email || '-'}</dd>
            </div>
          </dl>

          <div className="settings-fields">
            {isStudent && (
              <div className="settings-inline-row">
                <label className="field">
                  이름
                  <input value={name} minLength={2} maxLength={20} onChange={(e) => setName(e.target.value)} />
                </label>
                <button type="button" className="button small" disabled={name.trim().length < 2 || saveName.isPending} onClick={() => saveName.mutate()}>
                  이름 저장
                </button>
              </div>
            )}
            <div className="settings-inline-row">
              <label className="field">
                연락처
                <input value={phone} maxLength={20} onChange={(e) => setPhone(e.target.value)} placeholder="010-1234-5678" />
              </label>
              <button type="button" className="button small" disabled={!phone.trim() || savePhone.isPending} onClick={() => savePhone.mutate()}>
                연락처 저장
              </button>
            </div>
            {isStudent && (
              <div className="settings-inline-row">
                <label className="field">
                  재학 상태
                  <select value={studentStatus} onChange={(e) => setStudentStatus(e.target.value)}>
                    <option value="ENROLLED">재학생</option>
                    <option value="GRADUATED">졸업생</option>
                  </select>
                </label>
                <button type="button" className="button small" disabled={saveStatus.isPending} onClick={() => saveStatus.mutate()}>
                  상태 저장
                </button>
              </div>
            )}
          </div>

          {!isStudent && (
            <p className="muted settings-note">
              사장님·매니저·관리자 계정의 이름 변경 및 탈퇴 처리는 운영 관리자 문의를 통해 진행해요.
            </p>
          )}
          {saveName.isError && <ErrorMessage error={saveName.error} />}
          {savePhone.isError && <ErrorMessage error={savePhone.error} />}
          {saveStatus.isError && <ErrorMessage error={saveStatus.error} />}
        </section>

        {isStudent && (
          <section className="panel settings-card">
            <div className="settings-card-head">
              <h2>거래 예약 알림 설정</h2>
              <p className="muted">예약이 잡히면 선택한 채널로 알림을 준비합니다.</p>
            </div>
            {notifQuery.data && notifQuery.data.deliveryEnabled === false && (
              <div className="info-box settings-info-box">
                현재 외부 문자·카카오 발송 연동이 비활성화되어 있어 알림 이력은 앱 내 <strong>거래·알림</strong>에서 확인할 수 있어요.
              </div>
            )}
            <div className="settings-fields">
              <label className="field">
                알림 이메일
                <input type="email" value={notif.email} onChange={(e) => setNotif({ ...notif, email: e.target.value })} placeholder="example@campus.ac.kr" />
              </label>
              <label className="field">
                알림 전화번호
                <input maxLength={20} value={notif.phone} onChange={(e) => setNotif({ ...notif, phone: e.target.value })} placeholder="010-1234-5678" />
              </label>
              <div className="field">
                <span>수신 채널</span>
                <div className="channel-check-group">
                  <label className={`channel-check ${notif.emailEnabled ? 'checked' : ''}`}>
                    <input type="checkbox" checked={notif.emailEnabled} onChange={(e) => setNotif({ ...notif, emailEnabled: e.target.checked })} />
                    <span>이메일</span>
                  </label>
                  <label className={`channel-check ${notif.smsEnabled ? 'checked' : ''}`}>
                    <input type="checkbox" checked={notif.smsEnabled} onChange={(e) => setNotif({ ...notif, smsEnabled: e.target.checked })} />
                    <span>문자(SMS)</span>
                  </label>
                  <label className={`channel-check ${notif.kakaoEnabled ? 'checked' : ''}`}>
                    <input type="checkbox" checked={notif.kakaoEnabled} onChange={(e) => setNotif({ ...notif, kakaoEnabled: e.target.checked })} />
                    <span>카카오 알림톡</span>
                  </label>
                </div>
              </div>
            </div>
            <div className="settings-actions">
              <button type="button" className="button small primary" disabled={saveNotif.isPending} onClick={() => saveNotif.mutate()}>
                {saveNotif.isPending ? '저장 중…' : '알림 설정 저장'}
              </button>
            </div>
            {saveNotif.isError && <ErrorMessage error={saveNotif.error} />}
          </section>
        )}

        {isStudent && (
          <section id="freetime" className="panel settings-card settings-card-wide">
            <div className="settings-card-head freetime-head-row">
              <div>
                <h2>내 공강 시간표 ({selectedSlots.size}시간 선택)</h2>
                <p className="muted">거래 가능한 공강 시간을 눌러 선택하면, 같은 학교 판매자와 겹치는 공강을 자동으로 매칭해 드려요.</p>
              </div>
              <div className="freetime-head-actions">
                <button
                  type="button"
                  className="button small"
                  disabled={selectedSlots.size === 0 || saveFreeTime.isPending}
                  onClick={() => setSelectedSlots(new Set())}
                >
                  초기화
                </button>
                <button
                  type="button"
                  className="button small primary"
                  disabled={saveFreeTime.isPending}
                  onClick={() => saveFreeTime.mutate()}
                >
                  {saveFreeTime.isPending ? '저장 중…' : '공강 시간표 저장'}
                </button>
              </div>
            </div>

            <div className="freetime-table-wrap">
              <table className="freetime-grid" aria-label="요일별 공강 시간표">
                <thead>
                  <tr>
                    <th scope="col">요일</th>
                    {FREE_TIME_HOURS.map((hour) => (
                      <th key={hour} scope="col">{String(hour).padStart(2, '0')}시</th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {FREE_TIME_DAYS.map(({ day, label }) => (
                    <tr key={day}>
                      <th scope="row">{label}</th>
                      {FREE_TIME_HOURS.map((hour) => {
                        const active = selectedSlots.has(slotKey(day, hour));
                        return (
                          <td key={hour}>
                            <button
                              type="button"
                              className={`freetime-cell ${active ? 'selected' : ''}`}
                              aria-pressed={active}
                              aria-label={`${label}요일 ${hour}시~${hour + 1}시 공강 ${active ? '선택됨' : '선택 안 됨'}`}
                              onClick={() => toggleFreeSlot(day, hour)}
                            >
                              {active ? '공강' : ''}
                            </button>
                          </td>
                        );
                      })}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {(freeTimeQuery.data?.windows || []).length > 0 && (
              <div className="freetime-summary">
                <span className="muted">저장된 공강:</span>
                {freeTimeQuery.data.windows.map((w) => (
                  <span key={`${w.dayOfWeek}-${w.startHour}`} className="badge">{w.label}</span>
                ))}
              </div>
            )}
            {saveFreeTime.isError && <ErrorMessage error={saveFreeTime.error} />}
          </section>
        )}

        <form className={`panel settings-card ${isStudent ? 'settings-card-wide' : ''}`} onSubmit={submitPasswordChange}>
          <div className="settings-card-head">
            <h2>비밀번호 변경</h2>
            <p className="muted">변경 시 보안을 위해 모든 기존 로그인 세션이 즉시 로그아웃됩니다.</p>
          </div>
          <div className={isStudent ? 'settings-pw-grid' : 'settings-fields'}>
            <label className="field">
              현재 비밀번호
              <input type="password" required value={oldPassword} onChange={(e) => setOldPassword(e.target.value)} placeholder="현재 비밀번호 입력" />
            </label>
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
                placeholder="새 비밀번호 한 번 더 입력"
              />
            </label>
          </div>
          <div className="settings-actions">
            <button type="submit" className="button small primary" disabled={!oldPassword || !newPassword || !confirmPassword || savePw.isPending}>
              {savePw.isPending ? '변경 중…' : '비밀번호 변경'}
            </button>
          </div>
          {pwError && <p className="error-message settings-error" role="alert">{pwError}</p>}
          {savePw.isError && <ErrorMessage error={savePw.error} />}
        </form>
      </div>

      {isStudent && (
        <details className="panel settings-danger-details">
          <summary>
            <span>회원 탈퇴</span>
            <small className="muted">계정을 영구적으로 비활성화합니다</small>
          </summary>
          <div className="settings-danger-body">
            <label className="settings-consent-check">
              <input type="checkbox" checked={withdrawConsent} onChange={(e) => setWithdrawConsent(e.target.checked)} />
              <span>탈퇴 후 계정 복구가 불가능함을 확인했어요.</span>
            </label>
            <div className="settings-inline-row">
              <label className="field">
                비밀번호 확인
                <input type="password" value={withdrawPw} onChange={(e) => setWithdrawPw(e.target.value)} placeholder="현재 비밀번호 입력" />
              </label>
              <button
                type="button"
                className="button small danger"
                disabled={!withdrawConsent || !withdrawPw || doWithdraw.isPending}
                onClick={submitWithdraw}
              >
                {doWithdraw.isPending ? '처리 중…' : '회원 탈퇴'}
              </button>
            </div>
            {doWithdraw.isError && <ErrorMessage error={doWithdraw.error} />}
          </div>
        </details>
      )}
    </div>
  );
}
