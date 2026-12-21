import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { BrowserRouter, MemoryRouter } from 'react-router-dom';
import App from './App';
import { AuthProvider } from './context/AuthContext';
import i18n from './i18n';

describe('App Layout and Navigation', () => {
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    i18n.changeLanguage('mr');
    vi.restoreAllMocks();
  });

  const renderApp = () => {
    return render(
      <BrowserRouter>
        <AuthProvider>
          <App />
        </AuthProvider>
      </BrowserRouter>
    );
  };

  it('redirects to login when unauthenticated', async () => {
    renderApp();

    expect(await screen.findByRole('heading', { level: 2, name: /साइन इन करा/i })).toBeInTheDocument();
    expect(screen.getByLabelText(/ईमेल पत्ता/i)).toBeInTheDocument();
  });

  it('renders the sidebar with all required financial SaaS modules when authenticated', async () => {
    i18n.changeLanguage('en');
    sessionStorage.setItem('authToken', 'mock-valid-token');
    sessionStorage.setItem('authUser', JSON.stringify({ id: '1', fullName: 'Atharva', email: 'user@virtualca.com' }));

    renderApp();

    expect(await screen.findByText('Virtual CA')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Dashboard' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Business Setup' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Accounting' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Invoices' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Expenses' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Inventory' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Tax & Compliance' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Payroll' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Reports' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'AI Assistant' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Settings' })).toBeInTheDocument();
  });

  it('displays Coming Soon badge when navigating to placeholder module', async () => {
    sessionStorage.setItem('authToken', 'mock-valid-token');
    sessionStorage.setItem('authUser', JSON.stringify({ id: '1', fullName: 'Atharva', email: 'user@virtualca.com' }));

    renderApp();

    const aiAssistantLink = await screen.findByRole('link', { name: 'एआय सहाय्यक' });
    fireEvent.click(aiAssistantLink);

    expect(await screen.findByText('लवकरच येत आहे')).toBeInTheDocument();
    expect(screen.getByRole('heading', { level: 2, name: 'AI Assistant' })).toBeInTheDocument();
  });

  it('supports direct navigation to public and protected routes when authenticated', async () => {
    i18n.changeLanguage('en');
    sessionStorage.setItem('authToken', 'mock-valid-token');
    sessionStorage.setItem('authUser', JSON.stringify({ id: '1', fullName: 'Atharva', email: 'user@virtualca.com' }));
    localStorage.setItem('orgId', 'org-1');

    globalThis.fetch = vi.fn().mockImplementation((input: RequestInfo | URL) => {
      const url = String(input);
      if (url.includes('/api/auth/me')) {
        return Promise.resolve(new Response(JSON.stringify({ id: '1', fullName: 'Atharva', email: 'user@virtualca.com' }), { status: 200, headers: { 'Content-Type': 'application/json' } }));
      }
      if (url.includes('/api/organizations')) {
        return Promise.resolve(new Response(JSON.stringify([{ id: 'org-1', businessName: 'Acme Pvt Ltd', currentRole: 'OWNER', isActive: true }]), { status: 200, headers: { 'Content-Type': 'application/json' } }));
      }
      return Promise.resolve(new Response(JSON.stringify([]), { status: 200, headers: { 'Content-Type': 'application/json' } }));
    });

    const routeExpectations: Array<{ path: string; heading: RegExp }> = [
      { path: '/business-setup', heading: /Organization Settings/i },
      { path: '/dashboard', heading: /Dashboard/i },
      { path: '/accounting', heading: /Professional Accounting Engine/i },
      { path: '/invoices', heading: /GST Invoices & Documents/i },
      { path: '/expenses', heading: /Expenses/i },
      { path: '/inventory', heading: /Inventory Foundation/i },
      { path: '/tax-compliance', heading: /GST & Tax Compliance/i },
      { path: '/payroll', heading: /Payroll/i },
      { path: '/reports', heading: /^Reports Hub$/i },
      { path: '/ai-assistant', heading: /AI Assistant/i },
      { path: '/settings', heading: /Account Settings/i },
      { path: '/', heading: /Dashboard/i },
      { path: '/non-existent-route', heading: /Dashboard/i },
    ];

    for (const { path, heading } of routeExpectations) {
      const { unmount } = render(
        <MemoryRouter initialEntries={[path]}>
          <AuthProvider>
            <App />
          </AuthProvider>
        </MemoryRouter>
      );

      expect(await screen.findByRole('heading', { name: heading })).toBeInTheDocument();
      unmount();
    }
  });

  it('supports direct navigation to /login and /register when unauthenticated', async () => {
    i18n.changeLanguage('en');

    const { unmount } = render(
      <MemoryRouter initialEntries={['/register']}>
        <AuthProvider>
          <App />
        </AuthProvider>
      </MemoryRouter>
    );
    expect(await screen.findByRole('heading', { level: 2, name: /Create an Account/i })).toBeInTheDocument();
    unmount();

    render(
      <MemoryRouter initialEntries={['/business-setup']}>
        <AuthProvider>
          <App />
        </AuthProvider>
      </MemoryRouter>
    );
    expect(await screen.findByRole('heading', { level: 2, name: /Sign In to Virtual CA/i })).toBeInTheDocument();
  });
});
