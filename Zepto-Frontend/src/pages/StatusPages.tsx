import { Link } from 'react-router';

/** 404 page. */
export function NotFoundPage() {
  return (
    <section className="empty">
      <h1>Page not found</h1>
      <p>The page you are looking for does not exist.</p>
      <Link to="/">Go to the shop</Link>
    </section>
  );
}

/** 403 page for a signed-in user without the right role. */
export function ForbiddenPage() {
  return (
    <section className="empty">
      <h1>No access</h1>
      <p>Your account cannot open this page.</p>
      <Link to="/">Go to the shop</Link>
    </section>
  );
}
