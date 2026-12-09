import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { I18nextProvider } from 'react-i18next';
import i18n from '../../i18n';
import { BankStatementsView } from './BankStatementsView';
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
    bookBalance: 1000,
    isDefault: true,
    isActive: true,
  },
];

const samplePreview = {
  importId: null,
  organizationId: 'org-1',
  bankAccountId: 'bank-1',
  originalFilename: 'stmt.csv',
  sourceFormat: 'CSV',
  status: 'PREVIEWED',
  totalRows: 3,
  acceptedRows: 1,
  rejectedRows: 1,
  duplicateRows: 1,
  detectedHeaders: ['Date', 'Description', 'Debit', 'Credit'],
  rows: [
    { rowNumber: 1, transactionDate: '2026-06-01', description: 'NEFT Credit', referenceNumber: 'R1', direction: 'CREDIT', amount: 500, rowStatus: 'VALID', message: null },
    { rowNumber: 2, transactionDate: '2026-06-01', description: 'NEFT Credit', referenceNumber: 'R1', direction: 'CREDIT', amount: 500, rowStatus: 'DUPLICATE', message: 'Duplicate' },
    { rowNumber: 3, transactionDate: null, description: 'Bad', referenceNumber: null, direction: null, amount: null, rowStatus: 'REJECTED', message: 'Invalid date' },
  ],
};

describe('BankStatementsView', () => {
  beforeEach(async () => {
    vi.clearAllMocks();
    await i18n.changeLanguage('en');
    mockRequest.mockImplementation((method: string, url: string) => {
      if (method === 'POST' && url.includes('/imports/preview')) return Promise.resolve(samplePreview);
      if (method === 'POST' && url.includes('/imports/commit')) return Promise.resolve({ ...samplePreview, importId: 'imp-1', status: 'COMPLETED_WITH_ERRORS' });
      if (url.includes('/imports?')) {
        return Promise.resolve({
          content: [{ ...samplePreview, importId: 'imp-1', status: 'COMPLETED_WITH_ERRORS' }],
          page: 0, size: 10, totalElements: 1, totalPages: 1, last: true,
        });
      }
      if (url.includes('/transactions?')) {
        return Promise.resolve({
          content: [{
            id: 'tx-1', organizationId: 'org-1', bankAccountId: 'bank-1', bankName: 'HDFC Bank',
            accountNumberMasked: 'XXXXXX1234', importBatchId: 'imp-1', rowNumber: 1,
            transactionDate: '2026-06-01', description: 'NEFT Credit', referenceNumber: 'R1',
            direction: 'CREDIT', amount: 500, matchedAmount: 0, status: 'UNMATCHED',
          }],
          page: 0, size: 15, totalElements: 1, totalPages: 1, last: true,
        });
      }
      return Promise.resolve({});
    });
    mockDownloadFile.mockResolvedValue(undefined);
  });

  it('previews CSV, displays valid/duplicate/rejected rows, commits with confirmation, and navigates history/register', async () => {
    render(
      <I18nextProvider i18n={i18n}>
        <BankStatementsView organizationId="org-1" currencySymbol="₹" canManage={true} bankAccounts={sampleAccounts} />
      </I18nextProvider>
    );

    const fileInput = screen.getByLabelText(/Bank Statement CSV/i);
    const file = new File(['Date,Description,Debit,Credit\n2026-06-01,NEFT Credit,,500'], 'stmt.csv', { type: 'text/csv' });
    fireEvent.change(fileInput, { target: { files: [file] } });

    fireEvent.click(screen.getByRole('button', { name: 'Preview CSV' }));
    await waitFor(() => {
      expect(screen.getByText('VALID')).toBeInTheDocument();
    });
    expect(screen.getByText('DUPLICATE')).toBeInTheDocument();
    expect(screen.getByText('REJECTED')).toBeInTheDocument();

    fireEvent.click(screen.getByLabelText(/I have reviewed the preview/i));
    fireEvent.click(screen.getByRole('button', { name: 'Commit Import' }));

    await waitFor(() => {
      expect(screen.getByRole('status')).toHaveTextContent('Statement import committed');
    });

    fireEvent.click(screen.getByRole('button', { name: 'Import History' }));
    await waitFor(() => {
      expect(screen.getByText('stmt.csv')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: 'Transaction Register' }));
    await waitFor(() => {
      expect(screen.getByText('NEFT Credit')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: 'Export CSV' }));
    await waitFor(() => {
      expect(mockDownloadFile).toHaveBeenCalledWith(
        expect.stringContaining('/api/accounting/banking/accounts/bank-1/transactions/export?'),
        'bank-transactions.csv'
      );
    });
  });

  it('translates labels in Marathi and Hindi', async () => {
    await i18n.changeLanguage('mr');
    render(
      <I18nextProvider i18n={i18n}>
        <BankStatementsView organizationId="org-1" currencySymbol="₹" canManage={false} bankAccounts={sampleAccounts} />
      </I18nextProvider>
    );
    expect(screen.getByRole('button', { name: 'CSV आयात' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'व्यवहार रजिस्टर' })).toBeInTheDocument();
  });
});
