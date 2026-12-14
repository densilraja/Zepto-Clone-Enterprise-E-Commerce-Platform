import { zodResolver } from '@hookform/resolvers/zod';
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { adminApi } from '@/api/admin';
import type { Category, CategoryRequest } from '@/api/types';
import { Modal } from '@/components/Modal';
import { QueryBoundary } from '@/components/QueryBoundary';
import { Button, ErrorAlert, PageHeader, Pagination, TextField } from '@/components/ui';
import { applyServerErrors } from '@/lib/forms';

const schema = z.object({
  name: z.string().trim().min(2, 'At least 2 characters').max(100),
  description: z.string().max(500).optional(),
  imageUrl: z
    .string()
    .max(500)
    .regex(/^(https:\/\/|\/).*/, 'Must be an https:// or relative URL'),
  active: z.boolean(),
});
type CategoryForm = z.infer<typeof schema>;

/** Create or edit a category. */
function CategoryEditor({
  initial,
  onDone,
}: {
  initial: Category | undefined;
  onDone: () => void;
}) {
  const queryClient = useQueryClient();
  const [failure, setFailure] = useState<string | null>(null);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<CategoryForm>({
    resolver: zodResolver(schema),
    defaultValues: initial
      ? {
          name: initial.name,
          description: initial.description ?? '',
          imageUrl: initial.imageUrl ?? '',
          active: initial.active,
        }
      : { active: true },
  });
  const submit = async (values: CategoryForm) => {
    const body: CategoryRequest = {
      name: values.name,
      active: values.active,
      ...(values.description ? { description: values.description } : {}),
      imageUrl: values.imageUrl,
    };
    try {
      if (initial) {
        await adminApi.updateCategory(initial.id, body);
      } else {
        await adminApi.createCategory(body);
      }
      await queryClient.invalidateQueries({ queryKey: ['admin-categories'] });
      void queryClient.invalidateQueries({ queryKey: ['categories'] });
      onDone();
    } catch (error) {
      setFailure(applyServerErrors(error, setError, ['name', 'description', 'imageUrl']));
    }
  };
  return (
    <form noValidate onSubmit={(e) => void handleSubmit(submit)(e)} aria-label="Category">
      {failure ? <ErrorAlert error={new Error(failure)} /> : null}
      <TextField label="Name" error={errors.name?.message} {...register('name')} />
      <TextField
        label="Description"
        error={errors.description?.message}
        {...register('description')}
      />
      <TextField label="Image URL" error={errors.imageUrl?.message} {...register('imageUrl')} />
      <label className="checkbox">
        <input type="checkbox" {...register('active')} /> Active
      </label>
      <Button type="submit" busy={isSubmitting}>
        Save category
      </Button>
    </form>
  );
}

/** Category management. */
export default function CategoriesPage() {
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const [editing, setEditing] = useState<Category | 'new' | null>(null);
  const categories = useQuery({
    queryKey: ['admin-categories', page],
    queryFn: () => adminApi.categories(page),
    placeholderData: keepPreviousData,
  });
  const remove = useMutation({
    mutationFn: adminApi.deleteCategory,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin-categories'] }),
  });
  return (
    <div className="stack">
      <PageHeader
        title="Categories"
        actions={
          <Button
            onClick={() => {
              setEditing('new');
            }}
          >
            New category
          </Button>
        }
      />
      {remove.isError ? <ErrorAlert error={remove.error} /> : null}
      <QueryBoundary query={categories}>
        {(data) => (
          <>
            <table className="table">
              <thead>
                <tr>
                  <th scope="col">Name</th>
                  <th scope="col">Active</th>
                  <th scope="col">
                    <span className="sr-only">Actions</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((c) => (
                  <tr key={c.id}>
                    <td>{c.name}</td>
                    <td>{c.active ? 'Yes' : 'No'}</td>
                    <td className="actions">
                      <Button
                        variant="ghost"
                        onClick={() => {
                          setEditing(c);
                        }}
                        aria-label={`Edit ${c.name}`}
                      >
                        Edit
                      </Button>
                      <Button
                        variant="ghost"
                        onClick={() => {
                          remove.mutate(c.id);
                        }}
                        aria-label={`Delete ${c.name}`}
                      >
                        Delete
                      </Button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
          </>
        )}
      </QueryBoundary>
      <Modal
        title={editing === 'new' ? 'New category' : 'Edit category'}
        open={editing !== null}
        onClose={() => {
          setEditing(null);
        }}
      >
        <CategoryEditor
          initial={editing === 'new' || editing === null ? undefined : editing}
          onDone={() => {
            setEditing(null);
          }}
        />
      </Modal>
    </div>
  );
}
