import { useState } from 'react';

const SAMPLE_PRODUCT_PHOTOS = {
  '자료구조 & 알고리즘 전공서적': '/preview/images/products/01-algorithm-books.jpg',
  '조리 실습복 세트 · M 사이즈': '/preview/images/products/02-chef-uniform-m.jpg',
  '실내건축산업기사 제도도구 세트': '/preview/images/products/03-drafting-kit.jpg',
  'LG 그램 14인치 · 충전기 포함': '/preview/images/products/04-lg-gram-laptop.jpg',
  '건축설계 기초 전공책 2권': '/preview/images/products/sellers/01_INHA/A_20261231/04_architecture_books.jpg',
  '한식조리 실습용 조리복 · L': '/preview/images/products/sellers/01_INHA/A_20261231/03_chef_uniform_L.jpg',
  '스테들러 제도용 샤프 & 삼각자': '/preview/images/products/sellers/01_INHA/A_20261231/02_drafting_pencils_rulers.jpg',
  '아이패드 에어 · 필기용 추천': '/preview/images/products/sellers/01_INHA/A_20261231/01_ipad_air.jpg',
};

const CATEGORY_PALETTE = {
  전공서적: '#ecece2',
  '조리·실습복': '#f2e8df',
  '제도·자격증': '#e5ebdf',
  '노트북·디지털': '#e5e9eb',
};

export function safePhotoUrl(url) {
  if (typeof url !== 'string') return null;
  const trimmed = url.trim();
  return /^\/(?!\/)/.test(trimmed) || /^https?:\/\//i.test(trimmed) ? trimmed : null;
}

export function resolveShopPhotoUrl(photo) {
  if (typeof photo !== 'string') return null;
  const trimmed = photo.trim();
  if (!trimmed) return null;
  const direct = safePhotoUrl(trimmed);
  if (direct) return direct;
  if (/^[A-Za-z0-9._-]+$/.test(trimmed)) {
    return `/api/shops/photo/${encodeURIComponent(trimmed)}`;
  }
  return null;
}

export function resolveProductPhotoUrl(src, name) {
  return safePhotoUrl(src) || (name ? SAMPLE_PRODUCT_PHOTOS[name] || null : null);
}

function CategoryArt({ category }) {
  if (category === '전공서적') {
    return (
      <svg viewBox="0 0 200 185" aria-hidden="true">
        <g transform="rotate(-13 100 90)">
          <rect x="38" y="23" width="104" height="137" rx="4" fill="#d29f72" />
          <rect x="46" y="17" width="104" height="137" rx="4" fill="#f7f1df" />
          <rect x="42" y="17" width="98" height="132" rx="3" fill="#426f5a" />
          <path d="M52 17v132" stroke="#8ea18b" />
          <text x="64" y="55" fill="#ecebd5" fontSize="13" fontFamily="Georgia">CAMPUS</text>
          <text x="64" y="74" fill="#ecebd5" fontSize="13" fontFamily="Georgia">STUDIES</text>
          <path d="M64 98h55m-55 6h38" stroke="#9eb293" />
          <circle cx="110" cy="125" r="9" fill="#bdce9e" />
        </g>
      </svg>
    );
  }
  if (category === '조리·실습복') {
    return (
      <svg viewBox="0 0 200 185" aria-hidden="true">
        <path d="M67 46l-31 20 14 36 18-9v67h67V93l18 9 14-36-32-20-19-8H86z" fill="#faf9f2" stroke="#c8c7bb" strokeWidth="2" />
        <path d="M86 38l15 19-22 15-12-26m49-8l-15 19 23 15 11-26M101 57v103" fill="none" stroke="#c8c7bb" strokeWidth="2" />
        <g fill="#56634e">
          <circle cx="92" cy="84" r="2" />
          <circle cx="112" cy="84" r="2" />
          <circle cx="92" cy="102" r="2" />
          <circle cx="112" cy="102" r="2" />
        </g>
        <path d="M119 119h12v12h-12z" fill="none" stroke="#bac2b6" />
        <path d="M80 24c-9-1-11-13-3-16 2-12 19-9 23-3 10-7 23 1 18 11 5 8-2 12-10 12H80z" fill="#fffef8" stroke="#c8c7bb" />
      </svg>
    );
  }
  if (category === '제도·자격증') {
    return (
      <svg viewBox="0 0 200 185" aria-hidden="true">
        <g transform="rotate(-14 100 90)">
          <path d="M28 145L142 32v113z M57 130h69V62z" fill="#d5af68" fillRule="evenodd" stroke="#9f854f" strokeWidth="2" />
          <path d="M37 136l5 5m5-15l5 5m5-15l5 5m5-15l5 5m5-15l5 5m5-15l5 5m5-15l5 5" stroke="#796947" />
          <rect x="153" y="28" width="10" height="123" rx="3" fill="#374a42" />
          <path d="M153 151l5 14 5-14" fill="#d4b58c" />
          <path d="M72 48l34 66m-34-66l-13 66" stroke="#7b8981" strokeWidth="5" />
          <circle cx="72" cy="47" r="8" fill="#465e51" />
        </g>
      </svg>
    );
  }
  if (category === '노트북·디지털') {
    return (
      <svg viewBox="0 0 200 185" aria-hidden="true">
        <g transform="rotate(-6 100 90)">
          <rect x="29" y="35" width="143" height="96" rx="6" fill="#8e9c98" />
          <rect x="35" y="41" width="131" height="84" rx="2" fill="#2e514c" />
          <circle cx="107" cy="79" r="33" fill="#668b79" />
          <path d="M35 125l61-61 70 61" fill="#b6c6a1" opacity=".7" />
          <path d="M29 131L13 150h176l-17-19" fill="#b9c4bf" />
          <path d="M13 150h176l-7 7H21z" fill="#8e9c98" />
          <path d="M82 138h38l5 7H77z" fill="#dce2db" />
        </g>
      </svg>
    );
  }
  return null;
}

export default function ProductImage({ src, name, category, className = '' }) {
  const [failedSrc, setFailedSrc] = useState(null);
  const resolved = resolveProductPhotoUrl(src, name);

  if (resolved && failedSrc !== resolved) {
    return (
      <img
        className={`product-image ${className}`}
        src={resolved}
        alt={name}
        loading="lazy"
        onError={() => setFailedSrc(resolved)}
      />
    );
  }

  const art = CATEGORY_PALETTE[category] ? <CategoryArt category={category} /> : null;
  if (art) {
    return (
      <div
        className={`product-image image-placeholder category-art ${className}`}
        style={{ background: CATEGORY_PALETTE[category] }}
        role="img"
        aria-label={`${name} · ${category} 기본 이미지`}
      >
        {art}
      </div>
    );
  }

  return (
    <div className={`product-image image-placeholder ${className}`} role="img" aria-label={`${name} · 등록된 사진 없음`}>
      <span aria-hidden="true">R:</span><small>사진 준비 중</small>
    </div>
  );
}
