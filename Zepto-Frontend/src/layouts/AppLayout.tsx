import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link, NavLink, Outlet, useNavigate } from 'react-router';
import { authApi } from '@/api/auth';
import { shopApi } from '@/api/shop';
import { useAuthStore } from '@/store/authStore';
import { NAV } from './nav';

/** Cart link with the item count, for customers. */
function CartLink() {
  const cart = useQuery({ queryKey: ['cart'], queryFn: shopApi.cart });
  const count = cart.data?.totalItems ?? 0;
  return (
    <NavLink to="/cart" className="cart-link" aria-label={`Cart, ${count} items`}>
      Cart <span className="count">{count}</span>
    </NavLink>
  );
}

/** Header, navigation and main content area shared by every page. */
export function AppLayout() {
  const user = useAuthStore((s) => s.user);
  const clear = useAuthStore((s) => s.clear);
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const logout = useMutation({
    mutationFn: authApi.logout,
    onSettled: () => {
      clear();
      queryClient.clear();
      void navigate('/login');
    },
  });
  const items = NAV[user?.role ?? 'shop'];

  return (
    <>
      <a href="#main" className="skip-link">
        Skip to content
      </a>
      <header className="app-header">
        <Link to="/" className="brand">
          zepto
        </Link>
        <nav aria-label="Main">
          <ul>
            {items.map((item) => (
              <li key={item.to}>
                <NavLink to={item.to} end>
                  {item.label}
                </NavLink>
              </li>
            ))}
          </ul>
        </nav>
        <div className="header-actions">
          {user?.role === 'USER' ? <CartLink /> : null}
          {user ? (
            <>
              <span className="muted">Hi, {user.firstName}</span>
              <button
                type="button"
                className="btn btn-ghost"
                onClick={() => {
                  logout.mutate();
                }}
              >
                Sign out
              </button>
            </>
          ) : (
            <>
              <Link to="/login" className="btn btn-ghost">
                Sign in
              </Link>
              <Link to="/register" className="btn btn-primary">
                Sign up
              </Link>
            </>
          )}
        </div>
      </header>
      <main id="main" tabIndex={-1}>
        <Outlet />
      </main>
      <footer className="app-footer">
        <p>© Zepto clone · Groceries in minutes</p>
      </footer>
    </>
  );
}
