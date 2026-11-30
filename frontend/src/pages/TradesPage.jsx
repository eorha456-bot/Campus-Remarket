import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  cancelTrade,
  completeTrade,
  getTradeRating,
  getTrades,
  REVIEW_TAGS,
  submitReview,
  updateTradeMeeting,
} from '../api/trades.js';
import {
  getNotifications,
  markNotificationRead,
  retryNotification,
} from '../api/social.js';
import {
  ErrorMessage,
  formatDateTime,
  Loading,
  notifChannelLabel,
  notifStatusLabel,
  StudentRequired,
  tradeStatusLabel,
} from '../components/Feedback.jsx';

const RETRYABLE_STATUSES = new Set(['FAILED', 'SETUP_REQUIRED', 'PENDING']);

function TradeReviewSection({ orderId, onSubmitted }) {
  const queryClient = useQueryClient();
  const [open, setOpen] = useState(false);
  const [score, setScore] = useState(5);
  const [tags, setTags] = useState(['친절매너']);
  const [reviewText, setReviewText] = useState('');

  const ratingQuery = useQuery({
    queryKey: ['trade-rating', orderId],
    queryFn: () => getTradeRating(orderId),
  });

  const state = ratingQuery.data?.rating ?? ratingQuery.data;
  const ratingCsrf = ratingQuery.data?.csrfToken;

  const sendReview = useMutation({
    mutationFn: () =>
      submitReview(
        {
          orderId,
          score: Number(score),
          attitude: tags.join(','),
          content: reviewText.trim(),
        },
        ratingCsrf,
      ),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['trade-rating', orderId] });
      await queryClient.invalidateQueries({ queryKey: ['my-profile'] });
      setOpen(false);
      setReviewText('');
      onSubmitted?.('소중한 거래 후기를 등록했어요. 상대방의 매너온도에 반영되었어요.');
    },
  });

  function toggleTag(tag) {
    setTags((prev) => (prev.includes(tag) ? prev.filter((item) => item !== tag) : [...prev, tag]));
  }

  if (ratingQuery.isPending) {
    return <span className="muted" style={{ fontSize: 13 }}>평가 상태 확인 중…</span>;
  }

  if (state?.submitted) {
    return (
      <span className="badge student">
        매너 평가 완료 ✓{state.temp != null ? ` (상대 온도 ${(Number(state.temp) / 10).toFixed(1)}°C)` : ''}
      </span>
    );
  }
  if (state && !state.canRate) {
    return <span className="muted" style={{ fontSize: 13 }}>{state.message || '평가할 수 없는 거래입니다.'}</span>;
  }

  return (
    <div style={{ width: '100%' }}>
      <button
        type="button"
        className="button small primary"
        onClick={() => setOpen((v) => !v)}
      >
        {open ? '후기 창 닫기' : '매너 후기 작성'}
      </button>

      {open && (
        <form className="info-box" style={{ marginTop: 12 }} onSubmit={(e) => { e.preventDefault(); sendReview.mutate(); }}>
          <strong>거래 상대방 매너 평가</strong>
          <div className="form-grid" style={{ marginTop: 12 }}>
            <label className="field">
              별점 (1~5점)
              <select value={score} onChange={(e) => setScore(Number(e.target.value))}>
                <option value={5}>★★★★★ 5점 (최고예요 · +0.5°C)</option>
                <option value={4}>★★★★☆ 4점 (좋았어요 · +0.3°C)</option>
                <option value={3}>★★★☆☆ 3점 (보통이에요 · +0.1°C)</option>
                <option value={2}>★★☆☆☆ 2점 (아쉬워요 · -0.2°C)</option>
                <option value={1}>★☆☆☆☆ 1점 (불편했어요 · -0.5°C)</option>
              </select>
            </label>
            <div className="field">
              매너 태그 (선택)
              <div className="tag-checks">
                {REVIEW_TAGS.map((tag) => (
                  <button
                    key={tag}
                    type="button"
                    className={`button small ${tags.includes(tag) ? 'primary' : ''}`}
                    onClick={() => toggleTag(tag)}
                  >
                    {tag}
                  </button>
                ))}
              </div>
            </div>
          </div>
          <label className="field">
            한줄 후기 (선택)
            <textarea rows="3" maxLength={500} value={reviewText} onChange={(e) => setReviewText(e.target.value)} placeholder="거래 경험을 따뜻하게 남겨 주세요." />
          </label>
          <button className="button small primary" type="submit" disabled={sendReview.isPending}>
            {sendReview.isPending ? '등록 중…' : '후기 제출'}
          </button>
          {sendReview.isError && <ErrorMessage error={sendReview.error} />}
        </form>
      )}
    </div>
  );
}

