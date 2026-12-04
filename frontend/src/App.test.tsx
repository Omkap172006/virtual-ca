import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { BrowserRouter } from 'react-router-dom';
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

    const invoicesLink = await screen.findByRole('link', { name: 'Invoices' });
    fireEvent.click(invoicesLink);

    expect(await screen.findByText('लवकरच येत आहे')).toBeInTheDocument();
    expect(screen.getByRole('heading', { level: 2, name: 'Invoices' })).toBeInTheDocument();
  });
});
