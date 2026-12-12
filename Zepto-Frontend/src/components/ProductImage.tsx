import { useState } from 'react';
import { categoryEmoji, categoryTint } from '@/lib/catalog';

interface ProductImageProps {
  src: string | undefined;
  alt: string;
  categoryId?: number | undefined;
  categoryName?: string | undefined;
  size?: 'thumb' | 'card' | 'large';
}

/**
 * Product photo that falls back to a tinted category illustration when there is no image or
 * the image fails to load, so a broken URL never shows a broken-image icon.
 */
export function ProductImage({
  src,
  alt,
  categoryId,
  categoryName,
  size = 'card',
}: ProductImageProps) {
  const [failed, setFailed] = useState(false);
  const style = { background: categoryTint(categoryId) };
  if (!src || failed) {
    return (
      <div className={`product-img placeholder ${size}`} style={style} aria-hidden="true">
        <span>{categoryEmoji(categoryName)}</span>
      </div>
    );
  }
  return (
    <div className={`product-img ${size}`} style={style}>
      <img
        src={src}
        alt={alt}
        loading="lazy"
        onError={() => {
          setFailed(true);
        }}
      />
    </div>
  );
}
