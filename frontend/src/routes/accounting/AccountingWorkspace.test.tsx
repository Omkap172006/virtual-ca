import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor, act, within } from '@testing-library/react';
import Accounting from '../Accounting';
import { AuthProvider, useAuth } from '../../context/AuthContext';
import i18n from '../../i18n';

const ORG_A = '11111111-1111-1111-1111-111111111111';
const ORG_B = '22222222-2222-2222-2222-222222222222';

const OrgSwitchHelper = () => {
  const { setActiveOrgId } = useAuth();
  return (
    <button type="button" onClick={() => setActiveOrgId(ORG_B)}>
      Switch to Org B
    </button>
  );
};

const jsonResponse = (body: unknown, status = 200) =>
  Promise.resolve({
    ok: status >= 200 && status < 300,
    status,
    json: async () => body,
    text: async () => JSON.stringify(body),
    headers: new Headers({ 'Content-Type': 'application/json' }),
  } as Response);

const dashboardFor = (income: number) => ({
  totalIncome: income,
  totalExpenses: 1000,
  netProfitOrLoss: income - 1000,
  cashBalance: 500,
  bankBalance: 1500,
  cashAndBankBalance: 2000,
  accountsReceivable: 0,
  accountsPayable: 0,
  trialBalanceBalanced: true,
  totalAccountsCount: 2,
  postedEntriesCount: 1,
  draftEntriesCount: 0,
  currency: 'INR',
  recentTransactions: [],
});

