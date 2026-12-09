import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { I18nextProvider } from 'react-i18next';
import i18n from '../../i18n';
import { BankingReportsView } from './BankingReportsView';
import { BankAccountResponse } from '../../types/banking';

const mockRequest = vi.fn();
const mockDownloadFile = vi.fn();

vi.mock('../../hooks/useApi', () => ({
  useApi: () => ({
    request: mockRequest,
    downloadFile: mockDownloadFile,
  }),
}));

const sampleAccounts: BankAccountResponse[] = [
  {
    id: 'bank-1',
    organizationId: 'org-1',
    ledgerAccountId: 'coa-1',
    ledgerAccountCode: '1020',
    ledgerAccountName: 'HDFC Current',
    accountHolderName: 'Acme',
    bankName: 'HDFC Bank',
    accountNumberLast4: '1234',
    accountNumberMasked: 'XXXXXX1234',
    accountType: 'CURRENT',
    currency: 'INR',
    openingBalance: 1000,
    bookBalance: 1500,
    isDefault: true,
    isActive: true,
  },
];

describe('BankingReportsView', () => {
  beforeEach(async () => {
    vi.clearAllMocks();
    await i18n.changeLanguage('en');
  });

  it('loads activity, transactions, reconciliations, adjustments and triggers exports', async () => {
    mockRequest.mockImplementation((_m: string, url: string) => {
      if (url.includes('/reports/activity')) {
        return Promise.resolve({
          bankAccountId: 'bank-1',
          bankName: 'HDFC Bank',
          accountNumberMasked: 'XXXXXX1234',
          ledgerAccountId: 'coa-1',
          fromDate: '2026-04-01',
          toDate: '2026-04-30',
          openingBookBalance: 1000,
          bookDebits: 500,
          bookCredits: 0,
          closingBookBalance: 1500,
          statementTransactionCount: 1,
          statementCredits: 500,
          statementDebits: 0,
          matchedStatementAmount: 500,
          unmatchedStatementAmount: 0,
        });
      }
      if (url.includes('/reports/transactions')) {
        return Promise.resolve({
          content: [
            {
              id: 'tx-1',
              transactionDate: '2026-04-10',
              direction: 'CREDIT',
              description: 'NEFT Acme',
              amount: 500,
              matchedAmount: 500,
              status: 'MATCHED',
            },
          ],
          totalPages: 1,
        });
      }
      if (url.includes('/reconciliations/reports/history')) {
        return Promise.resolve({
          content: [
            {
              id: 'rec-1',
              asOfDate: '2026-04-30',
              statementClosingBalance: 1500,
              bookBalance: 1500,
              differenceAmount: 0,
              status: 'FINALIZED',
              items: [],
            },
          ],
          totalPages: 1,
        });
      }
      if (url.includes('/reports/adjustments')) {
        return Promise.resolve({
          content: [
            {
              id: 'adj-1',
              transactionDate: '2026-04-20',
              voucherNumber: 'ADJ-001',
              category: 'BANK_CHARGE',
              counterpartAccountName: 'Bank Charges',
              amount: 50,
              status: 'POSTED',
            },
          ],
          totalPages: 1,
        });
      }
      return Promise.resolve({});
    });

    render(
      <I18nextProvider i18n={i18n}>
        <BankingReportsView
          organizationId="org-1"
          currencySymbol="₹"
          bankAccounts={sampleAccounts}
        />
      </I18nextProvider>
    );

    await waitFor(() => {
      expect(screen.getByText('Opening Book Balance')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: 'PDF' }));
    expect(mockDownloadFile).toHaveBeenCalledWith(
      expect.stringContaining('/reports/activity/export'),
      'bank_activity.pdf'
    );

    fireEvent.click(screen.getByRole('button', { name: 'Transaction Register' }));
    await waitFor(() => {
      expect(screen.getByText('NEFT Acme')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: 'Reconciliation Reports' }));
    await waitFor(() => {
      expect(screen.getByText('FINALIZED')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: 'Adjustment Reports' }));
    await waitFor(() => {
      expect(screen.getByText('ADJ-001')).toBeInTheDocument();
    });
  });

  it('handles API errors and Hindi/Marathi translations', async () => {
    mockRequest.mockRejectedValueOnce(new Error('Report error'));

    render(
      <I18nextProvider i18n={i18n}>
        <BankingReportsView
          organizationId="org-1"
          currencySymbol="₹"
          bankAccounts={sampleAccounts}
        />
      </I18nextProvider>
    );

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('Report error');
    });

    await i18n.changeLanguage('hi');
    await waitFor(() => {
      expect(screen.getByRole('heading', { name: 'बैंकिंग रिपोर्ट और निर्यात' })).toBeInTheDocument();
    });

    await i18n.changeLanguage('mr');
    await waitFor(() => {
      expect(screen.getByRole('heading', { name: 'बँकिंग अहवाल आणि निर्यात' })).toBeInTheDocument();
    });
  });
});
