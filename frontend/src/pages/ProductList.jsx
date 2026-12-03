import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CATEGORIES, getProducts } from '../api/products.js';
import { getMatchingProductIds } from '../api/freetime.js';
import { getEngagementState, toggleEngagement } from '../api/social.js';
import { ErrorMessage, Loading } from '../components/Feedback.jsx';
import ProductImage from '../components/ProductImage.jsx';

function isDiscountActive(product) {
  if (!product || product.status !== '판매중') return false;
  if (Number(product.discount || 0) <= 0) return false;
  if (product.currentPrice != null && product.oprice != null && product.currentPrice < product.oprice) {
    return true;
  }
  return Boolean(product.endtime && new Date(product.endtime).getTime() > Date.now());
}

function getExposureTag(product) {
  if (product.bumpedAt) {
    const bumpedMs = new Date(product.bumpedAt).getTime();
    if (!Number.isNaN(bumpedMs) && Date.now() - bumpedMs < 48 * 60 * 60 * 1000) {
      return { label: '↟ 끌어올림', kind: 'bump' };
    }
  }
  if (product.regtime) {
    const regMs = new Date(product.regtime).getTime();
    if (!Number.isNaN(regMs) && Date.now() - regMs < 24 * 60 * 60 * 1000) {
      return { label: 'NEW', kind: 'new' };
    }
  }
  return null;
}

async function fetchEngagementChunked(targets) {
  const results = [];
  for (let i = 0; i < targets.length; i += 100) {
    const slice = targets.slice(i, i + 100);
    const rows = await getEngagementState(slice);
    results.push(...rows);
  }
  return Object.fromEntries(results.map((row) => [String(row.id), row]));
}

