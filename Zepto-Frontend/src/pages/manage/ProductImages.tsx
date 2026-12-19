import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useRef, type ChangeEvent } from 'react';
import { manageApi } from '@/api/manage';
import type { Product } from '@/api/types';
import { Button, ErrorAlert } from '@/components/ui';

const MAX_BYTES = 5 * 1024 * 1024;
const TYPES = ['image/jpeg', 'image/png', 'image/webp'];

/** Upload and remove a product's images (JPEG, PNG or WebP up to 5 MB). */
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
        return Promise.reject(new Error('Images must be 5 MB or smaller.'));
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
      <ul className="manage-thumbs">
        {product.images.map((img, i) => (
          <li key={img.id} className="manage-thumb-card">
            <img
              src={img.url}
              alt={`${product.name} (${i + 1} of ${product.images.length})`}
              width={96}
              height={96}
            />
            <Button
              variant="ghost"
              className="btn-sm"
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
      <label className="file manage-upload">
        <span className="manage-upload-label">Add image</span>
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
