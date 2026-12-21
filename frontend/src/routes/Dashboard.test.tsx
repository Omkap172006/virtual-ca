import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { MemoryRouter } from 'react-router-dom';
import Dashboard from './Dashboard';
import i18n from '../i18n';

const mockRequest = vi.fn();

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({
    user: { id: 'u1', fullName: 'Atharva', email: 'atharva@test.com' },
    activeOrgId: 'org-1',
    userOrganizations: [{ id: 'org-1', businessName: 'Acme Corp', currentRole: 'OWNER', isActive: true }],
  }),
}));

vi.mock('../hooks/useApi', () => ({
  useApi: () => ({
    request: mockRequest,
  }),
}));

describe('UI-4 Executive Dashboard', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    i18n.changeLanguage('en');
  });

  it('renders real KPIs, financial performance chart, AR/AP aging, and pending approvals', async () => {
    mockRequest.mockImplementation((_m: string, url: string) => {
      if (url.includes('/api/accounting/dashboard')) {
        return Promise.resolve({
          totalIncome: 250000,
          totalExpenses: 120000,
          netProfitOrLoss: 130000,
          cashAndBankBalance: 85000,
          trialBalanceBalanced: true,
          postedEntriesCount: 12,
          draftEntriesCount: 2,
          postedVouchersCount: 8,
          draftVouchersCount: 1,
          financialYearName: 'FY 2025-26',
        });
      }
      if (url.includes('/receivables/summary')) {
        return Promise.resolve({
          totalOutstanding: 45000,
          totalOverdue: 10000,
          currentAmount: 35000,
          days1To30Amount: 10000,
          days31To60Amount: 0,
          days61To90Amount: 0,
          daysOver90Amount: 0,
          openDocumentCount: 3,
        });
      }
      if (url.includes('/payables/summary')) {
        return Promise.resolve({
          totalOutstanding: 20000,
          totalOverdue: 0,
          currentAmount: 20000,
          days1To30Amount: 0,
          days31To60Amount: 0,
          days61To90Amount: 0,
          daysOver90Amount: 0,
          openDocumentCount: 2,
        });
      }
      if (url.includes('/enterprise/org/approvals')) {
        return Promise.resolve([
          { id: 'wf-1', moduleCode: 'EXPENSE', entityRef: 'EXP-101', currentStepOrder: 1, status: 'PENDING' },
        ]);
      }
      return Promise.resolve(null);
    });

    render(
      <MemoryRouter>
        <Dashboard />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getAllByText(/2,50,000\.00/).length).toBeGreaterThan(0);
      expect(screen.getByText(/1,30,000\.00/)).toBeInTheDocument();
      expect(screen.getByText('Balanced')).toBeInTheDocument();
      expect(screen.getByText(/EXP-101/)).toBeInTheDocument();
    });

    expect(screen.getByText(/Acme Corp/)).toBeInTheDocument();
    expect(screen.getByText(/FY 2025-26/)).toBeInTheDocument();

    // Refresh actually triggers new API calls
    const initialCalls = mockRequest.mock.calls.length;
    fireEvent.click(screen.getByRole('button', { name: 'Refresh' }));
    await waitFor(() => {
      expect(mockRequest.mock.calls.length).toBeGreaterThan(initialCalls);
    });
  });

  it('isolates widget failures and renders unavailable state without crashing', async () => {
    mockRequest.mockImplementation((_m: string, url: string) => {
      if (url.includes('/api/accounting/dashboard')) return Promise.reject(new Error('fail'));
      if (url.includes('/enterprise/org/approvals')) return Promise.resolve([]);
      return Promise.resolve(null);
    });

    render(
      <MemoryRouter>
        <Dashboard />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText('Unable to load accounting summary.')).toBeInTheDocument();
      expect(screen.getByText('No pending approval workflows.')).toBeInTheDocument();
    });
  });
});
