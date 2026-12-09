import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { I18nextProvider } from 'react-i18next';
import i18n from '../../i18n';
import { BankAdjustmentsView } from './BankAdjustmentsView';
import { BankAccountResponse } from '../../types/banking';
import { ChartOfAccount } from '../../types/accounting';

const mockRequest = vi.fn();

vi.mock('../../hooks/useApi', () => ({
  useApi: () => ({
    request: mockRequest,
  }),
}));

const sampleAccounts: BankAccountResponse[] = [
  {
    id: 'bank-1',
    organizationId: 'org-1',
    ledgerAccountId: 'coa-bank',
    ledgerAccountCode: '1020',
    ledgerAccountName: 'HDFC Current',
    accountHolderName: 'Acme',
    bankName: 'HDFC Bank',
    accountNumberLast4: '1234',
    accountNumberMasked: 'XXXXXX1234',
    accountType: 'CURRENT',
    currency: 'INR',
    openingBalance: 1000,
    bookBalance: 1000,
    isDefault: true,
    isActive: true,
  },
];

const sampleCoa: ChartOfAccount[] = [
  {
    id: 'coa-bank',
    organizationId: 'org-1',
    accountCode: '1020',
    accountName: 'HDFC Current',
    accountType: 'ASSET',
    accountSubtype: 'BANK',
    normalBalance: 'DEBIT',
    openingBalance: 1000,
    currentBalance: 1000,
    isActive: true,
    isSystemAccount: false,
  },
  {
    id: 'coa-exp',
    organizationId: 'org-1',
    accountCode: '5010',
    accountName: 'Bank Charges',
    accountType: 'EXPENSE',
    normalBalance: 'DEBIT',
    openingBalance: 0,
    currentBalance: 0,
    isActive: true,
    isSystemAccount: false,
  },
];

describe('BankAdjustmentsView', () => {
  beforeEach(async () => {
    vi.clearAllMocks();
    await i18n.changeLanguage('en');
  });

  it('previews and posts statement adjustment, and reverses posted adjustment with reason', async () => {
    const txData = {
      content: [
        {
          id: 'tx-1',
          organizationId: 'org-1',
          bankAccountId: 'bank-1',
          bankName: 'HDFC Bank',
          accountNumberMasked: 'XXXXXX1234',
          importBatchId: 'imp-1',
          rowNumber: 1,
          transactionDate: '2026-04-20',
          description: 'Bank SMS Fee',
          direction: 'DEBIT',
          amount: 50,
          matchedAmount: 0,
          status: 'UNMATCHED',
        },
      ],
    };
    const previewData = {
      bankAccountId: 'bank-1',
      bankStatementTransactionId: 'tx-1',
      transactionDate: '2026-04-20',
      category: 'BANK_CHARGE',
      direction: 'DEBIT',
      amount: 50,
      remainingEligibleAmount: 50,
      narration: 'Bank SMS Fee',
      lines: [
        { accountId: 'coa-exp', accountCode: '5010', accountName: 'Bank Charges', debitAmount: 50, creditAmount: 0 },
        { accountId: 'coa-bank', accountCode: '1020', accountName: 'HDFC Current', debitAmount: 0, creditAmount: 50 },
      ],
    };
    const historyData = {
      content: [
        {
          id: 'adj-1',
          bankAccountId: 'bank-1',
          voucherId: 'v-1',
          voucherNumber: 'ADJ-001',
          journalEntryId: 'je-1',
          category: 'BANK_CHARGE',
          direction: 'DEBIT',
          counterpartAccountId: 'coa-exp',
          counterpartAccountCode: '5010',
          counterpartAccountName: 'Bank Charges',
          transactionDate: '2026-04-20',
          amount: 50,
          narration: 'Bank SMS Fee',
          status: 'POSTED',
        },
      ],
    };

    mockRequest.mockImplementation((method: string, url: string) => {
      if (url.includes('/transactions?')) return Promise.resolve(txData);
      if (url.includes('/adjustments?')) return Promise.resolve(historyData);
      if (url.includes('/adjustment-preview')) return Promise.resolve(previewData);
      if (method === 'POST' && url.includes('/adjustments')) return Promise.resolve(historyData.content[0]);
      if (method === 'POST' && url.includes('/reverse')) return Promise.resolve({ ...historyData.content[0], status: 'REVERSED' });
      return Promise.resolve({});
    });

    render(
      <I18nextProvider i18n={i18n}>
        <BankAdjustmentsView
          organizationId="org-1"
          currencySymbol="₹"
          canManage={true}
          bankAccounts={sampleAccounts}
          accounts={sampleCoa}
        />
      </I18nextProvider>
    );

    await waitFor(() => {
      expect(screen.getByText('Bank SMS Fee')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByText('Bank SMS Fee'));
    fireEvent.change(screen.getByLabelText('Counterpart Ledger Account'), { target: { value: 'coa-exp' } });
    fireEvent.click(screen.getByRole('button', { name: 'Preview Entry' }));

    await waitFor(() => {
      expect(screen.getByText('Proposed Double-Entry Voucher')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: 'Confirm & Post Adjustment' }));
    await waitFor(() => {
      expect(screen.getByRole('status')).toHaveTextContent('Bank adjustment posted to voucher and general ledger.');
    });

    // Reverse existing adjustment
    fireEvent.click(screen.getByRole('button', { name: 'Reverse' }));
    fireEvent.change(screen.getByPlaceholderText('Reversal reason...'), { target: { value: 'Duplicate entry' } });
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Reverse' }));

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        expect.stringContaining('/api/accounting/banking/adjustments/adj-1/reverse'),
        { reason: 'Duplicate entry' }
      );
    });
  });

  it('handles API errors and Hindi/Marathi translations', async () => {
    mockRequest.mockRejectedValueOnce(new Error('Adjustment load failed'));

    render(
      <I18nextProvider i18n={i18n}>
        <BankAdjustmentsView
          organizationId="org-1"
          currencySymbol="₹"
          canManage={false}
          bankAccounts={sampleAccounts}
          accounts={sampleCoa}
        />
      </I18nextProvider>
    );

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('Adjustment load failed');
    });

    await i18n.changeLanguage('hi');
    await waitFor(() => {
      expect(screen.getByRole('heading', { name: 'बैंक-जनित लेखांकन समायोजन' })).toBeInTheDocument();
    });

    await i18n.changeLanguage('mr');
    await waitFor(() => {
      expect(screen.getByRole('heading', { name: 'बँक-जनित लेखांकन समायोजने' })).toBeInTheDocument();
    });
  });
});
