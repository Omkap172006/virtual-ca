import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { FinancialYearClosingModal } from './FinancialYearClosingModal';

const mockRequest = vi.fn();

vi.mock('../../hooks/useApi', () => ({
  useApi: () => ({ request: mockRequest }),
}));

vi.mock('../../context/AuthContext', () => ({
  useAuth: () => ({ activeOrgId: 'org-1' }),
}));

vi.mock('react-i18next', () => ({
  useTranslation: () => ({
    t: (_key: string, fallback?: string) => fallback || _key,
  }),
}));

describe('FinancialYearClosingModal', () => {
  beforeEach(() => {
    mockRequest.mockReset();
  });

  it('loads readiness and preview, distinguishes preview from posted close, and posts year-end close', async () => {
    mockRequest
      .mockResolvedValueOnce({
        financialYearId: 'fy-1',
        financialYearName: 'FY 2025-26',
        startDate: '2025-04-01',
        endDate: '2026-03-31',
        alreadyClosed: false,
        readyToClose: true,
        totalPeriods: 12,
        closedPeriods: 12,
        openPeriods: 0,
        blockerCount: 0,
        warningCount: 0,
        suggestedRetainedEarningsAccountId: 'eq-1',
        eligibleEquityAccounts: [
          { id: 'eq-1', accountCode: '3020', accountName: 'Retained Earnings', accountSubtype: 'EQUITY' },
        ],
        items: [
          {
            code: 'FY_ALL_PERIODS_CLOSED',
            title: 'All Accounting Periods Closed',
            severity: 'BLOCKER',
            status: 'PASS',
            affectedCount: 0,
            details: 'All 12 accounting period(s) are closed.',
            correctiveAction: 'None',
          },
        ],
      })
      .mockResolvedValueOnce({
        financialYearId: 'fy-1',
        financialYearName: 'FY 2025-26',
        startDate: '2025-04-01',
        endDate: '2026-03-31',
        retainedEarningsAccountId: 'eq-1',
        retainedEarningsAccountCode: '3020',
        retainedEarningsAccountName: 'Retained Earnings',
        totalIncome: 500000,
        totalExpenses: 350000,
        netProfitOrLoss: 150000,
        retainedEarningsTransferAmount: 150000,
        transferDirection: 'CREDIT',
        closingEntryRequired: true,
        totalClosingDebit: 500000,
        totalClosingCredit: 500000,
        balanced: true,
        incomeAccounts: [],
        expenseAccounts: [],
        journalLines: [
          {
            accountId: 'inc-1',
            accountCode: '4010',
            accountName: 'Sales Revenue',
            debitAmount: 500000,
            creditAmount: 0,
            description: 'Close income account 4010 - Sales Revenue',
          },
          {
            accountId: 'eq-1',
            accountCode: '3020',
            accountName: 'Retained Earnings',
            debitAmount: 0,
            creditAmount: 150000,
            description: 'Transfer net profit for FY 2025-26 to Retained Earnings',
          },
        ],
      })
      .mockResolvedValueOnce({
        financialYearId: 'fy-1',
        financialYearName: 'FY 2025-26',
        closed: true,
        closedAt: '2026-04-01T10:00:00Z',
        closedBy: 'user-1',
        retainedEarningsAccountId: 'eq-1',
        retainedEarningsAccountCode: '3020',
        retainedEarningsAccountName: 'Retained Earnings',
        closingJournalEntryId: 'je-99',
        closingJournalEntryNumber: 'JE-2026-0099',
        closingEntryPosted: true,
        totalIncome: 500000,
        totalExpense: 350000,
        netProfitOrLoss: 150000,
      });

    const onClose = vi.fn();
    const onClosedSuccess = vi.fn().mockResolvedValue(undefined);

    render(
      <FinancialYearClosingModal
        financialYear={{
          id: 'fy-1',
          organizationId: 'org-1',
          yearName: 'FY 2025-26',
          startDate: '2025-04-01',
          endDate: '2026-03-31',
          isClosed: false,
        }}
        onClose={onClose}
        onClosedSuccess={onClosedSuccess}
      />
    );

    await waitFor(() => {
      expect(screen.getByText('Ready for Year-End Close')).toBeTruthy();
      expect(screen.getByText(/Preview Only — Not Yet Posted/i)).toBeTruthy();
    });

    await waitFor(() => {
      expect(screen.getAllByText(/4010 - Sales Revenue/).length).toBeGreaterThan(0);
    });

    fireEvent.click(screen.getByRole('checkbox'));
    fireEvent.click(screen.getByRole('button', { name: /Post Closing Journal & Close Year/i }));

    await waitFor(() => {
      expect(screen.getByText(/JE-2026-0099/)).toBeTruthy();
      expect(screen.getByText(/POSTED & LOCKED/i)).toBeTruthy();
    });
    expect(onClosedSuccess).toHaveBeenCalledTimes(1);
  });

  it('displays readiness blockers and keeps close button disabled', async () => {
    mockRequest
      .mockResolvedValueOnce({
        financialYearId: 'fy-1',
        financialYearName: 'FY 2025-26',
        startDate: '2025-04-01',
        endDate: '2026-03-31',
        alreadyClosed: false,
        readyToClose: false,
        totalPeriods: 12,
        closedPeriods: 11,
        openPeriods: 1,
        blockerCount: 1,
        warningCount: 0,
        suggestedRetainedEarningsAccountId: 'eq-1',
        eligibleEquityAccounts: [
          { id: 'eq-1', accountCode: '3020', accountName: 'Retained Earnings', accountSubtype: 'EQUITY' },
        ],
        items: [
          {
            code: 'FY_ALL_PERIODS_CLOSED',
            title: 'All Accounting Periods Closed',
            severity: 'BLOCKER',
            status: 'FAIL',
            affectedCount: 1,
            details: '1 period(s) still open: March 2026',
            correctiveAction: 'Close all open accounting periods using Stage 16C period-close controls.',
          },
        ],
      })
      .mockResolvedValueOnce({
        financialYearId: 'fy-1',
        financialYearName: 'FY 2025-26',
        startDate: '2025-04-01',
        endDate: '2026-03-31',
        retainedEarningsAccountId: 'eq-1',
        retainedEarningsAccountCode: '3020',
        retainedEarningsAccountName: 'Retained Earnings',
        totalIncome: 0,
        totalExpenses: 0,
        netProfitOrLoss: 0,
        retainedEarningsTransferAmount: 0,
        transferDirection: 'NONE',
        closingEntryRequired: false,
        totalClosingDebit: 0,
        totalClosingCredit: 0,
        balanced: true,
        incomeAccounts: [],
        expenseAccounts: [],
        journalLines: [],
      });

    render(
      <FinancialYearClosingModal
        financialYear={{
          id: 'fy-1',
          organizationId: 'org-1',
          yearName: 'FY 2025-26',
          startDate: '2025-04-01',
          endDate: '2026-03-31',
          isClosed: false,
        }}
        onClose={vi.fn()}
        onClosedSuccess={vi.fn()}
      />
    );

    await waitFor(() => {
      expect(screen.getByText(/Blocked \/ Warnings Pending/i)).toBeTruthy();
      expect(screen.getByText(/1 period\(s\) still open: March 2026/i)).toBeTruthy();
    });

    const submitBtn = screen.getByRole('button', { name: /Post Closing Journal & Close Year/i }) as HTMLButtonElement;
    expect(submitBtn.disabled).toBe(true);
  });

  it('loads executed closing summary for closed financial year and supports journal navigation', async () => {
    mockRequest.mockResolvedValueOnce({
      financialYearId: 'fy-1',
      financialYearName: 'FY 2025-26',
      closed: true,
      closedAt: '2026-04-01T10:00:00Z',
      closedBy: 'user-1',
      retainedEarningsAccountId: 'eq-1',
      retainedEarningsAccountCode: '3020',
      retainedEarningsAccountName: 'Retained Earnings',
      closingJournalEntryId: 'je-99',
      closingJournalEntryNumber: 'JE-2026-0099',
      closingEntryPosted: true,
      totalIncome: 500000,
      totalExpense: 350000,
      netProfitOrLoss: 150000,
      notes: 'Audited close',
    });

    const onClose = vi.fn();
    const onViewJournalEntry = vi.fn();

    render(
      <FinancialYearClosingModal
        financialYear={{
          id: 'fy-1',
          organizationId: 'org-1',
          yearName: 'FY 2025-26',
          startDate: '2025-04-01',
          endDate: '2026-03-31',
          isClosed: true,
        }}
        onClose={onClose}
        onClosedSuccess={vi.fn()}
        onViewJournalEntry={onViewJournalEntry}
      />
    );

    await waitFor(() => {
      expect(screen.getByText(/POSTED & LOCKED/i)).toBeTruthy();
      expect(screen.getByText(/Audited close/i)).toBeTruthy();
    });

    fireEvent.click(screen.getByRole('button', { name: /View Closing Journal/i }));
    expect(onViewJournalEntry).toHaveBeenCalledWith('je-99');
    expect(onClose).toHaveBeenCalledTimes(1);
  });
});
