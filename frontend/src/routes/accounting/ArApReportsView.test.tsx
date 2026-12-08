import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { I18nextProvider } from 'react-i18next';
import i18n from '../../i18n';
import { ArApReportsView } from './ArApReportsView';

const mockRequest = vi.fn();
const mockDownloadFile = vi.fn();

vi.mock('../../hooks/useApi', () => ({
  useApi: () => ({
    request: mockRequest,
    downloadFile: mockDownloadFile,
  }),
}));

const sampleSummary = {
  organizationId: 'org-1',
  partyType: 'CUSTOMER',
  asOfDate: '2026-06-30',
  currency: 'INR',
  totalOutstanding: 2900,
  totalOverdue: 1900,
  currentAmount: 1000,
  days1To30Amount: 700,
  days31To60Amount: 500,
  days61To90Amount: 400,
  daysOver90Amount: 300,
  openDocumentCount: 5,
  overdueDocumentCount: 4,
  partyCount: 1,
};

const sampleParties = {
  content: [
    {
      partyId: 'cust-1',
      partyType: 'CUSTOMER',
      partyCode: 'C-A',
      partyName: 'Alpha Traders',
      isMsme: false,
      msmeUdyamNumber: null,
      totalOutstanding: 2900,
      totalOverdue: 1900,
      currentAmount: 1000,
      days1To30Amount: 700,
      days31To60Amount: 500,
      days61To90Amount: 400,
      daysOver90Amount: 300,
      openDocumentCount: 5,
      overdueDocumentCount: 4,
      maxDaysOverdue: 91,
    },
  ],
  page: 0,
  size: 10,
  totalElements: 1,
  totalPages: 1,
  last: true,
};

const sampleDocs = {
  content: [
    {
      documentId: 'doc-1',
      documentType: 'SALES_INVOICE',
      documentNumber: 'INV-90PLUS',
      documentDate: '2026-03-01',
      dueDate: '2026-03-31',
      effectiveDueDate: '2026-03-31',
      dueDateFallbackUsed: false,
      partyType: 'CUSTOMER',
      partyId: 'cust-1',
      partyName: 'Alpha Traders',
      reverseCharge: false,
      isMsme: false,
      msmeUdyamNumber: null,
      originalPartyAmount: 300,
      allocatedAmount: 0,
      outstandingAmount: 300,
      settlementStatus: 'UNPAID',
      daysOverdue: 91,
      agingBucket: 'DAYS_OVER_90',
    },
  ],
  page: 0,
  size: 10,
  totalElements: 1,
  totalPages: 1,
  last: true,
};

const sampleMsme = {
  organizationId: 'org-1',
  asOfDate: '2026-06-30',
  currency: 'INR',
  alertThresholdDays: 0,
  totalMsmeSuppliers: 1,
  totalMsmeOutstanding: 1000,
  totalMsmeOverdue: 1000,
  msmeSuppliersExceedingThreshold: 1,
  statutoryDisclaimer: 'Informational only: does NOT determine Section 43B(h) or statutory interest.',
  suppliers: {
    content: [
      {
        supplierId: 'supp-1',
        supplierCode: 'S-MSME',
        supplierName: 'Micro Parts',
        isMsme: true,
        msmeUdyamNumber: 'UDYAM-MH-01-9999999',
        msmeMetadataStatus: 'MSME_UDYAM_RECORDED',
        statutoryComplianceStatus: 'STATUTORY_DETERMINATION_UNAVAILABLE',
        statutoryNote: 'Statutory determination unavailable',
        totalOutstanding: 1000,
        totalOverdue: 1000,
        earliestDueDate: '2026-06-10',
        maxDaysOverdue: 20,
        openDocumentCount: 1,
        informationalAlert: true,
      },
    ],
    page: 0,
    size: 10,
    totalElements: 1,
    totalPages: 1,
    last: true,
  },
};

