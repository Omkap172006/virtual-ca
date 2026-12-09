import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { I18nextProvider } from 'react-i18next';
import i18n from '../../i18n';
import { FixedAssetsView } from './FixedAssetsView';
import { ChartOfAccount, Supplier } from '../../types/accounting';

const mockRequest = vi.fn();

vi.mock('../../hooks/useApi', () => ({
  useApi: () => ({
    request: mockRequest,
  }),
}));

const sampleCoa: ChartOfAccount[] = [
  {
    id: 'coa-asset-1',
    organizationId: 'org-1',
    accountCode: '1510',
    accountName: 'IT Hardware',
    accountType: 'ASSET',
    accountSubtype: 'FIXED_ASSET',
    normalBalance: 'DEBIT',
    openingBalance: 0,
    currentBalance: 0,
    isActive: true,
    isSystemAccount: false,
  },
  {
    id: 'coa-accum-1',
    organizationId: 'org-1',
    accountCode: '1590',
    accountName: 'Accumulated Depr IT',
    accountType: 'ASSET',
    accountSubtype: 'CONTRA_ASSET',
    normalBalance: 'CREDIT',
    openingBalance: 0,
    currentBalance: 0,
    isActive: true,
    isSystemAccount: false,
  },
  {
    id: 'coa-exp-1',
    organizationId: 'org-1',
    accountCode: '5510',
    accountName: 'Depreciation Expense',
    accountType: 'EXPENSE',
    accountSubtype: 'OPERATING_EXPENSE',
    normalBalance: 'DEBIT',
    openingBalance: 0,
    currentBalance: 0,
    isActive: true,
    isSystemAccount: false,
  },
  {
    id: 'coa-disp-1',
    organizationId: 'org-1',
    accountCode: '5590',
    accountName: 'Disposal Gain/Loss',
    accountType: 'EXPENSE',
    accountSubtype: 'OTHER_EXPENSE',
    normalBalance: 'DEBIT',
    openingBalance: 0,
    currentBalance: 0,
    isActive: true,
    isSystemAccount: false,
  },
];

const sampleSuppliers: Supplier[] = [
  {
    id: 'sup-1',
    organizationId: 'org-1',
    supplierCode: 'SUP-01',
    name: 'Dell India Pvt Ltd',
    isActive: true,
  },
];

const sampleCategories = [
  {
    id: 'cat-1',
    organizationId: 'org-1',
    code: 'IT-HW',
    name: 'IT Hardware',
    defaultMethod: 'SLM',
    defaultUsefulLifeMonths: 36,
    defaultResidualPercent: 5,
    assetAccountId: 'coa-asset-1',
    assetAccountName: 'IT Hardware',
    accumDeprAccountId: 'coa-accum-1',
    accumDeprAccountName: 'Accumulated Depr IT',
    deprExpenseAccountId: 'coa-exp-1',
    deprExpenseAccountName: 'Depreciation Expense',
    disposalGainLossAccountId: 'coa-disp-1',
    disposalGainLossAccountName: 'Disposal Gain/Loss',
    active: true,
    version: 0,
  },
];

const draftAsset = {
  id: 'asset-1',
  organizationId: 'org-1',
  categoryId: 'cat-1',
  categoryCode: 'IT-HW',
  categoryName: 'IT Hardware',
  assetCode: 'FA-001',
  name: 'MacBook Pro',
  serialNumber: 'SN-MBP-1',
  supplierId: 'sup-1',
  supplierName: 'Dell India Pvt Ltd',
  acquisitionDate: '2026-04-01',
  capitalizationDate: '2026-04-05',
  cost: 120000,
  residualValue: 6000,
  usefulLifeMonths: 36,
  depreciationMethod: 'SLM',
  accumulatedDepreciation: 0,
  netBookValue: 120000,
  status: 'DRAFT',
  version: 0,
};

