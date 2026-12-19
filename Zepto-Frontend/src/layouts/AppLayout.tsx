import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type SyntheticEvent } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate, useSearchParams } from 'react-router';
import { authApi } from '@/api/auth';
import { shopApi } from '@/api/shop';
import type { User } from '@/api/types';
import { Icon } from '@/components/Icon';
import { Modal } from '@/components/Modal';
import { formatMoney } from '@/lib/format';
import { useAuthStore } from '@/store/authStore';
import { AREA_LABEL, NAV } from './nav';

/** Delivery address indicator in the header, backed by the customer's saved DB addresses. */
function LocationPicker({ user }: { user: User | null }) {
  const [open, setOpen] = useState(false);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const addresses = useQuery({
    queryKey: ['addresses'],
    queryFn: shopApi.addresses,
    enabled: user?.role === 'USER',
  });

  if (user?.role !== 'USER') {
    return (
      <Link to="/login" className="eta eta-btn">
        <strong>
          <Icon name="bolt" size={14} /> Delivery in 10 mins
        </strong>
        <span>
          <Icon name="pin" size={13} />
          <span className="eta-city">Sign in for address</span>
        </span>
      </Link>
    );
  }

  const list = addresses.data ?? [];
  const active =
    list.find((a) => a.id === selectedId) ?? list.find((a) => a.defaultAddress) ?? list[0];
  const label = active ? `${active.city}, ${active.state} ${active.pincode}` : 'Add an address';

  return (
    <>
      <button
        type="button"
        className="eta eta-btn"
        onClick={() => {
          setOpen(true);
        }}
        aria-label={`Delivery address: ${label}`}
      >
        <strong>
          <Icon name="bolt" size={14} /> Delivery in 10 mins
        </strong>
        <span>
          <Icon name="pin" size={13} />
          <span className="eta-city">{label}</span>
          <Icon name="chevronDown" size={13} />
        </span>
      </button>
      <Modal
        title="Your delivery addresses"
        open={open}
        onClose={() => {
          setOpen(false);
        }}
      >
        <div className="stack">
          {list.length > 0 ? (
            <ul className="location-presets">
              {list.map((addr) => (
                <li key={addr.id}>
                  <button
                    type="button"
                    className={`location-chip${active?.id === addr.id ? ' active' : ''}`}
                    onClick={() => {
                      setSelectedId(addr.id);
                      setOpen(false);
                    }}
                  >
                    <Icon name="pin" size={14} />
                    <span>
                      <strong>{addr.fullName}</strong> · {addr.city} {addr.pincode}
                    </span>
                  </button>
                </li>
              ))}
            </ul>
          ) : (
            <p className="muted">No saved addresses yet.</p>
          )}
          <Link
            to="/account"
            className="btn btn-secondary btn-sm"
            onClick={() => {
              setOpen(false);
            }}
          >
            Manage addresses
          </Link>
        </div>
      </Modal>
    </>
  );
}

