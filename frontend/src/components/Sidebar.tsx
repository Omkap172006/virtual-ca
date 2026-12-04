import React from 'react';
import { NavLink } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';

const navItems = [
  { to: '/dashboard', label: 'Dashboard' },
  { to: '/business-setup', label: 'Business Setup' },
  { to: '/accounting', label: 'Accounting' },
  { to: '/invoices', label: 'Invoices' },
  { to: '/expenses', label: 'Expenses' },
  { to: '/inventory', label: 'Inventory' },
  { to: '/tax-compliance', label: 'Tax & Compliance' },
  { to: '/payroll', label: 'Payroll' },
  { to: '/reports', label: 'Reports' },
  { to: '/ai-assistant', label: 'AI Assistant' },
  { to: '/settings', label: 'Settings' },
];

const Sidebar: React.FC = () => {
  const { t } = useTranslation();
  const { isAuthenticated, logout } = useAuth();

  return (
    <nav className="sidebar" aria-label="Main Navigation">
      <h2 className="sidebar-title">Virtual CA</h2>
      <ul className="nav-list">
        {navItems.map((item) => (
          <li key={item.to}>
            <NavLink to={item.to} className={({ isActive }) => (isActive ? 'active' : undefined)}>
              {item.label}
            </NavLink>
          </li>
        ))}
        {isAuthenticated && (
          <li>
            <button onClick={logout} className="btn-sidebar-logout" aria-label="Logout">
              {t('auth.logout')}
            </button>
          </li>
        )}
      </ul>
    </nav>
  );
};

export default Sidebar;