export default function TradesPage({ session }) {
  const queryClient = useQueryClient();
  const isStudent = session?.authenticated && session.member?.role === 'STUDENT';
  const [tab, setTab] = useState('trades'); // 'trades' | 'notifications'
  const [filter, setFilter] = useState('ALL');
  const [editingId, setEditingId] = useState(null);
  const [meetingPlace, setMeetingPlace] = useState('');
  const [meetingTime, setMeetingTime] = useState('');
  const [feedbackMsg, setFeedbackMsg] = useState('');

  const tradesQuery = useQuery({
    queryKey: ['trades', session?.member?.id],
    queryFn: getTrades,
    enabled: isStudent,
  });
  const notifQuery = useQuery({
    queryKey: ['notifications', session?.member?.id],
    queryFn: getNotifications,
    enabled: isStudent,
  });

  const refreshTrades = async () => {
    await queryClient.invalidateQueries({ queryKey: ['trades'] });
    await queryClient.invalidateQueries({ queryKey: ['products'] });
    await queryClient.invalidateQueries({ queryKey: ['notifications'] });
  };

  const cancel = useMutation({
    mutationFn: (orderId) => cancelTrade(orderId),
    onSuccess: async () => {
      await refreshTrades();
      setFeedbackMsg('거래 예약을 취소했어요.');
    },
  });

  const complete = useMutation({
    mutationFn: (orderId) => completeTrade(orderId),
    onSuccess: async () => {
      await refreshTrades();
      setFeedbackMsg('거래를 완료 처리했어요. 이제 상대방 후기를 남길 수 있어요.');
    },
  });

  const saveMeeting = useMutation({
    mutationFn: (orderId) =>
      updateTradeMeeting(orderId, {
        meetingPlace: meetingPlace.trim(),
        meetingTime: meetingTime ? `${meetingTime}:00` : null,
      }),
    onSuccess: async () => {
      await refreshTrades();
      setEditingId(null);
      setFeedbackMsg('거래 약속 장소·시간을 수정했어요.');
    },
  });

  const readNotif = useMutation({
    mutationFn: (id) => markNotificationRead(id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['notifications'] }),
  });

  const retryNotif = useMutation({
    mutationFn: (id) => retryNotification(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['notifications'] });
      setFeedbackMsg('알림 재전송을 요청했어요.');
    },
  });

  if (!isStudent) return <StudentRequired session={session} />;

  const trades = (tradesQuery.data || []).filter((t) => {
    if (filter === 'ALL') return true;
    if (filter === 'COMPLETED') return t.completed || t.status === 'COMPLETED' || t.status === '거래완료';
    return t.status === filter;
  });
  const notifications = notifQuery.data || [];
  const unreadCount = notifications.filter((n) => !n.readAt).length;

  function confirmAndComplete(orderId) {
    if (!window.confirm('거래를 최종 완료 처리할까요? 완료 후에는 취소할 수 없어요.')) return;
    complete.mutate(orderId);
  }

  function confirmAndCancel(orderId) {
    if (!window.confirm('이 거래 예약을 취소할까요?')) return;
    cancel.mutate(orderId);
  }

  return (
    <div>
      <div className="page-heading">
        <div>
          <span className="eyebrow">TRADES & NOTIFICATIONS</span>
          <h1>내 거래와 알림</h1>
          <p className="muted">예약한 직거래 약속을 관리하고, 거래 완료 후 상대방에게 매너 후기를 남겨 보세요.</p>
        </div>
        <Link className="button" to="/mypage">알림 채널 설정 ↗</Link>
      </div>

      <div className="tab-strip" role="tablist">
        <button type="button" role="tab" aria-selected={tab === 'trades'} className={tab === 'trades' ? 'selected' : ''} onClick={() => setTab('trades')}>
          내 거래 ({(tradesQuery.data || []).length})
        </button>
        <button type="button" role="tab" aria-selected={tab === 'notifications'} className={tab === 'notifications' ? 'selected' : ''} onClick={() => setTab('notifications')}>
          예약 알림함 {unreadCount > 0 ? `(${unreadCount} 미읽음)` : `(${notifications.length})`}
        </button>
      </div>

      {feedbackMsg && <p className="success-message" role="status">{feedbackMsg}</p>}

      {tab === 'trades' ? (
        <>
          <div className="category-tabs">
            {[
              { value: 'ALL', label: '전체' },
              { value: 'RESERVED', label: '예약 중' },
              { value: 'COMPLETED', label: '거래 완료' },
              { value: 'CANCELED', label: '취소' },
            ].map((item) => (
              <button key={item.value} type="button" className={filter === item.value ? 'selected' : ''} onClick={() => setFilter(item.value)}>
                {item.label}
              </button>
            ))}
          </div>

          {tradesQuery.isPending ? <Loading /> : tradesQuery.isError ? (
            <ErrorMessage error={tradesQuery.error} retry={() => tradesQuery.refetch()} />
          ) : trades.length === 0 ? (
            <div className="panel feedback">
              <h3>표시할 거래 내역이 없어요</h3>
              <p className="muted">마음에 드는 캠퍼스 물건을 찾아 직거래를 예약해 보세요.</p>
              <Link className="button primary" to="/">상품 둘러보기</Link>
            </div>
          ) : (
            <div className="stack-list">
              {trades.map((trade) => {
                const isReserved = trade.status === 'RESERVED';
                const isDone = trade.completed || trade.status === 'COMPLETED' || trade.status === '거래완료';
                const myRole = trade.buyer === session.actorKey ? '구매자' : '판매자';
                return (
                  <article className="panel trade-card" key={trade.orderId}>
                    <div className="card-header-row">
                      <div>
                        <span className="badge">{tradeStatusLabel(trade.status)}</span>{' '}
                        <span className="badge student">{myRole}</span>
                        <h3 style={{ margin: '10px 0 6px' }}>
                          <Link className="text-link" to={`/products/${trade.selno}`}>
                            {trade.saleName || `상품 #${trade.selno}`}
                          </Link>
                        </h3>
                      </div>
                      <strong className="price">
                        {Number(trade.agreedPrice ?? 0) === 0 ? '무료 나눔' : `${Number(trade.agreedPrice).toLocaleString('ko-KR')}원`}
                      </strong>
                    </div>
                    <dl className="product-facts compact-facts">
                      <div><dt>주문번호</dt><dd>{trade.orderId}</dd></div>
                      <div><dt>거래 장소</dt><dd>{trade.meetingPlace || '미정'}</dd></div>
                      <div><dt>약속 일시</dt><dd>{formatDateTime(trade.meetingTime)}</dd></div>
                      <div><dt>예약 시각</dt><dd>{formatDateTime(trade.createdAt)}</dd></div>
                    </dl>
                    <div className="form-actions">
                      {isReserved && (
                        <>
                          <button
                            type="button"
                            className="button small"
                            onClick={() => {
                              setEditingId(editingId === trade.orderId ? null : trade.orderId);
                              setMeetingPlace(trade.meetingPlace || '');
                              setMeetingTime(trade.meetingTime ? String(trade.meetingTime).slice(0, 16) : '');
                            }}
                          >
                            약속 수정
                          </button>
                          <button type="button" className="button small primary" disabled={complete.isPending} onClick={() => confirmAndComplete(trade.orderId)}>
                            거래 완료
                          </button>
                          <button type="button" className="button small danger" disabled={cancel.isPending} onClick={() => confirmAndCancel(trade.orderId)}>
                            예약 취소
                          </button>
                        </>
                      )}
                      {isDone && (
                        <TradeReviewSection orderId={trade.orderId} onSubmitted={(msg) => setFeedbackMsg(msg)} />
                      )}
                    </div>

                    {editingId === trade.orderId && (
                      <form className="info-box" onSubmit={(e) => { e.preventDefault(); saveMeeting.mutate(trade.orderId); }}>
                        <div className="form-grid">
                          <label className="field">만날 장소<input required maxLength={150} value={meetingPlace} onChange={(e) => setMeetingPlace(e.target.value)} /></label>
                          <label className="field">약속 일시<input type="datetime-local" value={meetingTime} onChange={(e) => setMeetingTime(e.target.value)} /></label>
                        </div>
                        <button className="button small primary" type="submit" disabled={saveMeeting.isPending}>저장</button>
                        {saveMeeting.isError && <ErrorMessage error={saveMeeting.error} />}
                      </form>
                    )}
                  </article>
                );
              })}
            </div>
          )}
          {cancel.isError && <ErrorMessage error={cancel.error} />}
          {complete.isError && <ErrorMessage error={complete.error} />}
        </>
      ) : notifQuery.isPending ? <Loading /> : notifQuery.isError ? (
        <ErrorMessage error={notifQuery.error} retry={() => notifQuery.refetch()} />
      ) : notifications.length === 0 ? (
        <div className="panel feedback">
          <h3>도착한 예약 알림이 없어요</h3>
          <p className="muted">거래가 예약되면 이곳에서 알림과 발송 상태를 확인할 수 있어요.</p>
        </div>
      ) : (
        <div className="stack-list">
          {notifications.map((n) => {
            const hasRetryable = (n.deliveries || []).some((d) => RETRYABLE_STATUSES.has(d.status));
            return (
              <article className={`panel ${n.readAt ? '' : 'unread-card'}`} key={n.id}>
                <div className="card-header-row">
                  <div>
                    <span className={`badge ${n.readAt ? '' : 'student'}`}>{n.readAt ? '읽음' : '새 알림'}</span>
                    <h3 style={{ margin: '10px 0 6px' }}>{n.title}</h3>
                  </div>
                  <span className="muted">{formatDateTime(n.createdAt)}</span>
                </div>
                <p className="product-description">{n.message}</p>
                <div className="inline-meta" style={{ marginTop: 12 }}>
                  {(n.deliveries || []).map((d) => (
                    <span key={d.channel} className="badge">
                      {notifChannelLabel(d.channel)}: {notifStatusLabel(d.status)}
                    </span>
                  ))}
                </div>
                <div className="form-actions">
                  {n.saleId && <Link className="button small" to={`/products/${n.saleId}`}>상품 보기</Link>}
                  {!n.readAt && (
                    <button type="button" className="button small primary" disabled={readNotif.isPending} onClick={() => readNotif.mutate(n.id)}>
                      읽음 표시
                    </button>
                  )}
                  {hasRetryable && (
                    <button type="button" className="button small" disabled={retryNotif.isPending} onClick={() => retryNotif.mutate(n.id)}>
                      발송 재시도
                    </button>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}
    </div>
  );
}
