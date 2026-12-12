import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useRef, type ChangeEvent } from 'react';
import { manageApi } from '@/api/manage';
import type { Product } from '@/api/types';
import { Button, ErrorAlert } from '@/components/ui';

const MAX_BYTES = 2 * 1024 * 1024;
const TYPES = ['image/jpeg', 'image/png', 'image/webp'];

/** Upload and remove a product's images (JPEG, PNG or WebP up to 2 MB). */
export function ProductImages({ product }: { product: Product }) {
  const queryClient = useQueryClient();
  const input = useRef<HTMLInputElement>(null);
  const refresh = () => queryClient.invalidateQueries({ queryKey: ['manage-products'] });
  const upload = useMutation({
    mutationFn: (file: File) => {
      if (!TYPES.includes(file.type)) {
        return Promise.reject(new Error('Choose a JPEG, PNG or WebP image.'));
      }
      if (file.size > MAX_BYTES) {
        return Promise.reject(new Error('Images must be 2 MB or smaller.'));
      }
      return manageApi.uploadImage(product.id, file);
    },
    onSettled: () => {
      if (input.current) {
        input.current.value = '';
      }
    },
    onSuccess: refresh,
  });
  const remove = useMutation({
    mutationFn: (imageId: number) => manageApi.deleteImage(product.id, imageId),
    onSuccess: refresh,
  });
  const onFile = (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    if (file) {
      upload.mutate(file);
    }
  };
  return (
    <div className="stack">
      {upload.isError ? <ErrorAlert error={upload.error} /> : null}
      {remove.isError ? <ErrorAlert error={remove.error} /> : null}
      <ul className="thumbs">
        {product.images.map((img, i) => (
          <li key={img.id}>
            <img
              src={img.url}
              alt={`${product.name} (${i + 1} of ${product.images.length})`}
              width={96}
              height={96}
            />
            <Button
              variant="ghost"
              onClick={() => {
                remove.mutate(img.id);
              }}
              aria-label={`Remove image ${i + 1}`}
            >
              Remove
            </Button>
          </li>
        ))}
      </ul>
      <label className="file">
        <span>Add image</span>
        <input
          ref={input}
          type="file"
          accept={TYPES.join(',')}
          onChange={onFile}
          disabled={upload.isPending}
        />
      </label>
    </div>
  );
}
