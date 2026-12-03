import { useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ALLOWED_PRODUCT_PHOTO_TYPES,
  CATEGORIES,
  createProduct,
  getProduct,
  MAX_PRODUCT_PHOTO_BYTES,
  ownsProduct,
  productInput,
  updateProduct,
  uploadProductPhoto,
} from '../api/products.js';
import { ErrorMessage, Loading, StudentRequired } from '../components/Feedback.jsx';
import { safePhotoUrl } from '../components/ProductImage.jsx';

const PHOTO_KEYS = ['photo1', 'photo2', 'photo3'];
const ALLOWED_EXT_RE = /\.(jpe?g|png|webp|gif)$/i;

function formatMb(bytes) {
  return `${(bytes / (1024 * 1024)).toFixed(1)}MB`;
}

function validateSelectedPhoto(file) {
  if (!file) return '업로드할 사진을 선택해 주세요.';
  if (file.size === 0) return '비어 있는 파일은 업로드할 수 없어요.';
  if (file.size >= MAX_PRODUCT_PHOTO_BYTES) {
    return `사진 용량은 1장당 10MB 미만만 업로드할 수 있어요. (선택한 파일: ${formatMb(file.size)})`;
  }
  const type = String(file.type || '').toLowerCase();
  const hasAllowedType = ALLOWED_PRODUCT_PHOTO_TYPES.has(type);
  const hasAllowedExt = ALLOWED_EXT_RE.test(String(file.name || ''));
  if (!hasAllowedType && !hasAllowedExt) {
    return 'jpg, png, webp, gif 이미지 파일만 업로드할 수 있어요.';
  }
  return '';
}

export default function ProductForm({ session }) {
  const { id } = useParams();
  const student = session.authenticated && session.member.role === 'STUDENT';
  const product = useQuery({
    queryKey: ['product', session.member?.id ?? 'guest', id],
    queryFn: () => getProduct(id),
    enabled: Boolean(id) && student,
  });

  if (!student) return <StudentRequired session={session} />;
  if (id && product.isPending) return <Loading />;
  if (id && product.isError) return <ErrorMessage error={product.error} retry={() => product.refetch()} />;
  if (id && !ownsProduct(product.data, session)) {
    return <div className="panel feedback"><h1>본인 판매글만 수정할 수 있어요</h1><Link to="/">상품 목록으로</Link></div>;
  }
  return <ProductEditor key={id || 'new'} existing={id ? product.data : undefined} />;
}

