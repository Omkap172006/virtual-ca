import React, { useState, useEffect, useCallback, useRef } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { useApi } from '../hooks/useApi';
import { Alert, Badge, Button, Card, Drawer, EmptyState, PageHeader } from '../components/ui';
import {
  AccountingDashboardSummary,
  ChartOfAccount,
  JournalEntry,
  AccountingVoucher,
  FinancialYear,
  Customer,
  Supplier,
  GeneralLedgerResponse,
  TrialBalanceResponse,
  ProfitLossResponse,
  BalanceSheetResponse,
  CashFlowResponse,
  PartyLedgerResponse,
} from '../types/accounting';
import { AccountingDashboard } from './accounting/AccountingDashboard';
import { ChartOfAccountsView } from './accounting/ChartOfAccountsView';
import { AccountTemplatesView } from './accounting/AccountTemplatesView';
import { JournalEntriesView } from './accounting/JournalEntriesView';
import { VouchersView } from './accounting/VouchersView';
import { GeneralLedgerView } from './accounting/GeneralLedgerView';
import { TrialBalanceView, TrialBalanceFilterParams } from './accounting/TrialBalanceView';
import {
  FinancialReportsView,
  ProfitLossFilterParams,
  BalanceSheetFilterParams,
  CashFlowFilterParams,
} from './accounting/FinancialReportsView';
import { FinancialYearView } from './accounting/FinancialYearView';
import { CustomerSupplierView } from './accounting/CustomerSupplierView';
import { ArApReportsView } from './accounting/ArApReportsView';
import { ArApSettlementView } from './accounting/ArApSettlementView';
import { BankAccountsView } from './accounting/BankAccountsView';
import { FixedAssetsView } from './accounting/FixedAssetsView';
import { CostCentresView } from './accounting/CostCentresView';
import { CostCentreReportsView } from './accounting/CostCentreReportsView';
import { ComparativeReportsView } from './accounting/ComparativeReportsView';

