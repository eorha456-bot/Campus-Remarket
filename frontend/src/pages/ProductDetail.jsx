import { useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  bumpProduct,
  deleteProduct,
  endDiscount,
  getProduct,
  ownsProduct,
  startDiscount,
} from '../api/products.js';
import { createTrade } from '../api/trades.js';
import { getProductFreeTimeMatch } from '../api/freetime.js';
import { ErrorMessage, formatDateTime, Loading } from '../components/Feedback.jsx';
import ProductImage from '../components/ProductImage.jsx';
import EngagementBar from '../components/EngagementBar.jsx';

function isDiscountActive(item) {
  if (!item || item.status !== '판매중') return false;
  if (Number(item.discount || 0) <= 0) return false;
  if (item.endtime) {
    const endMs = new Date(item.endtime).getTime();
    if (!Number.isNaN(endMs)) return endMs > Date.now();
  }
  return item.currentPrice != null && item.oprice != null && item.currentPrice < item.oprice;
}

function getBumpCooldownHours(item) {
  if (!item?.bumpedAt) return 0;
  const diffMs = 24 * 60 * 60 * 1000 - (Date.now() - new Date(item.bumpedAt).getTime());
  if (Number.isNaN(diffMs) || diffMs <= 0) return 0;
  return Math.ceil(diffMs / (60 * 60 * 1000));
}

