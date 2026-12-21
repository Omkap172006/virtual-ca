import React, { useEffect, useState } from 'react';
import { NavLink, useLocation } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Drawer } from './ui/Drawer';

interface NavItem {
  to: string;
  labelKey: string;
  icon: string;
  color: string;
}

interface NavGroup {
  id: string;
  labelKey: string;
  items: NavItem[];
}

const navGroups: NavGroup[] = [
  {
    id: 'overview',
    labelKey: 'nav.groups.overview',
    items: [
      { to: '/dashboard', labelKey: 'nav.dashboard', icon: '◫', color: 'var(--vca-primary)' },
    ],
  },
  {
    id: 'accounting',
    labelKey: 'nav.groups.accounting',
    items: [
      { to: '/accounting', labelKey: 'nav.accounting', icon: '▤', color: 'var(--vca-finance)' },
    ],
  },
  {
    id: 'operations',
    labelKey: 'nav.groups.operations',
    items: [
      { to: '/invoices', labelKey: 'nav.invoices', icon: '◧', color: 'var(--vca-primary)' },
      { to: '/expenses', labelKey: 'nav.expenses', icon: '◩', color: 'var(--vca-warning)' },
      { to: '/inventory', labelKey: 'nav.inventory', icon: '◰', color: 'var(--vca-finance)' },
    ],
  },
  {
    id: 'compliancePeople',
    labelKey: 'nav.groups.compliancePeople',
    items: [
      { to: '/tax-compliance', labelKey: 'nav.taxCompliance', icon: '◈', color: 'var(--vca-success)' },
      { to: '/payroll', labelKey: 'nav.payroll', icon: '◎', color: 'var(--vca-hr)' },
    ],
  },
  {
    id: 'analytics',
    labelKey: 'nav.groups.analytics',
    items: [
      { to: '/reports', labelKey: 'nav.reports', icon: '◳', color: 'var(--vca-analytics)' },
      { to: '/ai-assistant', labelKey: 'nav.aiAssistant', icon: '✦', color: 'var(--vca-analytics)' },
    ],
  },
  {
    id: 'admin',
    labelKey: 'nav.groups.admin',
    items: [
      { to: '/business-setup', labelKey: 'nav.businessSetup', icon: '▣', color: 'var(--vca-info)' },
      { to: '/settings', labelKey: 'nav.settings', icon: '⚙', color: 'var(--vca-info)' },
    ],
  },
];

interface SidebarProps {
  mobileOpen?: boolean;
  onCloseMobile?: () => void;
}

const STORAGE_KEY = 'vca_sidebar_collapsed';

const SidebarContent: React.FC<{
  collapsed: boolean;
  onToggleCollapse?: () => void;
  onNavigate?: () => void;
  mobileMode?: boolean;
}> = ({ collapsed, onToggleCollapse, onNavigate, mobileMode = false }) => {
  const { t } = useTranslation();
  const location = useLocation();

  const [expandedGroups, setExpandedGroups] = useState<Record<string, boolean>>(() => {
    const initial: Record<string, boolean> = {};
    navGroups.forEach((g) => {
      initial[g.id] = true;
    });
    return initial;
  });

  // Automatically expand the group containing the active route
  useEffect(() => {
    const activeGroup = navGroups.find((g) =>
      g.items.some((item) => location.pathname === item.to || location.pathname.startsWith(item.to + '/'))
    );
    if (activeGroup) {
      setExpandedGroups((prev) => (prev[activeGroup.id] ? prev : { ...prev, [activeGroup.id]: true }));
    }
  }, [location.pathname]);

  const toggleGroup = (id: string) => {
    setExpandedGroups((prev) => ({ ...prev, [id]: !prev[id] }));
  };

  return (
    <nav
      className={`vca-sidebar ${collapsed && !mobileMode ? 'collapsed' : ''} ${mobileMode ? 'mobile-mode' : ''}`.trim()}
      aria-label="Main Navigation"
    >
      {!mobileMode && (
        <div className="vca-sidebar-header">
          <div className="vca-brand">
            <span className="vca-brand-mark" aria-hidden="true">VC</span>
            {!collapsed && <span className="vca-brand-text">Virtual CA</span>}
          </div>
          {onToggleCollapse && (
            <button
              type="button"
              className="vca-collapse-btn"
              onClick={onToggleCollapse}
              aria-label={collapsed ? t('shell.expandSidebar') : t('shell.collapseSidebar')}
              title={collapsed ? t('shell.expandSidebar') : t('shell.collapseSidebar')}
            >
              {collapsed ? '›' : '‹'}
            </button>
          )}
        </div>
      )}
      <div className="vca-sidebar-scroll">
        {navGroups.map((group) => {
          const isOpen = collapsed && !mobileMode ? true : expandedGroups[group.id] !== false;
          return (
            <div key={group.id} className="vca-nav-group">
              {(!collapsed || mobileMode) && (
                <button
                  type="button"
                  className="vca-nav-group-btn"
                  aria-expanded={isOpen}
                  onClick={() => toggleGroup(group.id)}
                >
                  <span>{t(group.labelKey)}</span>
                  <span aria-hidden="true">{isOpen ? '−' : '+'}</span>
                </button>
              )}
              {isOpen && (
                <ul className="vca-nav-list">
                  {group.items.map((item) => {
                    const label = t(item.labelKey);
                    return (
                      <li key={item.to}>
                        <NavLink
                          to={item.to}
                          title={collapsed && !mobileMode ? label : undefined}
                          aria-label={collapsed && !mobileMode ? label : undefined}
                          className={({ isActive }) => `vca-nav-link ${isActive ? 'active' : ''}`.trim()}
                          onClick={onNavigate}
                        >
                          <span className="vca-nav-icon" aria-hidden="true" style={{ color: item.color }}>
                            {item.icon}
                          </span>
                          {(!collapsed || mobileMode) && <span className="vca-nav-label">{label}</span>}
                        </NavLink>
                      </li>
                    );
                  })}
                </ul>
              )}
            </div>
          );
        })}
      </div>
    </nav>
  );
};

const Sidebar: React.FC<SidebarProps> = ({ mobileOpen = false, onCloseMobile }) => {
  const { t } = useTranslation();
  const [collapsed, setCollapsed] = useState<boolean>(() => {
    try {
      return localStorage.getItem(STORAGE_KEY) === 'true';
    } catch {
      return false;
    }
  });

  const handleToggleCollapse = () => {
    setCollapsed((prev) => {
      const next = !prev;
      try {
        localStorage.setItem(STORAGE_KEY, String(next));
      } catch {
        // Ignore storage errors
      }
      return next;
    });
  };

  return (
    <>
      <div className="vca-sidebar-desktop">
        <SidebarContent collapsed={collapsed} onToggleCollapse={handleToggleCollapse} />
      </div>
      {mobileOpen && onCloseMobile && (
        <Drawer
          open={mobileOpen}
          title="Virtual CA"
          side="left"
          onClose={onCloseMobile}
          closeLabel={t('shell.closeMenu')}
        >
          <SidebarContent collapsed={false} mobileMode onNavigate={onCloseMobile} />
        </Drawer>
      )}
    </>
  );
};

export default Sidebar;
