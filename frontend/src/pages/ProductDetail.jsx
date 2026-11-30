import { useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { deleteProduct, getProduct, ownsProduct } from '../api/products.js';
import { ErrorMessage, Loading } from '../components/Feedback.jsx';
import ProductImage from '../components/ProductImage.jsx';

export default function ProductDetail({ session }) {
  const { id } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [confirmDelete, setConfirmDelete] = useState(false);
  const deleting = useRef(false);
  const product = useQuery({
    queryKey: ['product', session.member?.id ?? 'guest', id],
    queryFn: () => getProduct(id),
  });
  const remove = useMutation({
    mutationFn: () => deleteProduct(id),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['products'] });
      queryClient.removeQueries({ queryKey: ['product'] });
      navigate('/', { replace: true });
    },
    onSettled: () => { deleting.current = false; },
  });

  if (product.isPending) return <Loading />;
  if (product.isError) return <ErrorMessage error={product.error} retry={() => product.refetch()} />;
  const item = product.data;
  const mine = ownsProduct(item, session);

  function handleDelete() {
    if (deleting.current) return;
    deleting.current = true;
    remove.mutate();
  }

  return (
    <>
      <Link className="back-link" to="/">← 상품 목록</Link>
      <article className="detail-layout">
        <div className="detail-photos">
          <ProductImage src={item.photo1} name={item.name} />
          {[item.photo2, item.photo3].filter(Boolean).map((src, index) => <ProductImage key={`${src}-${index}`} src={src} name={`${item.name} 추가 사진 ${index + 1}`} />)}
        </div>
        <div className="panel detail-information">
          <span className="eyebrow">{item.category}</span>
          <h1>{item.name}</h1>
          <span className="badge">{item.status}</span>
          <p className="price detail-price">{(item.currentPrice ?? item.oprice) === 0 ? '무료 나눔' : `${Number(item.currentPrice ?? item.oprice).toLocaleString('ko-KR')}원`}</p>
          {item.currentPrice != null && item.currentPrice < item.oprice && <p className="muted"><del>{Number(item.oprice).toLocaleString('ko-KR')}원</del> · {item.discount}% 할인</p>}
          <dl className="product-facts">
            <div><dt>판매자</dt><dd>{item.sellerName || '캠퍼스 이웃'}</dd></div>
            <div><dt>학교</dt><dd>{item.sellerSchoolName || '학교 정보 없음'}</dd></div>
            <div><dt>거래 장소</dt><dd>{item.location || '판매자와 협의'}</dd></div>
          </dl>
          <h2>상품 이야기</h2>
          <p className="product-description">{item.detail || '등록된 설명이 없어요.'}</p>
          <div className="form-actions">
            {mine ? (
              <>
                <Link className="button primary" to={`/products/${id}/edit`}>수정하기</Link>
                <button className="button danger" onClick={() => setConfirmDelete(true)}>삭제하기</button>
              </>
            ) : <a className="button primary" href={`/sales/selectAll#trade/${item.selno}`}>거래 예약하기 ↗</a>}
          </div>
          {confirmDelete && (
            <div className="delete-confirm" role="group" aria-label="판매글 삭제 확인">
              <p>이 판매글을 삭제할까요? 삭제한 글은 복구할 수 없어요.</p>
              <button className="button danger" disabled={remove.isPending} onClick={handleDelete}>{remove.isPending ? '삭제 중…' : '판매글 삭제 확인'}</button>
              <button className="button" disabled={remove.isPending} onClick={() => setConfirmDelete(false)}>취소</button>
            </div>
          )}
          {remove.isError && <ErrorMessage error={remove.error} />}
        </div>
      </article>
    </>
  );
}