export default function ProductDetail({ session }) {
  const { id } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [discountRate, setDiscountRate] = useState('15');
  const [showReserve, setShowReserve] = useState(false);
  const [meetingPlace, setMeetingPlace] = useState('');
  const [meetingTime, setMeetingTime] = useState('');
  const [actionMsg, setActionMsg] = useState('');
  const deleting = useRef(false);

  const isStudent = session?.authenticated && session.member?.role === 'STUDENT';
  const product = useQuery({
    queryKey: ['product', session.member?.id ?? 'guest', id],
    queryFn: () => getProduct(id),
  });
  const freeTimeMatch = useQuery({
    queryKey: ['freetime-sale-match', session.member?.id ?? 'guest', id],
    queryFn: () => getProductFreeTimeMatch(id),
    enabled: Boolean(isStudent && product.data && !ownsProduct(product.data, session)),
  });

  const invalidateProduct = async () => {
    await queryClient.invalidateQueries({ queryKey: ['products'] });
    await queryClient.invalidateQueries({ queryKey: ['product'] });
  };

  const remove = useMutation({
    mutationFn: () => deleteProduct(id),
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['products'] }),
        queryClient.invalidateQueries({ queryKey: ['trades'] }),
        queryClient.invalidateQueries({ queryKey: ['notifications'] }),
        queryClient.invalidateQueries({ queryKey: ['freetime-matches'] }),
      ]);
      queryClient.removeQueries({ queryKey: ['product'] });
      navigate('/', { replace: true });
    },
    onSettled: () => { deleting.current = false; },
  });

  const bump = useMutation({
    mutationFn: () => bumpProduct(id),
    onSuccess: async () => {
      await invalidateProduct();
      setActionMsg('판매글을 목록 상단으로 끌어올렸어요.');
    },
  });

  const applyDiscount = useMutation({
    mutationFn: () => startDiscount(id, discountRate),
    onSuccess: async () => {
      await invalidateProduct();
      setActionMsg(`24시간 ${discountRate}% 타임 할인을 시작했어요.`);
    },
  });

  const cancelDiscount = useMutation({
    mutationFn: () => endDiscount(id),
    onSuccess: async () => {
      await invalidateProduct();
      setActionMsg('타임 할인을 종료했어요.');
    },
  });

  const reserve = useMutation({
    mutationFn: () =>
      createTrade({
        selno: Number(id),
        meetingPlace: meetingPlace.trim() || item.location || '캠퍼스 정문',
        meetingTime: meetingTime ? `${meetingTime}:00` : null,
      }),
    onSuccess: async () => {
      await invalidateProduct();
      await queryClient.invalidateQueries({ queryKey: ['trades'] });
      navigate('/trades');
    },
  });

  if (product.isPending) return <Loading />;
  if (product.isError) return <ErrorMessage error={product.error} retry={() => product.refetch()} />;
  const item = product.data;
  const mine = ownsProduct(item, session);
  const canReserve = isStudent && !mine && item.status === '판매중';
  const discountActive = isDiscountActive(item);
  const bumpCooldownHours = getBumpCooldownHours(item);
  const canDelete = item.status === '판매중';
  const deleteDisabledReason = item.status === '예약중'
    ? '진행 중인 거래 예약이 있어요. 먼저 예약을 취소한 뒤 삭제해 주세요.'
    : '거래 완료된 판매글은 거래·매너 후기 기록 보존을 위해 삭제할 수 없어요.';
  const rateNum = Math.min(99, Math.max(1, Number(discountRate) || 0));
  const previewPrice = Math.max(0, Math.floor((Number(item.oprice || 0) * (100 - rateNum)) / 100));
  const placePresets = [...new Set([item.location, '학교 정문', '중앙도서관 앞', '학생회관 앞'].filter(Boolean))];
  const matchData = freeTimeMatch.data;

  function pickOverlapSlot(windowItem) {
    if (!canReserve) return;
    if (!meetingPlace.trim() && item.location) {
      setMeetingPlace(item.location);
    }
    setMeetingTime(windowItem.nextMeetingTime || '');
    setShowReserve(true);
    setActionMsg(`겹치는 공강(${windowItem.label})으로 약속 시간을 채웠어요. 아래에서 예약을 확정해 주세요.`);
  }

  function handleDelete() {
    if (deleting.current || !canDelete) return;
    deleting.current = true;
    remove.mutate();
  }

  return (
    <>
      <Link className="back-link" to="/">← 상품 목록</Link>
      <article className="detail-layout">
        <div className="detail-photos">
          <ProductImage src={item.photo1} name={item.name} category={item.category} />
          {[item.photo2, item.photo3].filter(Boolean).map((src, index) => (
            <ProductImage key={`${src}-${index}`} src={src} name={`${item.name} 추가 사진 ${index + 1}`} />
          ))}
        </div>
        <div className="panel detail-information">
          <span className="eyebrow">{item.category}</span>
          <h1>{item.name}</h1>
          <div className="inline-meta">
            <span className="badge">{item.status}</span>
            {item.sellerTemperature != null && <span className="badge student">매너온도 {item.sellerTemperature}°C</span>}
            {item.status === '판매중' && (
              <span className="badge">
                {item.freetimeBookingEnabled === false ? '공강 예약 꺼짐' : '🕒 공강 예약 가능'}
              </span>
            )}
          </div>
          <p className="price detail-price">
            {(item.currentPrice ?? item.oprice) === 0
              ? '무료 나눔'
              : `${Number(item.currentPrice ?? item.oprice).toLocaleString('ko-KR')}원`}
          </p>
          {discountActive && (
            <div className="price-row" style={{ marginBottom: 10 }}>
              <span className="discount-pill">{item.discount}% 타임 할인</span>
              <del className="old-price">{Number(item.oprice).toLocaleString('ko-KR')}원</del>
              {item.endtime && <span className="muted" style={{ fontSize: 12 }}>({formatDateTime(item.endtime)} 까지)</span>}
            </div>
          )}
          <EngagementBar type="SALE" id={item.selno} session={session} />

          <dl className="product-facts">
            <div>
              <dt>판매자</dt>
              <dd>
                <Link className="text-link" to={`/profile/sale/${item.selno}`}>
                  {item.sellerName || '캠퍼스 이웃'} 프로필 보기 ↗
                </Link>
              </dd>
            </div>
            <div><dt>학교</dt><dd>{item.sellerSchoolName || '학교 정보 없음'}</dd></div>
            <div><dt>거래 장소</dt><dd>{item.location || '판매자와 협의'}</dd></div>
            {item.buyprice != null && <div><dt>구입가</dt><dd>{Number(item.buyprice).toLocaleString('ko-KR')}원</dd></div>}
            {item.wishprice != null && <div><dt>희망가</dt><dd>{Number(item.wishprice).toLocaleString('ko-KR')}원</dd></div>}
            {item.regtime && <div><dt>등록일시</dt><dd>{formatDateTime(item.regtime)}</dd></div>}
            {item.bumpedAt && <div><dt>최근 끌어올림</dt><dd>{formatDateTime(item.bumpedAt)}</dd></div>}
          </dl>

          <h2>상품 이야기</h2>
          <p className="product-description">{item.detail || '등록된 설명이 없어요.'}</p>

          {isStudent && !mine && matchData && (
            <div className={`freetime-match-card ${matchData.freetimeBookingEnabled !== false && matchData.overlaps?.length > 0 ? 'has-overlap' : ''}`}>
              <div className="freetime-match-head">
                <strong>🕒 공강 시간 매칭</strong>
                <Link className="text-link" to="/mypage#freetime">내 공강 수정 →</Link>
              </div>
              {matchData.freetimeBookingEnabled === false || item.freetimeBookingEnabled === false ? (
                <p className="muted">판매자가 이 판매글의 원클릭 공강 예약 기능을 꺼 두었어요. 아래 거래 예약 버튼으로 약속 시간을 직접 제안해 보세요.</p>
              ) : matchData.overlaps?.length > 0 ? (
                <>
                  <p className="muted">판매자와 겹치는 공강이 있어요! 원하는 시간을 누르면 약속 시간이 자동 입력돼요.</p>
                  <div className="freetime-overlap-chips">
                    {matchData.overlaps.map((w) => (
                      <button
                        key={`${w.dayOfWeek}-${w.startHour}`}
                        type="button"
                        className={`freetime-overlap-btn ${meetingTime === w.nextMeetingTime ? 'selected' : ''}`}
                        disabled={!canReserve}
                        onClick={() => pickOverlapSlot(w)}
                      >
                        <span>{w.label}</span>
                        {canReserve && <small>이 시간으로 예약</small>}
                      </button>
                    ))}
                  </div>
                </>
              ) : matchData.mySlotCount === 0 ? (
                <>
                  <p className="muted">내 공강 시간표를 등록하면 판매자와 겹치는 직거래 시간을 바로 찾아드려요.</p>
                  {matchData.sellerWindows?.length > 0 && (
                    <div className="freetime-summary">
                      <span className="muted">판매자 공강:</span>
                      {matchData.sellerWindows.map((w) => (
                        <span key={`${w.dayOfWeek}-${w.startHour}`} className="badge">{w.label}</span>
                      ))}
                    </div>
                  )}
                </>
              ) : matchData.sellerSlotCount === 0 ? (
                <p className="muted">판매자가 아직 공강 시간표를 등록하지 않았어요. 아래에서 직접 약속 시간을 제안해 보세요.</p>
              ) : (
                <>
                  <p className="muted">현재 등록된 공강 중 겹치는 시간이 없어요. 판매자 공강을 참고해 약속을 잡아보세요.</p>
                  <div className="freetime-summary">
                    <span className="muted">판매자 공강:</span>
                    {matchData.sellerWindows.map((w) => (
                      <span key={`${w.dayOfWeek}-${w.startHour}`} className="badge">{w.label}</span>
                    ))}
                  </div>
                </>
              )}
            </div>
          )}

          {actionMsg && <p className="success-message">{actionMsg}</p>}

          <div className="form-actions">
            {mine ? (
              <>
                <Link className="button primary" to={`/products/${id}/edit`}>수정하기</Link>
                {item.status === '판매중' && (
                  <button
                    type="button"
                    className="button"
                    disabled={bump.isPending || bumpCooldownHours > 0}
                    title={bumpCooldownHours > 0 ? `약 ${bumpCooldownHours}시간 뒤 다시 끌어올릴 수 있어요.` : '목록 상단으로 올리기'}
                    onClick={() => bump.mutate()}
                  >
                    {bump.isPending ? '처리 중…' : bumpCooldownHours > 0 ? `끌어올리기 (${bumpCooldownHours}시간 남음)` : '끌어올리기'}
                  </button>
                )}
                <button
                  type="button"
                  className="button danger"
                  disabled={!canDelete}
                  title={canDelete ? '판매글 삭제' : deleteDisabledReason}
                  onClick={() => setConfirmDelete(true)}
                >
                  삭제하기
                </button>
              </>
            ) : canReserve ? (
              <button type="button" className="button primary" onClick={() => setShowReserve((v) => !v)}>
                {showReserve ? '예약 폼 닫기' : '직거래 예약하기'}
              </button>
            ) : !session?.authenticated ? (
              <Link className="button primary" to={`/login?next=/products/${item.selno}`}>로그인 후 거래 예약</Link>
            ) : (
              <span className="muted">현재 {item.status} 상태의 상품입니다.</span>
            )}
          </div>

          {mine && !canDelete && (
            <p className="muted" style={{ fontSize: 12, marginTop: 6 }}>
              {deleteDisabledReason}
            </p>
          )}

          {mine && item.status === '판매중' && Number(item.oprice || 0) > 0 && (
            <div className="info-box">
              <strong>24시간 타임 할인</strong>
              <div className="action-row" style={{ marginTop: 8 }}>
                {['10', '20', '30'].map((preset) => (
                  <button
                    key={preset}
                    type="button"
                    className={`button small ${discountRate === preset ? 'primary' : ''}`}
                    disabled={discountActive}
                    onClick={() => setDiscountRate(preset)}
                  >
                    {preset}%
                  </button>
                ))}
              </div>
              <div className="inline-form-row" style={{ marginTop: 10 }}>
                <input
                  type="number"
                  min="1"
                  max="99"
                  value={discountRate}
                  disabled={discountActive}
                  onChange={(e) => setDiscountRate(e.target.value)}
                  style={{ width: 96 }}
                  aria-label="할인율 (%)"
                />
                <span className="muted">% (할인가 {previewPrice.toLocaleString('ko-KR')}원)</span>
                {!discountActive ? (
                  <button
                    type="button"
                    className="button small primary"
                    disabled={applyDiscount.isPending || rateNum < 1 || rateNum > 99}
                    onClick={() => applyDiscount.mutate()}
                  >
                    {applyDiscount.isPending ? '적용 중…' : '할인 시작'}
                  </button>
                ) : (
                  <button
                    type="button"
                    className="button small danger"
                    disabled={cancelDiscount.isPending}
                    onClick={() => cancelDiscount.mutate()}
                  >
                    {cancelDiscount.isPending ? '종료 중…' : '할인 종료'}
                  </button>
                )}
              </div>
            </div>
          )}

          {showReserve && canReserve && (
            <form className="info-box" onSubmit={(e) => { e.preventDefault(); reserve.mutate(); }}>
              <strong>직거래 약속 잡기</strong>
              <div className="action-row" style={{ marginTop: 8 }}>
                {placePresets.map((place) => (
                  <button
                    key={place}
                    type="button"
                    className={`button small ${meetingPlace === place ? 'primary' : ''}`}
                    onClick={() => setMeetingPlace(place)}
                  >
                    {place}
                  </button>
                ))}
              </div>
              <label className="field" style={{ marginTop: 12 }}>
                만날 장소
                <input
                  value={meetingPlace}
                  onChange={(e) => setMeetingPlace(e.target.value)}
                  placeholder={item.location || '예: 정석학술정보관 앞'}
                  maxLength={150}
                />
              </label>
              <label className="field">
                약속 일시 (선택)
                <input type="datetime-local" value={meetingTime} onChange={(e) => setMeetingTime(e.target.value)} />
              </label>
              <div className="form-actions">
                <button className="button primary" type="submit" disabled={reserve.isPending}>
                  {reserve.isPending ? '예약 중…' : '예약 확정'}
                </button>
              </div>
              {reserve.isError && <ErrorMessage error={reserve.error} />}
            </form>
          )}

          {confirmDelete && canDelete && (
            <div className="delete-confirm" role="group" aria-label="판매글 삭제 확인">
              <p>이 판매글을 삭제할까요? 삭제한 글은 복구할 수 없어요.</p>
              <button type="button" className="button danger" disabled={remove.isPending} onClick={handleDelete}>
                {remove.isPending ? '삭제 중…' : '판매글 삭제 확인'}
              </button>
              <button type="button" className="button" disabled={remove.isPending} onClick={() => setConfirmDelete(false)}>취소</button>
            </div>
          )}
          {bump.isError && <ErrorMessage error={bump.error} />}
          {applyDiscount.isError && <ErrorMessage error={applyDiscount.error} />}
          {cancelDiscount.isError && <ErrorMessage error={cancelDiscount.error} />}
          {remove.isError && <ErrorMessage error={remove.error} />}
        </div>
      </article>
    </>
  );
}
