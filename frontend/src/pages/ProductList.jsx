import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { CATEGORIES, getProducts } from '../api/products.js';
import { ErrorMessage, Loading } from '../components/Feedback.jsx';
import ProductImage from '../components/ProductImage.jsx';

export default function ProductList({ session }) {
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('전체');
  const [sort, setSort] = useState('default');
  const products = useQuery({
    queryKey: ['products', session.member?.id ?? 'guest'],
    queryFn: getProducts,
  });

  const visible = (products.data || []).filter((product) => {
    const matchesCategory = category === '전체' || product.category === category;
    const words = `${product.name} ${product.detail || ''} ${product.location || ''}`.toLocaleLowerCase();
    return matchesCategory && words.includes(search.trim().toLocaleLowerCase());
  });
  if (sort !== 'default') {
    visible.sort((a, b) => {
      const difference = (a.currentPrice ?? a.oprice) - (b.currentPrice ?? b.oprice);
      return sort === 'low' ? difference : -difference;
    });
  }

  return (
    <>
      <section className="market-hero">
        <div>
          <span className="eyebrow">우리 캠퍼스의 작은 순환</span>
          <h1>필요했던 그 물건,<br />같은 캠퍼스에 있어요.</h1>
          <p>전공책부터 실습 준비물까지.<br />잘 쓰던 물건에 다음 학기를 선물하세요.</p>
          <Link className="button primary" to="/products/new">＋ 판매하기</Link>
        </div>
        <div className="hero-symbol" aria-hidden="true"><span>re:use</span><small>다시 쓰는 우리의 캠퍼스</small></div>
      </section>
      <section aria-labelledby="products-title">
        <div className="page-heading">
          <div>
            <span className="eyebrow">캠퍼스 물건 둘러보기</span>
            <h2 id="products-title">이번 학기, 가볍게 준비해요</h2>
            <p className="muted">{session.member?.schoolName ? `${session.member.schoolName} 이웃들이 올린 물건을 만나보세요.` : '학교 이웃들이 올린 물건을 만나보세요.'}</p>
          </div>
          <Link className="text-link" to="/calendar">우리 학교 일정 보기 ↗</Link>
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
            <button key={name} aria-pressed={category === name} className={category === name ? 'selected' : ''} onClick={() => setCategory(name)}>{name}</button>
          ))}
        </div>
        {products.isPending ? <Loading /> : products.isError ? (
          <ErrorMessage error={products.error} retry={() => products.refetch()} />
        ) : (
          <>
            <p className="result-count" role="status">총 {visible.length}개의 캠퍼스 물건</p>
            {visible.length === 0 ? (
              <div className="panel feedback">
                <h3>{products.data.length ? '검색 결과가 없어요' : '아직 등록된 물건이 없어요'}</h3>
                <p className="muted">{products.data.length ? '다른 검색어나 카테고리를 선택해 보세요.' : '사용하지 않는 물건을 이웃과 나눠 보세요.'}</p>
                <Link className="button" to="/products/new">첫 판매글 등록하기</Link>
              </div>
            ) : (
              <div className="product-grid">
                {visible.map((product) => (
                  <Link className="product-card" key={product.selno} to={`/products/${product.selno}`}>
                    <ProductImage src={product.photo1} name={product.name} />
                    <div className="product-body">
                      <span className="product-category">{product.category}</span>
                      <h3>{product.name}</h3>
                      <strong className="price">{(product.currentPrice ?? product.oprice) === 0 ? '무료 나눔' : `${Number(product.currentPrice ?? product.oprice).toLocaleString('ko-KR')}원`}</strong>
                      <p className="product-location">{product.location || product.sellerSchoolName}<span> · {product.status || '판매중'}</span></p>
                    </div>
                  </Link>
                ))}
              </div>
            )}
          </>
        )}
      </section>
    </>
  );
}