describe('UI-6 Accounting Workspace', () => {
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    i18n.changeLanguage('en');
    sessionStorage.setItem('authToken', 'test.jwt.token');
    sessionStorage.setItem(
      'authUser',
      JSON.stringify({ id: 'user-1', fullName: 'Test User', email: 'test@virtualca.com' })
    );
    sessionStorage.setItem('orgId', ORG_A);
    sessionStorage.setItem(
      'userOrganizations',
      JSON.stringify([
        {
          id: ORG_A,
          businessName: 'Alpha Traders',
          businessCategory: 'Retail',
          country: 'India',
          currency: 'INR',
          currentRole: 'OWNER',
        },
        {
          id: ORG_B,
          businessName: 'Beta Manufacturing',
          businessCategory: 'Manufacturing',
          country: 'India',
          currency: 'INR',
          currentRole: 'ADMIN',
        },
      ])
    );

    globalThis.fetch = vi.fn().mockImplementation((input: string) => {
      const url = String(input);
      if (url.includes('/api/organizations')) {
        return jsonResponse([
          {
            id: ORG_A,
            businessName: 'Alpha Traders',
            businessCategory: 'Retail',
            country: 'India',
            currency: 'INR',
            currentRole: 'OWNER',
          },
          {
            id: ORG_B,
            businessName: 'Beta Manufacturing',
            businessCategory: 'Manufacturing',
            country: 'India',
            currency: 'INR',
            currentRole: 'ADMIN',
          },
        ]);
      }
      if (url.includes('/templates/industries')) return jsonResponse(['Retail']);
      if (url.includes('/api/accounting/dashboard')) return jsonResponse(dashboardFor(50000));
      if (url.includes('/api/accounting/accounts')) return jsonResponse([]);
      if (url.includes('/api/accounting/journal-entries')) return jsonResponse([]);
      if (url.includes('/api/accounting/vouchers')) return jsonResponse([]);
      if (url.includes('/api/accounting/financial-years')) return jsonResponse([]);
      if (url.includes('/api/accounting/customers')) return jsonResponse([]);
      if (url.includes('/api/accounting/suppliers')) return jsonResponse([]);
      return jsonResponse([]);
    });
  });

  it('renders grouped secondary navigation with all 17 subviews and active indicator', async () => {
    render(
      <AuthProvider>
        <Accounting />
      </AuthProvider>
    );

    const nav = await screen.findByRole('navigation', { name: 'Accounting navigation' });
    expect(nav).toBeInTheDocument();

    const expectedLabels = [
      'Dashboard',
      'Chart of Accounts',
      'Account Templates',
      'Financial Calendar',
      'Cost Centres',
      'Journal Entries',
      'Vouchers',
      'Customers & Suppliers',
      'AR/AP Settlements',
      'Banking',
      'Fixed Assets',
      'General Ledger',
      'Trial Balance',
      'Financial Statements',
      'AR/AP & Aging',
      'Cost Centre Reports',
      'Comparative Reports',
    ];

    const escapeRegex = (s: string) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    for (const label of expectedLabels) {
      expect(
        within(nav).getByRole('button', { name: new RegExp(`^${escapeRegex(label)}(\\s*\\(\\d+\\))?$`, 'i') })
      ).toBeInTheDocument();
    }

    const dashBtn = within(nav).getByRole('button', { name: /Dashboard/i });
    expect(dashBtn).toHaveAttribute('aria-current', 'page');

    const coaBtn = within(nav).getByRole('button', { name: /Chart of Accounts/i });
    fireEvent.click(coaBtn);
    await waitFor(() => {
      expect(coaBtn).toHaveAttribute('aria-current', 'page');
    });
    expect(dashBtn).not.toHaveAttribute('aria-current');
  });

  it('supports collapsing and expanding navigation groups and opening mobile drawer', async () => {
    render(
      <AuthProvider>
        <Accounting />
      </AuthProvider>
    );

    const setupToggle = await screen.findByRole('button', { name: /Setup & Masters/i });
    expect(setupToggle).toHaveAttribute('aria-expanded', 'true');
    fireEvent.click(setupToggle);
    expect(setupToggle).toHaveAttribute('aria-expanded', 'false');
    expect(screen.queryByRole('button', { name: /Account Templates/i })).not.toBeInTheDocument();
    fireEvent.click(setupToggle);
    expect(setupToggle).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByRole('button', { name: /Account Templates/i })).toBeInTheDocument();

    // Open mobile drawer and pick a section
    const sectionsBtn = screen.getByRole('button', { name: /Sections/i });
    fireEvent.click(sectionsBtn);
    const dialog = await screen.findByRole('dialog', { name: 'Accounting navigation' });
    expect(dialog).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Close sections' }));
    await waitFor(() => {
      expect(screen.queryByRole('dialog', { name: 'Accounting navigation' })).not.toBeInTheDocument();
    });
  });

  it('shows error Alert with Retry button and reloads on click', async () => {
    let dashboardCalls = 0;
    globalThis.fetch = vi.fn().mockImplementation((input: string) => {
      const url = String(input);
      if (url.includes('/api/organizations')) {
        return jsonResponse([
          {
            id: ORG_A,
            businessName: 'Alpha Traders',
            businessCategory: 'Retail',
            country: 'India',
            currency: 'INR',
            currentRole: 'OWNER',
          },
        ]);
      }
      if (url.includes('/templates/industries')) return jsonResponse(['Retail']);
      if (url.includes('/api/accounting/dashboard')) {
        dashboardCalls += 1;
        if (dashboardCalls === 1) {
          return jsonResponse({ message: 'Temporary ledger failure' }, 500);
        }
        return jsonResponse(dashboardFor(75000));
      }
      return jsonResponse([]);
    });

    render(
      <AuthProvider>
        <Accounting />
      </AuthProvider>
    );

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Temporary ledger failure');

    fireEvent.click(screen.getByRole('button', { name: 'Retry' }));
    await waitFor(() => {
      expect(dashboardCalls).toBeGreaterThanOrEqual(2);
    });
  });

  it('discards stale responses from previous organization when switching orgs', async () => {
    let resolveOrgADashboard!: (value: Response) => void;
    const orgADashboardPromise = new Promise<Response>((resolve) => {
      resolveOrgADashboard = resolve;
    });

    globalThis.fetch = vi.fn().mockImplementation((input: string) => {
      const url = String(input);
      if (url.includes('/api/organizations')) {
        return jsonResponse([
          {
            id: ORG_A,
            businessName: 'Alpha Traders',
            businessCategory: 'Retail',
            country: 'India',
            currency: 'INR',
            currentRole: 'OWNER',
          },
          {
            id: ORG_B,
            businessName: 'Beta Manufacturing',
            businessCategory: 'Manufacturing',
            country: 'India',
            currency: 'INR',
            currentRole: 'ADMIN',
          },
        ]);
      }
      if (url.includes('/templates/industries')) return jsonResponse(['Retail']);
      if (url.includes(`/api/accounting/dashboard?organizationId=${ORG_A}`)) {
        return orgADashboardPromise;
      }
      if (url.includes(`/api/accounting/dashboard?organizationId=${ORG_B}`)) {
        return jsonResponse(dashboardFor(99999));
      }
      return jsonResponse([]);
    });

    render(
      <AuthProvider>
        <OrgSwitchHelper />
        <Accounting />
      </AuthProvider>
    );

    // Switch to Org B before Org A dashboard finishes
    fireEvent.click(screen.getByRole('button', { name: 'Switch to Org B' }));

    await waitFor(() => {
      expect(screen.getByText(/Beta Manufacturing/)).toBeInTheDocument();
      expect(screen.getByText(/99,999\.00/)).toBeInTheDocument();
    });

    // Now resolve stale Org A request with a different number
    await act(async () => {
      resolveOrgADashboard(await jsonResponse(dashboardFor(12345)));
    });

    // Org B value must remain; stale Org A value must never appear
    expect(screen.getByText(/99,999\.00/)).toBeInTheDocument();
    expect(screen.queryByText(/12,345\.00/)).not.toBeInTheDocument();
  });

  it('translates workspace groups and controls in Hindi and Marathi', async () => {
    render(
      <AuthProvider>
        <Accounting />
      </AuthProvider>
    );

    await screen.findByRole('navigation', { name: 'Accounting navigation' });

    await act(async () => {
      await i18n.changeLanguage('hi');
    });
    expect(await screen.findByRole('navigation', { name: 'लेखांकन नेविगेशन' })).toBeInTheDocument();
    expect(screen.getByText('सेटअप और मास्टर्स')).toBeInTheDocument();
    expect(screen.getByText('लेनदेन')).toBeInTheDocument();
    expect(screen.getByText('रिपोर्ट और विवरण')).toBeInTheDocument();

    await act(async () => {
      await i18n.changeLanguage('mr');
    });
    expect(await screen.findByRole('navigation', { name: 'लेखांकन नेव्हिगेशन' })).toBeInTheDocument();
    expect(screen.getByText('सेटअप आणि मास्टर्स')).toBeInTheDocument();
    expect(screen.getByText('व्यवहार')).toBeInTheDocument();
    expect(screen.getByText('अहवाल आणि विवरणे')).toBeInTheDocument();
  });
});
