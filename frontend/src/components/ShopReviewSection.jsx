import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  SHOP_REVIEW_TAGS,
  deleteShopReview,
  getShopReviews,
  refreshShopReviewSummary,
  saveShopReview,
} from '../api/shops.js';
import { ErrorMessage, Loading, formatDateTime } from './Feedback.jsx';

function renderStars(score) {
  const filled = Math.max(0, Math.min(5, Math.round(Number(score) || 0)));
  return '★'.repeat(filled) + '☆'.repeat(5 - filled);
}

function providerLabel(summary) {
  if (!summary) return '';
  if (summary.provider === 'GEMINI') return `AI 분석 · Gemini (${summary.modelName || 'flash'})`;
  if (summary.provider === 'OPENAI') return `AI 분석 · OpenAI (${summary.modelName || 'mini'})`;
  return 'AI 키워드 자동 분석 (로컬 폴백)';
}

export default function ShopReviewSection({ shopId, shopName, session, readOnly = false }) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [rating, setRating] = useState(5);
  const [selectedTags, setSelectedTags] = useState([]);
  const [content, setContent] = useState('');
  const [notice, setNotice] = useState('');

  const memberKey = session?.member?.id ?? 'guest';
  const reviewsQuery = useQuery({
    queryKey: ['shop-reviews', shopId, memberKey],
    queryFn: () => getShopReviews(shopId),
    enabled: Boolean(shopId),
  });

  const payload = reviewsQuery.data;
  const myReview = payload?.myReview || null;
  const allowedTags = payload?.allowedTags || SHOP_REVIEW_TAGS;
  const summary = payload?.summary || null;
  const reviews = payload?.reviews || [];

  useEffect(() => {
    setNotice('');
    if (myReview) {
      setRating(myReview.rating || 5);
      setSelectedTags(Array.isArray(myReview.tags) ? myReview.tags : []);
      setContent(myReview.content || '');
    } else {
      setRating(5);
      setSelectedTags([]);
      setContent('');
    }
  }, [shopId, myReview?.reviewId, myReview?.updatedAt]);

  const saveMutation = useMutation({
    mutationFn: () => saveShopReview(shopId, { rating, tags: selectedTags, content }),
    onSuccess: (updated) => {
      queryClient.setQueryData(['shop-reviews', shopId, memberKey], updated);
      queryClient.invalidateQueries({ queryKey: ['shops'] });
      setNotice(myReview ? '리뷰를 수정하고 AI 요약을 갱신했어요.' : '리뷰를 등록하고 AI 요약을 갱신했어요.');
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (reviewId) => deleteShopReview(shopId, reviewId),
    onSuccess: (updated) => {
      queryClient.setQueryData(['shop-reviews', shopId, memberKey], updated);
      queryClient.invalidateQueries({ queryKey: ['shops'] });
      setNotice('리뷰를 삭제하고 AI 요약을 갱신했어요.');
    },
  });

  const refreshMutation = useMutation({
    mutationFn: () => refreshShopReviewSummary(shopId),
    onSuccess: (freshSummary) => {
      queryClient.setQueryData(['shop-reviews', shopId, memberKey], (prev) =>
        prev ? { ...prev, summary: freshSummary } : prev,
      );
      setNotice('AI 리뷰 요약을 최신 리뷰 기준으로 다시 분석했어요.');
    },
  });

  function toggleTag(tag) {
    setSelectedTags((prev) => {
      if (prev.includes(tag)) return prev.filter((item) => item !== tag);
      if (prev.length >= 3) return prev;
      return [...prev, tag];
    });
  }

  function handleSubmit(event) {
    event.preventDefault();
    setNotice('');
    saveMutation.mutate();
  }

  const activeError = saveMutation.error || deleteMutation.error || refreshMutation.error;
  const isAdmin = session?.authenticated && session?.member?.role === 'ADMIN';

  return (
    <div className="shop-review-section">
      <div className="ai-summary-card" aria-label="AI 리뷰 분석 요약">
        <div className="ai-summary-head">
          <div>
            <span className="ai-pill">✨ AI 리뷰 요약</span>
            {summary && (
              <span className="ai-provider-tag" title="외부 LLM 키가 설정되면 Gemini/OpenAI로, 미설정 시 로컬 키워드 분석 엔진으로 동작합니다.">
                {providerLabel(summary)}
              </span>
            )}
          </div>
          {session?.authenticated && summary && (
            <button
              type="button"
              className="button small"
              disabled={refreshMutation.isPending}
              onClick={() => {
                setNotice('');
                refreshMutation.mutate();
              }}
            >
              {refreshMutation.isPending ? '분석 중...' : '요약 새로고침'}
            </button>
          )}
        </div>

        {reviewsQuery.isPending ? (
          <Loading message="리뷰와 AI 요약을 불러오는 중..." />
        ) : reviewsQuery.isError ? (
          <ErrorMessage error={reviewsQuery.error} retry={() => reviewsQuery.refetch()} />
        ) : !summary ? (
          <p className="muted" style={{ margin: '10px 0 0' }}>
            아직 등록된 리뷰가 없어요. 첫 리뷰가 등록되면 AI가 장점·참고사항·추천 메뉴를 자동으로 요약해 드립니다.
          </p>
        ) : (
          <>
            <div className="ai-summary-metrics">
              <div className="ai-score-badge">
                <strong className="ai-score-num">★ {Number(summary.averageRating || 0).toFixed(1)}</strong>
                <span className="muted">리뷰 {summary.reviewCount}건</span>
              </div>
              <div className="ai-positive-meter">
                <div className="ai-positive-label">
                  <span>긍정 평가 비율</span>
                  <strong>{summary.positiveRatio}%</strong>
                </div>
                <div className="temp-meter" aria-hidden="true">
                  <div className="temp-meter-fill" style={{ width: `${Math.min(100, Math.max(0, summary.positiveRatio))}%` }} />
                </div>
              </div>
            </div>

            <p className="ai-summary-text">{summary.summary}</p>

            <div className="ai-chip-groups">
              {summary.pros?.length > 0 && (
                <div className="ai-chip-row">
                  <span className="ai-chip-label">👍 장점</span>
                  <div className="ai-chips">
                    {summary.pros.map((item) => (
                      <span key={item} className="ai-chip pro">#{item}</span>
                    ))}
                  </div>
                </div>
              )}
              {summary.cons?.length > 0 && (
                <div className="ai-chip-row">
                  <span className="ai-chip-label">💡 참고</span>
                  <div className="ai-chips">
                    {summary.cons.map((item) => (
                      <span key={item} className="ai-chip con">#{item}</span>
                    ))}
                  </div>
                </div>
              )}
              {summary.recommendedMenus?.length > 0 && (
                <div className="ai-chip-row">
                  <span className="ai-chip-label">🍽️ 언급 메뉴</span>
                  <div className="ai-chips">
                    {summary.recommendedMenus.map((item) => (
                      <span key={item} className="ai-chip menu">{item}</span>
                    ))}
                  </div>
                </div>
              )}
            </div>
            {summary.analyzedAt && (
              <p className="muted" style={{ fontSize: 11, margin: '10px 0 0' }}>
                마지막 분석: {formatDateTime(summary.analyzedAt)}
              </p>
            )}
          </>
        )}
      </div>

      {notice && <div className="notice-banner" style={{ marginTop: 12 }}>{notice}</div>}
      {activeError && <ErrorMessage error={activeError} />}

      {!readOnly && (
        <div className="review-form-box">
          <div className="card-header-row" style={{ marginBottom: 10 }}>
            <h3 style={{ margin: 0 }}>{myReview ? '내 리뷰 수정' : `${shopName || '이 가게'} 리뷰 남기기`}</h3>
            {myReview && (
              <button
                type="button"
                className="button small danger"
                disabled={deleteMutation.isPending}
                onClick={() => {
                  setNotice('');
                  deleteMutation.mutate(myReview.reviewId);
                }}
              >
                내 리뷰 삭제
              </button>
            )}
          </div>

          {!session?.authenticated ? (
            <div className="inline-meta">
              <span className="muted">학생 계정으로 로그인하면 별점과 리뷰를 남길 수 있어요.</span>
              <button type="button" className="button small primary" onClick={() => navigate(`/login?next=/shops?shopId=${shopId}`)}>
                로그인하기
              </button>
            </div>
          ) : !payload?.canWrite ? (
            <p className="muted" style={{ margin: 0 }}>
              학생 계정으로 로그인한 경우에만 가게 리뷰를 작성할 수 있어요.
            </p>
          ) : (
            <form onSubmit={handleSubmit} className="review-form">
              <div className="star-picker" role="radiogroup" aria-label="별점 선택">
                {[1, 2, 3, 4, 5].map((score) => (
                  <button
                    key={score}
                    type="button"
                    role="radio"
                    aria-checked={rating === score}
                    className={`star-btn ${score <= rating ? 'active' : ''}`}
                    onClick={() => setRating(score)}
                  >
                    ★ {score}점
                  </button>
                ))}
              </div>

              <div className="review-tag-picker" aria-label="리뷰 태그 최대 3개 선택">
                {allowedTags.map((tag) => {
                  const active = selectedTags.includes(tag);
                  return (
                    <button
                      key={tag}
                      type="button"
                      className={`review-tag-btn ${active ? 'selected' : ''}`}
                      disabled={!active && selectedTags.length >= 3}
                      onClick={() => toggleTag(tag)}
                    >
                      #{tag}
                    </button>
                  );
                })}
                <span className="muted" style={{ fontSize: 12 }}>({selectedTags.length}/3)</span>
              </div>

              <textarea
                rows={3}
                maxLength={1000}
                value={content}
                onChange={(e) => setContent(e.target.value)}
                placeholder="맛, 양, 가성비, 웨이팅 시간, 추천 메뉴 등을 5자 이상 자유롭게 남겨주세요."
                required
              />
              <div className="review-form-actions">
                <span className="muted" style={{ fontSize: 12 }}>{content.trim().length} / 1000자</span>
                <button
                  type="submit"
                  className="button primary small"
                  disabled={saveMutation.isPending || content.trim().length < 5}
                >
                  {saveMutation.isPending ? '저장·분석 중...' : myReview ? '리뷰 수정' : '리뷰 등록'}
                </button>
              </div>
            </form>
          )}
        </div>
      )}

      {!reviewsQuery.isPending && reviews.length > 0 && (
        <div className="review-list-wrap">
          <h3 style={{ margin: '18px 0 10px' }}>학생 리뷰 ({reviews.length})</h3>
          <div className="review-list">
            {reviews.map((review) => (
              <article key={review.reviewId} className="comment-item">
                <div className="card-header-row">
                  <div className="inline-meta">
                    <strong>{review.authorName}</strong>
                    <span className="review-stars" aria-label={`별점 ${review.rating}점`}>
                      {renderStars(review.rating)}
                    </span>
                    {review.schoolName && <span className="muted" style={{ fontSize: 12 }}>{review.schoolName}</span>}
                    {review.mine && <span className="badge student">내 리뷰</span>}
                  </div>
                  <div className="inline-meta">
                    <span className="muted" style={{ fontSize: 12 }}>
                      {formatDateTime(review.updatedAt || review.createdAt)}
                    </span>
                    {!readOnly && (review.mine || isAdmin) && (
                      <button
                        type="button"
                        className="button small"
                        disabled={deleteMutation.isPending}
                        onClick={() => {
                          setNotice('');
                          deleteMutation.mutate(review.reviewId);
                        }}
                      >
                        삭제
                      </button>
                    )}
                  </div>
                </div>
                {review.tags?.length > 0 && (
                  <div className="ai-chips" style={{ marginTop: 6 }}>
                    {review.tags.map((tag) => (
                      <span key={tag} className="ai-chip neutral">#{tag}</span>
                    ))}
                  </div>
                )}
                <p>{review.content}</p>
              </article>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
