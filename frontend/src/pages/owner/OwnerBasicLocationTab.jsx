export default function OwnerBasicLocationTab({
  isOwner,
  shop,
  categories,
  basicForm,
  setBasicForm,
  locationForm,
  setLocationForm,
  geoNotice,
  onLookupAddress,
  onSaveBasic,
  onSaveLocation,
  isSavingBasic,
  isSavingLocation,
}) {
  if (!isOwner) {
    return (
      <section className="panel stack-gap">
        <h2>가게 기본 정보 · 위치 (매니저 조회 전용)</h2>
        <p className="muted">가게명·업종·주소·좌표 변경은 사장님 계정에서만 수정할 수 있어요.</p>
        <dl className="product-facts">
          <div><dt>가게명</dt><dd>{shop.name || '(미입력)'}</dd></div>
          <div><dt>업종</dt><dd>{shop.category || '(미입력)'}</dd></div>
          <div><dt>공간 안내</dt><dd>{shop.spaceType || '(미입력)'}</dd></div>
          <div><dt>주소</dt><dd>{shop.address || '(미입력)'}</dd></div>
          <div><dt>좌표</dt><dd>{shop.latitude != null && shop.longitude != null ? `${shop.latitude}, ${shop.longitude}` : '(미입력)'}</dd></div>
        </dl>
      </section>
    );
  }

  return (
    <div className="stack-gap">
      <section className="panel">
        <h2>가게 기본 정보 수정 (사장님 전용)</h2>
        <form onSubmit={onSaveBasic}>
          <div className="form-grid">
            <label className="field">
              가게명 *
              <input
                required
                maxLength={50}
                value={basicForm.shopname}
                onChange={(e) => setBasicForm({ ...basicForm, shopname: e.target.value })}
              />
            </label>
            <label className="field">
              업종 *
              <select
                required
                value={basicForm.busiKind}
                onChange={(e) => setBasicForm({ ...basicForm, busiKind: e.target.value })}
              >
                {categories.map((cat) => (
                  <option key={cat.id} value={cat.name}>{cat.name}</option>
                ))}
              </select>
            </label>
          </div>
          <label className="field">
            공간 안내
            <input
              maxLength={200}
              value={basicForm.sizeandtype}
              onChange={(e) => setBasicForm({ ...basicForm, sizeandtype: e.target.value })}
            />
          </label>
          <div className="form-actions">
            <button type="submit" className="button primary" disabled={isSavingBasic}>
              {isSavingBasic ? '저장 중…' : '기본 정보 저장'}
            </button>
          </div>
        </form>
      </section>

      <section className="panel">
        <h2>가게 주소 및 좌표 설정</h2>
        <form onSubmit={onSaveLocation}>
          <div className="field">
            <span>도로명 / 지번 주소</span>
            <div className="inline-form-row">
              <input
                maxLength={200}
                value={locationForm.address}
                onChange={(e) => setLocationForm({ ...locationForm, address: e.target.value })}
                placeholder="주소를 입력하세요"
              />
              <button
                type="button"
                className="button small"
                onClick={() => onLookupAddress(locationForm.address)}
              >
                좌표 검색
              </button>
            </div>
            {geoNotice && <small className="muted">{geoNotice}</small>}
          </div>
          <div className="form-grid">
            <label className="field">
              위도 *
              <input
                required
                type="number"
                step="any"
                value={locationForm.latitude}
                onChange={(e) => setLocationForm({ ...locationForm, latitude: e.target.value })}
              />
            </label>
            <label className="field">
              경도 *
              <input
                required
                type="number"
                step="any"
                value={locationForm.longitude}
                onChange={(e) => setLocationForm({ ...locationForm, longitude: e.target.value })}
              />
            </label>
          </div>
          <div className="form-actions">
            <button type="submit" className="button primary" disabled={isSavingLocation}>
              {isSavingLocation ? '저장 중…' : '위치 저장'}
            </button>
          </div>
        </form>
      </section>
    </div>
  );
}