export const Accounting: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId, userOrganizations } = useAuth();
  const { request, downloadFile } = useApi();

  const [activeTab, setActiveTab] = useState<string>('dashboard');
  const [mobileNavOpen, setMobileNavOpen] = useState(false);
  const [collapsedGroups, setCollapsedGroups] = useState<Record<string, boolean>>({});
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const loadRequestIdRef = useRef(0);

  // Core Data
  const [summary, setSummary] = useState<AccountingDashboardSummary | null>(null);
  const [accounts, setAccounts] = useState<ChartOfAccount[]>([]);
  const [journalEntries, setJournalEntries] = useState<JournalEntry[]>([]);
  const [vouchers, setVouchers] = useState<AccountingVoucher[]>([]);
  const [financialYears, setFinancialYears] = useState<FinancialYear[]>([]);
  const [customers, setCustomers] = useState<Customer[]>([]);
  const [suppliers, setSuppliers] = useState<Supplier[]>([]);
  const [availableIndustries, setAvailableIndustries] = useState<string[]>([]);

  // Find active organization details
  const activeOrg = Array.isArray(userOrganizations)
    ? userOrganizations.find((o) => o.id === activeOrgId)
    : undefined;
  const currencySymbol = activeOrg?.currency === 'USD' ? '$' : activeOrg?.currency === 'EUR' ? '€' : '₹';
  const canManageArAp = activeOrg?.currentRole === 'OWNER' || activeOrg?.currentRole === 'ADMIN';

  // Reset state immediately on organization switch to prevent stale cross-tenant display
  useEffect(() => {
    setSummary(null);
    setAccounts([]);
    setJournalEntries([]);
    setVouchers([]);
    setFinancialYears([]);
    setCustomers([]);
    setSuppliers([]);
    setSelectedLedgerAccountId('');
    setError(null);
  }, [activeOrgId]);

  // Load all accounting initial data for tenant (guarded against out-of-order responses)
  const loadInitialData = useCallback(async () => {
    if (!activeOrgId) return;
    const requestId = ++loadRequestIdRef.current;
    setLoading(true);
    setError(null);
    try {
      // 1. Fetch template industries
      const industries = await request('GET', '/api/accounting/templates/industries');
      if (requestId !== loadRequestIdRef.current) return;
      setAvailableIndustries(industries || []);

      // 2. Fetch dashboard summary
      const sum = await request('GET', `/api/accounting/dashboard?organizationId=${activeOrgId}`);
      if (requestId !== loadRequestIdRef.current) return;
      setSummary(sum);

      // 3. Fetch Chart of Accounts
      const accList = await request('GET', `/api/accounting/accounts?organizationId=${activeOrgId}`);
      if (requestId !== loadRequestIdRef.current) return;
      setAccounts(accList || []);

      // 4. Fetch Journal Entries
      const jeList = await request('GET', `/api/accounting/journal-entries?organizationId=${activeOrgId}`);
      if (requestId !== loadRequestIdRef.current) return;
      setJournalEntries(jeList || []);

      // 5. Fetch Vouchers
      const vList = await request('GET', `/api/accounting/vouchers?organizationId=${activeOrgId}`);
      if (requestId !== loadRequestIdRef.current) return;
      setVouchers(vList || []);

      // 6. Fetch Financial Years
      const fyList = await request('GET', `/api/accounting/financial-years?organizationId=${activeOrgId}`);
      if (requestId !== loadRequestIdRef.current) return;
      setFinancialYears(fyList || []);

      // 7. Fetch Customers & Suppliers
      const cList = await request('GET', `/api/accounting/customers?organizationId=${activeOrgId}`);
      if (requestId !== loadRequestIdRef.current) return;
      setCustomers(cList || []);
      const sList = await request('GET', `/api/accounting/suppliers?organizationId=${activeOrgId}`);
      if (requestId !== loadRequestIdRef.current) return;
      setSuppliers(sList || []);
    } catch (err: unknown) {
      if (requestId !== loadRequestIdRef.current) return;
      console.error('Failed to load accounting data:', err);
      setError(err instanceof Error ? err.message : 'Error loading accounting module.');
    } finally {
      if (requestId === loadRequestIdRef.current) {
        setLoading(false);
      }
    }
  }, [activeOrgId, request]);

  useEffect(() => {
    loadInitialData();
  }, [loadInitialData]);

  // Operations Handlers
  const handleInitializeCOA = async (industry: string) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/initialize?organizationId=${activeOrgId}`, {
      industry,
      country: activeOrg?.country || 'India',
    });
    await loadInitialData();
  };

  const handleCreateAccount = async (reqPayload: Record<string, unknown>) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/accounts?organizationId=${activeOrgId}`, reqPayload);
    await loadInitialData();
  };

  const handleUpdateAccount = async (id: string, reqPayload: Record<string, unknown>) => {
    if (!activeOrgId) return;
    await request('PUT', `/api/accounting/accounts/${id}?organizationId=${activeOrgId}`, reqPayload);
    await loadInitialData();
  };

  const handleDeactivateAccount = async (id: string) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/accounts/${id}/deactivate?organizationId=${activeOrgId}`);
    await loadInitialData();
  };

  const handleDeleteAccount = async (id: string) => {
    if (!activeOrgId) return;
    await request('DELETE', `/api/accounting/accounts/${id}?organizationId=${activeOrgId}`);
    await loadInitialData();
  };

  const handleCreateEntry = async (reqPayload: Record<string, unknown>) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/journal-entries?organizationId=${activeOrgId}`, reqPayload);
    await loadInitialData();
  };

  const handleUpdateDraftEntry = async (id: string, reqPayload: Record<string, unknown>) => {
    if (!activeOrgId) return;
    await request('PUT', `/api/accounting/journal-entries/${id}?organizationId=${activeOrgId}`, reqPayload);
    await loadInitialData();
  };

  const handleDeleteDraftEntry = async (id: string) => {
    if (!activeOrgId) return;
    await request('DELETE', `/api/accounting/journal-entries/${id}?organizationId=${activeOrgId}`);
    await loadInitialData();
  };

  const handleValidateEntry = async (id: string) => {
    if (!activeOrgId) return null;
    return await request('POST', `/api/accounting/journal-entries/${id}/validate?organizationId=${activeOrgId}`);
  };

  const handleValidateRequest = async (reqPayload: Record<string, unknown>) => {
    if (!activeOrgId) return null;
    return await request('POST', `/api/accounting/journal-entries/validate?organizationId=${activeOrgId}`, reqPayload);
  };

  const handlePostEntry = async (id: string) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/journal-entries/${id}/post?organizationId=${activeOrgId}`);
    await loadInitialData();
  };

  const handleReverseEntry = async (id: string, reason: string) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/journal-entries/${id}/reverse?organizationId=${activeOrgId}`, {
      reason,
    });
    await loadInitialData();
  };

  const handleCreateVoucher = async (reqPayload: unknown) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/vouchers?organizationId=${activeOrgId}`, reqPayload);
    await loadInitialData();
  };

  const handleUpdateDraftVoucher = async (id: string, reqPayload: unknown) => {
    if (!activeOrgId) return;
    await request('PUT', `/api/accounting/vouchers/${id}?organizationId=${activeOrgId}`, reqPayload);
    await loadInitialData();
  };

  const handleDeleteDraftVoucher = async (id: string) => {
    if (!activeOrgId) return;
    await request('DELETE', `/api/accounting/vouchers/${id}?organizationId=${activeOrgId}`);
    await loadInitialData();
  };

  const handleValidateVoucher = async (id: string) => {
    if (!activeOrgId) return null;
    return await request('POST', `/api/accounting/vouchers/${id}/validate?organizationId=${activeOrgId}`);
  };

  const handleValidateVoucherRequest = async (reqPayload: unknown) => {
    if (!activeOrgId) return null;
    return await request('POST', `/api/accounting/vouchers/validate?organizationId=${activeOrgId}`, reqPayload);
  };

  const handlePostVoucher = async (id: string) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/vouchers/${id}/post?organizationId=${activeOrgId}`);
    await loadInitialData();
  };

  const handleReverseVoucher = async (id: string, reason: string) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/vouchers/${id}/reverse?organizationId=${activeOrgId}`, {
      reason,
    });
    await loadInitialData();
  };

  const [selectedLedgerAccountId, setSelectedLedgerAccountId] = useState<string>('');

  const handleNavigateToLedger = (accountId: string) => {
    setSelectedLedgerAccountId(accountId);
    setActiveTab('ledger');
  };

  const handleFetchLedger = async (accountId: string, start?: string, end?: string, search?: string): Promise<GeneralLedgerResponse> => {
    let url = `/api/accounting/reports/general-ledger/${accountId}?organizationId=${activeOrgId}`;
    if (start) url += `&startDate=${start}`;
    if (end) url += `&endDate=${end}`;
    if (search) url += `&search=${encodeURIComponent(search)}`;
    return await request('GET', url);
  };

  const handleFetchTrialBalance = async (params?: TrialBalanceFilterParams | string): Promise<TrialBalanceResponse> => {
    let url = `/api/accounting/reports/trial-balance?organizationId=${activeOrgId}`;
    if (typeof params === 'string') {
      if (params) url += `&asOfDate=${params}`;
    } else if (params) {
      if (params.asOfDate) url += `&asOfDate=${params.asOfDate}`;
      if (params.startDate) url += `&startDate=${params.startDate}`;
      if (params.endDate) url += `&endDate=${params.endDate}`;
      if (params.financialYearId) url += `&financialYearId=${params.financialYearId}`;
      if (params.accountingPeriodId) url += `&accountingPeriodId=${params.accountingPeriodId}`;
      if (params.includeZeroBalances !== undefined) url += `&includeZeroBalances=${params.includeZeroBalances}`;
    }
    return await request('GET', url);
  };

  const handleFetchProfitLoss = async (startOrParams?: ProfitLossFilterParams | string, end?: string): Promise<ProfitLossResponse> => {
    let url = `/api/accounting/reports/profit-loss?organizationId=${activeOrgId}`;
    if (typeof startOrParams === 'string') {
      if (startOrParams) url += `&startDate=${startOrParams}`;
      if (end) url += `&endDate=${end}`;
    } else if (startOrParams) {
      if (startOrParams.startDate) url += `&startDate=${startOrParams.startDate}`;
      if (startOrParams.endDate) url += `&endDate=${startOrParams.endDate}`;
      if (startOrParams.financialYearId) url += `&financialYearId=${startOrParams.financialYearId}`;
      if (startOrParams.accountingPeriodId) url += `&accountingPeriodId=${startOrParams.accountingPeriodId}`;
      if (startOrParams.comparisonStartDate) url += `&comparisonStartDate=${startOrParams.comparisonStartDate}`;
      if (startOrParams.comparisonEndDate) url += `&comparisonEndDate=${startOrParams.comparisonEndDate}`;
    }
    return await request('GET', url);
  };

  const handleFetchBalanceSheet = async (asOfOrParams?: BalanceSheetFilterParams | string): Promise<BalanceSheetResponse> => {
    let url = `/api/accounting/reports/balance-sheet?organizationId=${activeOrgId}`;
    if (typeof asOfOrParams === 'string') {
      if (asOfOrParams) url += `&asOfDate=${asOfOrParams}`;
    } else if (asOfOrParams) {
      if (asOfOrParams.asOfDate) url += `&asOfDate=${asOfOrParams.asOfDate}`;
      if (asOfOrParams.financialYearId) url += `&financialYearId=${asOfOrParams.financialYearId}`;
      if (asOfOrParams.accountingPeriodId) url += `&accountingPeriodId=${asOfOrParams.accountingPeriodId}`;
    }
    return await request('GET', url);
  };

  const handleFetchCashFlow = async (startOrParams?: CashFlowFilterParams | string, end?: string): Promise<CashFlowResponse> => {
    let url = `/api/accounting/reports/cash-flow?organizationId=${activeOrgId}`;
    if (typeof startOrParams === 'string') {
      if (startOrParams) url += `&startDate=${startOrParams}`;
      if (end) url += `&endDate=${end}`;
    } else if (startOrParams) {
      if (startOrParams.startDate) url += `&startDate=${startOrParams.startDate}`;
      if (startOrParams.endDate) url += `&endDate=${startOrParams.endDate}`;
      if (startOrParams.financialYearId) url += `&financialYearId=${startOrParams.financialYearId}`;
      if (startOrParams.accountingPeriodId) url += `&accountingPeriodId=${startOrParams.accountingPeriodId}`;
    }
    return await request('GET', url);
  };

  const handleCreateFinancialYear = async (reqPayload: Record<string, unknown>) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/financial-years?organizationId=${activeOrgId}`, reqPayload);
    await loadInitialData();
  };

  const handleClosePeriod = async (periodId: string) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/periods/${periodId}/close?organizationId=${activeOrgId}`);
    await loadInitialData();
  };

  const handleReopenPeriod = async (periodId: string, reason: string) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/periods/${periodId}/reopen?organizationId=${activeOrgId}`, { reason });
    await loadInitialData();
  };

  const handleCreatePeriod = async (reqPayload: Record<string, unknown>) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/periods?organizationId=${activeOrgId}`, reqPayload);
    await loadInitialData();
  };

  const handleCreateCustomer = async (reqPayload: Record<string, unknown>) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/customers?organizationId=${activeOrgId}`, reqPayload);
    await loadInitialData();
  };

  const handleUpdateCustomer = async (id: string, reqPayload: Record<string, unknown>) => {
    if (!activeOrgId) return;
    await request('PUT', `/api/accounting/customers/${id}?organizationId=${activeOrgId}`, reqPayload);
    await loadInitialData();
  };

  const handleToggleCustomerActive = async (id: string, active: boolean) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/customers/${id}/status?organizationId=${activeOrgId}&active=${active}`);
    await loadInitialData();
  };

  const handleFetchCustomerLedger = async (id: string, start?: string, end?: string): Promise<PartyLedgerResponse> => {
    let url = `/api/accounting/customers/${id}/ledger?organizationId=${activeOrgId}`;
    if (start) url += `&startDate=${start}`;
    if (end) url += `&endDate=${end}`;
    return await request('GET', url);
  };

  const handleCreateSupplier = async (reqPayload: Record<string, unknown>) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/suppliers?organizationId=${activeOrgId}`, reqPayload);
    await loadInitialData();
  };

  const handleUpdateSupplier = async (id: string, reqPayload: Record<string, unknown>) => {
    if (!activeOrgId) return;
    await request('PUT', `/api/accounting/suppliers/${id}?organizationId=${activeOrgId}`, reqPayload);
    await loadInitialData();
  };

  const handleToggleSupplierActive = async (id: string, active: boolean) => {
    if (!activeOrgId) return;
    await request('POST', `/api/accounting/suppliers/${id}/status?organizationId=${activeOrgId}&active=${active}`);
    await loadInitialData();
  };

  const handleFetchSupplierLedger = async (id: string, start?: string, end?: string): Promise<PartyLedgerResponse> => {
    let url = `/api/accounting/suppliers/${id}/ledger?organizationId=${activeOrgId}`;
    if (start) url += `&startDate=${start}`;
    if (end) url += `&endDate=${end}`;
    return await request('GET', url);
  };

  const handleFilterDashboard = async (fyId?: string, periodId?: string, start?: string, end?: string) => {
    if (!activeOrgId) return;
    let url = `/api/accounting/dashboard?organizationId=${activeOrgId}`;
    if (fyId) url += `&financialYearId=${fyId}`;
    if (periodId) url += `&accountingPeriodId=${periodId}`;
    if (start) url += `&startDate=${start}`;
    if (end) url += `&endDate=${end}`;
    const sum = await request('GET', url);
    setSummary(sum);
  };

  const handleExport = async (
    dataset: string,
    format: 'csv' | 'xlsx' | 'pdf' = 'csv',
    params?: Record<string, string | boolean | undefined>
  ) => {
    if (!activeOrgId) return;
    try {
      const searchParams = new URLSearchParams();
      searchParams.set('organizationId', activeOrgId);
      searchParams.set('format', format);
      if (params) {
        Object.entries(params).forEach(([k, v]) => {
          if (v !== undefined && v !== '') {
            searchParams.set(k, String(v));
          }
        });
      }
      const cleanName = dataset.replace(/[^a-zA-Z0-9_-]/g, '_');
      const filename = `${cleanName}_${new Date().toISOString().slice(0, 10)}.${format}`;
      await downloadFile(`/api/accounting/export/${dataset}?${searchParams.toString()}`, filename);
    } catch (err: unknown) {
      console.error('Export failed:', err);
      alert(err instanceof Error ? err.message : 'Export failed');
    }
  };

  const handleExportCsv = async (dataset: string) => {
    await handleExport(dataset, 'csv');
  };

  if (!activeOrgId) {
    return (
      <Card>
        <EmptyState
          title={t('accounting.title', 'Professional Accounting')}
          description={t('organization.noActive', 'Please select or create an organization to manage accounts.')}
        />
      </Card>
    );
  }

  const navGroups: Array<{
    id: string;
    label: string;
    items: Array<{ id: string; icon: string; label: string; count?: number }>;
  }> = [
    {
      id: 'overview',
      label: t('accounting.workspace.group.overview', 'Overview'),
      items: [
        { id: 'dashboard', icon: '📊', label: t('accounting.nav.dashboard', 'Dashboard') },
      ],
    },
    {
      id: 'setup',
      label: t('accounting.workspace.group.setup', 'Setup & Masters'),
      items: [
        { id: 'accounts', icon: '📋', label: t('accounting.nav.coa', 'Chart of Accounts'), count: accounts.length },
        { id: 'templates', icon: '🏢', label: t('accounting.nav.templates', 'Account Templates') },
        { id: 'periods', icon: '📅', label: t('accounting.nav.periods', 'Financial Years & Periods') },
        { id: 'cost-centres', icon: '🏷️', label: t('accounting.nav.costCentres', 'Cost Centres') },
      ],
    },
    {
      id: 'transactions',
      label: t('accounting.workspace.group.transactions', 'Transactions'),
      items: [
        { id: 'journal', icon: '📖', label: t('accounting.nav.journal', 'Journal Entries'), count: journalEntries.length },
        { id: 'vouchers', icon: '🧾', label: t('accounting.nav.vouchers', 'Vouchers'), count: vouchers.length },
        { id: 'parties', icon: '👥', label: t('accounting.nav.parties', 'Customers & Suppliers') },
        { id: 'ar-ap-settlement', icon: '🤝', label: t('accounting.nav.arApSettlement', 'AR/AP Settlements') },
      ],
    },
    {
      id: 'assets',
      label: t('accounting.workspace.group.assets', 'Banking & Assets'),
      items: [
        { id: 'banking', icon: '🏦', label: t('accounting.nav.banking', 'Banking') },
        { id: 'fixed-assets', icon: '🏗️', label: t('accounting.nav.fixedAssets', 'Fixed Assets') },
      ],
    },
    {
      id: 'reports',
      label: t('accounting.workspace.group.reports', 'Reports & Statements'),
      items: [
        { id: 'ledger', icon: '📜', label: t('accounting.nav.ledger', 'General Ledger') },
        { id: 'trial-balance', icon: '⚖️', label: t('accounting.nav.trialBalance', 'Trial Balance') },
        { id: 'reports', icon: '📈', label: t('accounting.nav.reports', 'Financial Statements') },
        { id: 'ar-ap', icon: '⏳', label: t('accounting.nav.arAp', 'AR/AP & Aging') },
        { id: 'cost-centre-reports', icon: '📊', label: t('accounting.nav.costCentreReports', 'Cost Centre Reports') },
        { id: 'comparative-reports', icon: '📉', label: t('accounting.nav.comparativeReports', 'Comparative Reports') },
      ],
    },
  ];

  const allNavItems = navGroups.flatMap((g) => g.items);
  const currentNavItem = allNavItems.find((item) => item.id === activeTab) || allNavItems[0];

  const handleSelectTab = (tabId: string) => {
    setActiveTab(tabId);
    setMobileNavOpen(false);
  };

  const toggleGroup = (groupId: string) => {
    setCollapsedGroups((prev) => ({ ...prev, [groupId]: !prev[groupId] }));
  };

  const renderNav = () => (
    <nav className="vca-acct-nav" aria-label={t('accounting.workspace.navLabel', 'Accounting navigation')}>
      {navGroups.map((group) => {
        const isCollapsed = !!collapsedGroups[group.id];
        return (
          <div key={group.id} className="vca-acct-nav-group">
            <button
              type="button"
              className="vca-acct-nav-group-toggle"
              aria-expanded={!isCollapsed}
              onClick={() => toggleGroup(group.id)}
            >
              <span>{group.label}</span>
              <span aria-hidden="true">{isCollapsed ? '▸' : '▾'}</span>
            </button>
            {!isCollapsed && (
              <div className="vca-acct-nav-items">
                {group.items.map((item) => {
                  const isActive = activeTab === item.id;
                  return (
                    <button
                      key={item.id}
                      type="button"
                      className={`vca-acct-nav-btn ${isActive ? 'active' : ''}`.trim()}
                      aria-current={isActive ? 'page' : undefined}
                      onClick={() => handleSelectTab(item.id)}
                    >
                      <span className="vca-acct-nav-btn-label">
                        <span className="vca-acct-nav-icon" aria-hidden="true">{item.icon}</span>
                        <span>{item.label}</span>
                      </span>
                      {item.count !== undefined && (
                        <span className="vca-acct-nav-count">({item.count})</span>
                      )}
                    </button>
                  );
                })}
              </div>
            )}
          </div>
        );
      })}
    </nav>
  );

  const headerDesc = [activeOrg?.businessName, activeOrg?.businessCategory].filter(Boolean).join(' • ');

  return (
    <div className="accounting-module vca-acct-workspace">
      <PageHeader
        title={t('accounting.title', 'Accounting & Financial Engine')}
        description={headerDesc}
        actions={
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
            <Badge variant="primary">{activeOrg?.currency || 'INR'} ({currencySymbol})</Badge>
            {activeOrg?.currentRole && <Badge variant="neutral">{activeOrg.currentRole}</Badge>}
          </div>
        }
      />

      {error && (
        <Alert variant="error">
          <div className="vca-acct-alert-row">
            <span>{error}</span>
            <Button variant="secondary" size="sm" onClick={() => loadInitialData()}>
              {t('accounting.workspace.retry', 'Retry')}
            </Button>
          </div>
        </Alert>
      )}

      {/* Mobile / Tablet Navigation Bar */}
      <div className="vca-acct-mobile-bar">
        <span className="vca-acct-mobile-active">
          <span aria-hidden="true">{currentNavItem.icon}</span>
          <span>{currentNavItem.label}</span>
        </span>
        <Button
          variant="secondary"
          size="sm"
          aria-expanded={mobileNavOpen}
          onClick={() => setMobileNavOpen(true)}
        >
          ☰ {t('accounting.workspace.openNav', 'Sections')}
        </Button>
      </div>

      <Drawer
        open={mobileNavOpen}
        side="left"
        title={t('accounting.workspace.navLabel', 'Accounting navigation')}
        closeLabel={t('accounting.workspace.closeNav', 'Close sections')}
        onClose={() => setMobileNavOpen(false)}
      >
        {renderNav()}
      </Drawer>

      <div className="vca-acct-shell">
        <aside className="vca-acct-nav-panel">
          {renderNav()}
        </aside>

        {/* Tab Panels */}
        <div className="tab-content-area vca-acct-content">
        {activeTab === 'dashboard' && (
          <AccountingDashboard
            summary={summary}
            loading={loading}
            currencySymbol={currencySymbol}
            financialYears={financialYears}
            onNavigateTab={(tab) => setActiveTab(tab)}
            onInitializeCOA={handleInitializeCOA}
            onFilterDashboard={handleFilterDashboard}
            onExportCsv={handleExportCsv}
            onExport={handleExport}
            availableIndustries={availableIndustries}
          />
        )}

        {activeTab === 'accounts' && (
          <ChartOfAccountsView
            accounts={accounts}
            loading={loading}
            currencySymbol={currencySymbol}
            onCreateAccount={handleCreateAccount}
            onUpdateAccount={handleUpdateAccount}
            onDeactivateAccount={handleDeactivateAccount}
            onDeleteAccount={handleDeleteAccount}
            onExport={handleExport}
          />
        )}

        {activeTab === 'templates' && (
          <AccountTemplatesView
            organizationId={activeOrgId}
            onTemplateApplied={loadInitialData}
          />
        )}

        {activeTab === 'journal' && (
          <JournalEntriesView
            entries={journalEntries}
            accounts={accounts}
            loading={loading}
            currencySymbol={currencySymbol}
            onCreateEntry={handleCreateEntry}
            onUpdateDraftEntry={handleUpdateDraftEntry}
            onDeleteDraftEntry={handleDeleteDraftEntry}
            onValidateEntry={handleValidateEntry}
            onValidateRequest={handleValidateRequest}
            onPostEntry={handlePostEntry}
            onReverseEntry={handleReverseEntry}
            onExport={handleExport}
          />
        )}

        {activeTab === 'vouchers' && (
          <VouchersView
            vouchers={vouchers}
            accounts={accounts}
            customers={customers}
            suppliers={suppliers}
            loading={loading}
            currencySymbol={currencySymbol}
            onCreateVoucher={handleCreateVoucher}
            onUpdateDraftVoucher={handleUpdateDraftVoucher}
            onDeleteDraftVoucher={handleDeleteDraftVoucher}
            onValidateDraftVoucher={handleValidateVoucher}
            onValidateRequest={handleValidateVoucherRequest}
            onPostVoucher={handlePostVoucher}
            onReverseVoucher={handleReverseVoucher}
            onExport={handleExport}
          />
        )}

        {activeTab === 'ledger' && (
          <GeneralLedgerView
            accounts={accounts}
            currencySymbol={currencySymbol}
            initialAccountId={selectedLedgerAccountId}
            onFetchLedger={handleFetchLedger}
            onExport={handleExport}
          />
        )}

        {activeTab === 'trial-balance' && (
          <TrialBalanceView
            currencySymbol={currencySymbol}
            financialYears={financialYears}
            onFetchTrialBalance={handleFetchTrialBalance}
            onNavigateToLedger={handleNavigateToLedger}
            onExport={handleExport}
          />
        )}

        {activeTab === 'reports' && (
          <FinancialReportsView
            currencySymbol={currencySymbol}
            financialYears={financialYears}
            onFetchProfitLoss={handleFetchProfitLoss}
            onFetchBalanceSheet={handleFetchBalanceSheet}
            onFetchCashFlow={handleFetchCashFlow}
            onNavigateToLedger={handleNavigateToLedger}
            onExport={handleExport}
          />
        )}

        {activeTab === 'periods' && (
          <FinancialYearView
            financialYears={financialYears}
            loading={loading}
            onCreateFinancialYear={handleCreateFinancialYear}
            onClosePeriod={handleClosePeriod}
            onReopenPeriod={handleReopenPeriod}
            onCreatePeriod={handleCreatePeriod}
            onFinancialYearClosed={loadInitialData}
            onViewJournalEntry={() => setActiveTab('journal')}
          />
        )}

        {activeTab === 'parties' && (
          <CustomerSupplierView
            customers={customers}
            suppliers={suppliers}
            accounts={accounts}
            loading={loading}
            currencySymbol={currencySymbol}
            onCreateCustomer={handleCreateCustomer}
            onUpdateCustomer={handleUpdateCustomer}
            onToggleCustomerActive={handleToggleCustomerActive}
            onCreateSupplier={handleCreateSupplier}
            onUpdateSupplier={handleUpdateSupplier}
            onToggleSupplierActive={handleToggleSupplierActive}
            onFetchCustomerLedger={handleFetchCustomerLedger}
            onFetchSupplierLedger={handleFetchSupplierLedger}
            onExportCsv={handleExportCsv}
            onExport={handleExport}
          />
        )}

        {activeTab === 'ar-ap' && activeOrgId && (
          <ArApReportsView
            organizationId={activeOrgId}
            currencySymbol={currencySymbol}
            canManage={canManageArAp}
            customers={customers}
            suppliers={suppliers}
          />
        )}

        {activeTab === 'ar-ap-settlement' && activeOrgId && (
          <ArApSettlementView
            organizationId={activeOrgId}
            currencySymbol={currencySymbol}
            canManage={canManageArAp}
            customers={customers}
            suppliers={suppliers}
          />
        )}

        {activeTab === 'banking' && activeOrgId && (
          <BankAccountsView
            organizationId={activeOrgId}
            currencySymbol={currencySymbol}
            canManage={canManageArAp}
            accounts={accounts}
          />
        )}

        {activeTab === 'fixed-assets' && activeOrgId && (
          <FixedAssetsView
            organizationId={activeOrgId}
            currencySymbol={currencySymbol}
            canManage={canManageArAp}
            accounts={accounts}
            suppliers={suppliers}
          />
        )}

        {activeTab === 'cost-centres' && activeOrgId && (
          <CostCentresView canManage={canManageArAp} />
        )}

        {activeTab === 'cost-centre-reports' && activeOrgId && (
          <CostCentreReportsView financialYears={financialYears} currencySymbol={currencySymbol} />
        )}

        {activeTab === 'comparative-reports' && activeOrgId && (
          <ComparativeReportsView financialYears={financialYears} currencySymbol={currencySymbol} />
        )}
        </div>
      </div>
    </div>
  );
};

export default Accounting;

