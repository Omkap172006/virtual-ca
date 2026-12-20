import React, { useState, useEffect, useCallback } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { useApi } from '../hooks/useApi';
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
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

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

  // Load all accounting initial data for tenant
  const loadInitialData = useCallback(async () => {
    if (!activeOrgId) return;
    setLoading(true);
    setError(null);
    try {
      // 1. Fetch template industries
      const industries = await request('GET', '/api/accounting/templates/industries');
      setAvailableIndustries(industries || []);

      // 2. Fetch dashboard summary
      const sum = await request('GET', `/api/accounting/dashboard?organizationId=${activeOrgId}`);
      setSummary(sum);

      // 3. Fetch Chart of Accounts
      const accList = await request('GET', `/api/accounting/accounts?organizationId=${activeOrgId}`);
      setAccounts(accList || []);

      // 4. Fetch Journal Entries
      const jeList = await request('GET', `/api/accounting/journal-entries?organizationId=${activeOrgId}`);
      setJournalEntries(jeList || []);

      // 5. Fetch Vouchers
      const vList = await request('GET', `/api/accounting/vouchers?organizationId=${activeOrgId}`);
      setVouchers(vList || []);

      // 6. Fetch Financial Years
      const fyList = await request('GET', `/api/accounting/financial-years?organizationId=${activeOrgId}`);
      setFinancialYears(fyList || []);

      // 7. Fetch Customers & Suppliers
      const cList = await request('GET', `/api/accounting/customers?organizationId=${activeOrgId}`);
      setCustomers(cList || []);
      const sList = await request('GET', `/api/accounting/suppliers?organizationId=${activeOrgId}`);
      setSuppliers(sList || []);
    } catch (err: unknown) {
      console.error('Failed to load accounting data:', err);
      setError(err instanceof Error ? err.message : 'Error loading accounting module.');
    } finally {
      setLoading(false);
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
      <div className="content-card">
        <h2>{t('accounting.title', 'Professional Accounting')}</h2>
        <p className="text-muted">
          {t('organization.noActive', 'Please select or create an organization to manage accounts.')}
        </p>
      </div>
    );
  }

  return (
    <div className="accounting-module">
      {/* Top Header */}
      <div className="accounting-top-header">
        <div>
          <h1 className="module-title">{t('accounting.title', 'Accounting & Financial Engine')}</h1>
          <p className="module-subtitle">
            {activeOrg?.businessName} • {activeOrg?.businessCategory} ({currencySymbol})
          </p>
        </div>
      </div>

      {error && <div className="alert alert-danger mb-4">{error}</div>}

      {/* Primary Navigation Tabs */}
      <div className="tabs-container">
        <button
          className={`tab-btn ${activeTab === 'dashboard' ? 'active' : ''}`}
          onClick={() => setActiveTab('dashboard')}
        >
          📊 {t('accounting.nav.dashboard', 'Dashboard')}
        </button>
        <button
          className={`tab-btn ${activeTab === 'accounts' ? 'active' : ''}`}
          onClick={() => setActiveTab('accounts')}
        >
          📋 {t('accounting.nav.coa', 'Chart of Accounts')} ({accounts.length})
        </button>
        <button
          className={`tab-btn ${activeTab === 'templates' ? 'active' : ''}`}
          onClick={() => setActiveTab('templates')}
        >
          🏢 {t('accounting.nav.templates', 'Account Templates')}
        </button>
        <button
          className={`tab-btn ${activeTab === 'periods' ? 'active' : ''}`}
          onClick={() => setActiveTab('periods')}
        >
          📅 {t('accounting.nav.periods', 'Financial Years & Periods')}
        </button>
        <button
          className={`tab-btn ${activeTab === 'journal' ? 'active' : ''}`}
          onClick={() => setActiveTab('journal')}
        >
          📖 {t('accounting.nav.journal', 'Journal Entries')} ({journalEntries.length})
        </button>
        <button
          className={`tab-btn ${activeTab === 'vouchers' ? 'active' : ''}`}
          onClick={() => setActiveTab('vouchers')}
        >
          🧾 {t('accounting.nav.vouchers', 'Vouchers')} ({vouchers.length})
        </button>
        <button
          className={`tab-btn ${activeTab === 'ledger' ? 'active' : ''}`}
          onClick={() => setActiveTab('ledger')}
        >
          📜 {t('accounting.nav.ledger', 'General Ledger')}
        </button>
        <button
          className={`tab-btn ${activeTab === 'trial-balance' ? 'active' : ''}`}
          onClick={() => setActiveTab('trial-balance')}
        >
          ⚖️ {t('accounting.nav.trialBalance', 'Trial Balance')}
        </button>
        <button
          className={`tab-btn ${activeTab === 'reports' ? 'active' : ''}`}
          onClick={() => setActiveTab('reports')}
        >
          📈 {t('accounting.nav.reports', 'Financial Statements')}
        </button>
        <button
          className={`tab-btn ${activeTab === 'parties' ? 'active' : ''}`}
          onClick={() => setActiveTab('parties')}
        >
          👥 {t('accounting.nav.parties', 'Customers & Suppliers')}
        </button>
        <button
          className={`tab-btn ${activeTab === 'ar-ap' ? 'active' : ''}`}
          onClick={() => setActiveTab('ar-ap')}
        >
          ⏳ {t('accounting.nav.arAp', 'AR/AP & Aging')}
        </button>
        <button
          className={`tab-btn ${activeTab === 'ar-ap-settlement' ? 'active' : ''}`}
          onClick={() => setActiveTab('ar-ap-settlement')}
        >
          🤝 {t('accounting.nav.arApSettlement', 'AR/AP Settlements')}
        </button>
        <button
          className={`tab-btn ${activeTab === 'banking' ? 'active' : ''}`}
          onClick={() => setActiveTab('banking')}
        >
          🏦 {t('accounting.nav.banking', 'Banking')}
        </button>
        <button
          className={`tab-btn ${activeTab === 'fixed-assets' ? 'active' : ''}`}
          onClick={() => setActiveTab('fixed-assets')}
        >
          🏢 {t('accounting.nav.fixedAssets', 'Fixed Assets')}
        </button>
        <button
          className={`tab-btn ${activeTab === 'cost-centres' ? 'active' : ''}`}
          onClick={() => setActiveTab('cost-centres')}
        >
          🏷️ {t('accounting.nav.costCentres', 'Cost Centres')}
        </button>
        <button
          className={`tab-btn ${activeTab === 'cost-centre-reports' ? 'active' : ''}`}
          onClick={() => setActiveTab('cost-centre-reports')}
        >
          📊 {t('accounting.nav.costCentreReports', 'Cost Centre Reports')}
        </button>
        <button
          className={`tab-btn ${activeTab === 'comparative-reports' ? 'active' : ''}`}
          onClick={() => setActiveTab('comparative-reports')}
        >
          📈 {t('accounting.nav.comparativeReports', 'Comparative Reports')}
        </button>
      </div>

      {/* Tab Panels */}
      <div className="tab-content-area">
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
            onViewJournalEntry={() => setActiveTab('journals')}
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
  );
};

export default Accounting;

