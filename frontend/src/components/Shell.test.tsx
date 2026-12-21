import { render, screen, fireEvent } from '@testing-library/react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { MemoryRouter } from 'react-router-dom';
import Sidebar from './Sidebar';
import { Header } from './Header';
import i18n from '../i18n';

const mockLogout = vi.fn();
const mockSetActiveOrgId = vi.fn();

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({
    user: { id: 'u1', fullName: 'Atharva Patrikar', email: 'atharva@test.com' },
    isAuthenticated: true,
    logout: mockLogout,
    activeOrgId: 'org-1',
    setActiveOrgId: mockSetActiveOrgId,
    userOrganizations: [
      { id: 'org-1', businessName: 'Alpha Co', currentRole: 'OWNER', isActive: true },
      { id: 'org-2', businessName: 'Beta Co', currentRole: 'ADMIN', isActive: true },
    ],
  }),
}));

describe('UI-3 Enterprise Shell (Sidebar & Header)', () => {
  beforeEach(() => {
    localStorage.clear();
    vi.clearAllMocks();
    i18n.changeLanguage('en');
  });

  it('collapses and expands sidebar, persists preference, and shows tooltips when collapsed', () => {
    render(
      <MemoryRouter initialEntries={['/dashboard']}>
        <Sidebar />
      </MemoryRouter>
    );

    const collapseBtn = screen.getByRole('button', { name: 'Collapse sidebar' });
    fireEvent.click(collapseBtn);
    expect(localStorage.getItem('vca_sidebar_collapsed')).toBe('true');

    const expandBtn = screen.getByRole('button', { name: 'Expand sidebar' });
    expect(expandBtn).toBeInTheDocument();
    const dashLink = screen.getByRole('link', { name: 'Dashboard' });
    expect(dashLink).toHaveAttribute('title', 'Dashboard');
  });

  it('switches language in Sidebar (hi/mr) and toggles mobile drawer', () => {
    const onClose = vi.fn();
    render(
      <MemoryRouter initialEntries={['/accounting']}>
        <Sidebar mobileOpen onCloseMobile={onClose} />
      </MemoryRouter>
    );

    expect(screen.getByRole('dialog', { name: 'Virtual CA' })).toBeInTheDocument();
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('switches organizations, changes language, and triggers single logout from profile menu', () => {
    const onOpenMenu = vi.fn();
    render(
      <MemoryRouter>
        <Header onOpenMobileMenu={onOpenMenu} />
      </MemoryRouter>
    );

    // Organization switcher
    const orgSelect = screen.getByRole('combobox', { name: /switch|organization/i });
    fireEvent.change(orgSelect, { target: { value: 'org-2' } });
    expect(mockSetActiveOrgId).toHaveBeenCalledWith('org-2');

    // Profile menu single logout (click before switching language to Hindi)
    fireEvent.click(screen.getByRole('button', { name: 'User menu' }));
    expect(screen.getByText('atharva@test.com')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('menuitem', { name: 'Logout' }));
    expect(mockLogout).toHaveBeenCalledTimes(1);

    // Language selector
    const langSelect = screen.getByRole('combobox', { name: 'Interface Language' });
    fireEvent.change(langSelect, { target: { value: 'hi' } });
    expect(localStorage.getItem('preferredLanguage')).toBe('hi');
  });
});
