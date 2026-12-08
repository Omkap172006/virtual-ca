import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { I18nextProvider } from 'react-i18next';
import i18n from '../../i18n';
import { ArApSettlementView } from './ArApSettlementView';

const mockRequest = vi.fn();

vi.mock('../../hooks/useApi', () => ({
  useApi: () => ({
    request: mockRequest,
  }),
}));

const sampleCustomers = [
  { id: 'cust-1', organizationId: 'org-1', customerCode: 'C-1', name: 'Alpha Traders', isActive: true },
];
const sampleSuppliers = [
  { id: 'supp-1', organizationId: 'org-1', supplierCode: 'S-1', name: 'Micro Parts', isActive: true },
];

const sampleSummary = {
  organizationId: 'org-1',
  partyType: 'CUSTOMER',
  partyId: 'cust-1',
  partyName: 'Alpha Traders',
  openingBalance: 0,
  totalOpenTargetOutstanding: 1000,
  totalUnallocatedAdvances: 600,
  totalAvailableCreditNotes: 0,
  netOpenBalance: 400,
  openTargetCount: 1,
};

const sampleSources = [
  {
    sourceId: 'src-1',
    sourceType: 'VOUCHER',
    documentOrVoucherNumber: 'RV-100',
    sourceDate: '2026-06-15',
    partyType: 'CUSTOMER',
    partyId: 'cust-1',
    totalAmount: 1000,
    allocatedAmount: 400,
    availableAmount: 600,
  },
];

const sampleTargets = [
  {
    documentId: 'tgt-1',
    documentType: 'SALES_INVOICE',
    documentNumber: 'INV-100',
    documentDate: '2026-06-01',
    dueDate: '2026-06-10',
    partyType: 'CUSTOMER',
    partyId: 'cust-1',
    partyName: 'Alpha Traders',
    reverseCharge: false,
    authoritativePartyAmount: 1000,
    paidAmount: 0,
    outstandingAmount: 1000,
    settlementStatus: 'UNPAID',
  },
];

const sampleAllocations = {
  content: [
    {
      id: 'alloc-1',
      organizationId: 'org-1',
      partyType: 'CUSTOMER',
      customerId: 'cust-1',
      supplierId: null,
      sourceType: 'VOUCHER',
      sourceVoucherId: 'src-1',
      sourceGstDocumentId: null,
      targetGstDocumentId: 'tgt-1',
      allocatedAmount: 400,
      allocationDate: '2026-06-16',
      status: 'ACTIVE',
      reversalReason: null,
    },
  ],
  page: 0,
  size: 10,
  totalElements: 1,
  totalPages: 1,
  last: true,
};

describe('ArApSettlementView', () => {
  beforeEach(async () => {
    vi.clearAllMocks();
    await i18n.changeLanguage('en');
    mockRequest.mockImplementation((method: string, url: string) => {
      if (method === 'POST' && url.includes('/allocations/') && url.includes('/reverse')) {
        return Promise.resolve({ ...sampleAllocations.content[0], status: 'REVERSED', reversalReason: 'Test reverse' });
      }
      if (method === 'POST' && url.includes('/allocations')) {
        return Promise.resolve({ ...sampleAllocations.content[0], allocatedAmount: 600 });
      }
      if (url.includes('/party-summary')) return Promise.resolve(sampleSummary);
      if (url.includes('/available-sources')) return Promise.resolve(sampleSources);
      if (url.includes('/open-targets')) return Promise.resolve(sampleTargets);
      if (url.includes('/allocations')) return Promise.resolve(sampleAllocations);
      return Promise.resolve({});
    });
  });

  it('allows OWNER/ADMIN to allocate and reverse allocations', async () => {
    render(
      <I18nextProvider i18n={i18n}>
        <ArApSettlementView
          organizationId="org-1"
          currencySymbol="₹"
          canManage={true}
          customers={sampleCustomers}
          suppliers={sampleSuppliers}
        />
      </I18nextProvider>
    );

    await waitFor(() => {
      expect(screen.getByText('RV-100')).toBeInTheDocument();
    });
    expect(screen.getByText('INV-100')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Use' }));
    fireEvent.click(screen.getByRole('button', { name: 'Settle' }));
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Allocation' }));

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/accounting/ar-ap/allocations?organizationId=org-1',
        expect.objectContaining({
          partyType: 'CUSTOMER',
          partyId: 'cust-1',
          sourceType: 'VOUCHER',
          sourceId: 'src-1',
          targetDocumentId: 'tgt-1',
          allocatedAmount: 600,
        })
      );
    });

    fireEvent.click(screen.getByRole('button', { name: 'Reverse' }));
    fireEvent.change(screen.getByLabelText(/Reversal Reason/i), { target: { value: 'Wrong invoice' } });
    fireEvent.click(screen.getByRole('button', { name: 'Reverse Allocation' }));

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/accounting/ar-ap/allocations/alloc-1/reverse?organizationId=org-1',
        expect.objectContaining({ reason: 'Wrong invoice' })
      );
    });
  });

  it('enforces read-only UI for MEMBER and translates in Marathi', async () => {
    await i18n.changeLanguage('mr');
    render(
      <I18nextProvider i18n={i18n}>
        <ArApSettlementView
          organizationId="org-1"
          currencySymbol="₹"
          canManage={false}
          customers={sampleCustomers}
          suppliers={sampleSuppliers}
        />
      </I18nextProvider>
    );

    await waitFor(() => {
      expect(screen.getByText('RV-100')).toBeInTheDocument();
    });
    expect(screen.getByText('AR/AP समायोजन आणि आगाऊ व्यवस्थापन')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Confirm Allocation' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Reverse' })).not.toBeInTheDocument();
  });
});
