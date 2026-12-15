import { useState } from 'react';
import { categoryTint, productEmoji } from '@/lib/catalog';

interface ProductImageProps {
  src: string | undefined;
  alt: string;
  productName?: string | undefined;
  categoryId?: number | undefined;
  categoryName?: string | undefined;
  size?: 'thumb' | 'card' | 'large';
}

/**
 * Product photo that falls back to a studio-tinted product illustration when there is no image or
 * the image fails to load, so a broken URL never shows a broken-image icon.
 */
export function ProductImage({
  src,
  alt,
  productName,
  categoryId,
  categoryName,
  size = 'card',
}: ProductImageProps) {
  const [failed, setFailed] = useState(false);
  const style = { background: categoryTint(categoryId) };
  if (!src || failed) {
    return (
      <div className={`product-img placeholder ${size}`} style={style} aria-hidden="true">
        <span className="product-art-glyph">{productEmoji(productName ?? alt, categoryName)}</span>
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
