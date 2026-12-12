import { zodResolver } from '@hookform/resolvers/zod';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { shopApi } from '@/api/shop';
import type { Product, ProductRequest } from '@/api/types';
import { Button, ErrorAlert, SelectField, TextAreaField, TextField } from '@/components/ui';
import { applyServerErrors, optionalNumber } from '@/lib/forms';

const schema = z
  .object({
    name: z.string().trim().min(2, 'At least 2 characters').max(150),
    description: z.string().max(1000).optional(),
    price: z.coerce.number<string>({ error: 'Enter a price' }).positive('Must be more than 0'),
    discountPrice: z.preprocess(
      optionalNumber,
      z.number().positive('Must be more than 0').optional(),
    ),
    brand: z.string().max(100).optional(),
    unit: z.string().max(50).optional(),
    categoryId: z.coerce.number<string>().int().positive('Choose a category'),
    active: z.boolean(),
  })
  .refine((v) => v.discountPrice === undefined || v.discountPrice < v.price, {
    path: ['discountPrice'],
    error: 'Must be lower than the price',
  });
type ProductFormInput = z.input<typeof schema>;
type ProductFormValues = z.output<typeof schema>;
const FIELDS = [
  'name',
  'description',
  'price',
  'discountPrice',
  'brand',
  'unit',
  'categoryId',
  'active',
];

interface ProductFormProps {
  initial?: Product | undefined;
  onSubmit: (values: ProductRequest) => Promise<unknown>;
  onCancel: () => void;
}

/** Create or edit a product. */
export function ProductForm({ initial, onSubmit, onCancel }: ProductFormProps) {
  const categories = useQuery({ queryKey: ['categories'], queryFn: shopApi.categories });
  const [failure, setFailure] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<ProductFormInput, unknown, ProductFormValues>({
    resolver: zodResolver(schema),
    defaultValues: initial
      ? {
          name: initial.name,
          description: initial.description ?? '',
          price: String(initial.price),
          discountPrice: initial.discountPrice ?? '',
          brand: initial.brand ?? '',
          unit: initial.unit ?? '',
          categoryId: String(initial.categoryId),
          active: initial.active,
        }
      : { active: true, categoryId: '' },
  });
  const submit = async (values: ProductFormValues) => {
    setFailure(null);
    try {
      await onSubmit({
        ...values,
        description: values.description || undefined,
        brand: values.brand || undefined,
        unit: values.unit || undefined,
      });
    } catch (error) {
      setFailure(applyServerErrors(error, setError, FIELDS));
    }
  };
  return (
    <form noValidate onSubmit={(e) => void handleSubmit(submit)(e)} aria-label="Product">
      {failure ? <ErrorAlert error={new Error(failure)} /> : null}
      <TextField label="Name" error={errors.name?.message} {...register('name')} />
      <TextAreaField
        label="Description"
        rows={3}
        error={errors.description?.message}
        {...register('description')}
      />
      <div className="grid-2">
        <TextField
          label="Price (₹)"
          type="number"
          step="0.01"
          min="0"
          error={errors.price?.message}
          {...register('price')}
        />
        <TextField
          label="Discount price (₹)"
          type="number"
          step="0.01"
          min="0"
          error={errors.discountPrice?.message}
          {...register('discountPrice')}
        />
        <TextField label="Brand" error={errors.brand?.message} {...register('brand')} />
        <TextField
          label="Unit"
          placeholder="500 g"
          error={errors.unit?.message}
          {...register('unit')}
        />
      </div>
      <SelectField
        label="Category"
        error={errors.categoryId?.message}
        options={[
          { value: '', label: 'Choose…' },
          ...(categories.data ?? []).map((c) => ({ value: String(c.id), label: c.name })),
        ]}
        {...register('categoryId')}
      />
      <label className="checkbox">
        <input type="checkbox" {...register('active')} /> Visible to shoppers
      </label>
      <div className="actions">
        <Button type="submit" busy={isSubmitting}>
          Save product
        </Button>
        <Button variant="ghost" onClick={onCancel}>
          Cancel
        </Button>
      </div>
    </form>
  );
}
