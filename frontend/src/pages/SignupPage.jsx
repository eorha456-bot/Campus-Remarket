import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import {
  getSchools,
  sendEmailCode,
  signupOwnerMultipart,
  signupStudent,
  verifyEmailCode,
} from '../api/auth.js';
import { getBusinessCategories, searchAddress } from '../api/shops.js';
import { ErrorMessage } from '../components/Feedback.jsx';

const MAX_PHOTO_BYTES = 5 * 1024 * 1024;
const ALLOWED_PHOTO_TYPES = new Set(['image/jpeg', 'image/png', 'image/webp', 'image/gif']);

export default function SignupPage() {
  const navigate = useNavigate();
  const [tab, setTab] = useState('student'); // 'student' | 'owner'

  const schoolsQuery = useQuery({ queryKey: ['schools'], queryFn: getSchools });
  const categoriesQuery = useQuery({ queryKey: ['business-categories'], queryFn: getBusinessCategories });
  const schools = schoolsQuery.data || [];
  const categories = categoriesQuery.data || [];

  // Student signup state
  const [studentForm, setStudentForm] = useState({
    schoolId: '',
    studentNo: '',
    name: '',
    email: '',
    code: '',
    phone: '',
    password: '',
    password2: '',
    studentStatus: 'ENROLLED',
  });
  const [studentError, setStudentError] = useState('');
  const [emailInfo, setEmailInfo] = useState('');
  const [emailVerified, setEmailVerified] = useState(false);

  // Owner signup state
  const [ownerForm, setOwnerForm] = useState({
    schoolId: '',
    loginId: '',
    password: '',
    password2: '',
    name: '',
    phone: '',
    email: '',
    businessNo: '',
    shopname: '',
    busiKind: '',
    shopphone: '',
    address: '',
    addressDetail: '',
    busitime: '',
    offday: '',
    bmenu: '',
    latitude: '',
    longitude: '',
  });
  const [ownerError, setOwnerError] = useState('');
  const [photoFile, setPhotoFile] = useState(null);
  const [photoPreview, setPhotoPreview] = useState('');
  const [geoMessage, setGeoMessage] = useState('');

  useEffect(() => {
    if (!photoFile) {
      setPhotoPreview('');
      return undefined;
    }
    const url = URL.createObjectURL(photoFile);
    setPhotoPreview(url);
    return () => URL.revokeObjectURL(url);
  }, [photoFile]);

  const effectiveStudentSchool = studentForm.schoolId || (schools[0]?.id ? String(schools[0].id) : '');
  const effectiveOwnerSchool = ownerForm.schoolId || (schools[0]?.id ? String(schools[0].id) : '');
  const effectiveBusiKind = ownerForm.busiKind || categories[0]?.name || '카페';

  const selectedSchoolObj = schools.find((s) => String(s.id) === String(effectiveStudentSchool));
  const selectedOwnerSchoolObj = schools.find((s) => String(s.id) === String(effectiveOwnerSchool));

  const sendCode = useMutation({
    mutationFn: () => sendEmailCode(effectiveStudentSchool, studentForm.email),
    onSuccess: (res) => {
      setEmailVerified(false);
      setEmailInfo(res.devCode ? `${res.message} (시연 코드: ${res.devCode})` : res.message);
    },
  });

  const verifyCode = useMutation({
    mutationFn: () => verifyEmailCode(studentForm.email, studentForm.code),
    onSuccess: (res) => {
      setEmailVerified(true);
      setEmailInfo(res.message || '이메일 인증이 완료되었어요.');
    },
  });

  const registerStudent = useMutation({
    mutationFn: () =>
      signupStudent({
        schoolId: Number(effectiveStudentSchool),
        studentNo: studentForm.studentNo.trim(),
        password: studentForm.password,
        name: studentForm.name.trim(),
        email: studentForm.email.trim(),
        phone: studentForm.phone.trim(),
        studentStatus: studentForm.studentStatus,
      }),
    onSuccess: () => navigate('/login?registered=student', { replace: true }),
  });

  const findGeo = useMutation({
    mutationFn: () => searchAddress(ownerForm.address.trim()),
    onSuccess: (res) => {
      setGeoMessage(res.message || '');
      if (res.found && res.point) {
        setOwnerForm((prev) => ({
          ...prev,
          address: res.point.address || prev.address,
          latitude: String(res.point.latitude ?? ''),
          longitude: String(res.point.longitude ?? ''),
        }));
      }
    },
  });

  const registerOwner = useMutation({
    mutationFn: () => {
      const fd = new FormData();
      fd.append('schoolId', effectiveOwnerSchool);
      fd.append('loginId', ownerForm.loginId.trim());
      fd.append('password', ownerForm.password);
      fd.append('name', ownerForm.name.trim());
      fd.append('phone', ownerForm.phone.trim());
      fd.append('email', ownerForm.email.trim());
      fd.append('businessNo', ownerForm.businessNo.trim());
      fd.append('shopname', ownerForm.shopname.trim());
      fd.append('busiKind', effectiveBusiKind);
      fd.append('shopphone', ownerForm.shopphone.trim());
      fd.append('address', ownerForm.address.trim());
      fd.append('addressDetail', ownerForm.addressDetail.trim());
      fd.append('busitime', ownerForm.busitime.trim());
      fd.append('offday', ownerForm.offday.trim());
      fd.append('bmenu', ownerForm.bmenu.trim());
      if (ownerForm.latitude.trim()) fd.append('latitude', ownerForm.latitude.trim());
      if (ownerForm.longitude.trim()) fd.append('longitude', ownerForm.longitude.trim());
      if (photoFile) fd.append('photo', photoFile);
      return signupOwnerMultipart(fd);
    },
    onSuccess: () => navigate('/login?registered=owner', { replace: true }),
  });

  function handleStudentSubmit(e) {
    e.preventDefault();
    setStudentError('');
    if (!emailVerified) {
      setStudentError('학교 이메일 인증을 먼저 완료해 주세요.');
      return;
    }
    if (studentForm.password !== studentForm.password2) {
      setStudentError('비밀번호와 비밀번호 확인이 일치하지 않아요.');
      return;
    }
    registerStudent.mutate();
  }

  function handleOwnerSubmit(e) {
    e.preventDefault();
    setOwnerError('');
    if (ownerForm.password !== ownerForm.password2) {
      setOwnerError('비밀번호와 비밀번호 확인이 일치하지 않아요.');
      return;
    }
    if (effectiveOwnerSchool && (!ownerForm.latitude.trim() || !ownerForm.longitude.trim())) {
      setOwnerError('인근 학교에 가게를 등록하려면 좌표 검색 또는 "학교 좌표로 설정"으로 위도·경도를 입력해 주세요.');
      return;
    }
    registerOwner.mutate();
  }

  function handlePhotoChange(e) {
    const file = e.target.files?.[0] || null;
    setOwnerError('');
    if (!file) {
      setPhotoFile(null);
      return;
    }
    if (file.type && !ALLOWED_PHOTO_TYPES.has(file.type)) {
      setOwnerError('JPG, PNG, WEBP, GIF 형식의 이미지 파일만 올릴 수 있어요.');
      e.target.value = '';
      setPhotoFile(null);
      return;
    }
    if (file.size > MAX_PHOTO_BYTES) {
      setOwnerError('가게 사진은 5MB 이하 파일만 올릴 수 있어요.');
      e.target.value = '';
      setPhotoFile(null);
      return;
    }
    setPhotoFile(file);
  }

  function useSchoolCoordinates() {
    if (!selectedOwnerSchoolObj?.latitude || !selectedOwnerSchoolObj?.longitude) {
      setGeoMessage('선택한 학교에 등록된 기본 좌표가 없어요. 위도·경도를 직접 입력해 주세요.');
      return;
    }
    setOwnerForm((prev) => ({
      ...prev,
      latitude: String(selectedOwnerSchoolObj.latitude),
      longitude: String(selectedOwnerSchoolObj.longitude),
    }));
    setGeoMessage(`${selectedOwnerSchoolObj.name} 기준 좌표를 입력했어요.`);
  }

  return (
    <div className="form-page stack-gap">
      <Link className="back-link" to="/login">← 로그인으로 돌아가기</Link>
      <div className="page-heading">
        <div>
          <span className="eyebrow">JOIN CAMPUS RE:MARKET</span>
          <h1>회원가입</h1>
          <p className="muted">학생 회원과 캠퍼스 주변 가게 사장님 회원을 선택해 가입할 수 있어요.</p>
        </div>
      </div>

      <div className="tab-strip" role="tablist">
        <button type="button" role="tab" aria-selected={tab === 'student'} className={tab === 'student' ? 'selected' : ''} onClick={() => setTab('student')}>
          학생 회원가입
        </button>
        <button type="button" role="tab" aria-selected={tab === 'owner'} className={tab === 'owner' ? 'selected' : ''} onClick={() => setTab('owner')}>
          사장님 회원가입
        </button>
      </div>

      {tab === 'student' ? (
        <form className="panel" onSubmit={handleStudentSubmit}>
          <fieldset disabled={registerStudent.isPending}>
            <div className="form-grid">
              <label className="field">
                소속 학교
                <select
                  value={effectiveStudentSchool}
                  onChange={(e) => {
                    setStudentForm({ ...studentForm, schoolId: e.target.value, code: '' });
                    setEmailVerified(false);
                    setEmailInfo('');
                  }}
                >
                  {schools.map((s) => (
                    <option key={s.id} value={s.id}>{s.name}{s.region ? ` · ${s.region}` : ''}</option>
                  ))}
                </select>
              </label>
              <label className="field">
                재학 상태
                <select value={studentForm.studentStatus} onChange={(e) => setStudentForm({ ...studentForm, studentStatus: e.target.value })}>
                  <option value="ENROLLED">재학생</option>
                  <option value="GRADUATED">졸업생</option>
                </select>
              </label>
            </div>
            <div className="inline-form-row">
              <label className="field" style={{ flex: 1 }}>
                학교 이메일 {selectedSchoolObj?.emailDomain ? `(${selectedSchoolObj.emailDomain})` : ''}
                <input
                  type="email"
                  required
                  value={studentForm.email}
                  onChange={(e) => {
                    setStudentForm({ ...studentForm, email: e.target.value, code: '' });
                    setEmailVerified(false);
                    setEmailInfo('');
                  }}
                  placeholder={selectedSchoolObj?.emailDomain ? `student@${selectedSchoolObj.emailDomain}` : 'student@inha.edu'}
                />
              </label>
              <button type="button" className="button" disabled={!studentForm.email.trim() || sendCode.isPending} onClick={() => sendCode.mutate()}>
                {sendCode.isPending ? '발송 중…' : '인증번호 발송'}
              </button>
            </div>
            <div className="inline-form-row">
              <label className="field" style={{ flex: 1 }}>
                이메일 인증번호
                <input
                  value={studentForm.code}
                  onChange={(e) => setStudentForm({ ...studentForm, code: e.target.value })}
                  placeholder="6자리 인증번호"
                  maxLength={6}
                />
              </label>
              <button type="button" className="button" disabled={!studentForm.code.trim() || verifyCode.isPending} onClick={() => verifyCode.mutate()}>
                {emailVerified ? '인증 완료 ✓' : verifyCode.isPending ? '확인 중…' : '인증 확인'}
              </button>
            </div>
            {emailInfo && <p className="success-message">{emailInfo}</p>}
            {sendCode.isError && <ErrorMessage error={sendCode.error} />}
            {verifyCode.isError && <ErrorMessage error={verifyCode.error} />}

            <div className="form-grid">
              <label className="field">
                학번
                <input required maxLength={30} value={studentForm.studentNo} onChange={(e) => setStudentForm({ ...studentForm, studentNo: e.target.value })} placeholder="예: 20261234" />
              </label>
              <label className="field">
                이름
                <input required minLength={2} maxLength={30} value={studentForm.name} onChange={(e) => setStudentForm({ ...studentForm, name: e.target.value })} placeholder="홍길동" />
              </label>
            </div>
            <label className="field">
              휴대전화
              <input required maxLength={20} value={studentForm.phone} onChange={(e) => setStudentForm({ ...studentForm, phone: e.target.value })} placeholder="010-1234-5678" />
            </label>
            <div className="form-grid">
              <label className="field">
                비밀번호
                <input
                  type="password"
                  required
                  minLength={8}
                  maxLength={64}
                  value={studentForm.password}
                  onChange={(e) => setStudentForm({ ...studentForm, password: e.target.value })}
                  placeholder="영문·숫자 포함 8자 이상"
                />
              </label>
              <label className="field">
                비밀번호 확인
                <input
                  type="password"
                  required
                  minLength={8}
                  maxLength={64}
                  value={studentForm.password2}
                  onChange={(e) => setStudentForm({ ...studentForm, password2: e.target.value })}
                  placeholder="비밀번호를 한 번 더 입력"
                />
              </label>
            </div>
            <div className="form-actions">
              <button className="button primary" type="submit" disabled={!emailVerified || registerStudent.isPending}>
                {registerStudent.isPending ? '가입 처리 중…' : '학생 회원가입 완료'}
              </button>
            </div>
          </fieldset>
          {studentError && <p className="error-message" role="alert">{studentError}</p>}
          {registerStudent.isError && <ErrorMessage error={registerStudent.error} />}
        </form>
      ) : (
        <form className="panel" onSubmit={handleOwnerSubmit}>
          <fieldset disabled={registerOwner.isPending}>
            <h3>1. 사장님 계정 정보</h3>
            <div className="form-grid">
              <label className="field">
                인근 학교
                <select
                  value={effectiveOwnerSchool}
                  onChange={(e) => {
                    setOwnerForm({ ...ownerForm, schoolId: e.target.value, latitude: '', longitude: '' });
                    setGeoMessage('');
                  }}
                >
                  {schools.map((s) => (
                    <option key={s.id} value={s.id}>{s.name}{s.region ? ` · ${s.region}` : ''}</option>
                  ))}
                </select>
              </label>
              <label className="field">
                아이디
                <input
                  required
                  minLength={4}
                  maxLength={20}
                  value={ownerForm.loginId}
                  onChange={(e) => setOwnerForm({ ...ownerForm, loginId: e.target.value })}
                  placeholder="영문 소문자·숫자·_ 4~20자"
                />
              </label>
            </div>
            <div className="form-grid">
              <label className="field">
                비밀번호
                <input
                  type="password"
                  required
                  minLength={8}
                  maxLength={64}
                  value={ownerForm.password}
                  onChange={(e) => setOwnerForm({ ...ownerForm, password: e.target.value })}
                  placeholder="영문·숫자 포함 8자 이상"
                />
              </label>
              <label className="field">
                비밀번호 확인
                <input
                  type="password"
                  required
                  minLength={8}
                  maxLength={64}
                  value={ownerForm.password2}
                  onChange={(e) => setOwnerForm({ ...ownerForm, password2: e.target.value })}
                  placeholder="비밀번호를 한 번 더 입력"
                />
              </label>
            </div>
            <div className="form-grid">
              <label className="field">
                사장님 성함
                <input required minLength={2} maxLength={20} value={ownerForm.name} onChange={(e) => setOwnerForm({ ...ownerForm, name: e.target.value })} />
              </label>
              <label className="field">
                연락처
                <input required maxLength={20} value={ownerForm.phone} onChange={(e) => setOwnerForm({ ...ownerForm, phone: e.target.value })} placeholder="010-0000-0000" />
              </label>
            </div>
            <div className="form-grid">
              <label className="field">
                이메일
                <input type="email" required value={ownerForm.email} onChange={(e) => setOwnerForm({ ...ownerForm, email: e.target.value })} />
              </label>
              <label className="field">
                사업자등록번호
                <input required maxLength={20} value={ownerForm.businessNo} onChange={(e) => setOwnerForm({ ...ownerForm, businessNo: e.target.value })} placeholder="123-45-67890" />
              </label>
            </div>

            <h3>2. 가게 정보 (관리자 승인 후 공개)</h3>
            <div className="form-grid">
              <label className="field">
                가게명
                <input required maxLength={80} value={ownerForm.shopname} onChange={(e) => setOwnerForm({ ...ownerForm, shopname: e.target.value })} />
              </label>
              <label className="field">
                업종
                <select value={effectiveBusiKind} onChange={(e) => setOwnerForm({ ...ownerForm, busiKind: e.target.value })}>
                  {categories.map((c) => <option key={c.id} value={c.name}>{c.name}</option>)}
                </select>
              </label>
            </div>
            <div className="form-grid">
              <label className="field">
                가게 전화번호 (선택)
                <input maxLength={20} value={ownerForm.shopphone} onChange={(e) => setOwnerForm({ ...ownerForm, shopphone: e.target.value })} placeholder="032-000-0000" />
              </label>
              <label className="field">
                영업시간 (선택)
                <input maxLength={100} value={ownerForm.busitime} onChange={(e) => setOwnerForm({ ...ownerForm, busitime: e.target.value })} placeholder="예: 09:00~21:00" />
              </label>
            </div>
            <div className="inline-form-row">
              <label className="field" style={{ flex: 1 }}>
                가게 주소
                <input
                  required
                  maxLength={200}
                  value={ownerForm.address}
                  onChange={(e) => {
                    setOwnerForm({ ...ownerForm, address: e.target.value, latitude: '', longitude: '' });
                    setGeoMessage('');
                  }}
                  placeholder="도로명 주소 입력"
                />
              </label>
              <button type="button" className="button" disabled={!ownerForm.address.trim() || findGeo.isPending} onClick={() => findGeo.mutate()}>
                {findGeo.isPending ? '검색 중…' : '좌표 검색'}
              </button>
              <button type="button" className="button" onClick={useSchoolCoordinates}>
                학교 좌표로 설정
              </button>
            </div>
            {geoMessage && <p className="muted" style={{ marginTop: 6 }}>{geoMessage}</p>}
            {findGeo.isError && <ErrorMessage error={findGeo.error} />}
            <div className="form-grid">
              <label className="field">
                위도 (학교 인근 반경 검증용)
                <input
                  type="number"
                  step="any"
                  required={Boolean(effectiveOwnerSchool)}
                  value={ownerForm.latitude}
                  onChange={(e) => setOwnerForm({ ...ownerForm, latitude: e.target.value })}
                  placeholder="예: 37.4500"
                />
              </label>
              <label className="field">
                경도 (학교 인근 반경 검증용)
                <input
                  type="number"
                  step="any"
                  required={Boolean(effectiveOwnerSchool)}
                  value={ownerForm.longitude}
                  onChange={(e) => setOwnerForm({ ...ownerForm, longitude: e.target.value })}
                  placeholder="예: 126.6535"
                />
              </label>
            </div>
            <div className="form-grid">
              <label className="field">상세 주소<input maxLength={100} value={ownerForm.addressDetail} onChange={(e) => setOwnerForm({ ...ownerForm, addressDetail: e.target.value })} /></label>
              <label className="field">휴무일<input maxLength={50} value={ownerForm.offday} onChange={(e) => setOwnerForm({ ...ownerForm, offday: e.target.value })} placeholder="예: 매주 일요일" /></label>
            </div>
            <label className="field">대표 메뉴<textarea rows="3" maxLength={500} value={ownerForm.bmenu} onChange={(e) => setOwnerForm({ ...ownerForm, bmenu: e.target.value })} placeholder="아메리카노 3,000원 등" /></label>
            <label className="field">
              가게 대표 사진 (선택, JPG/PNG/WEBP/GIF, 5MB 이하)
              <input type="file" accept="image/jpeg,image/png,image/webp,image/gif" onChange={handlePhotoChange} />
            </label>
            {photoPreview && (
              <div className="action-row" style={{ marginBottom: 14 }}>
                <img className="preview-img" src={photoPreview} alt="선택한 가게 사진 미리보기" />
                <button type="button" className="button small" onClick={() => setPhotoFile(null)}>사진 선택 해제</button>
              </div>
            )}

            <div className="form-actions">
              <button className="button primary" type="submit">{registerOwner.isPending ? '가입 처리 중…' : '사장님 회원가입 완료'}</button>
            </div>
          </fieldset>
          {ownerError && <p className="error-message" role="alert">{ownerError}</p>}
          {registerOwner.isError && <ErrorMessage error={registerOwner.error} />}
        </form>
      )}
    </div>
  );
}
