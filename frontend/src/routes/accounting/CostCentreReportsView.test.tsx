import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { CostCentreReportsView } from './CostCentreReportsView';

const mockRequest = vi.fn();

vi.mock('../../context/AuthContext', () => ({
  useAuth: () => ({ activeOrgId: 'org-1' }),
}));

vi.mock('../../hooks/useApi', () => ({
  useApi: () => ({ request: mockRequest }),
}));

const mockT = (key: string) => key;

vi.mock('react-i18next', () => ({
  useTranslation: () => ({
    t: mockT,
  }),
}));

describe('CostCentreReportsView', () => {
  beforeEach(() => {
    mockRequest.mockReset();
  });

  it('renders P&L buckets including Unallocated and Inactive Historical badge, and switches tabs', async () => {
    mockRequest.mockImplementation((_method: string, url: string) => {
      if (url.includes('/api/accounting/cost-centres?')) {
        return Promise.resolve({
          content: [
            { id: 'cc-1', code: 'ENG', name: 'Engineering', active: true },
            { id: 'cc-2', code: 'OPS', name: 'Operations', active: false },
          ],
        });
      }
      if (url.includes('/reports/cost-centres/profit-loss')) {
        return Promise.resolve({
          totalIncome: 500000,
          totalExpenses: 200000,
          netProfit: 300000,
          buckets: [
            {
              costCentreId: 'cc-2',
              costCentreCode: 'OPS',
              costCentreName: 'Operations',
              unallocated: false,
              active: false,
              income: 0,
              expenses: 80000,
              netProfit: -80000,
              accounts: [{ accountId: 'a1', accountCode: '5010', accountName: 'Rent', accountType: 'EXPENSE', amount: 80000 }],
            },
            {
              costCentreId: null,
              costCentreCode: 'UNALLOCATED',
              costCentreName: 'Unallocated',
              unallocated: true,
              active: true,
              income: 500000,
              expenses: 120000,
              netProfit: 380000,
              accounts: [],
            },
          ],
        });
      }
      if (url.includes('/reports/cost-centres/comparison')) {
        return Promise.resolve({
          totalIncome: 500000,
          totalExpenses: 200000,
          netProfit: 300000,
          rows: [
            {
              costCentreId: 'cc-2',
              costCentreCode: 'OPS',
              costCentreName: 'Operations',
              unallocated: false,
              active: false,
              income: 0,
              expenses: 80000,
              netProfit: -80000,
            },
          ],
        });
      }
      return Promise.resolve({ content: [], totalPages: 0 });
    });

    render(<CostCentreReportsView financialYears={[]} />);

    await waitFor(() => {
      expect(screen.getAllByText(/OPS - Operations/).length).toBeGreaterThan(0);
      expect(screen.getByText('ccReports.badge.inactiveHistorical')).toBeTruthy();
      expect(screen.getByText('ccReports.badge.unallocated')).toBeTruthy();
    });

    fireEvent.click(screen.getByRole('button', { name: 'ccReports.tabs.comparison' }));
    await waitFor(() => {
      expect(screen.getByText('ccReports.columns.income')).toBeTruthy();
    });
  });

  it('shows validation error when startDate is after endDate', async () => {
    mockRequest.mockResolvedValue({ content: [], buckets: [], totalPages: 0 });
    render(<CostCentreReportsView financialYears={[]} />);

    fireEvent.change(screen.getByLabelText('ccReports.filters.startDate'), { target: { value: '2026-12-31' } });
    fireEvent.change(screen.getByLabelText('ccReports.filters.endDate'), { target: { value: '2026-01-01' } });
    fireEvent.click(screen.getByRole('button', { name: 'ccReports.filters.apply' }));

    await waitFor(() => {
      expect(screen.getByRole('alert').textContent).toContain('ccReports.invalidDateRange');
    });
  });
});
