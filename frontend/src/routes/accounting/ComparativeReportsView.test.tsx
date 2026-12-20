import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { ComparativeReportsView } from './ComparativeReportsView';

const mockRequest = vi.fn();
const mockDownload = vi.fn();
const mockT = (key: string) => key;

vi.mock('../../context/AuthContext', () => ({
  useAuth: () => ({ activeOrgId: 'org-1' }),
}));

vi.mock('../../hooks/useApi', () => ({
  useApi: () => ({ request: mockRequest, downloadFile: mockDownload }),
}));

vi.mock('react-i18next', () => ({
  useTranslation: () => ({ t: mockT }),
}));

describe('ComparativeReportsView', () => {
  beforeEach(() => {
    mockRequest.mockReset();
    mockDownload.mockReset();
  });

  it('loads comparative P&L, shows favorability & N/A percentage, and warns on unequal lengths', async () => {
    mockRequest.mockResolvedValueOnce({
      currentStartDate: '2026-04-01',
      currentEndDate: '2026-06-30',
      comparisonStartDate: '2025-04-01',
      comparisonEndDate: '2026-03-31',
      unequalPeriodLengths: true,
      rangesOverlap: false,
      totalIncome: { currentValue: 300000, comparisonValue: 200000, absoluteVariance: 100000, percentageVariance: 50, percentageNotApplicable: false, direction: 'POSITIVE', favorability: 'FAVORABLE' },
      totalExpenses: { currentValue: 150000, comparisonValue: 0, absoluteVariance: 150000, percentageVariance: null, percentageNotApplicable: true, direction: 'POSITIVE', favorability: 'UNFAVORABLE' },
      netProfit: { currentValue: 150000, comparisonValue: 200000, absoluteVariance: -50000, percentageVariance: -25, percentageNotApplicable: false, direction: 'NEGATIVE', favorability: 'UNFAVORABLE' },
      accountRows: [],
    });

    render(<ComparativeReportsView financialYears={[]} />);
    fireEvent.click(screen.getByRole('button', { name: 'ccReports.filters.apply' }));

    await waitFor(() => {
      expect(screen.getByText('compReports.unequalWarning')).toBeTruthy();
      expect(screen.getByText('FAVORABLE')).toBeTruthy();
      expect(screen.getByText('compReports.notApplicable')).toBeTruthy();
      expect(screen.getByText('+50.00%')).toBeTruthy();
    });
  });

  it('switches to Balance Sheet tab and shows balanced badges', async () => {
    mockRequest.mockResolvedValueOnce({
      currentAsOfDate: '2026-06-30',
      comparisonAsOfDate: '2026-03-31',
      currentBalanced: true,
      comparisonBalanced: true,
      totalAssets: { currentValue: 500000, comparisonValue: 400000, absoluteVariance: 100000, percentageVariance: 25, percentageNotApplicable: false, direction: 'POSITIVE', favorability: 'FAVORABLE' },
      totalLiabilities: { currentValue: 200000, comparisonValue: 200000, absoluteVariance: 0, percentageVariance: 0, percentageNotApplicable: false, direction: 'ZERO', favorability: 'NEUTRAL' },
      totalEquity: { currentValue: 300000, comparisonValue: 200000, absoluteVariance: 100000, percentageVariance: 50, percentageNotApplicable: false, direction: 'POSITIVE', favorability: 'NEUTRAL' },
      assetRows: [],
      liabilityRows: [],
      equityRows: [],
    });

    render(<ComparativeReportsView financialYears={[]} />);
    fireEvent.click(screen.getByRole('button', { name: 'compReports.tabs.balanceSheet' }));
    fireEvent.click(screen.getByRole('button', { name: 'ccReports.filters.apply' }));

    await waitFor(() => {
      expect(screen.getByText(/Current: compReports\.balanced/)).toBeTruthy();
      expect(screen.getByText(/Comparison: compReports\.balanced/)).toBeTruthy();
    });
  });
});
