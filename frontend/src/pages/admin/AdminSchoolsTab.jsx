import { useRef } from 'react';
import { ErrorMessage, Loading } from '../../components/Feedback.jsx';

export default function AdminSchoolsTab({
  schoolForm,
  setSchoolForm,
  emptySchool,
  geoNotice,
  uploadingField,
  schoolsQuery,
  onSearchAddress,
  onUploadImage,
  onSaveSchool,
  onDeleteSchool,
  isSaving,
  isDeleting,
}) {
  const schoolFormRef = useRef(null);

  return (
    <div className="stack-gap">
      <section className="panel" ref={schoolFormRef}>
        <h2>{schoolForm.id ? '학교 정보 수정' : '새 학교 등록'}</h2>
        <form onSubmit={onSaveSchool}>
          <div className="form-grid">
            <label className="field">
              학교명 *
              <input
                required
                maxLength={50}
                value={schoolForm.name}
                onChange={(e) => setSchoolForm({ ...schoolForm, name: e.target.value })}
              />
            </label>
            <label className="field">
              지역 (선택)
              <input
                maxLength={50}
                value={schoolForm.region}
                onChange={(e) => setSchoolForm({ ...schoolForm, region: e.target.value })}
                placeholder="예: 서울"
              />
            </label>
            <label className="field">
              이메일 도메인 *
              <input
                required
                maxLength={100}
                value={schoolForm.emailDomain}
                onChange={(e) => setSchoolForm({ ...schoolForm, emailDomain: e.target.value })}
                placeholder="예: campus.ac.kr"
              />
            </label>
            <div className="field">
              <span>학교 주소 *</span>
              <div className="inline-form-row">
                <input
                  required
                  maxLength={200}
                  value={schoolForm.address}
                  onChange={(e) => setSchoolForm({ ...schoolForm, address: e.target.value })}
                  placeholder="도로명 주소 입력"
                />
                <button type="button" className="button small" onClick={onSearchAddress}>
                  좌표 검색
                </button>
              </div>
            </div>
            <label className="field">
              위도 *
              <input
                required
                type="number"
                step="any"
                value={schoolForm.latitude}
                onChange={(e) => setSchoolForm({ ...schoolForm, latitude: e.target.value })}
              />
            </label>
            <label className="field">
              경도 *
              <input
                required
                type="number"
                step="any"
                value={schoolForm.longitude}
                onChange={(e) => setSchoolForm({ ...schoolForm, longitude: e.target.value })}
              />
            </label>
          </div>

          <div className="form-grid">
            <div className="field">
              <span>대표 사진 (업로드 전용)</span>
              <input readOnly value={schoolForm.photo} placeholder="업로드하면 파일명이 자동 입력돼요" />
              <input
                type="file"
                accept="image/png,image/jpeg,image/webp"
                disabled={uploadingField === 'photo'}
                onChange={(e) => onUploadImage('photo', e.target.files?.[0])}
              />
              {schoolForm.photo && (
                <div className="action-row" style={{ marginTop: 6 }}>
                  <img
                    className="preview-img"
                    src={`/api/school-images/${encodeURIComponent(schoolForm.photo)}`}
                    alt="학교 대표 사진 미리보기"
                  />
                  <button
                    type="button"
                    className="button small"
                    onClick={() => setSchoolForm((prev) => ({ ...prev, photo: '' }))}
                  >
                    이미지 해제
                  </button>
                </div>
              )}
            </div>

            <div className="field">
              <span>캠퍼스 지도 이미지 (업로드 전용)</span>
              <input readOnly value={schoolForm.mapImage} placeholder="업로드하면 파일명이 자동 입력돼요" />
              <input
                type="file"
                accept="image/png,image/jpeg,image/webp"
                disabled={uploadingField === 'mapImage'}
                onChange={(e) => onUploadImage('mapImage', e.target.files?.[0])}
              />
              {schoolForm.mapImage && (
                <div className="action-row" style={{ marginTop: 6 }}>
                  <img
                    className="preview-img"
                    src={`/api/school-images/${encodeURIComponent(schoolForm.mapImage)}`}
                    alt="캠퍼스 약도 미리보기"
                  />
                  <button
                    type="button"
                    className="button small"
                    onClick={() => setSchoolForm((prev) => ({ ...prev, mapImage: '' }))}
                  >
                    이미지 해제
                  </button>
                </div>
              )}
            </div>
          </div>

          {geoNotice && <p className="muted">{geoNotice}</p>}
          <div className="form-actions">
            <button
              type="submit"
              className="button primary"
              disabled={isSaving || Boolean(uploadingField)}
            >
              {uploadingField ? '이미지 업로드 중…' : isSaving ? '저장 중…' : schoolForm.id ? '학교 수정 저장' : '학교 등록'}
            </button>
            {schoolForm.id && (
              <button type="button" className="button" onClick={() => setSchoolForm(emptySchool)}>
                새 등록으로 전환
              </button>
            )}
          </div>
        </form>
      </section>

      <section className="panel">
        <h2>등록된 학교 목록</h2>
        {schoolsQuery.isPending ? (
          <Loading />
        ) : schoolsQuery.isError ? (
          <ErrorMessage error={schoolsQuery.error} retry={() => schoolsQuery.refetch()} />
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>사진</th>
                  <th>학교명 / 코드</th>
                  <th>지역 / 주소</th>
                  <th>도메인</th>
                  <th>회원 수</th>
                  <th>관리</th>
                </tr>
              </thead>
              <tbody>
                {(schoolsQuery.data || []).map((school) => (
                  <tr key={school.id}>
                    <td>
                      {school.photo ? (
                        <img
                          className="thumb-img"
                          src={`/api/school-images/${encodeURIComponent(school.photo)}`}
                          alt={`${school.name} 사진`}
                        />
                      ) : (
                        <span className="muted" style={{ fontSize: 12 }}>없음</span>
                      )}
                    </td>
                    <td>
                      <strong>{school.name}</strong>
                      {school.campusCode && <div><span className="badge">{school.campusCode}</span></div>}
                    </td>
                    <td>
                      <div>{school.region || '-'}</div>
                      <small className="muted">{school.address || '-'}</small>
                    </td>
                    <td>{school.emailDomain || '-'}</td>
                    <td>{school.members ?? 0}명</td>
                    <td>
                      <div className="inline-meta">
                        <button
                          type="button"
                          className="button small"
                          onClick={() => {
                            setSchoolForm({
                              id: school.id,
                              name: school.name || '',
                              region: school.region || '',
                              address: school.address || '',
                              latitude: school.latitude ?? '',
                              longitude: school.longitude ?? '',
                              emailDomain: school.emailDomain || '',
                              photo: school.photo || '',
                              mapImage: school.mapImage || '',
                              version: school.version,
                            });
                            schoolFormRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
                          }}
                        >
                          수정
                        </button>
                        <button
                          type="button"
                          className="button small danger"
                          disabled={isDeleting}
                          onClick={() => {
                            if (window.confirm(`${school.name}을(를) 삭제할까요?`)) {
                              onDeleteSchool({ id: school.id, version: school.version });
                            }
                          }}
                        >
                          삭제
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}
