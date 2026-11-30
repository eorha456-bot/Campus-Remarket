import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { getSellerProfile } from '../api/products.js';
import { getMyLikes, getMyProfile } from '../api/social.js';
import {
  ErrorMessage,
  formatDateTime,
  formatTempDelta,
  Loading,
  roleLabel,
  targetTypeLabel,
} from '../components/Feedback.jsx';
import ProductImage, { resolveShopPhotoUrl } from '../components/ProductImage.jsx';

const LIKE_FILTERS = [
  { value: 'ALL', label: '전체' },
  { value: 'SALE', label: '중고상품' },
  { value: 'POST', label: '게시글' },
  { value: 'COMMENT', label: '댓글' },
  { value: 'SHOP', label: '주변 가게' },
];

export default function ProfilePage({ session }) {
  const { saleId } = useParams();
  const isOther = Boolean(saleId);
  const [tab, setTab] = useState('overview'); // 'overview' | 'likes'
  const [likeType, setLikeType] = useState('ALL');
  const [likePage, setLikePage] = useState(0);

  const profileQuery = useQuery({
    queryKey: isOther ? ['seller-profile', saleId] : ['my-profile', session?.member?.id],
    queryFn: () => (isOther ? getSellerProfile(saleId) : getMyProfile()),
    enabled: isOther || Boolean(session?.authenticated),
  });

  const likesQuery = useQuery({
    queryKey: ['my-likes', session?.member?.id, likeType, likePage],
    queryFn: () => getMyLikes(likeType, likePage),
    enabled: !isOther && Boolean(session?.authenticated) && tab === 'likes',
  });

  if (!isOther && !session?.authenticated) {
    return (
      <div className="panel feedback">
        <h2>로그인이 필요해요</h2>
        <p className="muted">내 프로필과 좋아요한 항목을 보려면 로그인해 주세요.</p>
        <Link className="button primary" to="/login?next=/profile">로그인하기</Link>
      </div>
    );
  }

  if (profileQuery.isPending) return <Loading />;
  if (profileQuery.isError) return <ErrorMessage error={profileQuery.error} retry={() => profileQuery.refetch()} />;

  const profile = profileQuery.data;
  const summary = profile.summary || {};
  const tempPct = profile.temperature != null ? Math.max(0, Math.min(100, (Number(profile.temperature) / 99) * 100)) : 0;

  function targetLink(item) {
    if (item.type === 'SALE') return `/products/${item.parentId || item.id}`;
    if (item.type === 'POST' || item.type === 'COMMENT') return `/community/${item.parentId || item.id}`;
    if (item.type === 'SHOP') return `/shops?shopId=${item.id}`;
    return '/';
  }

  const likesData = likesQuery.data || {};
  const likedItems = likesData.items || [];
  const hasMoreLikes = Boolean(likesData.hasMore || (likesData.totalPages != null && likePage + 1 < likesData.totalPages));

  return (
    <div>
      {isOther && <Link className="back-link" to={`/products/${saleId}`}>← 상품 상세로 돌아가기</Link>}
      <div className="page-heading">
        <div>
          <span className="eyebrow">{profile.own ? 'MY PROFILE' : 'SELLER PROFILE'}</span>
          <h1>{profile.name}님의 프로필</h1>
          <p className="muted">
            {profile.schoolName || '학교 정보 없음'} · {roleLabel(profile.role)}
            {profile.verifiedMember ? ' · 인증 회원' : ' · 시연 판매자'}
          </p>
        </div>
        {profile.own && <Link className="button" to="/mypage">계정 설정 ↗</Link>}
      </div>

      <section className="stat-grid">
        <div className="panel stat-card">
          <span className="muted">매너온도</span>
          <strong>{profile.temperature != null ? `${Number(profile.temperature).toFixed(1)}°C` : '-'}</strong>
          {profile.temperature != null && (
            <div className="temp-meter" aria-label={`매너온도 ${Number(profile.temperature).toFixed(1)}도`}>
              <span style={{ width: `${tempPct}%` }} />
            </div>
          )}
        </div>
        <div className="panel stat-card">
          <span className="muted">완료한 판매</span>
          <strong>{summary.completedTrades ?? 0}건</strong>
        </div>
        <div className="panel stat-card">
          <span className="muted">받은 후기</span>
          <strong>{summary.total ?? 0}건</strong>
        </div>
        <div className="panel stat-card">
          <span className="muted">긍정 만족도</span>
          <strong>{summary.satisfactionRate != null ? `${Math.round(summary.satisfactionRate)}%` : '-'}</strong>
        </div>
      </section>

      {!isOther && (
        <div className="tab-strip" role="tablist">
          <button type="button" role="tab" aria-selected={tab === 'overview'} className={tab === 'overview' ? 'selected' : ''} onClick={() => setTab('overview')}>
            프로필·후기·판매글
          </button>
          <button type="button" role="tab" aria-selected={tab === 'likes'} className={tab === 'likes' ? 'selected' : ''} onClick={() => setTab('likes')}>
            ♥ 좋아요한 항목
          </button>
        </div>
      )}

      {tab === 'overview' && (
        <div className="stack-list">
          {(summary.feedback || []).length > 0 && (
            <section className="panel">
              <h2>받은 매너 칭찬</h2>
              <div className="inline-meta">
                {summary.feedback.map((f) => (
                  <span key={f.label} className="badge">{f.label} ({f.count})</span>
                ))}
              </div>
            </section>
          )}

          {profile.own && (
            <section className="panel">
              <h2>내가 받은 거래 후기 ({(profile.reviews || []).length})</h2>
              {(profile.reviews || []).length === 0 ? (
                <p className="muted">아직 받은 후기가 없어요.</p>
              ) : (
                <div className="stack-list">
                  {profile.reviews.map((r, idx) => (
                    <div className="comment-item" key={`${r.createdAt}-${idx}`}>
                      <div className="card-header-row">
                        <div className="inline-meta">
                          <span className={`badge ${r.sentiment === 'BAD' ? 'student' : ''}`}>
                            {r.score != null ? `별점 ${r.score}점` : r.feedback}
                          </span>
                          {r.delta != null && <span className="badge">{formatTempDelta(r.delta)}</span>}
                          {r.attitude && <span className="muted">{r.attitude}</span>}
                        </div>
                        <span className="muted">{formatDateTime(r.createdAt)}</span>
                      </div>
                      {r.content && <p style={{ margin: '8px 0 0' }}>{r.content}</p>}
                    </div>
                  ))}
                </div>
              )}
            </section>
          )}

          <section className="panel">
            <h2>등록한 판매글 ({(profile.listings || []).length})</h2>
            {(profile.listings || []).length === 0 ? (
              <p className="muted">등록한 판매글이 없어요.</p>
            ) : (
              <div className="product-grid">
                {profile.listings.map((item) => (
                  <Link className="product-card" key={item.selno} to={`/products/${item.selno}`}>
                    <ProductImage src={item.photo1} name={item.name} category={item.category} />
                    <div className="product-body">
                      <span className="product-category">{item.category} · {item.status}</span>
                      <h3>{item.name}</h3>
                      <strong className="price">{item.currentPrice === 0 ? '무료 나눔' : `${Number(item.currentPrice ?? 0).toLocaleString('ko-KR')}원`}</strong>
                      <p className="product-location">{item.location}</p>
                    </div>
                  </Link>
                ))}
              </div>
            )}
          </section>
        </div>
      )}

      {tab === 'likes' && (
        <div>
          <div className="category-tabs">
            {LIKE_FILTERS.map((f) => (
              <button
                key={f.value}
                type="button"
                className={likeType === f.value ? 'selected' : ''}
                onClick={() => { setLikeType(f.value); setLikePage(0); }}
              >
                {f.label}
              </button>
            ))}
          </div>
          {likesQuery.isPending ? <Loading /> : likesQuery.isError ? (
            <ErrorMessage error={likesQuery.error} retry={() => likesQuery.refetch()} />
          ) : likedItems.length === 0 ? (
            <div className="panel feedback"><h3>좋아요한 항목이 없어요</h3></div>
          ) : (
            <>
              <div className="stack-list">
                {likedItems.map((item) => (
                  <Link className="panel board-row" key={`${item.type}-${item.id}`} to={targetLink(item)}>
                    {(item.type === 'SALE' || item.type === 'SHOP') && (
                      <div style={{ width: 72, flexShrink: 0, borderRadius: 10, overflow: 'hidden' }}>
                        <ProductImage
                          src={item.type === 'SHOP' ? resolveShopPhotoUrl(item.photo || item.thumbnail) : (item.photo || item.thumbnail)}
                          name={item.title}
                        />
                      </div>
                    )}
                    <div className="card-header-row">
                      <div>
                        <span className="badge">{targetTypeLabel(item.type)}</span>
                        <h3 style={{ margin: '8px 0 4px' }}>{item.title}</h3>
                        <p className="muted" style={{ marginBottom: 0 }}>{item.subtitle}</p>
                      </div>
                      <div className="board-meta-right">
                        {item.price != null && (
                          <strong>{Number(item.price) === 0 ? '무료 나눔' : `${Number(item.price).toLocaleString('ko-KR')}원`}</strong>
                        )}
                        <span>{formatDateTime(item.savedAt)}</span>
                      </div>
                    </div>
                  </Link>
                ))}
              </div>
              {(likePage > 0 || hasMoreLikes) && (
                <div className="form-actions" style={{ justifyContent: 'center' }}>
                  <button type="button" className="button small" disabled={likePage === 0} onClick={() => setLikePage((p) => Math.max(0, p - 1))}>
                    ← 이전
                  </button>
                  <span className="muted" style={{ alignSelf: 'center', fontSize: 13 }}>{likePage + 1} 페이지</span>
                  <button type="button" className="button small" disabled={!hasMoreLikes} onClick={() => setLikePage((p) => p + 1)}>
                    다음 →
                  </button>
                </div>
              )}
            </>
          )}
        </div>
      )}
    </div>
  );
}