export default function ProductList({ session }) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('전체');
  const [sort, setSort] = useState('default');
  const [discountOnly, setDiscountOnly] = useState(false);
  const [freeTimeOnly, setFreeTimeOnly] = useState(false);
  const [slideIdx, setSlideIdx] = useState(0);
  const [campusPhotoOk, setCampusPhotoOk] = useState(true);

  const isStudent = Boolean(session?.authenticated && session?.member?.role === 'STUDENT');
  const schoolName = session?.member?.schoolName || '';
  const campusPhotoUrl = schoolName ? `/school-photos/${encodeURIComponent(schoolName)}.jpg` : '';

  const slides = [
    {
      eyebrow: '우리 캠퍼스의 작은 순환',
      title: '필요했던 그 물건,\n같은 캠퍼스에 있어요.',
      desc: '전공책부터 실습 준비물까지.\n잘 쓰던 물건에 다음 학기를 선물하세요.',
      ctaLabel: '＋ 판매하기',
      ctaTo: '/products/new',
      badge: 're:use',
      badgeSub: '다시 쓰는 우리의 캠퍼스',
    },
    {
      eyebrow: '24시간 타임 할인 & 매너 거래',
      title: '믿을 수 있는 학교 인증,\n가볍게 직거래해요.',
      desc: '학교 이메일 인증과 매너온도로\n캠퍼스 안에서 안심하고 거래할 수 있어요.',
      ctaLabel: '내 거래·알림 보기',
      ctaTo: '/trades',
      badge: '36.5°C',
      badgeSub: '따뜻한 캠퍼스 매너',
    },
    {
      eyebrow: schoolName ? `${schoolName} 캠퍼스 라이프` : '캠퍼스 주변 혜택',
      title: schoolName ? `${schoolName} 주변 가게와\n학사일정도 한눈에.` : '캠퍼스 주변 가게와\n학사일정도 한눈에.',
      desc: '실시간 영업 상태, 학생 할인 혜택,\n캠퍼스 커뮤니티 소식까지 모아봤어요.',
      ctaLabel: '주변 가게 둘러보기',
      ctaTo: '/shops',
      badge: 'local',
      badgeSub: schoolName || '우리 동네 캠퍼스',
      useCampusPhoto: Boolean(campusPhotoUrl && campusPhotoOk),
    },
  ];

  useEffect(() => {
    setCampusPhotoOk(true);
  }, [campusPhotoUrl]);

  useEffect(() => {
    const timer = window.setInterval(() => {
      setSlideIdx((prev) => (prev + 1) % 3);
    }, 6000);
    return () => window.clearInterval(timer);
  }, []);

  const products = useQuery({
    queryKey: ['products', session.member?.id ?? 'guest'],
    queryFn: getProducts,
  });

  const allItems = products.data || [];
  const saleTargets = allItems.map((p) => `SALE:${p.selno}`);
  const engagementQuery = useQuery({
    queryKey: ['engagement-batch', 'SALE', session.member?.id ?? 'guest', saleTargets.join(',')],
    queryFn: () => fetchEngagementChunked(saleTargets),
    enabled: saleTargets.length > 0,
  });

  const toggleLike = useMutation({
    mutationFn: ({ id, active }) => toggleEngagement('SALE', id, 'like', active),
    onSuccess: (updated) => {
      const memberKey = session.member?.id ?? 'guest';
      queryClient.setQueryData(['engagement', `SALE:${updated.id}`, memberKey], updated);
      queryClient.setQueryData(
        ['engagement-batch', 'SALE', memberKey, saleTargets.join(',')],
        (prev) => ({ ...(prev || {}), [String(updated.id)]: updated }),
      );
      queryClient.invalidateQueries({ queryKey: ['my-likes'] });
    },
  });

  const freeTimeMatchQuery = useQuery({
    queryKey: ['freetime-matches', session.member?.id ?? 'guest'],
    queryFn: getMatchingProductIds,
    enabled: isStudent,
  });

  const engagementMap = engagementQuery.data || {};
  const discountedCount = allItems.filter((p) => isDiscountActive(p)).length;
  const mySlotCount = freeTimeMatchQuery.data?.mySlotCount ?? 0;
  const matchingIdSet = new Set((freeTimeMatchQuery.data?.matchingSaleIds || []).map(Number));
  const isFreeTimeMatched = (product) =>
    isStudent && matchingIdSet.has(Number(product.selno)) && (!product.status || product.status === '판매중');
  const matchingCount = allItems.filter((p) => isFreeTimeMatched(p)).length;

  const visible = allItems.filter((product) => {
    const matchesCategory = category === '전체' || product.category === category;
    const matchesDiscount = !discountOnly || isDiscountActive(product);
    const matchesFreeTime = !isStudent || !freeTimeOnly || isFreeTimeMatched(product);
    const words = `${product.name} ${product.detail || ''} ${product.location || ''}`.toLocaleLowerCase();
    return matchesCategory && matchesDiscount && matchesFreeTime && words.includes(search.trim().toLocaleLowerCase());
  });
  if (sort !== 'default') {
    visible.sort((a, b) => {
      const difference = (a.currentPrice ?? a.oprice) - (b.currentPrice ?? b.oprice);
      return sort === 'low' ? difference : -difference;
    });
  }

  function handleQuickLike(event, productId, currentlyLiked) {
    event.preventDefault();
    event.stopPropagation();
    if (!session?.authenticated) {
      navigate('/login?next=/');
      return;
    }
    toggleLike.mutate({ id: productId, active: !currentlyLiked });
  }

  const activeSlide = slides[slideIdx];

  return (
    <>
      <section className="market-hero" aria-label="캠퍼스 주요 안내">
        <div>
          <span className="eyebrow">{activeSlide.eyebrow}</span>
          <h1 style={{ whiteSpace: 'pre-line' }}>{activeSlide.title}</h1>
          <p style={{ whiteSpace: 'pre-line' }}>{activeSlide.desc}</p>
          <div className="hero-carousel-controls">
            <Link className="button primary" to={activeSlide.ctaTo}>{activeSlide.ctaLabel}</Link>
            <div style={{ display: 'flex', alignItems: 'center', gap: 6, marginLeft: 'auto' }}>
              <button
                type="button"
                className="button small"
                aria-label="이전 배너"
                onClick={() => setSlideIdx((prev) => (prev + slides.length - 1) % slides.length)}
              >
                ‹
              </button>
              {slides.map((s, idx) => (
                <button
                  key={s.eyebrow}
                  type="button"
                  className={`hero-dot ${idx === slideIdx ? 'active' : ''}`}
                  aria-label={`${idx + 1}번 배너 보기`}
                  aria-pressed={idx === slideIdx}
                  onClick={() => setSlideIdx(idx)}
                />
              ))}
              <button
                type="button"
                className="button small"
                aria-label="다음 배너"
                onClick={() => setSlideIdx((prev) => (prev + 1) % slides.length)}
              >
                ›
              </button>
            </div>
          </div>
        </div>
        {activeSlide.useCampusPhoto ? (
          <img
            className="hero-campus-photo"
            src={campusPhotoUrl}
            alt={`${schoolName} 캠퍼스 전경`}
            onError={() => setCampusPhotoOk(false)}
          />
        ) : (
          <div className="hero-symbol" aria-hidden="true">
            <span>{activeSlide.badge}</span>
            <small>{activeSlide.badgeSub}</small>
          </div>
        )}
      </section>

      <section aria-labelledby="products-title">
        <div className="page-heading">
          <div>
            <span className="eyebrow">캠퍼스 물건 둘러보기</span>
            <h2 id="products-title">이번 학기, 가볍게 준비해요</h2>
            <p className="muted">{schoolName ? `${schoolName} 이웃들이 올린 물건을 만나보세요.` : '학교 이웃들이 올린 물건을 만나보세요.'}</p>
          </div>
          <div className="page-heading-links">
            {isStudent && <Link className="text-link" to="/mypage#freetime">🕒 내 공강 설정 ↗</Link>}
            <Link className="text-link" to="/calendar">우리 학교 일정 보기 ↗</Link>
          </div>
        </div>
        <div className="listing-controls">
          <label className="search-field">
            <span aria-hidden="true">⌕</span>
            <input type="search" aria-label="상품 검색" placeholder="어떤 물건을 찾으세요?" value={search} onChange={(event) => setSearch(event.target.value)} />
          </label>
          <select aria-label="상품 정렬" value={sort} onChange={(event) => setSort(event.target.value)}>
            <option value="default">기본순</option><option value="low">낮은 가격순</option><option value="high">높은 가격순</option>
          </select>
        </div>
        <div className="category-tabs" aria-label="상품 카테고리">
          {['전체', ...CATEGORIES].map((name) => (
            <button key={name} type="button" aria-pressed={category === name} className={category === name ? 'selected' : ''} onClick={() => setCategory(name)}>
              {name}
            </button>
          ))}
          <button
            type="button"
            aria-pressed={discountOnly}
            className={discountOnly ? 'selected' : ''}
            onClick={() => setDiscountOnly((v) => !v)}
          >
            🔥 타임 할인만 {discountedCount > 0 ? `(${discountedCount})` : ''}
          </button>
          {isStudent && (
            freeTimeMatchQuery.isSuccess && mySlotCount === 0 ? (
              <button type="button" onClick={() => navigate('/mypage#freetime')}>
                🕒 공강 등록하고 매칭
              </button>
            ) : (
              <button
                type="button"
                aria-pressed={freeTimeOnly}
                className={freeTimeOnly ? 'selected' : ''}
                onClick={() => setFreeTimeOnly((v) => !v)}
              >
                🕒 공강 겹치는 상품만 {matchingCount > 0 ? `(${matchingCount})` : ''}
              </button>
            )
          )}
        </div>
        {products.isPending ? <Loading /> : products.isError ? (
          <ErrorMessage error={products.error} retry={() => products.refetch()} />
        ) : (
          <>
            <p className="result-count" role="status">총 {visible.length}개의 캠퍼스 물건</p>
            {visible.length === 0 ? (
              <div className="panel feedback">
                <h3>
                  {freeTimeOnly && isStudent
                    ? '공강이 겹치는 판매글이 없어요'
                    : products.data.length
                      ? '검색 결과가 없어요'
                      : '아직 등록된 물건이 없어요'}
                </h3>
                <p className="muted">
                  {freeTimeOnly && isStudent
                    ? '내 공강 시간을 더 추가하거나 필터를 해제해 전체 상품을 확인해 보세요.'
                    : products.data.length
                      ? '다른 검색어나 카테고리를 선택해 보세요.'
                      : '사용하지 않는 물건을 이웃과 나눠 보세요.'}
                </p>
                {freeTimeOnly && isStudent ? (
                  <div className="form-actions" style={{ justifyContent: 'center' }}>
                    <button type="button" className="button" onClick={() => setFreeTimeOnly(false)}>전체 상품 보기</button>
                    <Link className="button primary" to="/mypage#freetime">내 공강 수정하기</Link>
                  </div>
                ) : (
                  <Link className="button" to="/products/new">첫 판매글 등록하기</Link>
                )}
              </div>
            ) : (
              <div className="product-grid">
                {visible.map((product) => {
                  const state = engagementMap[String(product.selno)] || { liked: false, likeCount: 0 };
                  const discounted = isDiscountActive(product);
                  const freeTimeMatched = isFreeTimeMatched(product);
                  const exposure = getExposureTag(product);
                  const finalPrice = product.currentPrice ?? product.oprice;
                  return (
                    <article className="product-card" key={product.selno}>
                      <button
                        type="button"
                        className={`card-like-btn ${state.liked ? 'active-like' : ''}`}
                        aria-label={`${product.name} 좋아요 (${state.likeCount ?? 0})`}
                        aria-pressed={Boolean(state.liked)}
                        title={session?.authenticated ? (state.liked ? '좋아요 취소' : '좋아요') : '로그인 후 좋아요'}
                        disabled={toggleLike.isPending && toggleLike.variables?.id === product.selno}
                        onClick={(event) => handleQuickLike(event, product.selno, state.liked)}
                      >
                        <span aria-hidden="true">{state.liked ? '♥' : '♡'}</span>
                        <span>{state.likeCount ?? 0}</span>
                      </button>
                      <Link className="product-card-link" to={`/products/${product.selno}`}>
                        <div className="card-media">
                          <ProductImage src={product.photo1} name={product.name} category={product.category} />
                          {product.status && product.status !== '판매중' && (
                            <span className="status-overlay">{product.status}</span>
                          )}
                          {exposure && (!product.status || product.status === '판매중') && (
                            <span className="exposure-badge">{exposure.label}</span>
                          )}
                        </div>
                        <div className="product-body">
                          <div className="product-card-meta">
                            <span className="product-category">{product.category}</span>
                            {freeTimeMatched && <span className="freetime-card-pill">🕒 공강 매칭</span>}
                          </div>
                          <h3>{product.name}</h3>
                          <div className="price-row">
                            <strong className="price">
                              {finalPrice === 0 ? '무료 나눔' : `${Number(finalPrice).toLocaleString('ko-KR')}원`}
                            </strong>
                            {discounted && (
                              <>
                                <span className="discount-pill">{product.discount}%</span>
                                <del className="old-price">{Number(product.oprice).toLocaleString('ko-KR')}원</del>
                              </>
                            )}
                          </div>
                          <p className="product-location">{product.location || product.sellerSchoolName}<span> · {product.status || '판매중'}</span></p>
                        </div>
                      </Link>
                    </article>
                  );
                })}
              </div>
            )}
          </>
        )}
      </section>
    </>
  );
}
