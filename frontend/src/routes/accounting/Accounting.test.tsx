import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import Accounting from '../Accounting';
import { AuthProvider } from '../../context/AuthContext';
import i18n from '../../i18n';

describe('Accounting Module', () => {
  const orgId = '11111111-1111-1111-1111-111111111111';

  const mockDashboard = {
    totalIncome: 125000,
    totalExpenses: 75000,
    netProfitOrLoss: 50000,
    cashBalance: 15000,
    bankBalance: 30000,
    cashAndBankBalance: 45000,
    accountsReceivable: 30000,
    accountsPayable: 15000,
    trialBalanceBalanced: true,
    totalAccountsCount: 6,
    postedEntriesCount: 12,
    draftEntriesCount: 1,
    currency: 'INR',
    recentTransactions: [
      {
        id: 'je-1',
        entryNumber: 'JE-2026-00001',
        entryDate: '2026-04-10',
        description: 'Sales of merchandise',
        totalDebit: 15000,
        totalCredit: 15000,
        status: 'POSTED',
        lines: [],
      },
    ],
  };

  const mockAccounts = [
    {
      id: 'acc-1',
      organizationId: orgId,
      accountCode: '1001',
      accountName: 'Cash on Hand',
      accountType: 'ASSET',
      normalBalance: 'DEBIT',
      openingBalance: 10000,
      currentBalance: 25000,
      isActive: true,
      isSystemAccount: false,
    },
    {
      id: 'acc-2',
      organizationId: orgId,
      accountCode: '4001',
      accountName: 'Sales Revenue',
      accountType: 'REVENUE',
      normalBalance: 'CREDIT',
      openingBalance: 0,
      currentBalance: 125000,
      isActive: true,
      isSystemAccount: false,
    },
  ];

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    sessionStorage.setItem('authToken', 'test.jwt.token');
    sessionStorage.setItem(
      'authUser',
      JSON.stringify({ id: 'user-1', fullName: 'Atharva Patrikar', email: 'atharva@test.com' })
    );
    sessionStorage.setItem('orgId', orgId);
    sessionStorage.setItem(
      'userOrganizations',
      JSON.stringify([
        {
          id: orgId,
          businessName: 'Patrikar Retail & E-commerce',
          businessCategory: 'Retail & E-commerce',
          country: 'India',
          currency: 'INR',
          interfaceLanguage: 'mr',
          currentRole: 'OWNER',
        },
      ])
    );

    i18n.changeLanguage('mr');

    globalThis.fetch = vi.fn().mockImplementation((url: string) => {
      if (url.includes('/api/organizations')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => [
            {
              id: orgId,
              businessName: 'Patrikar Retail & E-commerce',
              businessCategory: 'Retail & E-commerce',
              country: 'India',
              currency: 'INR',
              interfaceLanguage: 'mr',
              currentRole: 'OWNER',
            },
          ],
        });
      }
      if (url.includes('/templates/industries')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ['Retail and E-commerce', 'Manufacturing', 'Healthcare and Clinics'],
        });
      }
      if (url.endsWith('/api/accounting/templates') || url.includes('/templates?')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => [
            {
              id: 'retail-ecommerce',
              name: 'Retail and E-commerce',
              description: 'Retail stores and e-commerce brands',
              accountCount: 18,
            },
            {
              id: 'manufacturing',
              name: 'Manufacturing',
              description: 'Factories and production plants',
              accountCount: 20,
            },
          ],
        });
      }
      if (url.includes('/dashboard')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => mockDashboard,
        });
      }
      if (url.includes('/accounts')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => mockAccounts,
        });
      }
      if (url.includes('/journal-entries')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => mockDashboard.recentTransactions,
        });
      }
      if (url.includes('/vouchers')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => [],
        });
      }
      if (url.includes('/financial-years')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => [
            {
              id: 'fy-1',
              organizationId: orgId,
              yearName: 'FY 2026-27',
              startDate: '2026-04-01',
              endDate: '2027-03-31',
              isClosed: false,
              periods: [
                {
                  id: 'p-1',
                  financialYearId: 'fy-1',
                  periodNumber: 1,
                  periodName: 'April 2026',
                  startDate: '2026-04-01',
                  endDate: '2026-04-30',
                  isClosed: false,
                },
              ],
            },
          ],
        });
      }
      if (url.includes('/reports/trial-balance')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({
            startDate: '2026-04-01',
            endDate: '2027-03-31',
            asOfDate: '2026-04-30',
            balanced: true,
            totalDebit: 25000,
            totalCredit: 25000,
            totalOpeningDebit: 10000,
            totalOpeningCredit: 10000,
            totalPeriodDebit: 15000,
            totalPeriodCredit: 15000,
            totalClosingDebit: 25000,
            totalClosingCredit: 25000,
            difference: 0,
            accounts: [
              {
                accountId: 'acc-1',
                accountCode: '1001',
                accountName: 'Cash on Hand',
                accountType: 'ASSET',
                normalBalance: 'DEBIT',
                openingDebit: 10000,
                openingCredit: 0,
                periodDebit: 15000,
                periodCredit: 0,
                closingDebit: 25000,
                closingCredit: 0,
                debitBalance: 25000,
                creditBalance: 0,
              },
              {
                accountId: 'acc-2',
                accountCode: '4001',
                accountName: 'Sales Revenue',
                accountType: 'INCOME',
                normalBalance: 'CREDIT',
                openingDebit: 0,
                openingCredit: 10000,
                periodDebit: 0,
                periodCredit: 15000,
                closingDebit: 0,
                closingCredit: 25000,
                debitBalance: 0,
                creditBalance: 25000,
              },
            ],
          }),
        });
      }
      if (url.includes('/reports/profit-loss')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({
            startDate: '2026-04-01',
            endDate: '2026-04-30',
            totalRevenue: 25000,
            otherIncome: 0,
            totalIncome: 25000,
            costOfGoodsSold: 5000,
            grossProfit: 20000,
            operatingExpenses: 5000,
            operatingProfit: 15000,
            otherExpenses: 0,
            totalExpenses: 10000,
            netProfit: 15000,
            revenueItems: [
              { accountId: 'acc-2', accountCode: '4001', accountName: 'Sales Revenue', amount: 25000 },
            ],
            cogsItems: [
              { accountId: 'acc-3', accountCode: '5001', accountName: 'Cost of Goods Sold', amount: 5000 },
            ],
            operatingExpenseItems: [
              { accountId: 'acc-4', accountCode: '6001', accountName: 'Store Rent', amount: 5000 },
            ],
            otherIncomeItems: [],
            otherExpenseItems: [],
          }),
        });
      }
      if (url.includes('/reports/balance-sheet')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({
            asOfDate: '2026-04-30',
            totalAssets: 35000,
            currentAssetsTotal: 35000,
            fixedAssetsTotal: 0,
            totalLiabilities: 5000,
            currentLiabilitiesTotal: 5000,
            longTermLiabilitiesTotal: 0,
            capitalEquity: 15000,
            priorRetainedEarnings: 0,
            retainedEarnings: 15000,
            currentPeriodProfit: 15000,
            totalEquity: 30000,
            totalLiabilitiesAndEquity: 35000,
            imbalanceAmount: 0,
            balanced: true,
            currentAssetItems: [
              { accountId: 'acc-1', accountCode: '1001', accountName: 'Cash on Hand', amount: 35000 },
            ],
            fixedAssetItems: [],
            currentLiabilityItems: [
              { accountId: 'acc-5', accountCode: '2001', accountName: 'Accounts Payable', amount: 5000 },
            ],
            longTermLiabilityItems: [],
            equityItems: [
              { accountId: 'acc-6', accountCode: '3001', accountName: 'Owner Equity', amount: 15000 },
            ],
          }),
        });
      }
      if (url.includes('/reports/cash-flow')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => ({
            startDate: '2026-04-01',
            endDate: '2026-04-30',
            operatingActivitiesTotal: 25000,
            investingActivitiesTotal: 0,
            financingActivitiesTotal: 0,
            netCashFlow: 25000,
            openingCashBalance: 10000,
            closingCashBalance: 35000,
            ledgerClosingCashBalance: 35000,
            isReconciledWithLedger: true,
            reconciliationDiscrepancy: 0,
            operatingItems: [
              { accountId: 'acc-2', accountCode: '4001', accountName: 'Sales Receipts', amount: 25000 },
            ],
            investingItems: [],
            financingItems: [],
            unclassifiedItems: [],
          }),
        });
      }
      if (url.includes('/customers')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => [],
        });
      }
      if (url.includes('/suppliers')) {
        return Promise.resolve({
          ok: true,
          status: 200,
          json: async () => [],
        });
      }

      return Promise.resolve({
        ok: true,
        status: 200,
        json: async () => ({}),
      });
    });
  });

  const renderComponent = () => {
    return render(
      <AuthProvider>
        <Accounting />
      </AuthProvider>
    );
  };

  it('renders accounting dashboard with metric cards and double-entry equilibrium notice', async () => {
    renderComponent();

    await waitFor(() => {
      expect(screen.getByText('व्यावसायिक लेखा इंजिन (Accounting)')).toBeInTheDocument();
      expect(screen.getByText(/Patrikar Retail & E-commerce/i)).toBeInTheDocument();
    });

    // Check KPI cards rendered
    expect(screen.getByText('एकूण उत्पन्न (Income)')).toBeInTheDocument();
    expect(screen.getByText('एकूण खर्च (Expenses)')).toBeInTheDocument();
    expect(screen.getByText('निव्वळ नफा / तोटा (Net Profit)')).toBeInTheDocument();
    expect(screen.getByText('रोख शिल्लक (Cash)')).toBeInTheDocument();
    expect(screen.getByText('बँक शिल्लक (Bank)')).toBeInTheDocument();

    // Equilibrium verified banner
    await waitFor(() => {
      expect(screen.getByText(/समतोल प्रमाणित/i)).toBeInTheDocument();
    });
  });

  it('navigates to Chart of Accounts tab and displays accounts', async () => {
    renderComponent();

    await waitFor(() => {
      expect(screen.getByText(/खात्यांची सूची \(Chart of Accounts\)/i)).toBeInTheDocument();
    });

    const coaTab = screen.getByRole('button', { name: /खात्यांची सूची \(Chart of Accounts\)/i });
    fireEvent.click(coaTab);

    await waitFor(() => {
      expect(screen.getByText('1001')).toBeInTheDocument();
      expect(screen.getByText('Cash on Hand')).toBeInTheDocument();
      expect(screen.getByText('4001')).toBeInTheDocument();
      expect(screen.getByText('Sales Revenue')).toBeInTheDocument();
    });
  });

  it('navigates to Journal Entries tab and opens new journal entry modal', async () => {
    renderComponent();

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /रोजकीर्द \(Journal Entries\)/i })).toBeInTheDocument();
    });

    const jeTab = screen.getByRole('button', { name: /रोजकीर्द \(Journal Entries\)/i });
    fireEvent.click(jeTab);

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /\+ नवीन रोजकीर्द नोंद/i })).toBeInTheDocument();
    });

    const newBtn = screen.getByRole('button', { name: /\+ नवीन रोजकीर्द नोंद/i });
    fireEvent.click(newBtn);

    expect(screen.getByText('दुहेरी नोंद रोजकीर्द तयार करा')).toBeInTheDocument();
    expect(screen.getByText(/असंतुलित/i)).toBeInTheDocument();
  });

  it('navigates to Financial Calendar tab and displays periods', async () => {
    renderComponent();

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /आर्थिक वर्षे आणि कालावधी/i })).toBeInTheDocument();
    });

    const fyTab = screen.getByRole('button', { name: /आर्थिक वर्षे आणि कालावधी/i });
    fireEvent.click(fyTab);

    await waitFor(() => {
      expect(screen.getByText('FY 2026-27')).toBeInTheDocument();
      expect(screen.getByText('April 2026')).toBeInTheDocument();
      expect(screen.getByText('खुले')).toBeInTheDocument();
    });
  });

  it('navigates to Account Templates tab and displays available industry templates', async () => {
    renderComponent();

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /खाते टेम्पलेट्स/i })).toBeInTheDocument();
    });

    const tmplTab = screen.getByRole('button', { name: /खाते टेम्पलेट्स/i });
    fireEvent.click(tmplTab);

    await waitFor(() => {
      expect(screen.getByText('उद्योग खाते टेम्पलेट्स')).toBeInTheDocument();
      expect(screen.getByText('Retail and E-commerce')).toBeInTheDocument();
      expect(screen.getByText('Manufacturing')).toBeInTheDocument();
    });
  });

  it('navigates to Trial Balance tab and displays 8-column table with equilibrium status', async () => {
    renderComponent();

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /तेरीज पत्रक \(Trial Balance\)/i })).toBeInTheDocument();
    });

    const tbTab = screen.getByRole('button', { name: /तेरीज पत्रक \(Trial Balance\)/i });
    fireEvent.click(tbTab);

    await waitFor(() => {
      expect(screen.getByText(/समतोल प्रमाणित/i)).toBeInTheDocument();
      expect(screen.getByText('1001')).toBeInTheDocument();
      expect(screen.getByText('Cash on Hand')).toBeInTheDocument();
      expect(screen.getByText('4001')).toBeInTheDocument();
      expect(screen.getByText('Sales Revenue')).toBeInTheDocument();
      expect(screen.getByRole('button', { name: /CSV निर्यात करा/i })).toBeInTheDocument();
      expect(screen.getByRole('button', { name: /अहवाल छापा/i })).toBeInTheDocument();
    });
  });

  it('navigates to Financial Statements tab and displays P&L, Balance Sheet, and Cash Flow', async () => {
    renderComponent();

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /आर्थिक विवरणपत्रे/i })).toBeInTheDocument();
    });

    const reportsTab = screen.getByRole('button', { name: /आर्थिक विवरणपत्रे/i });
    fireEvent.click(reportsTab);

    await waitFor(() => {
      // P&L
      expect(screen.getByText('नफा आणि तोटा विवरण')).toBeInTheDocument();
      expect(screen.getByText('1. Revenue from Operations')).toBeInTheDocument();
      expect(screen.getByText('स्थूल नफा (Gross Profit)')).toBeInTheDocument();
      expect(screen.getByText('निव्वळ नफा / तोटा (Net Profit)')).toBeInTheDocument();
    });

    // Switch to Balance Sheet sub-tab
    const bsTab = screen.getByRole('button', { name: /ताळेबंद \(Balance Sheet\)/i });
    fireEvent.click(bsTab);

    await waitFor(() => {
      expect(screen.getByText(/लेखांकन समीकरण प्रमाणित/i)).toBeInTheDocument();
      expect(screen.getByText('I. ASSETS')).toBeInTheDocument();
      expect(screen.getByText('II. LIABILITIES')).toBeInTheDocument();
      expect(screen.getByText('III. EQUITY')).toBeInTheDocument();
      expect(screen.getByText('एकूण देयता आणि भांडवल')).toBeInTheDocument();
    });

    // Switch to Cash Flow sub-tab
    const cfTab = screen.getByRole('button', { name: /रोख प्रवाह विवरण \(Cash Flow\)/i });
    fireEvent.click(cfTab);

    await waitFor(() => {
      expect(screen.getByText(/खातेवही \(GL\) रोख व बँक शिलकीशी पूर्णपणे जुळलेले/i)).toBeInTheDocument();
      expect(screen.getByText('आरंभीची रोख आणि बँक शिल्लक')).toBeInTheDocument();
      expect(screen.getByText('अखेरची रोख आणि बँक शिल्लक')).toBeInTheDocument();
    });
  });

  it('displays Cash Balance and Bank Balance on Dashboard and navigates to Customers & Suppliers with exports', async () => {
    renderComponent();

    await waitFor(() => {
      expect(screen.getByText(/रोख शिल्लक/i)).toBeInTheDocument();
      expect(screen.getByText(/बँक शिल्लक/i)).toBeInTheDocument();
      expect(screen.getAllByText(/15,000\.00/).length).toBeGreaterThan(0);
      expect(screen.getAllByText(/30,000\.00/).length).toBeGreaterThan(0);
    });

    const partiesTab = screen.getByRole('button', { name: /ग्राहक आणि पुरवठादार/i });
    fireEvent.click(partiesTab);

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /CSV निर्यात करा/i })).toBeInTheDocument();
      expect(screen.getByRole('button', { name: /Excel/i })).toBeInTheDocument();
      expect(screen.getByRole('button', { name: /PDF/i })).toBeInTheDocument();
    });
  });
});

