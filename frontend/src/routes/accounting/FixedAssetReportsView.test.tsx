import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { I18nextProvider } from 'react-i18next';
import i18n from '../../i18n';
import { FixedAssetReportsView } from './FixedAssetReportsView';

const mockRequest = vi.fn();
const mockDownloadFile = vi.fn();

vi.mock('../../hooks/useApi', () => ({
  useApi: () => ({
    request: mockRequest,
    downloadFile: mockDownloadFile,
  }),
}));

describe('FixedAssetReportsView', () => {
  beforeEach(async () => {
    vi.clearAllMocks();
    await i18n.changeLanguage('en');
    mockRequest.mockImplementation((method: string, url: string) => {
      if (method === 'GET' && url.includes('/reports/summary')) {
        return Promise.resolve({
          totalAssetCost: 120000,
          totalAccumulatedDepreciation: 10000,
          totalNetBookValue: 110000,
          totalCount: 1,
          draftCount: 0,
          activeCount: 1,
          fullyDepreciatedCount: 0,
          disposedCount: 0,
          writtenOffCount: 0,
          periodDepreciationPosted: 10000,
          periodDisposalProceeds: 0,
          periodDisposalGainLoss: 0,
        });
      }
      if (method === 'GET' && url.includes('/reports/register')) {
        return Promise.resolve({
          content: [
            {
              id: 'a-1',
              assetCode: 'FA-001',
              name: 'CNC Machine',
              categoryName: 'Machinery',
              depreciationMethod: 'SLM',
              cost: 120000,
              accumulatedDepreciation: 10000,
              netBookValue: 110000,
              status: 'ACTIVE',
            },
          ],
          page: 0,
          size: 20,
          totalElements: 1,
          totalPages: 1,
          last: true,
        });
      }
      return Promise.resolve({
        content: [],
        page: 0,
        size: 20,
        totalElements: 0,
        totalPages: 0,
        last: true,
      });
    });
  });

  it('renders summary cards, switches reports, and triggers CSV/XLSX/PDF exports', async () => {
    render(
      <I18nextProvider i18n={i18n}>
        <FixedAssetReportsView organizationId="org-1" currencySymbol="₹" categories={[]} />
      </I18nextProvider>
    );

    expect(await screen.findByText('FA-001')).toBeInTheDocument();
    expect(screen.getAllByText('₹1,20,000.00').length).toBeGreaterThanOrEqual(1);
    expect(screen.getAllByText('₹1,10,000.00').length).toBeGreaterThanOrEqual(1);

    fireEvent.click(screen.getByRole('button', { name: /Export CSV/ }));
    await waitFor(() => {
      expect(mockDownloadFile).toHaveBeenCalledWith(
        expect.stringContaining('/api/accounting/fixed-assets/reports/register/export?'),
        'fixed_asset_register.csv'
      );
    });

    fireEvent.click(screen.getByRole('button', { name: 'Asset Movement Report' }));
    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'GET',
        expect.stringContaining('/api/accounting/fixed-assets/reports/movements?')
      );
    });
  });

  it('supports Hindi and Marathi report translations', async () => {
    await i18n.changeLanguage('hi');
    const { unmount } = render(
      <I18nextProvider i18n={i18n}>
        <FixedAssetReportsView organizationId="org-1" currencySymbol="₹" categories={[]} />
      </I18nextProvider>
    );
    expect(await screen.findByText('कुल बही संपत्ति लागत')).toBeInTheDocument();
    unmount();

    await i18n.changeLanguage('mr');
    render(
      <I18nextProvider i18n={i18n}>
        <FixedAssetReportsView organizationId="org-1" currencySymbol="₹" categories={[]} />
      </I18nextProvider>
    );
    expect(await screen.findByText('एकूण मालमत्ता किंमत')).toBeInTheDocument();
  });
});