function ProductEditor({ existing }) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const sending = useRef(false);
  const cameraInputRef = useRef(null);
  const albumInputRef = useRef(null);
  const [validation, setValidation] = useState('');
  const [photoError, setPhotoError] = useState('');
  const [uploadingCount, setUploadingCount] = useState(0);
  const [form, setForm] = useState({
    name: existing?.name || '',
    category: existing?.category || CATEGORIES[0],
    oprice: existing?.oprice ?? '',
    buyprice: existing?.buyprice ?? '',
    wishprice: existing?.wishprice ?? '',
    location: existing?.location || '',
    detail: existing?.detail || '',
    photo1: existing?.photo1 || '',
    photo2: existing?.photo2 || '',
    photo3: existing?.photo3 || '',
    freetimeBookingEnabled: existing?.freetimeBookingEnabled ?? true,
  });
  const save = useMutation({
    mutationFn: (input) => (existing ? updateProduct(existing.selno, input) : createProduct(input)),
    onSuccess: async (product) => {
      await queryClient.invalidateQueries({ queryKey: ['products'] });
      await queryClient.invalidateQueries({ queryKey: ['product'] });
      await queryClient.invalidateQueries({ queryKey: ['freetime-matches'] });
      await queryClient.invalidateQueries({ queryKey: ['freetime-sale-match'] });
      navigate(`/products/${product.selno}`, { replace: true });
    },
    onSettled: () => { sending.current = false; },
  });

  const hasActiveDiscount = Boolean(
    existing
    && Number(existing.discount || 0) > 0
    && ((existing.endtime && new Date(existing.endtime).getTime() > Date.now())
      || (existing.currentPrice != null && existing.oprice != null && existing.currentPrice < existing.oprice)),
  );
  const priceLocked = Boolean(existing && (existing.status !== '판매중' || hasActiveDiscount));

  const photos = PHOTO_KEYS.map((key) => form[key].trim()).filter(Boolean);
  const remainingSlots = Math.max(0, PHOTO_KEYS.length - photos.length);
  const isUploading = uploadingCount > 0;

  function applyPhotoList(nextPhotos) {
    setForm((previous) => ({
      ...previous,
      photo1: nextPhotos[0] || '',
      photo2: nextPhotos[1] || '',
      photo3: nextPhotos[2] || '',
    }));
  }

  async function handlePhotoFiles(event) {
    const selected = Array.from(event.target.files || []);
    event.target.value = '';
    if (selected.length === 0) return;

    if (remainingSlots <= 0) {
      setPhotoError('상품 사진은 최대 3장까지 등록할 수 있어요. 기존 사진을 삭제한 뒤 추가해 주세요.');
      return;
    }

    const errors = [];
    const targetFiles = selected.slice(0, remainingSlots);
    if (selected.length > remainingSlots) {
      errors.push(`최대 3장까지 등록할 수 있어 앞의 ${remainingSlots}장만 업로드해요.`);
    }

    const validFiles = [];
    for (const file of targetFiles) {
      const err = validateSelectedPhoto(file);
      if (err) {
        errors.push(`${file.name}: ${err}`);
      } else {
        validFiles.push(file);
      }
    }

    if (validFiles.length === 0) {
      setPhotoError(errors.join(' '));
      return;
    }

    setPhotoError(errors.join(' '));
    setUploadingCount((c) => c + validFiles.length);
    const uploadedUrls = [];

    for (const file of validFiles) {
      try {
        const res = await uploadProductPhoto(file);
        if (res?.url) uploadedUrls.push(res.url);
      } catch (err) {
        errors.push(err?.message || '사진 업로드에 실패했어요.');
      } finally {
        setUploadingCount((c) => Math.max(0, c - 1));
      }
    }

    if (uploadedUrls.length > 0) {
      setForm((previous) => {
        const current = PHOTO_KEYS.map((key) => previous[key].trim()).filter(Boolean);
        const merged = [...current, ...uploadedUrls].slice(0, PHOTO_KEYS.length);
        return {
          ...previous,
          photo1: merged[0] || '',
          photo2: merged[1] || '',
          photo3: merged[2] || '',
        };
      });
    }
    if (errors.length > 0) {
      setPhotoError(errors.join(' '));
    }
  }

  function removePhotoAt(index) {
    setPhotoError('');
    applyPhotoList(photos.filter((_, i) => i !== index));
  }

  function setPrimaryPhoto(index) {
    if (index <= 0 || index >= photos.length) return;
    const picked = photos[index];
    const rest = photos.filter((_, i) => i !== index);
    applyPhotoList([picked, ...rest]);
  }

  function change(event) {
    setForm((previous) => ({ ...previous, [event.target.name]: event.target.value }));
  }

  function submit(event) {
    event.preventDefault();
    if (sending.current || isUploading) return;
    const price = Number(form.oprice);
    if (!form.name.trim() || form.oprice === '' || !Number.isInteger(price) || price < 0 || price > 99999999) {
      setValidation('상품명과 0~99,999,999원 사이의 정수 가격을 입력해 주세요.');
      return;
    }
    setValidation('');
    sending.current = true;
    save.mutate(productInput(form, existing));
  }

  return (
    <div className="form-page">
      <Link className="back-link" to={existing ? `/products/${existing.selno}` : '/'}>← 돌아가기</Link>
      <div className="page-heading">
        <div>
          <span className="eyebrow">다음 주인을 기다려요</span>
          <h1>{existing ? '판매글 수정' : '물건 판매하기'}</h1>
          <p className="muted">상품 상태와 거래 장소를 자세히 알려주세요.</p>
        </div>
      </div>
      <form className="panel product-form" onSubmit={submit}>
        <fieldset disabled={save.isPending}>
          <label className="field">상품명<input name="name" required maxLength={150} value={form.name} onChange={change} placeholder="예: 통계학개론 전공서적" /></label>
          <div className="form-grid">
            <label className="field">카테고리<select name="category" value={form.category} onChange={change}>{[...new Set([...CATEGORIES, form.category])].map((category) => <option key={category}>{category}</option>)}</select></label>
            <label className="field">
              판매 가격 (원) {priceLocked ? '· 변경 불가' : ''}
              <input
                name="oprice"
                type="number"
                min="0"
                max="99999999"
                step="1"
                required
                readOnly={priceLocked}
                value={form.oprice}
                onChange={change}
                placeholder="0원은 무료 나눔"
              />
            </label>
          </div>
          {priceLocked && (
            <p className="muted" style={{ fontSize: 12, marginTop: -8, marginBottom: 14 }}>
              예약·거래완료 상태이거나 타임 할인 진행 중인 상품은 판매 가격을 수정할 수 없어요.
            </p>
          )}
          <div className="form-grid">
            <label className="field">구입 가격 (선택)<input name="buyprice" type="number" min="0" max="99999999" step="1" value={form.buyprice} onChange={change} placeholder="원래 샀던 가격" /></label>
            <label className="field">희망 매가 (선택)<input name="wishprice" type="number" min="0" max="99999999" step="1" value={form.wishprice} onChange={change} placeholder="희망 판매가" /></label>
          </div>
          <label className="field">거래 장소<input name="location" maxLength={80} value={form.location} onChange={change} placeholder="예: 학교 정문 / 비워 두면 소속 학교" /></label>
          <label className={`freetime-toggle-box ${form.freetimeBookingEnabled ? 'checked' : ''}`}>
            <input
              type="checkbox"
              name="freetimeBookingEnabled"
              checked={Boolean(form.freetimeBookingEnabled)}
              onChange={(event) =>
                setForm((previous) => ({ ...previous, freetimeBookingEnabled: event.target.checked }))
              }
            />
            <span className="freetime-toggle-copy">
              <strong>🕒 원클릭 공강 예약 허용</strong>
              <span className="muted">
                {form.freetimeBookingEnabled
                  ? '켜 두면 내 공강 시간표와 겹치는 구매자가 원클릭으로 약속 시간을 채워 바로 예약할 수 있어요.'
                  : '꺼 두면 공강 매칭 필터와 원클릭 공강 예약 추천에서 이 판매글이 제외돼요.'}
              </span>
            </span>
          </label>
          <label className="field">상품 설명<textarea name="detail" rows="6" maxLength={1500} value={form.detail} onChange={change} placeholder="사용 기간, 상태, 구성품을 알려주세요." /></label>

          <div className="field photo-uploader">
            <div className="photo-uploader-head">
              <span>상품 사진 ({photos.length}/3)</span>
              <small className="muted">1장당 10MB 미만 · jpg, png, webp, gif</small>
            </div>
            <div className="photo-upload-actions">
              <button
                type="button"
                className="button small primary"
                disabled={isUploading || remainingSlots === 0}
                onClick={() => cameraInputRef.current?.click()}
              >
                {isUploading ? '사진 업로드 중…' : '카메라로 촬영'}
              </button>
              <button
                type="button"
                className="button small"
                disabled={isUploading || remainingSlots === 0}
                onClick={() => albumInputRef.current?.click()}
              >
                앨범·파일에서 선택
              </button>
              <input
                ref={cameraInputRef}
                type="file"
                accept="image/*"
                capture="environment"
                hidden
                onChange={handlePhotoFiles}
              />
              <input
                ref={albumInputRef}
                type="file"
                accept="image/jpeg,image/png,image/webp,image/gif"
                multiple
                hidden
                onChange={handlePhotoFiles}
              />
            </div>

            {photoError && <p className="error-message" role="alert" style={{ margin: 0 }}>{photoError}</p>}

            {photos.length > 0 ? (
              <div className="photo-preview-grid">
                {photos.map((url, index) => {
                  const preview = safePhotoUrl(url);
                  return (
                    <div key={`${url}-${index}`} className="photo-preview-card">
                      {index === 0 && <span className="photo-primary-badge">대표</span>}
                      {preview ? (
                        <img src={preview} alt={`상품 사진 ${index + 1}`} />
                      ) : (
                        <div className="photo-preview-fallback">미리보기 불가</div>
                      )}
                      <div className="photo-preview-actions">
                        {index > 0 && (
                          <button type="button" className="link-button" onClick={() => setPrimaryPhoto(index)}>
                            대표 지정
                          </button>
                        )}
                        <button type="button" className="link-button danger-text" onClick={() => removePhotoAt(index)}>
                          삭제
                        </button>
                      </div>
                    </div>
                  );
                })}
              </div>
            ) : (
              <p className="photo-empty-hint muted">
                촬영하거나 앨범에서 선택한 사진이 여기에 미리보기로 표시돼요. 첫 번째 사진이 대표 사진으로 노출됩니다.
              </p>
            )}

            <details className="photo-url-details">
              <summary>이미지 주소(URL) 직접 입력 (선택)</summary>
              <div className="photo-url-fields">
                <label className="field">대표 사진 주소 (/ 경로 또는 https://)<input name="photo1" maxLength={500} value={form.photo1} onChange={change} placeholder="예: /preview/images/products/01-algorithm-books.jpg" /></label>
                <div className="form-grid">
                  <label className="field">추가 사진 2<input name="photo2" maxLength={500} value={form.photo2} onChange={change} /></label>
                  <label className="field">추가 사진 3<input name="photo3" maxLength={500} value={form.photo3} onChange={change} /></label>
                </div>
              </div>
            </details>
          </div>

          {validation && <p className="error-message" role="alert">{validation}</p>}
          <div className="form-actions">
            <button className="button primary" type="submit" disabled={save.isPending || isUploading}>
              {isUploading ? '사진 업로드 중…' : save.isPending ? '저장 중…' : existing ? '수정 완료' : '판매글 등록'}
            </button>
            <button className="button" type="button" onClick={() => navigate(existing ? `/products/${existing.selno}` : '/')}>취소</button>
          </div>
        </fieldset>
        {save.isError && <ErrorMessage error={save.error} />}
      </form>
    </div>
  );
}
