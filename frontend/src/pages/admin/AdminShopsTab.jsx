import ProductImage, { resolveShopPhotoUrl } from '../../components/ProductImage.jsx';

export default function AdminShopsTab({
  shops,
  owners,
  shopFilter,
  setShopFilter,
  shopSearch,
  setShopSearch,
  shopNotes,
  setShopNotes,
  ownerChoices,
  setOwnerChoices,
  onToggleApproval,
  onAssignOwner,
  isApproving,
  isAssigning,
}) {
  const filteredShops = shops.filter((shop) => {
    if (shopFilter === 'PENDING' && shop.approved) return false;
    if (shopFilter === 'APPROVED' && !shop.approved) return false;
    if (!shopSearch.trim()) return true;
    const q = shopSearch.trim().toLowerCase();
    return (
      (shop.name || '').toLowerCase().includes(q) ||
      (shop.ownerName || '').toLowerCase().includes(q) ||
      (shop.category || '').toLowerCase().includes(q) ||
      (shop.businessNo || '').toLowerCase().includes(q) ||
      (shop.address || '').toLowerCase().includes(q)
    );
  });

  return (
    <section className="stack-gap">
      <div className="listing-controls">
        <div className="search-field">
          <span aria-hidden="true">⌕</span>
          <input
            type="search"
            value={shopSearch}
            onChange={(e) => setShopSearch(e.target.value)}
            placeholder="가게명, 대표자, 업종, 사업자번호, 주소 검색"
          />
        </div>
        <select value={shopFilter} onChange={(e) => setShopFilter(e.target.value)}>
          <option value="ALL">전체 가게</option>
          <option value="PENDING">승인 대기만</option>
          <option value="APPROVED">공개 중만</option>
        </select>
      </div>

      {filteredShops.length === 0 ? (
        <div className="panel feedback"><p className="muted">조건에 맞는 가게가 없어요.</p></div>
      ) : (
        <div className="stack-list">
          {filteredShops.map((shop) => {
            const selectedOwner =
              ownerChoices[shop.id] !== undefined ? ownerChoices[shop.id] : (shop.ownerId ?? '');
            const assignedElsewhere = new Set(
              shops
                .filter((other) => other.id !== shop.id && other.ownerId != null)
                .map((other) => Number(other.ownerId)),
            );
            const availableOwners = owners.filter((o) => !assignedElsewhere.has(Number(o.id)));
            const ownerChanged = String(selectedOwner || '') !== String(shop.ownerId ?? '');

            return (
              <article key={shop.id} className="panel stack-gap">
                <div className="card-header-row">
                  <div style={{ display: 'flex', gap: 14, alignItems: 'flex-start' }}>
                    <div style={{ width: 84, flexShrink: 0, borderRadius: 10, overflow: 'hidden' }}>
                      <ProductImage src={resolveShopPhotoUrl(shop.photo)} name={shop.name} />
                    </div>
                    <div>
                      <span className="product-category">#{shop.id} · {shop.category} · {shop.status || '상태 없음'}</span>
                      <h3 style={{ margin: '4px 0' }}>{shop.name}</h3>
                      <p className="muted" style={{ marginBottom: 4 }}>
                        대표: {shop.ownerName || '미배정'} · 사업자번호: {shop.businessNo || '-'}
                      </p>
                      <p className="muted" style={{ marginBottom: 0, fontSize: 13 }}>
                        주소: {shop.address || '-'} · 영업시간: {shop.hours || '-'} · 전화: {shop.phone || '-'}
                      </p>
                      {shop.menu && (
                        <p className="muted" style={{ marginTop: 4, marginBottom: 0, fontSize: 12 }}>
                          메뉴: {shop.menu.slice(0, 80)}{shop.menu.length > 80 ? '…' : ''}
                        </p>
                      )}
                    </div>
                  </div>
                  <span className={`badge ${shop.approved ? '' : 'student'}`}>
                    {shop.approved ? '공개 중' : '승인 대기'}
                  </span>
                </div>

                <div className="inline-form-row">
                  <input
                    type="text"
                    placeholder={shop.approved ? '공개 해제 사유 (필수) / 배정 메모' : '심사·배정 메모 (선택)'}
                    value={shopNotes[shop.id] || ''}
                    onChange={(e) => setShopNotes({ ...shopNotes, [shop.id]: e.target.value })}
                  />
                  <button
                    type="button"
                    className={`button small ${shop.approved ? 'danger' : 'primary'}`}
                    disabled={isApproving}
                    onClick={() => onToggleApproval(shop)}
                  >
                    {shop.approved ? '공개 해제' : '공개 승인'}
                  </button>
                </div>

                <div className="inline-form-row">
                  <select
                    aria-label={`${shop.name} 담당 사장님 선택`}
                    value={selectedOwner}
                    onChange={(e) => setOwnerChoices({ ...ownerChoices, [shop.id]: e.target.value })}
                  >
                    <option value="">담당 사장님 없음 (배정 해제)</option>
                    {availableOwners.map((o) => (
                      <option key={o.id} value={o.id}>
                        {o.name} ({o.loginId}{o.schoolName ? ` · ${o.schoolName}` : ''})
                      </option>
                    ))}
                  </select>
                  <button
                    type="button"
                    className="button small"
                    disabled={isAssigning || !ownerChanged}
                    onClick={() => onAssignOwner(shop, selectedOwner)}
                  >
                    사장님 배정 저장
                  </button>
                </div>
              </article>
            );
          })}
        </div>
      )}
    </section>
  );
}
