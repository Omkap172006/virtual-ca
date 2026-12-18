import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../context/AuthContext';
import ExpenseReportsView from './ExpenseReportsView';
import i18n from '../../i18n';

describe('ExpenseReportsView', () => {
  const orgId = '11111111-1111-1111-1111-111111111111';

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    localStorage.setItem('orgId', orgId);
    sessionStorage.setItem('authToken', 'mock-jwt-token');
    sessionStorage.setItem('authUser', JSON.stringify({ id: 'u1', fullName: 'Owner', email: 'owner@virtualca.com' }));
    i18n.changeLanguage('en');
    vi.restoreAllMocks();
  });

  const renderView = (onError = vi.fn()) =>
    render(
      <MemoryRouter>
        <AuthProvider>
          <ExpenseReportsView
            employees={[{ id: 'e1', employeeCode: 'EMP-001', fullName: 'Aarav', organizationId: orgId, firstName: 'Aarav', lastName: 'Patel', workEmail: 'a@test.in', phone: '999', joiningDate: '2026-01-01', employmentStatus: 'ACTIVE', employmentType: 'FULL_TIME', hasBankAccount: false, hasPan: false }]}
            categories={[{ id: 'cat1', organizationId: orgId, code: 'TRAVEL', name: 'Travel', glAccountId: 'coa1', active: true }]}
            onError={onError}
          />
        </AuthProvider>
      </MemoryRouter>
    );

  it('renders summary, breakdowns, aging, reconciliation mismatches, and triggers exports in en/hi/mr', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input.toString();
      if (url.endsWith('/api/auth/me') || url.endsWith('/api/organizations')) {
        return new Response(JSON.stringify([{ id: orgId, name: 'Test Org', currentRole: 'OWNER' }]), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/reports/summary')) {
        return new Response(JSON.stringify({
          totalClaimsSubmitted: 2, totalClaimsApproved: 2, totalClaimsRejected: 0, totalClaimsAccrued: 2,
          totalClaimsPartiallyPaid: 1, totalClaimsPaid: 1, totalSubmittedAmount: 2000, totalApprovedAmount: 2000,
          totalAccruedAmount: 2000, totalPaidAmount: 1400, totalOutstandingPayable: 600,
          totalReversedAccrualsCount: 0, totalReversedAccrualsAmount: 0, totalReversedPaymentsCount: 0, totalReversedPaymentsAmount: 0,
        }), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/reports/reconciliation')) {
        return new Response(JSON.stringify({
          approvedAwaitingAccrualCount: 0, approvedAwaitingAccrualAmount: 0,
          postedAccrualsCount: 2, postedAccrualsAmount: 2000, reversedAccrualsCount: 0, reversedAccrualsAmount: 0,
          postedAllocationsCount: 2, postedAllocationsAmount: 1400, reversedAllocationsCount: 0, reversedAllocationsAmount: 0,
          outstandingPayable: 600,
          mismatches: [{ claimId: 'c2', claimNumber: 'EXP-2', claimStatus: 'ACCRUED', accountingStatus: null, issueType: 'MISSING_ACCOUNTING_RECORD', issueDescription: 'Missing accrual' }],
        }), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/reports/aging')) {
        return new Response(JSON.stringify({
          asOfDate: '2026-05-20', agingBasis: 'ACCRUAL_POSTING_DATE_OR_APPROVED_DATE', totalOutstandingPayable: 600,
          buckets: [{ bucketLabel: '0-30 days', claimCount: 1, outstandingAmount: 600 }], claims: [],
        }), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/reports/categories')) {
        return new Response(JSON.stringify([{ groupCode: 'TRAVEL', groupName: 'Travel', claimCount: 2, submittedAmount: 2000, approvedAmount: 2000, accruedAmount: 2000, paidAmount: 1400, outstandingAmount: 600 }]), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/reports/employees')) {
        return new Response(JSON.stringify([{ groupCode: 'EMP-001', groupName: 'Aarav', secondaryLabel: 'Sales', claimCount: 2, approvedAmount: 2000, accruedAmount: 2000, paidAmount: 1400, outstandingAmount: 600 }]), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/reports/departments')) {
        return new Response(JSON.stringify([{ groupCode: 'SLS', groupName: 'Sales', employeeCount: 1, claimCount: 2, approvedAmount: 2000, accruedAmount: 2000, paidAmount: 1400, outstandingAmount: 600 }]), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/reports/register')) {
        return new Response(JSON.stringify({
          content: [{ claimId: 'c1', claimNumber: 'EXP-1', employeeCode: 'EMP-001', employeeName: 'Aarav', departmentName: 'Sales', claimDate: '2026-05-10', totalAmount: 1000, status: 'PARTIALLY_PAID', accountingStatus: 'POSTED', paidAmount: 400, outstandingAmount: 600 }],
          page: 0, size: 20, totalElements: 1, totalPages: 1, last: true,
        }), { status: 200 });
      }
      if (url.includes('/api/hr/expenses/reports/export/')) {
        return new Response('col1,col2\n1,2', { status: 200 });
      }
      return new Response(JSON.stringify([]), { status: 200 });
    });

    vi.stubGlobal('URL', { createObjectURL: vi.fn(() => 'blob:mock'), revokeObjectURL: vi.fn() });
    renderView();

    await screen.findByText('Expense Reports & Reconciliation');
    await screen.findByText('MISSING_ACCOUNTING_RECORD');
    await screen.findByText('0-30 days');
    await screen.findByText('EXP-1');

    const csvButtons = screen.getAllByRole('button', { name: 'CSV' });
    fireEvent.click(csvButtons[0]);
    await waitFor(() => {
      expect(fetchSpy.mock.calls.some(([u]) => String(u).includes('/api/hr/expenses/reports/export/SUMMARY?'))).toBe(true);
    });

    await i18n.changeLanguage('hi');
    await waitFor(() => {
      expect(screen.getByText('व्यय रिपोर्ट और मिलान')).toBeInTheDocument();
    });
    await i18n.changeLanguage('mr');
    await waitFor(() => {
      expect(screen.getByText('खर्च अहवाल आणि जुळवणी')).toBeInTheDocument();
    });
  });

  it('calls onError when report API fails', async () => {
    const onError = vi.fn();
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input.toString();
      if (url.endsWith('/api/auth/me') || url.endsWith('/api/organizations')) {
        return new Response(JSON.stringify([{ id: orgId, name: 'Test Org', currentRole: 'OWNER' }]), { status: 200 });
      }
      return new Response(JSON.stringify({ message: 'Report query failed' }), { status: 500 });
    });

    renderView(onError);
    await waitFor(() => {
      expect(onError).toHaveBeenCalledWith('Report query failed');
    });
  });
});
