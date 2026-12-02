import { useEffect, useRef, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { getBusinessCategories, getCampus, getShops } from '../api/shops.js';
import { getEngagementState, toggleEngagement } from '../api/social.js';
import { ErrorMessage, Loading } from '../components/Feedback.jsx';
import ProductImage, { resolveShopPhotoUrl } from '../components/ProductImage.jsx';
import EngagementBar from '../components/EngagementBar.jsx';
import ShopReviewSection from '../components/ShopReviewSection.jsx';

function shopStatusClass(status) {
  if (status === '영업중') return 'shop-status-open';
  if (status === '준비중' || status === '브레이크타임' || status === '혼잡') return 'shop-status-busy';
  if (status === '휴무') return 'shop-status-off';
  return 'shop-status-closed';
}

export default function ShopsPage({ session }) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const detailRef = useRef(null);
  const [category, setCategory] = useState('전체');
  const [search, setSearch] = useState('');
  const [selectedId, setSelectedId] = useState(() => {
    const raw = searchParams.get('shopId');
    return raw ? Number(raw) : null;
  });

  const campusQuery = useQuery({ queryKey: ['campus', session?.member?.id ?? 'guest'], queryFn: getCampus });
  const shopsQuery = useQuery({
    queryKey: ['shops', session?.member?.id ?? 'guest'],
    queryFn: getShops,
    refetchInterval: 15000,
  });
  const catQuery = useQuery({ queryKey: ['business-categories'], queryFn: getBusinessCategories });

  useEffect(() => {
    const raw = searchParams.get('shopId');
    if (raw) {
      setSelectedId(Number(raw));
    }
  }, [searchParams]);

  const allShops = shopsQuery.data || [];
  const shopTargets = allShops.slice(0, 100).map((s) => `SHOP:${s.id}`);
  const engagementQuery = useQuery({
    queryKey: ['engagement-batch', 'SHOP', session?.member?.id ?? 'guest', shopTargets.join(',')],
    queryFn: async () => {
      const rows = await getEngagementState(shopTargets);
      return Object.fromEntries(rows.map((row) => [String(row.id), row]));
    },
    enabled: shopTargets.length > 0,
  });

  const toggleLike = useMutation({
    mutationFn: ({ id, active }) => toggleEngagement('SHOP', id, 'like', active),
    onSuccess: (updated) => {
      const memberKey = session?.member?.id ?? 'guest';
      queryClient.setQueryData(['engagement', `SHOP:${updated.id}`, memberKey], updated);
      queryClient.setQueryData(
        ['engagement-batch', 'SHOP', memberKey, shopTargets.join(',')],
        (prev) => ({ ...(prev || {}), [String(updated.id)]: updated }),
      );
      queryClient.invalidateQueries({ queryKey: ['my-likes'] });
    },
  });

  const campus = campusQuery.data;
  const categories = (catQuery.data || []).map((c) => c.name);
  const shops = allShops.filter((shop) => {
    const matchCat = category === '전체' || shop.category === category;
    const text = `${shop.title} ${shop.category || ''} ${shop.menu || ''} ${shop.address || ''}`.toLocaleLowerCase();
    return matchCat && text.includes(search.trim().toLocaleLowerCase());
  });
  const selected = allShops.find((s) => Number(s.id) === Number(selectedId)) || null;
  const engagementMap = engagementQuery.data || {};

  useEffect(() => {
    if (selected && detailRef.current) {
      detailRef.current.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    }
  }, [selected?.id]);

  function selectShop(id) {
    setSelectedId(id);
    if (id != null) {
      setSearchParams({ shopId: String(id) }, { replace: true });
    } else {
      setSearchParams({}, { replace: true });
    }
  }

  function handleQuickLike(event, shopId, currentlyLiked) {
    event.preventDefault();
    event.stopPropagation();
    if (!session?.authenticated) {
      navigate('/login?next=/shops');
      return;
    }
    toggleLike.mutate({ id: shopId, active: !currentlyLiked });
  }

  return (
    <div>
      <div className="page-heading">
        <div>
          <span className="eyebrow">CAMPUS NEIGHBORHOOD SHOPS</span>
          <h1>{campus?.name ? `${campus.name} 주변 가게` : '캠퍼스 주변 가게'}</h1>
          <p className="muted">
            {campus?.address ? `${campus.address} 인근 제휴·승인 매장의 영업 상태와 학생 혜택을 확인하세요.` : '학교 근처 승인된 가게들의 실시간 영업 상태와 메뉴를 확인하세요.'}
          </p>
        </div>
      </div>

      <div className="listing-controls">
        <label className="search-field">
          <span aria-hidden="true">⌕</span>
          <input type="search" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="가게명·메뉴·주소 검색" />
        </label>
      </div>

      <div className="category-tabs">
        {['전체', ...categories].map((name) => (
          <button key={name} type="button" className={category === name ? 'selected' : ''} onClick={() => setCategory(name)}>
            {name}
          </button>
        ))}
      </div>

      {shopsQuery.isPending ? <Loading /> : shopsQuery.isError ? (
        <ErrorMessage error={shopsQuery.error} retry={() => shopsQuery.refetch()} />
      ) : shops.length === 0 ? (
        <div className="panel feedback">
          <h3>조건에 맞는 주변 가게가 없어요</h3>
          <p className="muted">다른 업종이나 검색어를 선택해 보세요.</p>
        </div>
      ) : (
        <>
          {selected && (
            <section
              ref={detailRef}
              className="panel shop-detail-panel"
              aria-label="선택한 가게 상세"
            >
              <div className="detail-layout">
                <div>
                  <ProductImage src={resolveShopPhotoUrl(selected.photo)} name={selected.title} />
                  {selected.photo && String(selected.photo).startsWith('menu-') && (
                    <p className="muted" style={{ fontSize: 12, marginTop: 8 }}>
                      예시 매장 사진 (출처: <a className="text-link" href="https://unsplash.com" target="_blank" rel="noreferrer">Unsplash</a>)
                    </p>
                  )}
                </div>
                <div>
                  <div className="card-header-row">
                    <span className="badge">{selected.category}</span>
                    <button type="button" className="button small" onClick={() => selectShop(null)}>닫기 ×</button>
                  </div>
                  <h2 style={{ marginTop: 12 }}>{selected.title}</h2>
                  <div className="inline-meta" style={{ marginBottom: 14 }}>
                    <span className={`badge ${shopStatusClass(selected.status)}`}>{selected.status}</span>
                    {selected.reviewCount > 0 && (
                      <span className="shop-rating-pill">
                        ★ {Number(selected.averageRating || 0).toFixed(1)} ({selected.reviewCount})
                      </span>
                    )}
                    {selected.space && <span className="muted">여유 공간: {selected.space}</span>}
                  </div>
                  <EngagementBar type="SHOP" id={selected.id} session={session} />
                  <dl className="product-facts">
                    <div><dt>영업시간</dt><dd>{selected.hours || '-'}</dd></div>
                    <div><dt>휴무일</dt><dd>{selected.offday || '연중무휴 / 별도 문의'}</dd></div>
                    <div><dt>전화번호</dt><dd>{selected.phone || '-'}</dd></div>
                    <div><dt>주소</dt><dd>{selected.address || '-'}</dd></div>
                    {selected.event && (
                      <div>
                        <dt>{/휴무|마감|지연|임시|공사/.test(selected.event) ? '운영 공지' : '학생 혜택'}</dt>
                        <dd>{selected.event}</dd>
                      </div>
                    )}
                  </dl>
                  <h3>대표 메뉴</h3>
                  <p className="product-description">{selected.menu || '등록된 메뉴가 없어요.'}</p>
                </div>
              </div>

              <ShopReviewSection shopId={selected.id} shopName={selected.title} session={session} />
            </section>
          )}

          <p className="result-count">총 {shops.length}개의 주변 가게</p>
          <div className="product-grid">
            {shops.map((shop) => {
              const state = engagementMap[String(shop.id)] || { liked: false, likeCount: 0 };
              return (
                <article
                  className="product-card"
                  key={shop.id}
                  onClick={() => selectShop(shop.id)}
                  style={{ cursor: 'pointer' }}
                >
                  <button
                    type="button"
                    className={`card-like-btn ${state.liked ? 'active-like' : ''}`}
                    aria-label={`${shop.title} 좋아요 (${state.likeCount ?? 0})`}
                    aria-pressed={Boolean(state.liked)}
                    title={session?.authenticated ? (state.liked ? '좋아요 취소' : '좋아요') : '로그인 후 좋아요'}
                    disabled={toggleLike.isPending && toggleLike.variables?.id === shop.id}
                    onClick={(event) => handleQuickLike(event, shop.id, state.liked)}
                  >
                    <span aria-hidden="true">{state.liked ? '♥' : '♡'}</span>
                    <span>{state.likeCount ?? 0}</span>
                  </button>
                  <ProductImage src={resolveShopPhotoUrl(shop.photo)} name={shop.title} />
                  <div className="product-body">
                    <div className="inline-meta" style={{ marginBottom: 6 }}>
                      <span className="product-category" style={{ marginBottom: 0 }}>{shop.category}</span>
                      <span className={`badge ${shopStatusClass(shop.status)}`}>{shop.status}</span>
                      {shop.reviewCount > 0 && (
                        <span className="shop-rating-pill">
                          ★ {Number(shop.averageRating || 0).toFixed(1)} ({shop.reviewCount})
                        </span>
                      )}
                    </div>
                    <h3>{shop.title}</h3>
                    <p className="muted" style={{ fontSize: 12, marginBottom: 6 }}>
                      {shop.hours || '영업시간 문의'}{shop.space ? ` · 여유 ${shop.space}` : ''}
                    </p>
                    {shop.event && <span className="badge student">{shop.event}</span>}
                    <p className="product-location">{shop.address || '캠퍼스 인근'}</p>
                  </div>
                </article>
              );
            })}
          </div>
        </>
      )}
    </div>
  );
}
