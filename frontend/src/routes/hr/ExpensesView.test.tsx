import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../context/AuthContext';
import Payroll from '../Payroll';
import i18n from '../../i18n';

describe('ExpensesView & Self-Service My Expenses via Payroll', () => {
  const orgId = '11111111-1111-1111-1111-111111111111';

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    localStorage.setItem('orgId', orgId);
    sessionStorage.setItem('authToken', 'mock-jwt-token');
    sessionStorage.setItem(
      'authUser',
      JSON.stringify({ id: 'u1', fullName: 'Owner', email: 'owner@virtualca.com' })
    );
    i18n.changeLanguage('en');
    vi.restoreAllMocks();
  });

  const setupFetch = (options?: { role?: string; failCreate?: boolean }) => {
    const role = options?.role || 'OWNER';
    let categories = [
      { id: 'cat1', organizationId: orgId, code: 'TRAVEL', name: 'Travel', glAccountId: 'coa1', glAccountCode: '5300', glAccountName: 'Travel Expense', active: true },
    ];
    let claims: unknown[] = [];

    return vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      const method = (init?.method || 'GET').toUpperCase();

      if (url.endsWith('/api/auth/me') || url.endsWith('/api/organizations')) {
        return new Response(JSON.stringify([{ id: orgId, name: 'Test Org', currentRole: role }]), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        });
      }
      if (url.includes('/api/hr/departments') || url.includes('/api/hr/designations')) {
        return new Response(JSON.stringify([]), { status: 200 });
      }
      if (url.includes('/api/hr/employees')) {
        return new Response(JSON.stringify({ content: [{ id: 'e1', employeeCode: 'EMP-001', fullName: 'Aarav' }], totalPages: 1 }), { status: 200 });
      }
      if (url.includes('/api/accounting/accounts')) {
        return new Response(JSON.stringify([{ id: 'coa1', accountCode: '5300', accountName: 'Travel Expense', accountType: 'EXPENSE', active: true }]), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/categories') && method === 'GET') {
        return new Response(JSON.stringify(categories), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/categories') && method === 'POST') {
        const body = JSON.parse(String(init?.body || '{}'));
        const created = { id: 'cat2', organizationId: orgId, ...body, glAccountCode: '5300', glAccountName: 'Travel Expense', active: true };
        categories = [...categories, created];
        return new Response(JSON.stringify(created), { status: 201 });
      }
      if (url.includes('/api/hr/expenses/claims') && method === 'GET') {
        return new Response(JSON.stringify({ content: claims, page: 0, size: 20, totalElements: claims.length, totalPages: 1, last: true }), { status: 200 });
      }

      // Self-service
      if (url.includes('/api/hr/self-service/profile')) {
        return new Response(JSON.stringify({ id: 'e1', employeeCode: 'EMP-001', fullName: 'Aarav' }), { status: 200 });
      }
      if (url.includes('/api/hr/self-service/expenses/categories')) {
        return new Response(JSON.stringify(categories), { status: 200 });
      }
      if (url.includes('/api/hr/self-service/expenses/claims') && method === 'GET') {
        return new Response(JSON.stringify(claims), { status: 200 });
      }
      if (url.includes('/api/hr/self-service/expenses/claims') && method === 'POST' && !url.includes('/submit')) {
        if (options?.failCreate) {
          return new Response(JSON.stringify({ message: 'Closed accounting period' }), { status: 400 });
        }
        const created = {
          id: 'cl1',
          claimNumber: 'EXP-202605-0001',
          claimDate: '2026-05-10',
          totalAmount: 1500,
          status: 'DRAFT',
          lines: [{ id: 'l1', expenseCategoryId: 'cat1', expenseDate: '2026-05-10', amount: 1500 }],
        };
        claims = [created];
        return new Response(JSON.stringify(created), { status: 201 });
      }
      if (url.includes('/api/hr/self-service/expenses/claims/cl1/submit') && method === 'POST') {
        const sub = { ...(claims[0] as Record<string, unknown>), status: 'SUBMITTED' };
        claims = [sub];
        return new Response(JSON.stringify(sub), { status: 200 });
      }

      return new Response(JSON.stringify([]), { status: 200 });
    });
  };

  const renderPayroll = () =>
    render(
      <MemoryRouter>
        <AuthProvider>
          <Payroll />
        </AuthProvider>
      </MemoryRouter>
    );

  it('allows OWNER to create expense categories and switch languages', async () => {
    setupFetch({ role: 'OWNER' });
    renderPayroll();

    await screen.findByText('Expenses');
    fireEvent.click(screen.getByText('Expenses'));

    await screen.findByText('Expense Categories');
    fireEvent.change(screen.getByLabelText('Category Code'), { target: { value: 'MEALS' } });
    fireEvent.change(screen.getByLabelText('Category Name'), { target: { value: 'Meals' } });
    fireEvent.change(screen.getByLabelText('Expense GL Account'), { target: { value: 'coa1' } });
    fireEvent.click(screen.getByRole('button', { name: 'Create Category' }));
    await screen.findByText('Expense category created.');

    await i18n.changeLanguage('hi');
    await waitFor(() => {
      expect(screen.getByText('व्यय (Expenses)')).toBeInTheDocument();
    });
    await i18n.changeLanguage('mr');
    await waitFor(() => {
      expect(screen.getByText('खर्च (Expenses)')).toBeInTheDocument();
    });
  });

  it('allows MEMBER self-service to create and submit My Expenses without exposing admin tabs', async () => {
    const fetchSpy = setupFetch({ role: 'MEMBER' });
    renderPayroll();

    await screen.findByText('My Expenses');
    expect(screen.queryByText('Expense Categories')).not.toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('My Expense Category 1'), { target: { value: 'cat1' } });
    fireEvent.change(screen.getByLabelText('My Expense Amount 1'), { target: { value: '1500' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save Draft Claim' }));
    await screen.findByText('Draft expense claim created.');

    fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
    await screen.findByText('Expense claim submitted.');

    expect(fetchSpy.mock.calls.filter(([u]) => String(u).includes('/api/hr/expenses/'))).toHaveLength(0);
  });

  it('shows API validation errors on self-service expense creation failure', async () => {
    setupFetch({ role: 'MEMBER', failCreate: true });
    renderPayroll();

    await screen.findByText('My Expenses');
    fireEvent.change(screen.getByLabelText('My Expense Category 1'), { target: { value: 'cat1' } });
    fireEvent.change(screen.getByLabelText('My Expense Amount 1'), { target: { value: '1500' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save Draft Claim' }));
    await screen.findByText('Closed accounting period');
  });
});
