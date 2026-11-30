import { SHOP_STATUSES } from '../../api/portal.js';

export default function OwnerCreateShopForm({
  createForm,
  setCreateForm,
  categories,
  geoNotice,
  onLookupAddress,
  onSubmit,
  isPending,
}) {
  return (
    <section className="panel">
      <h2>내 가게 등록하기</h2>
      <p className="muted">가게 정보를 등록하면 관리자 확인 후 우리 학교 학생들에게 노출돼요.</p>
      <form onSubmit={onSubmit}>
        <div className="form-grid">
          <label className="field">
            가게명 *
            <input
              required
              maxLength={50}
              value={createForm.shopname}
              onChange={(e) => setCreateForm({ ...createForm, shopname: e.target.value })}
              placeholder="예: 캠퍼스 커피랩"
            />
          </label>
          <label className="field">
            업종 *
            <select
              required
              value={createForm.busiKind}
              onChange={(e) => setCreateForm({ ...createForm, busiKind: e.target.value })}
            >
              <option value="">업종 선택</option>
              {categories.map((cat) => (
                <option key={cat.id} value={cat.name}>{cat.name}</option>
              ))}
            </select>
          </label>
          <label className="field">
            영업시간 *
            <input
              required
              maxLength={100}
              value={createForm.busitime}
              onChange={(e) => setCreateForm({ ...createForm, busitime: e.target.value })}
              placeholder="예: 평일 09:00 ~ 21:00"
            />
          </label>
          <label className="field">
            영업 상태 *
            <select
              value={createForm.status}
              onChange={(e) => setCreateForm({ ...createForm, status: e.target.value })}
            >
              {SHOP_STATUSES.map((status) => (
                <option key={status} value={status}>{status}</option>
              ))}
            </select>
          </label>
          <label className="field">
            전화번호
            <input
              maxLength={50}
              value={createForm.shopphone}
              onChange={(e) => setCreateForm({ ...createForm, shopphone: e.target.value })}
              placeholder="02-000-0000"
            />
          </label>
          <label className="field">
            휴무일
            <input
              maxLength={20}
              value={createForm.offday}
              onChange={(e) => setCreateForm({ ...createForm, offday: e.target.value })}
              placeholder="예: 매주 일요일"
            />
          </label>
        </div>
        <label className="field">
          대표 메뉴
          <textarea
            rows={3}
            maxLength={400}
            value={createForm.bmenu}
            onChange={(e) => setCreateForm({ ...createForm, bmenu: e.target.value })}
            placeholder="아메리카노 3,000원 / 샌드위치 5,500원"
          />
        </label>
        <div className="form-grid">
          <label className="field">
            예약 안내
            <input
              maxLength={100}
              value={createForm.reservtime}
              onChange={(e) => setCreateForm({ ...createForm, reservtime: e.target.value })}
            />
          </label>
          <label className="field">
            여유 공간 / 좌석
            <input
              maxLength={50}
              value={createForm.availablespace}
              onChange={(e) => setCreateForm({ ...createForm, availablespace: e.target.value })}
            />
          </label>
          <label className="field">
            공간 안내
            <input
              maxLength={200}
              value={createForm.sizeandtype}
              onChange={(e) => setCreateForm({ ...createForm, sizeandtype: e.target.value })}
            />
          </label>
          <label className="field">
            이벤트
            <input
              maxLength={50}
              value={createForm.specialevent}
              onChange={(e) => setCreateForm({ ...createForm, specialevent: e.target.value })}
            />
          </label>
        </div>
        <div className="field">
          <span>주소</span>
          <div className="inline-form-row">
            <input
              maxLength={200}
              value={createForm.address}
              onChange={(e) => setCreateForm({ ...createForm, address: e.target.value })}
              placeholder="도로명 주소 입력"
            />
            <button
              type="button"
              className="button small"
              onClick={() => onLookupAddress(createForm.address)}
            >
              좌표 검색
            </button>
          </div>
          {geoNotice && <small className="muted">{geoNotice}</small>}
        </div>
        <div className="form-grid">
          <label className="field">
            위도
            <input
              type="number"
              step="any"
              value={createForm.latitude}
              onChange={(e) => setCreateForm({ ...createForm, latitude: e.target.value })}
            />
          </label>
          <label className="field">
            경도
            <input
              type="number"
              step="any"
              value={createForm.longitude}
              onChange={(e) => setCreateForm({ ...createForm, longitude: e.target.value })}
            />
          </label>
        </div>
        <div className="form-actions">
          <button type="submit" className="button primary" disabled={isPending}>
            {isPending ? '등록 중…' : '가게 등록하기'}
          </button>
        </div>
      </form>
    </section>
  );
}
