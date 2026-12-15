import type { ReactNode } from 'react';
import { Icon } from './Icon';

const POINTS = [
  { icon: 'clock', text: 'Delivery in as little as 10 minutes' },
  { icon: 'percent', text: 'Daily deals and instant coupon savings' },
  { icon: 'shield', text: 'Secure checkout with Razorpay' },
] as const;

/** Two-panel frame for sign-in and sign-up: brand story on the left, the form on the right. */
export function AuthShell({ wide = false, children }: { wide?: boolean; children: ReactNode }) {
  return (
    <div className={`auth-shell${wide ? ' wide' : ''}`}>
      <aside className="auth-aside" aria-hidden="true">
        <p className="hero-kicker">
          <Icon name="bolt" size={16} /> zepto
        </p>
        <p className="auth-aside-title">Groceries and essentials, delivered before you know it.</p>
        <ul>
          {POINTS.map((point) => (
            <li key={point.text}>
              <span className="auth-point-icon">
                <Icon name={point.icon} size={18} />
              </span>
              {point.text}
            </li>
          ))}
        </ul>
        <span className="auth-art">🛒🥑🥛🍞</span>
      </aside>
      <section className="auth-card">{children}</section>
    </div>
  );
}
