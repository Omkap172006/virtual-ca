import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { I18nextProvider } from 'react-i18next';
import i18n from '../../i18n';
import { BankAccountsView } from './BankAccountsView';
import { ChartOfAccount } from '../../types/accounting';

const mockRequest = vi.fn();

vi.mock('../../hooks/useApi', () => ({
  useApi: () => ({
    request: mockRequest,
  }),
}));

const sampleCoa: ChartOfAccount[] = [
  {
    id: 'coa-bank-1',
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
];

const sampleBanks = [
  {
    id: 'bank-1',
    organizationId: 'org-1',
    ledgerAccountId: 'coa-bank-1',
    ledgerAccountCode: '1020',
    ledgerAccountName: 'HDFC Current',
    accountHolderName: 'Acme Pvt Ltd',
    bankName: 'HDFC Bank',
    branchName: 'Fort',
    accountNumberLast4: '5678',
    accountNumberMasked: 'XXXXXXXXXX5678',
    ifscCode: 'HDFC0001234',
    accountType: 'CURRENT',
    currency: 'INR',
    openingBalance: 1000,
    bookBalance: 1500,
    isDefault: true,
    isActive: true,
  },
];

describe('BankAccountsView', () => {
  beforeEach(async () => {
    vi.clearAllMocks();
    await i18n.changeLanguage('en');
    mockRequest.mockImplementation((method: string, url: string) => {
      if (method === 'GET' && url.includes('/api/accounting/banking/accounts')) {
        return Promise.resolve(sampleBanks);
      }
      if (method === 'POST' && url.includes('/api/accounting/banking/accounts')) {
        return Promise.resolve(sampleBanks[0]);
      }
      return Promise.resolve({});
    });
  });

  it('renders bank accounts with masked number, IFSC, book balance, and allows OWNER/ADMIN creation', async () => {
    render(
      <I18nextProvider i18n={i18n}>
        <BankAccountsView
          organizationId="org-1"
          currencySymbol="₹"
          canManage={true}
          accounts={sampleCoa}
        />
      </I18nextProvider>
    );

    await waitFor(() => {
      expect(screen.getByText('HDFC Bank')).toBeInTheDocument();
    });
    expect(screen.getByText(/XXXXXXXXXX5678/)).toBeInTheDocument();
    expect(screen.getByText('HDFC0001234')).toBeInTheDocument();
    expect(screen.getByText('₹1,500.00')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /\+ Add Bank Account/i }));
    fireEvent.change(screen.getByLabelText(/Bank Name/i), { target: { value: 'ICICI Bank' } });
    fireEvent.change(screen.getByLabelText(/Account Holder Name/i), { target: { value: 'Acme Pvt Ltd' } });
    fireEvent.change(screen.getByLabelText(/Account Number/i), { target: { value: '1234567890' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save Bank Account' }));

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/accounting/banking/accounts?organizationId=org-1',
        expect.objectContaining({
          ledgerAccountId: 'coa-bank-1',
          bankName: 'ICICI Bank',
          accountNumber: '1234567890',
        })
      );
    });
  });

  it('enforces MEMBER read-only UI and translates in Marathi', async () => {
    await i18n.changeLanguage('mr');
    render(
      <I18nextProvider i18n={i18n}>
        <BankAccountsView
          organizationId="org-1"
          currencySymbol="₹"
          canManage={false}
          accounts={sampleCoa}
        />
      </I18nextProvider>
    );

    await waitFor(() => {
      expect(screen.getByText('HDFC Bank')).toBeInTheDocument();
    });
    expect(screen.getByRole('heading', { name: 'बँक खाती' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /\+ बँक खाते जोडा/i })).not.toBeInTheDocument();
  });
});
