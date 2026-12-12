import { Link, useRouteError } from 'react-router';

/** Shown when a route throws while rendering, instead of a blank page. */
export function RouteError() {
  const error = useRouteError();
  console.error(error);
  return (
    <section className="empty" role="alert">
      <span className="empty-icon" aria-hidden="true">
        😵
      </span>
      <h1>Something went wrong</h1>
      <p>Please reload the page. If it keeps happening, contact support.</p>
      <Link to="/" className="btn btn-primary">
        Go to the shop
      </Link>
    </section>
  );
}
