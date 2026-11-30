import { useState } from 'react';

export default function ProductImage({ src, name, className = '' }) {
  const [failedSrc, setFailedSrc] = useState(null);
  const safe = typeof src === 'string' && (/^\/(?!\/)/.test(src) || /^https?:\/\//i.test(src));

  return safe && failedSrc !== src ? (
    <img className={`product-image ${className}`} src={src} alt={name}
      loading="lazy" onError={() => setFailedSrc(src)} />
  ) : (
    <div className={`product-image image-placeholder ${className}`} role="img" aria-label={`${name} · 등록된 사진 없음`}>
      <span aria-hidden="true">R:</span><small>사진 준비 중</small>
    </div>
  );
}
