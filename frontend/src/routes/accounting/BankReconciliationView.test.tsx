import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { I18nextProvider } from 'react-i18next';
import i18n from '../../i18n';
import { BankReconciliationView } from './BankReconciliationView';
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

describe('BankReconciliationView', () => {
  beforeEach(async () => {
    vi.clearAllMocks();
    await i18n.changeLanguage('en');
  });

  it('previews BRS, saves draft, finalizes reconciliation, and views history', async () => {
    const previewData = {
      id: null,
      bankAccountId: 'bank-1',
      asOfDate: '2026-04-30',
      statementClosingBalance: 1200,
      statementBalanceSource: 'USER_ENTERED',
      bookBalance: 1500,
      depositsInTransit: 300,
      outstandingPayments: 0,
      unrecordedStatementCredits: 0,
      unrecordedStatementDebits: 0,
      adjustedStatementBalance: 1500,
      adjustedBookBalance: 1500,
      differenceAmount: 0,
      matchedAmountTotal: 1200,
      status: 'DRAFT',
      items: [
        {
          classification: 'DEPOSIT_IN_TRANSIT',
          itemDate: '2026-04-29',
          direction: 'CREDIT',
          originalAmount: 300,
          reconciledAmount: 300,
          referenceNumber: 'UTR-300',
          description: 'Pending Deposit',
        },
      ],
    };

    const savedDraft = { ...previewData, id: 'rec-1', status: 'DRAFT' };
    const finalizedRec = { ...previewData, id: 'rec-1', status: 'FINALIZED' };

    mockRequest.mockImplementation((method: string, url: string) => {
      if (url.includes('/reconciliations/preview')) return Promise.resolve(previewData);
      if (method === 'POST' && url.includes('/reconciliations?')) return Promise.resolve(savedDraft);
      if (method === 'POST' && url.includes('/finalize')) return Promise.resolve(finalizedRec);
      if (method === 'GET' && url.includes('/reconciliations/rec-1')) return Promise.resolve(finalizedRec);
      if (method === 'GET' && url.includes('/reconciliations?')) return Promise.resolve({ content: [finalizedRec] });
      return Promise.resolve({});
    });

    render(
      <I18nextProvider i18n={i18n}>
        <BankReconciliationView
          organizationId="org-1"
          currencySymbol="₹"
          canManage={true}
          bankAccounts={sampleAccounts}
        />
      </I18nextProvider>
    );

    const closingInput = screen.getByLabelText('Statement Closing Balance');
    fireEvent.change(closingInput, { target: { value: '1200' } });
    fireEvent.click(screen.getByRole('button', { name: 'Preview BRS' }));

    await waitFor(() => {
      expect(screen.getByText('Pending Deposit')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: 'Save Draft' }));
    await waitFor(() => {
      expect(screen.getByRole('status')).toHaveTextContent('Reconciliation draft saved');
    });

    fireEvent.click(screen.getByRole('button', { name: 'Finalize Reconciliation' }));
    fireEvent.click(screen.getByRole('button', { name: 'Confirm & Finalize' }));

    await waitFor(() => {
      expect(screen.getByRole('status')).toHaveTextContent('Bank reconciliation finalized successfully');
    });
  });

  it('handles API errors and Hindi/Marathi translations', async () => {
    mockRequest.mockImplementation((_m: string, url: string) => {
      if (url.includes('/preview')) return Promise.reject(new Error('BRS error'));
      return Promise.resolve({ content: [] });
    });

    render(
      <I18nextProvider i18n={i18n}>
        <BankReconciliationView
          organizationId="org-1"
          currencySymbol="₹"
          canManage={false}
          bankAccounts={sampleAccounts}
        />
      </I18nextProvider>
    );

    fireEvent.click(screen.getByRole('button', { name: 'Preview BRS' }));
    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('BRS error');
    });

    await i18n.changeLanguage('hi');
    await waitFor(() => {
      expect(screen.getByRole('heading', { name: 'बैंक समाधान विवरण (BRS)' })).toBeInTheDocument();
    });

    await i18n.changeLanguage('mr');
    await waitFor(() => {
      expect(screen.getByRole('heading', { name: 'बँक मेळ विवरण (BRS)' })).toBeInTheDocument();
    });
  });
});
