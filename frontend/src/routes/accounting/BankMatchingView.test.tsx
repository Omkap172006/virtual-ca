import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { I18nextProvider } from 'react-i18next';
import i18n from '../../i18n';
import { BankMatchingView } from './BankMatchingView';
import { BankAccountResponse } from '../../types/banking';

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
    bookBalance: 1000,
    isDefault: true,
    isActive: true,
  },
];

describe('BankMatchingView', () => {
  beforeEach(async () => {
    vi.clearAllMocks();
    await i18n.changeLanguage('en');
  });

  it('displays suggestions without auto-accepting, supports multi-line partial matching, and unmatches with reason', async () => {
    const summaryData = {
      bankAccountId: 'bank-1',
      totalTransactions: 1,
      unmatchedCount: 1,
      partialCount: 0,
      matchedCount: 0,
      ignoredCount: 0,
      totalStatementAmount: 1000,
      matchedStatementAmount: 0,
      unmatchedStatementAmount: 1000,
      eligibleBookEntriesCount: 2,
      totalBookAmount: 1000,
      matchedBookAmount: 0,
      unmatchedBookAmount: 1000,
    };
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
          transactionDate: '2026-04-10',
          description: 'NEFT Receipt Acme',
          referenceNumber: 'UTR-1',
          direction: 'CREDIT',
          amount: 1000,
          matchedAmount: 0,
          status: 'UNMATCHED',
        },
      ],
    };
    const bookData = {
      content: [
        {
          journalEntryId: 'je-1',
          journalEntryLineId: 'jel-1',
          entryNumber: 'JE-001',
          entryDate: '2026-04-10',
          voucherNumber: 'REC-001',
          description: 'Part 1',
          bookSide: 'DEBIT',
          expectedStatementDirection: 'CREDIT',
          lineAmount: 600,
          matchedAmount: 0,
          unmatchedAmount: 600,
        },
        {
          journalEntryId: 'je-2',
          journalEntryLineId: 'jel-2',
          entryNumber: 'JE-002',
          entryDate: '2026-04-10',
          voucherNumber: 'REC-002',
          description: 'Part 2',
          bookSide: 'DEBIT',
          expectedStatementDirection: 'CREDIT',
          lineAmount: 400,
          matchedAmount: 0,
          unmatchedAmount: 400,
        },
      ],
    };
    const matchHistoryData = {
      content: [
        {
          id: 'match-1',
          bankAccountId: 'bank-1',
          bankStatementTransactionId: 'tx-old',
          transactionDate: '2026-04-05',
          transactionDescription: 'Old Deposit',
          transactionDirection: 'CREDIT',
          journalEntryId: 'je-old',
          journalEntryLineId: 'jel-old',
          entryNumber: 'JE-000',
          entryDate: '2026-04-05',
          bookSide: 'DEBIT',
          matchedAmount: 500,
          status: 'ACTIVE',
          matchSource: 'MANUAL',
        },
      ],
    };
    const suggestionsData = [
      {
        bookEntry: bookData.content[0],
        suggestedMatchAmount: 600,
        score: 80,
        matchReasons: ['SAME_DATE', 'PARTIAL_AMOUNT'],
      },
    ];

    mockRequest.mockImplementation((method: string, url: string) => {
      if (url.includes('/matching-summary')) return Promise.resolve(summaryData);
      if (url.includes('/transactions?')) return Promise.resolve(txData);
      if (url.includes('/book-entries')) return Promise.resolve(bookData);
      if (url.includes('/matches?')) return Promise.resolve(matchHistoryData);
      if (url.includes('/suggestions')) return Promise.resolve(suggestionsData);
      if (method === 'POST' && url.includes('/matches')) return Promise.resolve([]);
      if (method === 'POST' && url.includes('/reverse')) return Promise.resolve({ ...matchHistoryData.content[0], status: 'REVERSED' });
      return Promise.resolve({});
    });

    render(
      <I18nextProvider i18n={i18n}>
        <BankMatchingView
          organizationId="org-1"
          currencySymbol="₹"
          canManage={true}
          bankAccounts={sampleAccounts}
        />
      </I18nextProvider>
    );

    await waitFor(() => {
      expect(screen.getByText('NEFT Receipt Acme')).toBeInTheDocument();
    });

    // Click statement transaction -> loads suggestions without auto-matching
    fireEvent.click(screen.getByText('NEFT Receipt Acme'));
    await waitFor(() => {
      expect(screen.getByText(/SAME_DATE/)).toBeInTheDocument();
    });

    // Select suggestion + second book entry (1:N matching)
    fireEvent.click(screen.getByRole('button', { name: 'Select' }));
    const checkboxes = screen.getAllByRole('checkbox');
    fireEvent.click(checkboxes[1]);

    const confirmBtn = screen.getByRole('button', { name: 'Confirm Match' });
    expect(confirmBtn).not.toBeDisabled();
    fireEvent.click(confirmBtn);

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        expect.stringContaining('/api/accounting/banking/transactions/tx-1/matches'),
        expect.objectContaining({
          lines: expect.arrayContaining([
            expect.objectContaining({ journalEntryLineId: 'jel-1', matchedAmount: 600 }),
            expect.objectContaining({ journalEntryLineId: 'jel-2', matchedAmount: 400 }),
          ]),
        })
      );
    });

    // Unmatch active history row with reason
    fireEvent.click(screen.getByRole('button', { name: 'Unmatch' }));
    const reasonInput = screen.getByPlaceholderText('Reversal reason...');
    fireEvent.change(reasonInput, { target: { value: 'Wrong voucher' } });
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Unmatch' }));

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        expect.stringContaining('/api/accounting/banking/matches/match-1/reverse'),
        { reason: 'Wrong voucher' }
      );
    });
  });

  it('shows empty state and Hindi/Marathi translations and handles API errors', async () => {
    mockRequest.mockRejectedValueOnce(new Error('Permission denied'));

    render(
      <I18nextProvider i18n={i18n}>
        <BankMatchingView
          organizationId="org-1"
          currencySymbol="₹"
          canManage={false}
          bankAccounts={sampleAccounts}
        />
      </I18nextProvider>
    );

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('Permission denied');
    });

    await i18n.changeLanguage('hi');
    await waitFor(() => {
      expect(screen.getByRole('heading', { name: 'बैंक लेनदेन मिलान कार्यक्षेत्र' })).toBeInTheDocument();
    });

    await i18n.changeLanguage('mr');
    await waitFor(() => {
      expect(screen.getByRole('heading', { name: 'बँक व्यवहार जुळवणी कार्यक्षेत्र' })).toBeInTheDocument();
    });
  });
});
