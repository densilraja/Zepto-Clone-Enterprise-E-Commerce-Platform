import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type SyntheticEvent } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate, useSearchParams } from 'react-router';
import { authApi } from '@/api/auth';
import { shopApi } from '@/api/shop';
import type { User } from '@/api/types';
import { Icon } from '@/components/Icon';
import { formatMoney } from '@/lib/format';
import { useAuthStore } from '@/store/authStore';
import { AREA_LABEL, NAV } from './nav';

/** Cart button with the item count and total, for customers. */
function CartLink() {
  const cart = useQuery({ queryKey: ['cart'], queryFn: shopApi.cart });
  const count = cart.data?.totalItems ?? 0;
  return (
    <NavLink to="/cart" className="cart-link" aria-label={`Cart, ${count} items`}>
      <Icon name="cart" />
      {count > 0 && cart.data ? (
        <span className="cart-link-text" aria-hidden="true">
          <span className="count">{count} items</span>
          <strong>{formatMoney(cart.data.total)}</strong>
        </span>
      ) : (
        <span className="cart-link-text" aria-hidden="true">
          My cart
        </span>
      )}
    </NavLink>
  );
}

/** Product search in the header. Lands on the catalogue with ?q= so the URL stays shareable. */
function HeaderSearch() {
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const location = useLocation();
  const current = location.pathname === '/' ? (params.get('q') ?? '') : '';
  const [draft, setDraft] = useState(current);
  const [synced, setSynced] = useState(current);
  if (synced !== current) {
    setSynced(current);
    setDraft(current);
  }
  const onSubmit = (event: SyntheticEvent) => {
    event.preventDefault();
    const next = new URLSearchParams(location.pathname === '/' ? params : undefined);
    const q = draft.trim();
    if (q) {
      next.set('q', q);
    } else {
      next.delete('q');
    }
    next.delete('page');
    const query = next.toString();
    void navigate(query ? `/?${query}` : '/');
  };
  return (
    <form role="search" onSubmit={onSubmit} className="header-search">
      <label htmlFor="search" className="sr-only">
        Search products
      </label>
      <Icon name="search" size={18} />
      <input
        id="search"
        type="search"
        placeholder='Search for "milk", "bread" or "fruit"'
        value={draft}
        onChange={(e) => {
          setDraft(e.target.value);
        }}
      />
      <button type="submit" className="btn btn-primary btn-sm">
        Search
      </button>
    </form>
  );
}

function useLogout() {
  const clear = useAuthStore((s) => s.clear);
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  return useMutation({
    mutationFn: authApi.logout,
    onSettled: () => {
      clear();
      queryClient.clear();
      void navigate('/login');
    },
  });
}

function Avatar({ user }: { user: User }) {
  return (
    <span className="avatar" aria-hidden="true">
      {user.firstName.charAt(0).toUpperCase()}
    </span>
  );
}

/** Storefront chrome for guests and customers: header with search, cart and account. */
function ShopLayout({ user }: { user: User | null }) {
  const logout = useLogout();
  const items = NAV[user?.role ?? 'shop'];
  return (
    <div className="shop-shell">
      <a href="#main" className="skip-link">
        Skip to content
      </a>
      <header className="app-header">
        <div className="header-inner">
          <Link to="/" className="brand" aria-label="zepto home">
            <span className="brand-mark" aria-hidden="true">
              <Icon name="bolt" size={18} />
            </span>
            zepto
          </Link>
          <div className="eta">
            <strong>Delivery in 10 mins</strong>
            <span>
              <Icon name="pin" size={14} /> Bengaluru, Karnataka
            </span>
          </div>
          <HeaderSearch />
          <div className="header-actions">
            {user ? (
              <>
                <nav aria-label="Main" className="top-nav">
                  <ul>
                    {items
                      .filter((item) => item.to !== '/')
                      .map((item) => (
                        <li key={item.to}>
                          <NavLink to={item.to} end>
                            <Icon name={item.icon} size={18} />
                            <span>{item.label}</span>
                          </NavLink>
                        </li>
                      ))}
                  </ul>
                </nav>
                <span className="greeting">
                  <Avatar user={user} />
                  <span className="greeting-text">Hi, {user.firstName}</span>
                </span>
                <button
                  type="button"
                  className="btn btn-ghost btn-sm"
                  onClick={() => {
                    logout.mutate();
                  }}
                >
                  Sign out
                </button>
              </>
            ) : (
              <>
                <Link to="/login" className="btn btn-ghost btn-sm">
                  Sign in
                </Link>
                <Link to="/register" className="btn btn-primary btn-sm">
                  Sign up
                </Link>
              </>
            )}
            {user?.role === 'USER' ? <CartLink /> : null}
          </div>
        </div>
      </header>
      <main id="main" tabIndex={-1} className="shop-main">
        <Outlet />
      </main>
      <footer className="app-footer">
        <div className="footer-inner">
          <div>
            <Link to="/" className="brand">
              <span className="brand-mark" aria-hidden="true">
                <Icon name="bolt" size={18} />
              </span>
              zepto
            </Link>
            <p className="muted">Groceries and essentials delivered in minutes.</p>
          </div>
          <ul className="footer-points">
            <li>
              <Icon name="clock" size={18} /> 10-minute delivery
            </li>
            <li>
              <Icon name="percent" size={18} /> Best prices and offers
            </li>
            <li>
              <Icon name="shield" size={18} /> Secure payments
            </li>
          </ul>
          <p className="muted small">© Zepto clone · Groceries in minutes</p>
        </div>
      </footer>
    </div>
  );
}

/** Console chrome for admins, vendors and delivery partners: sidebar plus content. */
function StaffLayout({ user }: { user: User }) {
  const logout = useLogout();
  const items = NAV[user.role];
  return (
    <div className="staff-shell">
      <a href="#main" className="skip-link">
        Skip to content
      </a>
      <aside className="sidebar">
        <Link to="/" className="brand">
          <span className="brand-mark" aria-hidden="true">
            <Icon name="bolt" size={18} />
          </span>
          zepto
        </Link>
        <p className="area-label">{AREA_LABEL[user.role]}</p>
        <nav aria-label="Main">
          <ul>
            {items.map((item) => (
              <li key={item.to}>
                <NavLink to={item.to} end>
                  <Icon name={item.icon} size={18} />
                  <span>{item.label}</span>
                </NavLink>
              </li>
            ))}
          </ul>
        </nav>
        <div className="sidebar-user">
          <Avatar user={user} />
          <span className="greeting-text">Hi, {user.firstName}</span>
          <button
            type="button"
            className="btn btn-ghost btn-sm"
            onClick={() => {
              logout.mutate();
            }}
          >
            Sign out
          </button>
        </div>
      </aside>
      <main id="main" tabIndex={-1} className="staff-main">
        <Outlet />
      </main>
    </div>
  );
}

/** Header, navigation and main content area shared by every page. */
export function AppLayout() {
  const user = useAuthStore((s) => s.user);
  if (user && user.role !== 'USER') {
    return <StaffLayout user={user} />;
  }
  return <ShopLayout user={user} />;
}
