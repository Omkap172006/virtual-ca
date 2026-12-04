import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { AccountingDashboardSummary, FinancialYear } from '../../types/accounting';
import { ExportFormat } from '../../components/ExportButtons';

interface AccountingDashboardProps {
  summary: AccountingDashboardSummary | null;
  loading: boolean;
  currencySymbol: string;
  financialYears: FinancialYear[];
  onNavigateTab: (tab: string, subParam?: Record<string, unknown>) => void;
  onInitializeCOA: (industry: string) => void;
  onFilterDashboard: (fyId?: string, periodId?: string, startDate?: string, endDate?: string) => Promise<void>;
  onExportCsv: (dataset: string) => Promise<void>;
  onExport?: (dataset: string, format: ExportFormat, params?: Record<string, string | boolean | undefined>) => Promise<void>;
  availableIndustries: string[];
}

export const AccountingDashboard: React.FC<AccountingDashboardProps> = ({
  summary,
  loading,
  currencySymbol,
  financialYears,
  onNavigateTab,
  onInitializeCOA,
  onFilterDashboard,
  onExportCsv,
  onExport,
  availableIndustries,
}) => {
  const { t } = useTranslation();
  const [selectedIndustry, setSelectedIndustry] = useState('Retail and E-commerce');
  const [initLoading, setInitLoading] = useState(false);

  // Period / Date filter state
  const [selectedFyId, setSelectedFyId] = useState('');
  const [selectedPeriodId, setSelectedPeriodId] = useState('');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [exportMenuOpen, setExportMenuOpen] = useState(false);

  const formatCurrency = (val: number | undefined | null) => {
    const num = val || 0;
    return `${currencySymbol} ${num.toLocaleString('en-IN', {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })}`;
  };

  const handleInit = async () => {
    setInitLoading(true);
    try {
      await onInitializeCOA(selectedIndustry);
    } finally {
      setInitLoading(false);
    }
  };

  const handleApplyFilter = async () => {
    await onFilterDashboard(
      selectedFyId || undefined,
      selectedPeriodId || undefined,
      startDate || undefined,
      endDate || undefined
    );
  };

  const handleResetFilter = async () => {
    setSelectedFyId('');
    setSelectedPeriodId('');
    setStartDate('');
    setEndDate('');
    await onFilterDashboard();
  };

  const activeFy = financialYears.find((fy) => fy.id === selectedFyId);

  if (loading) {
    return <div className="loading-spinner">{t('loading', 'Loading accounting data…')}</div>;
  }

  const isCoaEmpty = !summary || summary.totalAccountsCount === 0;

  return (
    <div className="accounting-dashboard">
      {isCoaEmpty && (
        <div className="coa-init-card">
          <div className="coa-init-icon">📋</div>
          <div className="coa-init-body">
            <h3>{t('accounting.coa.setupTitle', 'Initialize Your Industry Chart of Accounts')}</h3>
            <p>
              {t(
                'accounting.coa.setupSubtitle',
                'Your organization does not have an active chart of accounts yet. Select your industry template to seed a professional standard ledger.'
              )}
            </p>
            <div className="coa-init-actions">
              <select
                className="form-control"
                value={selectedIndustry}
                onChange={(e) => setSelectedIndustry(e.target.value)}
                disabled={initLoading}
              >
                {availableIndustries.map((ind) => (
                  <option key={ind} value={ind}>
                    {ind}
                  </option>
                ))}
              </select>
              <button
                className="btn btn-primary"
                onClick={handleInit}
                disabled={initLoading}
              >
                {initLoading
                  ? t('loading', 'Initializing…')
                  : t('accounting.coa.seedButton', 'Initialize Chart of Accounts')}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Date & Financial Year Filter Bar */}
      <div className="filter-bar" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem', background: '#FFFFFF', padding: '0.85rem 1.25rem', borderRadius: '8px', border: '1px solid #E2E8F0', marginBottom: '1.25rem' }}>
        <div style={{ display: 'flex', gap: '0.75rem', alignItems: 'center', flexWrap: 'wrap' }}>
          <div style={{ display: 'flex', flexDirection: 'column', gap: '0.2rem' }}>
            <span style={{ fontSize: '0.75rem', fontWeight: 600, color: '#64748B' }}>FINANCIAL YEAR</span>
            <select
              className="form-control"
              value={selectedFyId}
              onChange={(e) => {
                setSelectedFyId(e.target.value);
                setSelectedPeriodId('');
              }}
              style={{ minWidth: '160px', height: '36px', fontSize: '0.85rem' }}
            >
              <option value="">All Financial Years</option>
              {financialYears.map((fy) => (
                <option key={fy.id} value={fy.id}>
                  {fy.yearName} {fy.isClosed ? '(Closed)' : '(Active)'}
                </option>
              ))}
            </select>
          </div>

          {activeFy && activeFy.periods && activeFy.periods.length > 0 && (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.2rem' }}>
              <span style={{ fontSize: '0.75rem', fontWeight: 600, color: '#64748B' }}>PERIOD</span>
              <select
                className="form-control"
                value={selectedPeriodId}
                onChange={(e) => setSelectedPeriodId(e.target.value)}
                style={{ minWidth: '140px', height: '36px', fontSize: '0.85rem' }}
              >
                <option value="">Full Year</option>
                {activeFy.periods.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.periodName} {p.isClosed ? '🔒' : ''}
                  </option>
                ))}
              </select>
            </div>
          )}

          <div style={{ display: 'flex', flexDirection: 'column', gap: '0.2rem' }}>
            <span style={{ fontSize: '0.75rem', fontWeight: 600, color: '#64748B' }}>FROM</span>
            <input
              type="date"
              className="form-control"
              value={startDate}
              onChange={(e) => setStartDate(e.target.value)}
              style={{ height: '36px', fontSize: '0.85rem' }}
            />
          </div>

          <div style={{ display: 'flex', flexDirection: 'column', gap: '0.2rem' }}>
            <span style={{ fontSize: '0.75rem', fontWeight: 600, color: '#64748B' }}>TO</span>
            <input
              type="date"
              className="form-control"
              value={endDate}
              onChange={(e) => setEndDate(e.target.value)}
              style={{ height: '36px', fontSize: '0.85rem' }}
            />
          </div>

          <div style={{ display: 'flex', gap: '0.4rem', marginTop: '1.1rem' }}>
            <button className="btn btn-primary" style={{ height: '36px', padding: '0 1rem' }} onClick={handleApplyFilter}>
              Filter
            </button>
            <button className="btn btn-outline" style={{ height: '36px', padding: '0 0.75rem' }} onClick={handleResetFilter}>
              Reset
            </button>
          </div>
        </div>

        {/* Global Export Dropdown */}
        <div style={{ position: 'relative' }}>
          <button
            className="btn btn-outline"
            style={{ height: '36px', display: 'flex', alignItems: 'center', gap: '0.4rem' }}
            onClick={() => setExportMenuOpen(!exportMenuOpen)}
          >
            📥 {t('accounting.dashboard.exportData', 'Export Data')} ▼
          </button>
          {exportMenuOpen && (
            <div
              style={{
                position: 'absolute',
                right: 0,
                top: '42px',
                background: '#FFFFFF',
                border: '1px solid #CBD5E1',
                borderRadius: '8px',
                boxShadow: '0 10px 15px -3px rgba(0,0,0,0.1)',
                zIndex: 50,
                minWidth: '280px',
                padding: '0.5rem 0',
              }}
            >
              {[
                { key: 'trial-balance', label: '⚖️ Trial Balance', filterable: true },
                { key: 'profit-loss', label: '📈 Profit & Loss', filterable: true },
                { key: 'balance-sheet', label: '📊 Balance Sheet', filterable: true },
                { key: 'cash-flow', label: '💵 Cash Flow', filterable: true },
                { key: 'chart-of-accounts', label: '📋 Chart of Accounts', filterable: false },
                { key: 'customers', label: '👥 Customers List', filterable: false },
                { key: 'suppliers', label: '🏢 Suppliers List', filterable: false },
                { key: 'vouchers', label: '🧾 All Vouchers', filterable: true },
                { key: 'journal-entries', label: '📖 Journal Entries', filterable: true },
              ].map((item) => {
                const triggerExport = (fmt: ExportFormat) => {
                  const params = item.filterable
                    ? {
                        financialYearId: selectedFyId || undefined,
                        accountingPeriodId: selectedPeriodId || undefined,
                        startDate: startDate || undefined,
                        endDate: endDate || undefined,
                        asOfDate: endDate || undefined,
                      }
                    : undefined;
                  if (onExport) {
                    onExport(item.key, fmt, params);
                  } else if (fmt === 'csv') {
                    onExportCsv(item.key);
                  }
                  setExportMenuOpen(false);
                };
                return (
                  <div
                    key={item.key}
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                      padding: '0.4rem 0.9rem',
                      borderBottom: '1px solid #F1F5F9',
                    }}
                  >
                    <span style={{ fontSize: '0.85rem', fontWeight: 500 }}>{item.label}</span>
                    <div style={{ display: 'flex', gap: '0.25rem' }}>
                      {(['csv', 'xlsx', 'pdf'] as ExportFormat[]).map((fmt) => (
                        <button
                          key={fmt}
                          type="button"
                          className="btn btn-sm btn-outline"
                          style={{ padding: '0.15rem 0.4rem', fontSize: '0.72rem', textTransform: 'uppercase' }}
                          onClick={() => triggerExport(fmt)}
                        >
                          {fmt}
                        </button>
                      ))}
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </div>

      {/* KPI Cards Grid */}
      <div className="metrics-grid">
        <div className="metric-card">
          <div className="metric-label">{t('accounting.kpi.totalIncome', 'Total Income')}</div>
          <div className="metric-value text-success">
            {formatCurrency(summary?.totalIncome)}
          </div>
          <div className="metric-sub">{t('accounting.kpi.revenueSubtitle', 'Operating & non-operating income')}</div>
        </div>

        <div className="metric-card">
          <div className="metric-label">{t('accounting.kpi.totalExpenses', 'Total Expenses')}</div>
          <div className="metric-value text-danger">
            {formatCurrency(summary?.totalExpenses)}
          </div>
          <div className="metric-sub">{t('accounting.kpi.expenseSubtitle', 'COGS & operating expenses')}</div>
        </div>

        <div className="metric-card highlight-card">
          <div className="metric-label">{t('accounting.kpi.netProfit', 'Net Profit / Loss')}</div>
          <div
            className={`metric-value ${
              (summary?.netProfitOrLoss || 0) >= 0 ? 'text-success' : 'text-danger'
            }`}
          >
            {formatCurrency(summary?.netProfitOrLoss)}
          </div>
          <div className="metric-sub">
            {(summary?.netProfitOrLoss || 0) >= 0
              ? t('accounting.kpi.inProfit', 'Net surplus')
              : t('accounting.kpi.inLoss', 'Net deficit')}
          </div>
        </div>

        <div className="metric-card">
          <div className="metric-label">{t('accounting.dashboard.totalAssets', 'Total Assets')}</div>
          <div className="metric-value text-primary font-mono">
            {formatCurrency(summary?.totalAssets)}
          </div>
          <div className="metric-sub">Current & Fixed Assets</div>
        </div>

        <div className="metric-card">
          <div className="metric-label">{t('accounting.dashboard.totalLiabilities', 'Total Liabilities')}</div>
          <div className="metric-value font-mono">
            {formatCurrency(summary?.totalLiabilities)}
          </div>
          <div className="metric-sub">Current & Long-Term Liabilities</div>
        </div>

        <div className="metric-card">
          <div className="metric-label">{t('accounting.dashboard.totalEquity', 'Total Equity')}</div>
          <div className="metric-value font-mono">
            {formatCurrency(summary?.totalEquity)}
          </div>
          <div className="metric-sub">Capital + Retained Net Profit</div>
        </div>

        <div className="metric-card">
          <div className="metric-label">{t('accounting.kpi.cashBalance', 'Cash Balance')}</div>
          <div className="metric-value text-primary font-mono">
            {formatCurrency(summary?.cashBalance ?? summary?.cashAndBankBalance)}
          </div>
          <div className="metric-sub">{t('accounting.kpi.cashSubtitle', 'Cash on hand')}</div>
        </div>

        <div className="metric-card">
          <div className="metric-label">{t('accounting.kpi.bankBalance', 'Bank Balance')}</div>
          <div className="metric-value text-primary font-mono">
            {formatCurrency(summary?.bankBalance)}
          </div>
          <div className="metric-sub">{t('accounting.kpi.bankSubtitle', 'Bank & digital accounts')}</div>
        </div>

        <div className="metric-card">
          <div className="metric-label">{t('accounting.kpi.accountsReceivable', 'Accounts Receivable (AR)')}</div>
          <div className="metric-value font-mono">
            {formatCurrency(summary?.accountsReceivable)}
          </div>
          <div className="metric-sub">{t('accounting.kpi.arSubtitle', 'Pending from customers')}</div>
        </div>

        <div className="metric-card">
          <div className="metric-label">{t('accounting.kpi.accountsPayable', 'Accounts Payable (AP)')}</div>
          <div className="metric-value font-mono">
            {formatCurrency(summary?.accountsPayable)}
          </div>
          <div className="metric-sub">{t('accounting.kpi.apSubtitle', 'Pending to suppliers')}</div>
        </div>
      </div>

      {/* Trial Balance Health Banner */}
      <div className="equilibrium-banner">
        <div className="equilibrium-status">
          <span className={`status-dot ${summary?.trialBalanceBalanced ? 'dot-success' : 'dot-warning'}`} />
          <span className="equilibrium-text font-bold">
            {summary?.trialBalanceBalanced
              ? t('accounting.trialBalance.balancedText', 'Double-Entry Equilibrium Verified: Total Debits = Total Credits')
              : `${t('accounting.trialBalance.discrepancyText', 'Trial Balance Discrepancy Detected')}: ${formatCurrency(summary?.trialBalanceDifference)}`}
          </span>
        </div>
        <div className="action-buttons-group">
          <button className="btn btn-outline" onClick={() => onNavigateTab('trial-balance')}>
            ⚖️ Trial Balance
          </button>
          <button className="btn btn-outline" onClick={() => onNavigateTab('reports')}>
            📊 Financial Statements
          </button>
        </div>
      </div>

      {/* Quick Actions Panel */}
      <div style={{ background: '#FFFFFF', padding: '1.25rem', borderRadius: '8px', border: '1px solid #E2E8F0', marginBottom: '1.5rem' }}>
        <h4 style={{ margin: '0 0 0.85rem 0', color: '#1E293B', fontSize: '0.95rem', fontWeight: 700 }}>
          ⚡ QUICK ACTIONS
        </h4>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: '0.75rem' }}>
          <button
            className="btn btn-outline"
            style={{ padding: '0.75rem', display: 'flex', alignItems: 'center', gap: '0.6rem', borderColor: '#E2E8F0', justifyContent: 'flex-start' }}
            onClick={() => onNavigateTab('vouchers', { type: 'PAYMENT' })}
          >
            <span style={{ fontSize: '1.2rem' }}>💸</span>
            <div style={{ textAlign: 'left' }}>
              <div style={{ fontWeight: 600, fontSize: '0.85rem' }}>Payment Voucher</div>
              <div style={{ fontSize: '0.75rem', color: '#64748B' }}>Supplier / Expense payout</div>
            </div>
          </button>

          <button
            className="btn btn-outline"
            style={{ padding: '0.75rem', display: 'flex', alignItems: 'center', gap: '0.6rem', borderColor: '#E2E8F0', justifyContent: 'flex-start' }}
            onClick={() => onNavigateTab('vouchers', { type: 'RECEIPT' })}
          >
            <span style={{ fontSize: '1.2rem' }}>💰</span>
            <div style={{ textAlign: 'left' }}>
              <div style={{ fontWeight: 600, fontSize: '0.85rem' }}>Receipt Voucher</div>
              <div style={{ fontSize: '0.75rem', color: '#64748B' }}>Customer sales collection</div>
            </div>
          </button>

          <button
            className="btn btn-outline"
            style={{ padding: '0.75rem', display: 'flex', alignItems: 'center', gap: '0.6rem', borderColor: '#E2E8F0', justifyContent: 'flex-start' }}
            onClick={() => onNavigateTab('vouchers', { type: 'CONTRA' })}
          >
            <span style={{ fontSize: '1.2rem' }}>🔄</span>
            <div style={{ textAlign: 'left' }}>
              <div style={{ fontWeight: 600, fontSize: '0.85rem' }}>Contra Voucher</div>
              <div style={{ fontSize: '0.75rem', color: '#64748B' }}>Bank / Cash transfer</div>
            </div>
          </button>

          <button
            className="btn btn-outline"
            style={{ padding: '0.75rem', display: 'flex', alignItems: 'center', gap: '0.6rem', borderColor: '#E2E8F0', justifyContent: 'flex-start' }}
            onClick={() => onNavigateTab('vouchers', { type: 'JOURNAL' })}
          >
            <span style={{ fontSize: '1.2rem' }}>📝</span>
            <div style={{ textAlign: 'left' }}>
              <div style={{ fontWeight: 600, fontSize: '0.85rem' }}>Journal Voucher</div>
              <div style={{ fontSize: '0.75rem', color: '#64748B' }}>Adjustments & non-cash</div>
            </div>
          </button>
        </div>
      </div>

      {/* Dual Activity Section: Recent Journal Entries & Recent Vouchers */}
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(420px, 1fr))', gap: '1.5rem', marginBottom: '1.5rem' }}>
        {/* Recent Journal Transactions */}
        <div className="section-card" style={{ margin: 0 }}>
          <div className="section-header">
            <h3>📖 Recent Journal Entries</h3>
            <button className="btn-link" onClick={() => onNavigateTab('journal')}>
              View All →
            </button>
          </div>

          {summary?.recentTransactions && summary.recentTransactions.length > 0 ? (
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Date</th>
                    <th>Entry #</th>
                    <th>Description</th>
                    <th className="text-right">Debit</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {summary.recentTransactions.slice(0, 5).map((tx) => (
                    <tr key={tx.id}>
                      <td>{tx.entryDate}</td>
                      <td className="font-mono font-bold" style={{ color: '#FF6600' }}>{tx.entryNumber}</td>
                      <td style={{ maxWidth: '160px', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                        {tx.description || '—'}
                      </td>
                      <td className="text-right font-mono">{formatCurrency(tx.totalDebit)}</td>
                      <td>
                        <span className={`badge badge-${tx.status.toLowerCase()}`}>
                          {tx.status}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <div className="empty-state">
              <p>No transactions recorded yet.</p>
            </div>
          )}
        </div>

        {/* Recent Posted Vouchers */}
        <div className="section-card" style={{ margin: 0 }}>
          <div className="section-header">
            <h3>🧾 Recent Vouchers</h3>
            <button className="btn-link" onClick={() => onNavigateTab('vouchers')}>
              View All →
            </button>
          </div>

          {summary?.recentVouchers && summary.recentVouchers.length > 0 ? (
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Date</th>
                    <th>Voucher #</th>
                    <th>Type</th>
                    <th className="text-right">Amount</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {summary.recentVouchers.slice(0, 5).map((v) => (
                    <tr key={v.id}>
                      <td>{v.voucherDate}</td>
                      <td className="font-mono font-bold" style={{ color: '#FF6600' }}>{v.voucherNumber}</td>
                      <td>
                        <span className="font-bold" style={{ fontSize: '0.8rem' }}>
                          {v.voucherType}
                        </span>
                      </td>
                      <td className="text-right font-mono font-bold">{formatCurrency(v.amount)}</td>
                      <td>
                        <span className={`badge badge-${v.status.toLowerCase()}`}>
                          {v.status}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <div className="empty-state">
              <p>No vouchers recorded yet.</p>
            </div>
          )}
        </div>
      </div>

      {/* Account Balances Summary Widget */}
      {summary?.accountBalances && summary.accountBalances.length > 0 && (
        <div className="section-card">
          <div className="section-header">
            <h3>💼 Account Balances Overview</h3>
            <button className="btn-link" onClick={() => onNavigateTab('accounts')}>
              Full Chart of Accounts →
            </button>
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(260px, 1fr))', gap: '0.85rem' }}>
            {summary.accountBalances.slice(0, 8).map((acc) => (
              <div
                key={acc.accountId}
                style={{
                  padding: '0.75rem 1rem',
                  background: '#F8FAFC',
                  border: '1px solid #E2E8F0',
                  borderRadius: '6px',
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                }}
              >
                <div>
                  <div style={{ fontWeight: 600, fontSize: '0.85rem', color: '#1E293B' }}>
                    <span style={{ color: '#FF6600', marginRight: '0.35rem' }}>{acc.accountCode}</span>
                    {acc.accountName}
                  </div>
                  <div style={{ fontSize: '0.75rem', color: '#64748B' }}>{acc.accountType}</div>
                </div>
                <div style={{ textAlign: 'right' }}>
                  <div className="font-mono font-bold" style={{ fontSize: '0.95rem' }}>
                    {formatCurrency(acc.currentBalance)}
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
};
