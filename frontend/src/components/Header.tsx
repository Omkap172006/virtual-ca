import React, { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';

interface HeaderProps {
  onOpenMobileMenu?: () => void;
}

export const Header: React.FC<HeaderProps> = ({ onOpenMobileMenu }) => {
  const { i18n, t } = useTranslation();
  const { user, isAuthenticated, logout, userOrganizations, activeOrgId, setActiveOrgId } = useAuth();
  const [profileOpen, setProfileOpen] = useState(false);
  const profileRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!profileOpen) return;
    const handleClickOutside = (e: MouseEvent) => {
      if (profileRef.current && !profileRef.current.contains(e.target as Node)) {
        setProfileOpen(false);
      }
    };
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setProfileOpen(false);
    };
    document.addEventListener('mousedown', handleClickOutside);
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [profileOpen]);

  const handleLanguageChange = (e: React.ChangeEvent<HTMLSelectElement>) => {
    const nextLang = e.target.value;
    i18n.changeLanguage(nextLang);
    try {
      localStorage.setItem('preferredLanguage', nextLang);
    } catch {
      // Ignore storage access errors
    }
  };

  const initials = (user?.fullName || user?.email || 'U')
    .split(/\s+/)
    .map((part) => part[0])
    .join('')
    .slice(0, 2)
    .toUpperCase();

  return (
    <header className="vca-header">
      <div className="vca-header-left">
        {isAuthenticated && onOpenMobileMenu && (
          <button
            type="button"
            className="vca-menu-btn"
            onClick={onOpenMobileMenu}
            aria-label={t('shell.openMenu')}
          >
            ☰
          </button>
        )}
        <div className="vca-header-title">{t('platform.title', 'Virtual CA & Business Platform')}</div>
      </div>

      <div className="vca-header-right">
        {isAuthenticated && userOrganizations && userOrganizations.length > 0 && (
          <div className="org-switcher-wrapper">
            <select
              className="org-selector"
              value={activeOrgId || ''}
              onChange={(e) => setActiveOrgId(e.target.value)}
              aria-label={t('organization.switcher')}
            >
              {userOrganizations.map((o) => (
                <option key={o.id} value={o.id}>
                  {o.businessName} {o.currentRole ? `(${o.currentRole})` : ''}
                </option>
              ))}
            </select>
          </div>
        )}

        <select
          className="lang-selector"
          value={i18n.language}
          onChange={handleLanguageChange}
          aria-label="Interface Language"
        >
          <option value="en">English</option>
          <option value="hi">हिन्दी (Hindi)</option>
          <option value="mr">मराठी (Marathi)</option>
        </select>

        {isAuthenticated && user && (
          <div className="vca-profile-wrap" ref={profileRef}>
            <button
              type="button"
              className="vca-profile-btn"
              aria-expanded={profileOpen}
              aria-haspopup="menu"
              aria-label={t('shell.profileMenu')}
              onClick={() => setProfileOpen((o) => !o)}
            >
              <span className="vca-avatar" aria-hidden="true">{initials}</span>
              <span className="vca-profile-label">{user.fullName || user.email}</span>
            </button>

            {profileOpen && (
              <div className="vca-profile-menu" role="menu">
                <div className="vca-profile-meta">
                  <div className="vca-profile-name">{user.fullName || user.email}</div>
                  {user.email && <div className="vca-profile-email">{user.email}</div>}
                </div>
                <Link
                  to="/settings"
                  role="menuitem"
                  className="vca-profile-item"
                  onClick={() => setProfileOpen(false)}
                >
                  {t('shell.accountSettings')}
                </Link>
                <button
                  type="button"
                  role="menuitem"
                  className="vca-profile-item danger"
                  aria-label="Logout"
                  onClick={() => {
                    setProfileOpen(false);
                    logout();
                  }}
                >
                  {t('auth.logout')}
                </button>
              </div>
            )}
          </div>
        )}
      </div>
    </header>
  );
};