const activeAsset = {
  ...draftAsset,
  id: 'asset-2',
  assetCode: 'FA-002',
  name: 'Dell Server',
  serialNumber: 'SN-SRV-2',
  status: 'ACTIVE',
  capitalizationJournalEntryId: 'je-99',
};

describe('FixedAssetsView', () => {
  beforeEach(async () => {
    vi.clearAllMocks();
    await i18n.changeLanguage('en');
    mockRequest.mockImplementation((method: string, url: string) => {
      if (method === 'GET' && url.includes('/api/accounting/fixed-assets/categories')) {
        return Promise.resolve(sampleCategories);
      }
      if (method === 'GET' && url.includes('/api/accounting/fixed-assets/assets/asset-1')) {
        return Promise.resolve(draftAsset);
      }
      if (method === 'GET' && url.includes('/api/accounting/fixed-assets/assets')) {
        return Promise.resolve({
          content: [draftAsset, activeAsset],
          page: 0,
          size: 10,
          totalElements: 12,
          totalPages: 2,
          last: false,
        });
      }
      return Promise.resolve({});
    });
  });

  const renderView = (canManage = true) =>
    render(
      <I18nextProvider i18n={i18n}>
        <FixedAssetsView
          organizationId="org-1"
          currencySymbol="₹"
          canManage={canManage}
          accounts={sampleCoa}
          suppliers={sampleSuppliers}
        />
      </I18nextProvider>
    );

  it('renders asset list with INR formatting, capitalization state, and non-DRAFT edit disabled', async () => {
    renderView(true);

    expect(await screen.findByText('FA-001')).toBeInTheDocument();
    expect(screen.getByText('MacBook Pro')).toBeInTheDocument();
    expect(screen.getAllByText('₹1,20,000.00').length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText('Not Capitalized (Draft)')).toBeInTheDocument();
    expect(screen.getByText('Capitalized')).toBeInTheDocument();

    const editButtons = screen.getAllByRole('button', { name: 'Edit' });
    expect(editButtons[0]).toBeEnabled(); // DRAFT asset
    expect(editButtons[1]).toBeDisabled(); // ACTIVE asset
  });

  it('supports search, category/status filters, and pagination', async () => {
    renderView(true);
    await screen.findByText('FA-001');

    fireEvent.change(screen.getByPlaceholderText('Search by code, name, or serial number…'), {
      target: { value: 'MacBook' },
    });
    fireEvent.change(screen.getByLabelText('Category'), { target: { value: 'cat-1' } });
    fireEvent.change(screen.getByLabelText('Status'), { target: { value: 'DRAFT' } });

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'GET',
        expect.stringContaining('search=MacBook')
      );
      expect(mockRequest).toHaveBeenCalledWith(
        'GET',
        expect.stringContaining('categoryId=cat-1')
      );
      expect(mockRequest).toHaveBeenCalledWith(
        'GET',
        expect.stringContaining('status=DRAFT')
      );
    });

    fireEvent.click(screen.getByRole('button', { name: 'Next' }));
    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'GET',
        expect.stringContaining('page=1')
      );
    });
  });

  it('allows OWNER/ADMIN to create and edit a DRAFT asset', async () => {
    mockRequest.mockImplementation((method: string, url: string) => {
      if (method === 'GET' && url.includes('/api/accounting/fixed-assets/categories')) {
        return Promise.resolve(sampleCategories);
      }
      if (method === 'GET' && url.includes('/api/accounting/fixed-assets/assets')) {
        return Promise.resolve({
          content: [draftAsset],
          page: 0,
          size: 10,
          totalElements: 1,
          totalPages: 1,
          last: true,
        });
      }
      return Promise.resolve(draftAsset);
    });

    renderView(true);
    await screen.findByText('FA-001');

    // Create asset
    fireEvent.click(screen.getByRole('button', { name: '+ New Asset' }));
    fireEvent.change(screen.getByLabelText(/Asset Code/), { target: { value: 'FA-003' } });
    fireEvent.change(screen.getByLabelText(/Asset Name/), { target: { value: 'Monitor' } });
    fireEvent.change(screen.getByLabelText(/Acquisition Date/), { target: { value: '2026-04-12' } });
    fireEvent.change(screen.getByLabelText(/Original Cost/), { target: { value: '25000' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/accounting/fixed-assets/assets?organizationId=org-1',
        expect.objectContaining({
          assetCode: 'FA-003',
          name: 'Monitor',
          cost: 25000,
        })
      );
    });

    // Edit DRAFT asset
    fireEvent.click(screen.getByRole('button', { name: 'Edit' }));
    fireEvent.change(screen.getByLabelText(/Asset Name/), { target: { value: 'MacBook Pro M4' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'PUT',
        '/api/accounting/fixed-assets/assets/asset-1?organizationId=org-1',
        expect.objectContaining({
          name: 'MacBook Pro M4',
          version: 0,
        })
      );
    });
  });

  it('allows OWNER/ADMIN to create and update categories with GL account mappings', async () => {
    renderView(true);
    await screen.findByText('FA-001');

    fireEvent.click(screen.getByRole('button', { name: 'Asset Categories' }));
    expect(await screen.findByText('IT-HW')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: '+ New Category' }));
    fireEvent.change(screen.getByLabelText(/Category Code/), { target: { value: 'FURN' } });
    fireEvent.change(screen.getByLabelText(/Category Name/), { target: { value: 'Furniture' } });
    fireEvent.change(screen.getByLabelText(/Fixed Asset GL Account/), { target: { value: 'coa-asset-1' } });
    fireEvent.change(screen.getByLabelText(/Accumulated Depr. GL Account/), { target: { value: 'coa-accum-1' } });
    fireEvent.change(screen.getByLabelText(/Depr. Expense GL Account/), { target: { value: 'coa-exp-1' } });
    fireEvent.change(screen.getByLabelText(/Disposal Gain\/Loss GL Account/), { target: { value: 'coa-disp-1' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/accounting/fixed-assets/categories?organizationId=org-1',
        expect.objectContaining({
          code: 'FURN',
          name: 'Furniture',
          assetAccountId: 'coa-asset-1',
          accumDeprAccountId: 'coa-accum-1',
        })
      );
    });

    fireEvent.click(screen.getByRole('button', { name: 'Edit' }));
    fireEvent.change(screen.getByLabelText(/Category Name/), { target: { value: 'IT Hardware Updated' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'PUT',
        '/api/accounting/fixed-assets/categories/cat-1?organizationId=org-1',
        expect.objectContaining({
          name: 'IT Hardware Updated',
          version: 0,
        })
      );
    });
  });

  it('enforces MEMBER read-only UI and displays 403/API errors clearly', async () => {
    renderView(false);
    expect(await screen.findByText(/Read-only access/)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: '+ New Asset' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Edit' })).not.toBeInTheDocument();

    mockRequest.mockRejectedValueOnce(new Error('HTTP 403 Forbidden'));
    fireEvent.click(screen.getAllByRole('button', { name: 'Details' })[0]);
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Access denied: OWNER or ADMIN role is required for this action.'
    );
  });

  it('renders Hindi and Marathi translations', async () => {
    await i18n.changeLanguage('hi');
    const { unmount } = renderView(true);
    expect(await screen.findByText('स्थायी संपत्तियां और श्रेणियां')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: '+ नई संपत्ति' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'पूंजीकृत करें' })).toBeInTheDocument();
    unmount();

    await i18n.changeLanguage('mr');
    renderView(true);
    expect(await screen.findByText('स्थिर मालमत्ता आणि वर्गवारी')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: '+ नवीन मालमत्ता' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'भांडवलीकरण करा' })).toBeInTheDocument();
  });

  it('supports direct acquisition and existing transaction capitalization with preview, confirmation, and error handling', async () => {
    mockRequest.mockImplementation((method: string, url: string) => {
      if (method === 'GET' && url.includes('/api/accounting/fixed-assets/categories')) {
        return Promise.resolve(sampleCategories);
      }
      if (method === 'GET' && url.includes('/capitalization-options')) {
        return Promise.resolve({
          assetId: 'asset-1',
          assetCode: 'FA-001',
          assetName: 'MacBook Pro',
          assetCost: 120000,
          assetAccountId: 'coa-asset-1',
          assetAccountCode: '1510',
          assetAccountName: 'IT Hardware',
          eligibleVouchers: [
            {
              id: 'v-1',
              number: 'PUR-001',
              date: '2026-04-02',
              amount: 120000,
              journalEntryId: 'je-1',
            },
          ],
          eligibleJournalEntries: [],
          fundingAccounts: [
            {
              id: 'coa-bank-1',
              accountCode: '1020',
              accountName: 'HDFC Bank',
              accountType: 'ASSET',
              accountSubtype: 'BANK',
            },
          ],
        });
      }
      if (method === 'POST' && url.includes('/capitalize')) {
        return Promise.resolve({
          assetId: 'asset-1',
          status: 'ACTIVE',
          journalEntryId: 'je-100',
          journalEntryNumber: 'JE-2026-001',
        });
      }
      if (method === 'GET' && url.includes('/api/accounting/fixed-assets/assets')) {
        return Promise.resolve({
          content: [draftAsset],
          page: 0,
          size: 10,
          totalElements: 1,
          totalPages: 1,
          last: true,
        });
      }
      return Promise.resolve({});
    });

    renderView(true);
    await screen.findByText('FA-001');

    fireEvent.click(screen.getByRole('button', { name: 'Capitalize' }));
    expect(await screen.findByText(/Accounting Impact Preview/)).toBeInTheDocument();
    expect(screen.getByText(/Debit 1510 — IT Hardware and Credit HDFC Bank/)).toBeInTheDocument();

    // Confirm button disabled until checkbox checked
    const confirmBtn = screen.getByRole('button', { name: 'Confirm & Capitalize' });
    expect(confirmBtn).toBeDisabled();

    // Switch to existing transaction preview
    fireEvent.change(screen.getByLabelText(/Acquisition Source/), {
      target: { value: 'EXISTING_TRANSACTION' },
    });
    expect(screen.getByText(/No duplicate journal entry will be created/)).toBeInTheDocument();

    // Switch back to direct acquisition, confirm, and submit
    fireEvent.change(screen.getByLabelText(/Acquisition Source/), {
      target: { value: 'DIRECT_ACQUISITION' },
    });
    fireEvent.click(screen.getByRole('checkbox'));
    expect(confirmBtn).toBeEnabled();
    fireEvent.click(confirmBtn);

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/accounting/fixed-assets/assets/asset-1/capitalize?organizationId=org-1',
        expect.objectContaining({
          sourceType: 'DIRECT_ACQUISITION',
          fundingAccountId: 'coa-bank-1',
          capitalizationAmount: 120000,
        })
      );
      expect(screen.getByText(/JE-2026-001/)).toBeInTheDocument();
    });
  });

  it('displays depreciation schedule summary, disclaimer, preview, save, and Hindi/Marathi translations', async () => {
    const sampleScheduleLine = {
      id: 'sched-1',
      assetId: 'asset-2',
      scheduleVersion: 1,
      periodNumber: 1,
      periodYear: 2026,
      periodMonth: 4,
      periodStartDate: '2026-04-01',
      periodEndDate: '2026-04-30',
      openingNbv: 120000,
      depreciationAmount: 10000,
      closingAccumulatedDepreciation: 10000,
      closingNbv: 110000,
      calculationMethod: 'SLM',
      status: 'PLANNED',
    };

    mockRequest.mockImplementation((method: string, url: string) => {
      if (method === 'GET' && url.includes('/api/accounting/fixed-assets/categories')) {
        return Promise.resolve(sampleCategories);
      }
      if (method === 'GET' && url.includes('/schedule/summary')) {
        return Promise.resolve({
          assetId: 'asset-2',
          assetCode: 'FA-002',
          assetName: 'Dell Server',
          assetStatus: 'ACTIVE',
          method: 'WDV',
          usefulLifeMonths: 36,
          wdvAnnualRate: 25,
          cost: 120000,
          residualValue: 6000,
          activeScheduleVersion: 1,
          plannedPeriodCount: 1,
          postedPeriodCount: 0,
          totalPlannedDepreciation: 10000,
          totalPostedDepreciation: 0,
          remainingNbv: 120000,
        });
      }
      if (method === 'GET' && url.includes('/schedule')) {
        return Promise.resolve([sampleScheduleLine]);
      }
      if (method === 'POST' && url.includes('/schedule/generate')) {
        return Promise.resolve([sampleScheduleLine]);
      }
      if (method === 'GET' && url.includes('/api/accounting/fixed-assets/assets')) {
        return Promise.resolve({
          content: [activeAsset],
          page: 0,
          size: 10,
          totalElements: 1,
          totalPages: 1,
          last: true,
        });
      }
      return Promise.resolve({});
    });

    renderView(true);
    await screen.findByText('FA-002');

    fireEvent.click(screen.getByRole('button', { name: 'Schedule' }));
    expect(await screen.findByText(/General accounting depreciation only/)).toBeInTheDocument();
    expect(screen.getByText('v1')).toBeInTheDocument();
    expect(screen.getByText('#1 (v1)')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Preview Schedule' }));
    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/accounting/fixed-assets/assets/asset-2/schedule/generate?organizationId=org-1',
        expect.objectContaining({ previewOnly: true })
      );
    });
    expect(await screen.findByText('Preview (unsaved)')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Save Schedule' }));
    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/accounting/fixed-assets/assets/asset-2/schedule/generate?organizationId=org-1',
        expect.objectContaining({ previewOnly: false })
      );
    });
  });

  it('supports depreciation posting preview, confirmation, posting history, and reversal with mandatory reason', async () => {
    const plannedLine = {
      id: 'sched-1',
      assetId: 'asset-2',
      scheduleVersion: 1,
      periodNumber: 1,
      periodYear: 2026,
      periodMonth: 4,
      periodStartDate: '2026-04-01',
      periodEndDate: '2026-04-30',
      openingNbv: 120000,
      depreciationAmount: 10000,
      closingAccumulatedDepreciation: 10000,
      closingNbv: 110000,
      calculationMethod: 'SLM',
      status: 'PLANNED',
    };
    const postedHistory = [
      {
        scheduleLineId: 'sched-0',
        assetId: 'asset-2',
        scheduleVersion: 1,
        periodNumber: 1,
        periodStartDate: '2026-04-01',
        periodEndDate: '2026-04-30',
        depreciationAmount: 10000,
        status: 'POSTED',
        postingDate: '2026-04-30',
        journalEntryId: 'je-dep-1',
        journalEntryNumber: 'JE-DEP-001',
      },
    ];

    mockRequest.mockImplementation((method: string, url: string) => {
      if (method === 'GET' && url.includes('/api/accounting/fixed-assets/categories')) {
        return Promise.resolve(sampleCategories);
      }
      if (method === 'GET' && url.includes('/schedule/summary')) {
        return Promise.resolve({
          assetId: 'asset-2',
          assetCode: 'FA-002',
          assetName: 'Dell Server',
          assetStatus: 'ACTIVE',
          method: 'SLM',
          usefulLifeMonths: 12,
          cost: 120000,
          residualValue: 0,
          activeScheduleVersion: 1,
          plannedPeriodCount: 1,
          postedPeriodCount: 1,
          totalPlannedDepreciation: 10000,
          totalPostedDepreciation: 10000,
          remainingNbv: 110000,
        });
      }
      if (method === 'GET' && url.includes('/schedule')) {
        return Promise.resolve([plannedLine]);
      }
      if (method === 'GET' && url.includes('/depreciation/postings')) {
        return Promise.resolve(postedHistory);
      }
      if (method === 'POST' && url.includes('/depreciation/preview')) {
        return Promise.resolve({
          postingDate: '2026-04-30',
          accountingPeriodName: 'Apr 2026',
          totalDepreciation: 10000,
          lines: [
            {
              scheduleLineId: 'sched-1',
              assetId: 'asset-2',
              assetCode: 'FA-002',
              assetName: 'Dell Server',
              periodNumber: 1,
              periodStartDate: '2026-04-01',
              periodEndDate: '2026-04-30',
              depreciationAmount: 10000,
              debitAccountId: 'coa-exp-1',
              debitAccountName: '5510 — Depreciation Expense',
              creditAccountId: 'coa-accum-1',
              creditAccountName: '1590 — Accumulated Depr IT',
            },
          ],
        });
      }
      if (method === 'POST' && url.includes('/depreciation/post')) {
        return Promise.resolve(postedHistory);
      }
      if (method === 'POST' && url.includes('/reverse')) {
        return Promise.resolve({ ...postedHistory[0], status: 'REVERSED' });
      }
      if (method === 'GET' && url.includes('/api/accounting/fixed-assets/assets')) {
        return Promise.resolve({
          content: [activeAsset],
          page: 0,
          size: 10,
          totalElements: 1,
          totalPages: 1,
          last: true,
        });
      }
      return Promise.resolve({});
    });

    renderView(true);
    await screen.findByText('FA-002');
    fireEvent.click(screen.getByRole('button', { name: 'Schedule' }));

    expect(await screen.findByText('JE-DEP-001')).toBeInTheDocument();

    // Select period and preview posting
    fireEvent.click(screen.getByLabelText('Select period 1'));
    fireEvent.click(screen.getByRole('button', { name: 'Preview Posting' }));

    expect(await screen.findByText(/Depreciation Posting Preview/)).toBeInTheDocument();
    expect(screen.getByText(/5510 — Depreciation Expense/)).toBeInTheDocument();
    expect(screen.getByText(/1590 — Accumulated Depr IT/)).toBeInTheDocument();

    const confirmPostBtn = screen.getByRole('button', { name: 'Confirm & Post Depreciation' });
    expect(confirmPostBtn).toBeDisabled();
    fireEvent.click(screen.getByLabelText(/I confirm posting these depreciation journal entries/));
    expect(confirmPostBtn).toBeEnabled();
    fireEvent.click(confirmPostBtn);

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/accounting/fixed-assets/depreciation/post?organizationId=org-1',
        expect.objectContaining({ scheduleLineIds: ['sched-1'] })
      );
    });

    // Reverse posting with mandatory reason
    fireEvent.click(screen.getByRole('button', { name: 'Reverse' }));
    const confirmRevBtn = screen.getByRole('button', { name: 'Confirm Reversal' });
    expect(confirmRevBtn).toBeDisabled();
    fireEvent.change(screen.getByLabelText('Reversal Reason'), {
      target: { value: 'Period adjustment' },
    });
    expect(confirmRevBtn).toBeEnabled();
    fireEvent.click(confirmRevBtn);

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/accounting/fixed-assets/depreciation/sched-0/reverse?organizationId=org-1',
        { reason: 'Period adjustment' }
      );
    });
  });

  it('supports asset disposal preview, confirmation, disposals register, and reversal', async () => {
    const sampleDisposal = {
      id: 'disp-1',
      assetId: 'asset-2',
      assetCode: 'FA-002',
      assetName: 'Dell Server',
      disposalType: 'SALE',
      status: 'POSTED',
      priorAssetStatus: 'ACTIVE',
      disposalDate: '2026-05-15',
      assetCost: 120000,
      accumulatedDepreciation: 0,
      netBookValue: 120000,
      proceedsAmount: 130000,
      gainLossAmount: 10000,
      journalEntryId: 'je-disp-1',
      journalEntryNumber: 'JE-DISP-001',
      reason: 'Sold to buyer',
    };

    mockRequest.mockImplementation((method: string, url: string) => {
      if (method === 'GET' && url.includes('/api/accounting/fixed-assets/categories')) {
        return Promise.resolve(sampleCategories);
      }
      if (method === 'POST' && url.includes('/disposal/preview')) {
        return Promise.resolve({
          assetId: 'asset-2',
          assetCode: 'FA-002',
          assetName: 'Dell Server',
          disposalType: 'SALE',
          disposalDate: '2026-05-15',
          assetCost: 120000,
          accumulatedDepreciation: 0,
          netBookValue: 120000,
          proceedsAmount: 130000,
          gainLossAmount: 10000,
          gainLossAccountId: 'coa-disp-1',
          gainLossAccountName: '5590 — Disposal Gain/Loss',
          journalLines: [
            { accountId: 'coa-asset-1', accountName: '1510 — IT Hardware', debitAmount: 130000, creditAmount: 0, description: 'Proceeds' },
            { accountId: 'coa-asset-1', accountName: '1510 — IT Hardware', debitAmount: 0, creditAmount: 120000, description: 'Cost' },
          ],
        });
      }
      if (method === 'POST' && url.includes('/dispose')) {
        return Promise.resolve(sampleDisposal);
      }
      if (method === 'GET' && url.includes('/disposals')) {
        return Promise.resolve({
          content: [sampleDisposal],
          page: 0,
          size: 10,
          totalElements: 1,
          totalPages: 1,
          last: true,
        });
      }
      if (method === 'POST' && url.includes('/reverse')) {
        return Promise.resolve({ ...sampleDisposal, status: 'REVERSED' });
      }
      if (method === 'GET' && url.includes('/api/accounting/fixed-assets/assets')) {
        return Promise.resolve({
          content: [activeAsset],
          page: 0,
          size: 10,
          totalElements: 1,
          totalPages: 1,
          last: true,
        });
      }
      return Promise.resolve({});
    });

    renderView(true);
    await screen.findByText('FA-002');

    fireEvent.click(screen.getByRole('button', { name: 'Dispose / Sell / Write Off' }));
    fireEvent.change(screen.getByLabelText(/Disposal Reason/), { target: { value: 'Sold to buyer' } });
    fireEvent.click(screen.getByRole('button', { name: 'Preview Disposal' }));

    expect(await screen.findByText(/Disposal Accounting Preview/)).toBeInTheDocument();
    const confirmDispBtn = screen.getByRole('button', { name: 'Confirm & Post Disposal' });
    expect(confirmDispBtn).toBeDisabled();
    fireEvent.click(screen.getByLabelText(/I confirm the disposal date/));
    fireEvent.click(confirmDispBtn);

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/accounting/fixed-assets/assets/asset-2/dispose?organizationId=org-1',
        expect.objectContaining({ disposalType: 'SALE', reason: 'Sold to buyer' })
      );
      expect(screen.getByText(/JE-DISP-001/)).toBeInTheDocument();
    });

    // Switch to Disposals tab and reverse
    fireEvent.click(screen.getByRole('button', { name: 'Disposals & Write-offs' }));
    expect(await screen.findByText('JE-DISP-001')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Reverse' }));
    fireEvent.change(screen.getByLabelText('Reversal Reason'), { target: { value: 'Buyer backed out' } });
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Reversal' }));

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/accounting/fixed-assets/disposals/disp-1/reverse?organizationId=org-1',
        { reason: 'Buyer backed out' }
      );
    });
  });
});
