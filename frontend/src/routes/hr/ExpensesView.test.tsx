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

  it('supports Stage 14C Approval Queue, Accounting Workbench, Reimbursement Workbench, and Reversals', async () => {
    let claim1 = {
      id: 'cl-14c',
      organizationId: orgId,
      employeeId: 'e1',
      employeeCode: 'EMP-001',
      employeeName: 'Aarav',
      claimNumber: 'EXP-202605-0099',
      claimDate: '2026-05-10',
      totalAmount: 1000,
      accruedAmount: 0,
      paidAmount: 0,
      outstandingAmount: 0,
      status: 'SUBMITTED',
      lines: [{ id: 'l1', expenseCategoryId: 'cat1', categoryCode: 'TRAVEL', categoryName: 'Travel', expenseDate: '2026-05-10', amount: 1000 }],
    };
    let accruals: Record<string, unknown>[] = [];
    let reimbursements: Record<string, unknown>[] = [];

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      const method = (init?.method || 'GET').toUpperCase();

      if (url.endsWith('/api/auth/me') || url.endsWith('/api/organizations')) {
        return new Response(JSON.stringify([{ id: orgId, name: 'Test Org', currentRole: 'OWNER' }]), { status: 200 });
      }
      if (url.includes('/api/hr/departments') || url.includes('/api/hr/designations')) {
        return new Response(JSON.stringify([]), { status: 200 });
      }
      if (url.includes('/api/hr/employees')) {
        return new Response(JSON.stringify({ content: [{ id: 'e1', employeeCode: 'EMP-001', fullName: 'Aarav', departmentName: 'Consulting' }], totalPages: 1 }), { status: 200 });
      }
      if (url.includes('/api/accounting/accounts')) {
        return new Response(JSON.stringify([
          { id: 'coa-exp', accountCode: '5300', accountName: 'Travel Expense', accountType: 'EXPENSE', active: true },
          { id: 'coa-liab', accountCode: '2150', accountName: 'Reimbursement Payable', accountType: 'LIABILITY', active: true },
          { id: 'coa-bank', accountCode: '1010', accountName: 'HDFC Bank', accountType: 'ASSET', active: true },
        ]), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/categories')) {
        return new Response(JSON.stringify([]), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/claims/') && url.includes('/approve') && method === 'POST') {
        claim1 = { ...claim1, status: 'APPROVED' };
        return new Response(JSON.stringify(claim1), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/claims/') && url.includes('/reject') && method === 'POST') {
        claim1 = { ...claim1, status: 'REJECTED' };
        return new Response(JSON.stringify(claim1), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/claims') && method === 'GET') {
        const match = url.includes(`status=${claim1.status}`) || !url.includes('status=');
        return new Response(JSON.stringify({ content: match ? [claim1] : [], page: 0, size: 20, totalElements: match ? 1 : 0, totalPages: 1, last: true }), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/accounting/claims/') && url.includes('/accrue') && method === 'POST') {
        claim1 = { ...claim1, status: 'ACCRUED', accruedAmount: 1000, paidAmount: 0, outstandingAmount: 1000 };
        accruals = [{
          id: 'acc-1',
          organizationId: orgId,
          expenseClaimId: 'cl-14c',
          claimNumber: 'EXP-202605-0099',
          employeeCode: 'EMP-001',
          employeeName: 'Aarav',
          journalEntryId: 'je-1',
          journalEntryNumber: 'JE-202605-0001',
          postingDate: '2026-05-11',
          payableAccountId: 'coa-liab',
          accruedAmount: 1000,
          paidAmount: 0,
          outstandingAmount: 1000,
          accountingStatus: 'POSTED',
          canReverse: true,
          version: 0,
        }];
        return new Response(JSON.stringify(accruals[0]), { status: 201 });
      }
      if (url.includes('/api/hr/expenses/accounting/claims/') && url.includes('/reverse') && method === 'POST') {
        claim1 = { ...claim1, status: 'APPROVED', accruedAmount: 0, paidAmount: 0, outstandingAmount: 0 };
        accruals = [{ ...accruals[0], accountingStatus: 'REVERSED', canReverse: false }];
        return new Response(JSON.stringify(accruals[0]), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/accounting') && method === 'GET') {
        return new Response(JSON.stringify(accruals), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/reimbursements') && method === 'POST') {
        claim1 = { ...claim1, status: 'PARTIALLY_PAID', accruedAmount: 1000, paidAmount: 400, outstandingAmount: 600 };
        accruals = [{ ...accruals[0], paidAmount: 400, outstandingAmount: 600, canReverse: false }];
        reimbursements = [{
          id: 'reimb-1',
          organizationId: orgId,
          expenseClaimId: 'cl-14c',
          claimNumber: 'EXP-202605-0099',
          paymentVoucherId: 'v-1',
          paymentVoucherNumber: 'PAY-202605-0001',
          paymentAccountId: 'coa-bank',
          paymentAccountCode: '1010',
          paymentAccountName: 'HDFC Bank',
          paymentAmount: 400,
          paymentDate: '2026-05-12',
          status: 'POSTED',
        }];
        return new Response(JSON.stringify(reimbursements[0]), { status: 201 });
      }
      if (url.includes('/api/hr/expenses/reimbursements') && method === 'GET') {
        return new Response(JSON.stringify(reimbursements), { status: 200 });
      }
      if (url.includes('/api/accounting/vouchers/v-1/reverse') && method === 'POST') {
        claim1 = { ...claim1, status: 'ACCRUED', accruedAmount: 1000, paidAmount: 0, outstandingAmount: 1000 };
        accruals = [{ ...accruals[0], paidAmount: 0, outstandingAmount: 1000, canReverse: true }];
        reimbursements = [{ ...reimbursements[0], status: 'REVERSED' }];
        return new Response(JSON.stringify({ id: 'v-rev' }), { status: 200 });
      }
      return new Response(JSON.stringify([]), { status: 200 });
    });

    renderPayroll();
    await screen.findByText('Expenses');
    fireEvent.click(screen.getByText('Expenses'));

    // 1. Approval Queue
    await screen.findByText('Approval Queue');
    fireEvent.click(screen.getByText('Approval Queue'));
    await screen.findByText('EXP-202605-0099');

    // Reject requires mandatory reason
    fireEvent.click(screen.getByRole('button', { name: 'Reject' }));
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Reject' }));
    await screen.findByText('Rejection reason is required.');

    // Approve claim
    fireEvent.click(screen.getByRole('button', { name: 'Approve' }));
    await screen.findByText('Expense claim approved.');

    // 2. Accounting Workbench
    fireEvent.click(screen.getByText('Accounting Workbench'));
    await screen.findByText('EXP-202605-0099');
    fireEvent.change(screen.getByLabelText('Reimbursement Payable Account (Liability)'), { target: { value: 'coa-liab' } });
    fireEvent.click(screen.getByRole('button', { name: 'Post GL Accrual' }));
    await screen.findByText('Expense claim accrued to General Ledger.');
    await screen.findByText('JE-202605-0001');

    // 3. Reimbursement Workbench (Partial payment -> Reversal -> Accrual Reversal)
    fireEvent.click(screen.getByText('Reimbursement Workbench'));
    await screen.findByText('EXP-202605-0099');
    fireEvent.click(screen.getByRole('button', { name: 'Record Payment' }));
    fireEvent.change(screen.getByLabelText('Bank / Cash Account'), { target: { value: 'coa-bank' } });
    fireEvent.change(screen.getByLabelText('Payment Amount'), { target: { value: '400' } });
    fireEvent.click(screen.getByRole('button', { name: 'Post Payment Voucher' }));
    await screen.findByText('Reimbursement payment voucher posted.');
    await screen.findByText('PAY-202605-0001');
    await screen.findByText('PARTIALLY_PAID');

    // Reverse payment voucher
    fireEvent.click(screen.getByRole('button', { name: 'Reverse Payment' }));
    fireEvent.change(screen.getByLabelText('Payment Reversal Reason'), { target: { value: 'Wrong bank' } });
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Reverse' }));
    await screen.findByText('Reimbursement payment voucher reversed.');

    // Now accrual can be reversed in Accounting Workbench
    fireEvent.click(screen.getByText('Accounting Workbench'));
    await screen.findByRole('button', { name: 'Reverse Accrual' });
    fireEvent.click(screen.getByRole('button', { name: 'Reverse Accrual' }));
    fireEvent.change(screen.getByLabelText('Accrual Reversal Reason'), { target: { value: 'Reclassifying' } });
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Reverse' }));
    await screen.findByText('Expense accrual reversed.');
  });
});
