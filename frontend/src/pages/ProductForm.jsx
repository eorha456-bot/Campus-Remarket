import { useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CATEGORIES, createProduct, getProduct, ownsProduct, productInput, updateProduct } from '../api/products.js';
import { ErrorMessage, Loading, StudentRequired } from '../components/Feedback.jsx';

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
  const [validation, setValidation] = useState('');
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
  });
  const save = useMutation({
    mutationFn: (input) => (existing ? updateProduct(existing.selno, input) : createProduct(input)),
    onSuccess: async (product) => {
      await queryClient.invalidateQueries({ queryKey: ['products'] });
      await queryClient.invalidateQueries({ queryKey: ['product'] });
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

  function change(event) {
    setForm((previous) => ({ ...previous, [event.target.name]: event.target.value }));
  }

  function submit(event) {
    event.preventDefault();
    if (sending.current) return;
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
          <label className="field">상품 설명<textarea name="detail" rows="6" maxLength={1500} value={form.detail} onChange={change} placeholder="사용 기간, 상태, 구성품을 알려주세요." /></label>
          <label className="field">대표 사진 주소 (선택, / 경로 또는 https://)<input name="photo1" maxLength={500} value={form.photo1} onChange={change} placeholder="예: /preview/images/products/01-algorithm-books.jpg" /></label>
          <div className="form-grid">
            <label className="field">추가 사진 2 (선택)<input name="photo2" maxLength={500} value={form.photo2} onChange={change} /></label>
            <label className="field">추가 사진 3 (선택)<input name="photo3" maxLength={500} value={form.photo3} onChange={change} /></label>
          </div>
          {validation && <p className="error-message" role="alert">{validation}</p>}
          <div className="form-actions">
            <button className="button primary" type="submit">{save.isPending ? '저장 중…' : existing ? '수정 완료' : '판매글 등록'}</button>
            <button className="button" type="button" onClick={() => navigate(existing ? `/products/${existing.selno}` : '/')}>취소</button>
          </div>
        </fieldset>
        {save.isError && <ErrorMessage error={save.error} />}
      </form>
    </div>
  );
}