/** Cart button with the item count and total, for customers. */
function CartLink() {
  const cart = useQuery({ queryKey: ['cart'], queryFn: shopApi.cart });
  const count = cart.data?.totalItems ?? 0;
  return (
    <NavLink
      to="/cart"
      className={`cart-link${count > 0 ? ' has-items' : ''}`}
      aria-label={`Cart, ${String(count)} items`}
    >
      <Icon name="cart" size={19} />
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

/** Sticky floating bottom cart bar shown on mobile when the customer has items in their cart. */
function MobileCartBar() {
  const location = useLocation();
  const cart = useQuery({ queryKey: ['cart'], queryFn: shopApi.cart });
  const count = cart.data?.totalItems ?? 0;
  if (
    count === 0 ||
    !cart.data ||
    location.pathname === '/cart' ||
    location.pathname === '/checkout'
  ) {
    return null;
  }
  return (
    <div className="mobile-cart-bar">
      <Link to="/cart" className="mobile-cart-link">
        <span className="mobile-cart-meta">
          <span className="mobile-cart-count">
            {count} {count === 1 ? 'item' : 'items'}
          </span>
          <strong>{formatMoney(cart.data.total)}</strong>
        </span>
        <span className="mobile-cart-cta">
          View cart <Icon name="chevronRight" size={16} />
        </span>
      </Link>
    </div>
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
  const applySearch = (raw: string) => {
    const next = new URLSearchParams(location.pathname === '/' ? params : undefined);
    const q = raw.trim();
    if (q) {
      next.set('q', q);
    } else {
      next.delete('q');
    }
    next.delete('page');
    const query = next.toString();
    void navigate(query ? `/?${query}` : '/');
  };
  const onSubmit = (event: SyntheticEvent) => {
    event.preventDefault();
    applySearch(draft);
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
        placeholder='Search for "milk", "bread", "mango" or "snacks"'
        value={draft}
        onChange={(e) => {
          setDraft(e.target.value);
        }}
      />
      {draft ? (
        <button
          type="button"
          className="search-clear"
          aria-label="Clear"
          onClick={() => {
            setDraft('');
            applySearch('');
          }}
        >
          <Icon name="x" size={15} />
        </button>
      ) : null}
      <button type="submit" className="btn btn-primary btn-sm search-submit">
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
  const categories = useQuery({
    queryKey: ['categories'],
    queryFn: shopApi.categories,
    staleTime: 5 * 60_000,
  });
  return (
    <div className="shop-shell">
      <a href="#main" className="skip-link">
        Skip to content
      </a>
      <header className="app-header">
        <div className="header-inner">
          <div className="header-left">
            <Link to="/" className="brand" aria-label="zepto home">
              <span className="brand-mark" aria-hidden="true">
                <Icon name="bolt" size={18} />
              </span>
              zepto
            </Link>
            <LocationPicker user={user} />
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
                            <Icon name={item.icon} size={17} />
                            <span>{item.label}</span>
                          </NavLink>
                        </li>
                      ))}
                  </ul>
                </nav>
                <span className="greeting" title={`Hi, ${user.firstName}`}>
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
      {user?.role === 'USER' ? <MobileCartBar /> : null}
      <footer className="app-footer">
        <div className="footer-inner">
          <div className="footer-grid">
            <div className="footer-brand">
              <Link to="/" className="brand">
                <span className="brand-mark" aria-hidden="true">
                  <Icon name="bolt" size={18} />
                </span>
                zepto
              </Link>
              <p className="muted">
                Farm-fresh produce, dairy, bakery and daily essentials delivered to your doorstep in
                10 minutes.
              </p>
              <ul className="footer-points">
                <li>
                  <Icon name="clock" size={16} /> 10-minute delivery
                </li>
                <li>
                  <Icon name="percent" size={16} /> Everyday best prices
                </li>
                <li>
                  <Icon name="shield" size={16} /> 100% secure payments
                </li>
              </ul>
            </div>
            <div className="footer-col">
              <h3>Shop</h3>
              <ul>
                <li>
                  <Link to="/">All groceries</Link>
                </li>
                {categories.data?.slice(0, 4).map((c) => (
                  <li key={c.id}>
                    <Link to={`/?category=${String(c.id)}`}>{c.name}</Link>
                  </li>
                ))}
              </ul>
            </div>
            <div className="footer-col">
              <h3>Your Account</h3>
              <ul>
                {user ? (
                  <>
                    <li>
                      <Link to="/orders">Order history</Link>
                    </li>
                    <li>
                      <Link to="/cart">View cart</Link>
                    </li>
                    <li>
                      <Link to="/account">Account &amp; addresses</Link>
                    </li>
                  </>
                ) : (
                  <>
                    <li>
                      <Link to="/login">Customer sign in</Link>
                    </li>
                    <li>
                      <Link to="/register">Create an account</Link>
                    </li>
                  </>
                )}
              </ul>
            </div>
            <div className="footer-col">
              <h3>Partner with us</h3>
              <ul>
                <li>
                  <Link to="/vendor/register">Sell on Zepto</Link>
                </li>
                <li>
                  <span className="muted small">24/7 order &amp; delivery tracking</span>
                </li>
                <li>
                  <span className="muted small">Powered by Razorpay Checkout</span>
                </li>
              </ul>
            </div>
          </div>
          <div className="footer-bottom">
            <p className="muted small">
              © {new Date().getFullYear()} Zepto · Quick-commerce groceries in minutes
            </p>
            <p className="muted small">Freshness guaranteed · Instant refunds on cancellations</p>
          </div>
        </div>
      </footer>
      <nav aria-label="Mobile navigation" className="mobile-bottom-nav">
        <NavLink to="/" end className={({ isActive }) => (isActive ? 'active' : undefined)}>
          <Icon name="home" size={18} />
          <span>Home</span>
        </NavLink>
        <NavLink
          to={user ? '/cart' : '/login'}
          className={({ isActive }) => (isActive ? 'active' : undefined)}
        >
          <Icon name="cart" size={18} />
          <span>Cart</span>
        </NavLink>
        <NavLink
          to={user ? '/orders' : '/login'}
          className={({ isActive }) => (isActive ? 'active' : undefined)}
        >
          <Icon name="box" size={18} />
          <span>Orders</span>
        </NavLink>
        <NavLink
          to={user ? '/account' : '/login'}
          className={({ isActive }) => (isActive ? 'active' : undefined)}
        >
          <Icon name="user" size={18} />
          <span>Account</span>
        </NavLink>
      </nav>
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
          <div className="sidebar-user-meta">
            <span className="greeting-text">Hi, {user.firstName}</span>
            <span className="sidebar-role">{user.role.replace(/_/g, ' ')}</span>
          </div>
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
      <div className="staff-body">
        <header className="staff-topbar">
          <span className="staff-topbar-title">Zepto Operations</span>
          <span className="staff-topbar-pill">
            <Icon name="bolt" size={14} /> Live operations
          </span>
        </header>
        <main id="main" tabIndex={-1} className="staff-main">
          <Outlet />
        </main>
      </div>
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