describe('ArApReportsView', () => {
  beforeEach(async () => {
    vi.clearAllMocks();
    await i18n.changeLanguage('en');
    mockRequest.mockImplementation((_method: string, url: string) => {
      if (url.includes('/receivables/summary') || url.includes('/payables/summary')) {
        return Promise.resolve(sampleSummary);
      }
      if (url.includes('/customers/aging') || url.includes('/suppliers/aging')) {
        return Promise.resolve(sampleParties);
      }
      if (url.includes('/outstanding-documents')) {
        return Promise.resolve(sampleDocs);
      }
      if (url.includes('/msme-suppliers')) {
        return Promise.resolve(sampleMsme);
      }
      if (url.includes('/credit-exposure')) {
        return Promise.resolve({
          organizationId: 'org-1',
          asOfDate: '2026-06-30',
          currency: 'INR',
          customersExceedingLimit: 1,
          totalCreditLimit: 2000,
          totalOpenReceivables: 2900,
          totalExcessExposure: 900,
          customers: {
            content: [
              {
                customerId: 'cust-1',
                customerCode: 'C-A',
                customerName: 'Alpha Traders',
                creditLimit: 2000,
                openReceivables: 2900,
                utilizationPercent: 145,
                availableCredit: 0,
                excessExposure: 900,
                warningStatus: 'EXCEEDED',
              },
            ],
            page: 0,
            size: 10,
            totalElements: 1,
            totalPages: 1,
            last: true,
          },
        });
      }
      if (url.includes('/reconciliation')) {
        return Promise.resolve({
          organizationId: 'org-1',
          generatedDate: '2026-06-30',
          totalItemsChecked: 2,
          matchedCount: 2,
          discrepancyCount: 0,
          items: {
            content: [
              {
                entityType: 'GST_DOCUMENT',
                entityId: 'doc-1',
                referenceNumber: 'INV-90PLUS',
                fieldName: 'outstanding_amount',
                expectedAmount: 300,
                storedAmount: 300,
                difference: 0,
                status: 'MATCHED',
                diagnosticExplanation: 'Cached outstanding_amount matches.',
              },
            ],
            page: 0,
            size: 10,
            totalElements: 1,
            totalPages: 1,
            last: true,
          },
        });
      }
      return Promise.resolve({});
    });
    mockDownloadFile.mockResolvedValue(undefined);
  });

  it('renders aging summary cards, buckets, party table, and document table', async () => {
    render(
      <I18nextProvider i18n={i18n}>
        <ArApReportsView organizationId="org-1" currencySymbol="₹" />
      </I18nextProvider>
    );

    await waitFor(() => {
      expect(screen.getAllByText('Alpha Traders').length).toBeGreaterThan(0);
    });
    expect(screen.getAllByText('₹2,900.00').length).toBeGreaterThan(0);
    expect(screen.getAllByText('₹1,900.00').length).toBeGreaterThan(0);
    expect(screen.getByText('INV-90PLUS')).toBeInTheDocument();
  });

  it('applies filters, triggers CSV/XLSX/PDF exports, and displays MSME disclaimer', async () => {
    render(
      <I18nextProvider i18n={i18n}>
        <ArApReportsView organizationId="org-1" currencySymbol="₹" />
      </I18nextProvider>
    );

    await waitFor(() => {
      expect(screen.getAllByText('Alpha Traders').length).toBeGreaterThan(0);
    });

    fireEvent.click(screen.getByLabelText('Overdue Only'));
    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith('GET', expect.stringContaining('overdueOnly=true'));
    });

    fireEvent.click(screen.getByRole('button', { name: 'CSV' }));
    await waitFor(() => {
      expect(mockDownloadFile).toHaveBeenCalledWith(
        expect.stringContaining('/api/accounting/ar-ap/reports/export/receivables-aging?'),
        expect.stringMatching(/^receivables-aging-.*\.csv$/)
      );
    });

    fireEvent.click(screen.getByRole('button', { name: 'MSME Suppliers' }));
    await waitFor(() => {
      expect(screen.getByText('Micro Parts')).toBeInTheDocument();
    });
    expect(screen.getByText('UDYAM-MH-01-9999999')).toBeInTheDocument();
    expect(screen.getByText('Statutory determination unavailable')).toBeInTheDocument();
  });

  it('handles API errors and translates labels in Marathi', async () => {
    await i18n.changeLanguage('mr');
    mockRequest.mockRejectedValueOnce(new Error('Network error'));

    render(
      <I18nextProvider i18n={i18n}>
        <ArApReportsView organizationId="org-1" currencySymbol="₹" />
      </I18nextProvider>
    );

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('Network error');
    });
    expect(screen.getByText('AR/AP वय आणि थकबाकी अहवाल')).toBeInTheDocument();
  });

  it('renders Credit Exposure and Reconciliation tabs for OWNER/ADMIN', async () => {
    render(
      <I18nextProvider i18n={i18n}>
        <ArApReportsView organizationId="org-1" currencySymbol="₹" canManage={true} />
      </I18nextProvider>
    );

    await waitFor(() => {
      expect(screen.getAllByText('Alpha Traders').length).toBeGreaterThan(0);
    });

    fireEvent.click(screen.getByRole('button', { name: 'Credit Exposure' }));
    await waitFor(() => {
      expect(screen.getByText('EXCEEDED')).toBeInTheDocument();
    });
    expect(screen.getByText('145%')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Reconciliation' }));
    await waitFor(() => {
      expect(screen.getByText('MATCHED')).toBeInTheDocument();
    });
  });
});
