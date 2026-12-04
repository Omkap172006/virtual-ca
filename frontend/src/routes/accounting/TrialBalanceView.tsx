import React, { useState, useEffect, useCallback } from 'react';
import { useTranslation } from 'react-i18next';
import {
  TrialBalanceResponse,
  FinancialYear,
  AccountingPeriod,
} from '../../types/accounting';
import { ExportButtons, ExportFormat } from '../../components/ExportButtons';

export interface TrialBalanceFilterParams {
  asOfDate?: string;
  startDate?: string;
  endDate?: string;
  financialYearId?: string;
  accountingPeriodId?: string;
  includeZeroBalances?: boolean;
}

interface TrialBalanceViewProps {
  currencySymbol: string;
  financialYears?: FinancialYear[];
  onFetchTrialBalance: (params?: TrialBalanceFilterParams | string) => Promise<TrialBalanceResponse>;
  onNavigateToLedger?: (accountId: string) => void;
  onExport?: (dataset: string, format: ExportFormat, params?: Record<string, string | boolean | undefined>) => Promise<void>;
}

export const TrialBalanceView: React.FC<TrialBalanceViewProps> = ({
  currencySymbol,
  financialYears = [],
  onFetchTrialBalance,
  onNavigateToLedger,
  onExport,
}) => {
  const { t } = useTranslation();

  // Filter modes: 'fiscal' | 'dateRange' | 'asOf'
  const [filterMode, setFilterMode] = useState<'fiscal' | 'dateRange' | 'asOf'>('fiscal');

  // Filter values
  const [selectedFyId, setSelectedFyId] = useState<string>(() => {
    return financialYears.find((fy) => !fy.isClosed)?.id || financialYears[0]?.id || '';
  });
  const [selectedPeriodId, setSelectedPeriodId] = useState<string>('');
  const [startDate, setStartDate] = useState<string>('');
  const [endDate, setEndDate] = useState<string>('');
  const [asOfDate, setAsOfDate] = useState<string>(new Date().toISOString().split('T')[0]);
  const [includeZeroBalances, setIncludeZeroBalances] = useState<boolean>(false);

  const [trialBalance, setTrialBalance] = useState<TrialBalanceResponse | null>(null);
  const [loading, setLoading] = useState(false);

  // Derive available periods from selected FY
  const activeFy = financialYears.find((fy) => fy.id === selectedFyId);
  const periods: AccountingPeriod[] = activeFy?.periods || [];

  // Update selected FY if list loads later
  useEffect(() => {
    if (!selectedFyId && financialYears.length > 0) {
      const openFy = financialYears.find((fy) => !fy.isClosed) || financialYears[0];
      setSelectedFyId(openFy.id);
    }
  }, [financialYears, selectedFyId]);

  const loadTrialBalance = useCallback(async () => {
    setLoading(true);
    try {
      const params: TrialBalanceFilterParams = {
        includeZeroBalances,
      };

      if (filterMode === 'fiscal') {
        if (selectedFyId) params.financialYearId = selectedFyId;
        if (selectedPeriodId) params.accountingPeriodId = selectedPeriodId;
      } else if (filterMode === 'dateRange') {
        if (startDate) params.startDate = startDate;
        if (endDate) params.endDate = endDate;
      } else if (filterMode === 'asOf') {
        if (asOfDate) params.asOfDate = asOfDate;
      }

      const data = await onFetchTrialBalance(params);
      setTrialBalance(data);
    } catch (err) {
      console.error('Failed to load trial balance:', err);
    } finally {
      setLoading(false);
    }
  }, [filterMode, selectedFyId, selectedPeriodId, startDate, endDate, asOfDate, includeZeroBalances, onFetchTrialBalance]);

  useEffect(() => {
    loadTrialBalance();
  }, [loadTrialBalance]);

  const formatCurrency = (val: number | undefined | null) => {
    const num = val || 0;
    return `${currencySymbol} ${num.toLocaleString('en-IN', {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })}`;
  };

  const handleExportCSV = () => {
    if (!trialBalance) return;
    const headers = [
      'Account Code',
      'Account Name',
      'Classification',
      'Normal Balance',
      'Opening Debit',
      'Opening Credit',
      'Period Debit',
      'Period Credit',
      'Closing Debit',
      'Closing Credit',
    ];

    const rows = trialBalance.accounts.map((acc) => [
      `"${acc.accountCode}"`,
      `"${acc.accountName.replace(/"/g, '""')}"`,
      acc.accountType,
      acc.normalBalance || '',
      (acc.openingDebit ?? 0).toFixed(2),
      (acc.openingCredit ?? 0).toFixed(2),
      (acc.periodDebit ?? 0).toFixed(2),
      (acc.periodCredit ?? 0).toFixed(2),
      (acc.closingDebit ?? acc.debitBalance ?? 0).toFixed(2),
      (acc.closingCredit ?? acc.creditBalance ?? 0).toFixed(2),
    ]);

    const opDebit = trialBalance.totalOpeningDebit ?? 0;
    const opCredit = trialBalance.totalOpeningCredit ?? 0;
    const perDebit = trialBalance.totalPeriodDebit ?? 0;
    const perCredit = trialBalance.totalPeriodCredit ?? 0;
    const clDebit = trialBalance.totalClosingDebit ?? trialBalance.totalDebit;
    const clCredit = trialBalance.totalClosingCredit ?? trialBalance.totalCredit;

    rows.push([
      '"TOTALS"',
      '""',
      '""',
      '""',
      opDebit.toFixed(2),
      opCredit.toFixed(2),
      perDebit.toFixed(2),
      perCredit.toFixed(2),
      clDebit.toFixed(2),
      clCredit.toFixed(2),
    ]);

    const csvContent =
      'data:text/csv;charset=utf-8,' +
      [headers.join(','), ...rows.map((r) => r.join(','))].join('\n');
    const encodedUri = encodeURI(csvContent);
    const link = document.createElement('a');
    link.setAttribute('href', encodedUri);
    const filenameDate = trialBalance.asOfDate || trialBalance.endDate || 'export';
    link.setAttribute('download', `trial_balance_${filenameDate}.csv`);
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
  };

  const handlePrint = () => {
    window.print();
  };

  // Calculations for equilibrium verification
  const totalOpDebit = trialBalance?.totalOpeningDebit ?? 0;
  const totalOpCredit = trialBalance?.totalOpeningCredit ?? 0;
  const totalPerDebit = trialBalance?.totalPeriodDebit ?? 0;
  const totalPerCredit = trialBalance?.totalPeriodCredit ?? 0;
  const totalClDebit = trialBalance?.totalClosingDebit ?? trialBalance?.totalDebit ?? 0;
  const totalClCredit = trialBalance?.totalClosingCredit ?? trialBalance?.totalCredit ?? 0;

  const isClosingBalanced = trialBalance ? trialBalance.balanced : true;
  const closingDifference = trialBalance?.difference ?? Math.abs(totalClDebit - totalClCredit);

  return (
    <div className="trial-balance-view">
      <div className="view-header">
        <div>
          <h2>{t('accounting.trialBalance.title', 'Trial Balance')}</h2>
          <p className="subtitle">
            {t(
              'accounting.trialBalance.subtitle',
              'Verification of mathematical equilibrium across all ledger debit and credit balances.'
            )}
          </p>
        </div>
        <div className="header-actions" style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', alignItems: 'center' }}>
          <button className="btn btn-outline" onClick={handlePrint} disabled={!trialBalance}>
            🖨️ {t('accounting.trialBalance.print', 'Print Report')}
          </button>
          {onExport ? (
            <ExportButtons
              disabled={!trialBalance}
              onExport={(fmt) =>
                onExport('trial-balance', fmt, {
                  financialYearId: filterMode === 'fiscal' && selectedFyId ? selectedFyId : undefined,
                  accountingPeriodId: filterMode === 'fiscal' && selectedPeriodId ? selectedPeriodId : undefined,
                  startDate: filterMode === 'dateRange' && startDate ? startDate : undefined,
                  endDate: filterMode === 'dateRange' && endDate ? endDate : undefined,
                  asOfDate: filterMode === 'asOf' && asOfDate ? asOfDate : undefined,
                  includeZeroBalances,
                })
              }
            />
          ) : (
            <button className="btn btn-outline" onClick={handleExportCSV} disabled={!trialBalance}>
              📥 {t('exportCSV', 'Export CSV')}
            </button>
          )}
        </div>
      </div>

      {/* Filter Mode Selector */}
      <div className="filter-bar filter-mode-bar">
        <div className="type-pills">
          <button
            className={`pill-btn ${filterMode === 'fiscal' ? 'active' : ''}`}
            onClick={() => setFilterMode('fiscal')}
          >
            📅 {t('accounting.trialBalance.financialYear', 'Financial Year & Period')}
          </button>
          <button
            className={`pill-btn ${filterMode === 'dateRange' ? 'active' : ''}`}
            onClick={() => setFilterMode('dateRange')}
          >
            📆 {t('accounting.trialBalance.customDateRange', 'Custom Date Range')}
          </button>
          <button
            className={`pill-btn ${filterMode === 'asOf' ? 'active' : ''}`}
            onClick={() => setFilterMode('asOf')}
          >
            🎯 {t('accounting.trialBalance.asOfDate', 'As of Date')}
          </button>
        </div>

        {/* Zero balances toggle */}
        <label className="checkbox-label" style={{ marginLeft: 'auto', display: 'flex', alignItems: 'center', gap: '8px', cursor: 'pointer' }}>
          <input
            type="checkbox"
            checked={includeZeroBalances}
            onChange={(e) => setIncludeZeroBalances(e.target.checked)}
          />
          <span style={{ fontSize: '0.9rem' }}>
            {t('accounting.trialBalance.includeZeroBalances', 'Include Zero Balances')}
          </span>
        </label>
      </div>

      {/* Filter Inputs Bar */}
      <div className="filter-bar date-bar" style={{ flexWrap: 'wrap', gap: '12px' }}>
        {filterMode === 'fiscal' && (
          <>
            <div className="filter-item">
              <label>{t('accounting.trialBalance.financialYear', 'Financial Year')}:</label>
              <select
                className="form-control"
                value={selectedFyId}
                onChange={(e) => {
                  setSelectedFyId(e.target.value);
                  setSelectedPeriodId('');
                }}
              >
                {financialYears.length === 0 && <option value="">No Financial Years</option>}
                {financialYears.map((fy) => (
                  <option key={fy.id} value={fy.id}>
                    {fy.yearName} ({fy.startDate} to {fy.endDate}) {fy.isClosed ? '🔒' : '🟢'}
                  </option>
                ))}
              </select>
            </div>

            {periods.length > 0 && (
              <div className="filter-item">
                <label>{t('accounting.trialBalance.accountingPeriod', 'Accounting Period')}:</label>
                <select
                  className="form-control"
                  value={selectedPeriodId}
                  onChange={(e) => setSelectedPeriodId(e.target.value)}
                >
                  <option value="">{t('accounting.trialBalance.allPeriods', 'All Periods / Full Year')}</option>
                  {periods.map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.periodName} ({p.startDate} to {p.endDate}) {p.isClosed ? '🔒' : ''}
                    </option>
                  ))}
                </select>
              </div>
            )}
          </>
        )}

        {filterMode === 'dateRange' && (
          <>
            <div className="filter-item">
              <label>{t('accounting.trialBalance.startDate', 'Start Date')}:</label>
              <input
                type="date"
                className="form-control"
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
              />
            </div>
            <div className="filter-item">
              <label>{t('accounting.trialBalance.endDate', 'End Date')}:</label>
              <input
                type="date"
                className="form-control"
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
              />
            </div>
          </>
        )}

        {filterMode === 'asOf' && (
          <div className="filter-item">
            <label>{t('accounting.trialBalance.asOfDate', 'As of Date')}:</label>
            <input
              type="date"
              className="form-control"
              value={asOfDate}
              onChange={(e) => setAsOfDate(e.target.value)}
            />
          </div>
        )}

        <button
          className="btn btn-primary"
          onClick={loadTrialBalance}
          disabled={loading}
          style={{ alignSelf: 'flex-end', minWidth: '100px' }}
        >
          {loading ? t('loading', 'Refreshing…') : t('refresh', 'Apply & Refresh')}
        </button>
      </div>

      {/* Equilibrium Verification Banners */}
      {trialBalance && (
        <div className="equilibrium-container mb-4">
          <div
            className={`equilibrium-banner ${
              isClosingBalanced ? 'banner-success' : 'banner-warning'
            }`}
            style={{
              padding: '14px 18px',
              borderRadius: '8px',
              border: isClosingBalanced ? '1px solid #10b981' : '1px solid #ef4444',
              backgroundColor: isClosingBalanced ? '#ecfdf5' : '#fef2f2',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              flexWrap: 'wrap',
              gap: '12px',
            }}
          >
            <div className="equilibrium-status" style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
              <span
                style={{
                  display: 'inline-block',
                  width: '12px',
                  height: '12px',
                  borderRadius: '50%',
                  backgroundColor: isClosingBalanced ? '#10b981' : '#ef4444',
                }}
              />
              <span className="equilibrium-text font-bold" style={{ color: isClosingBalanced ? '#065f46' : '#991b1b' }}>
                {isClosingBalanced
                  ? `${t('accounting.trialBalance.balancedNotice', 'Equilibrium Verified: Total Debits')} (${formatCurrency(
                      totalClDebit
                    )}) = ${t('accounting.trialBalance.totalCredits', 'Total Credits')} (${formatCurrency(
                      totalClCredit
                    )})`
                  : `${t('accounting.trialBalance.unbalancedNotice', 'Discrepancy: Difference of')} ${formatCurrency(
                      closingDifference
                    )}`}
              </span>
            </div>

            <div style={{ display: 'flex', gap: '20px', fontSize: '0.88rem' }}>
              <div>
                <span className="text-muted">{t('accounting.trialBalance.openingTotal', 'Opening')}: </span>
                <span className="font-mono font-bold">
                  {formatCurrency(totalOpDebit)} / {formatCurrency(totalOpCredit)}
                </span>
              </div>
              <div>
                <span className="text-muted">{t('accounting.trialBalance.periodTotal', 'Period')}: </span>
                <span className="font-mono font-bold">
                  {formatCurrency(totalPerDebit)} / {formatCurrency(totalPerCredit)}
                </span>
              </div>
              <div>
                <span className="text-muted">{t('accounting.trialBalance.closingTotal', 'Closing')}: </span>
                <span className="font-mono font-bold" style={{ color: '#FF6600' }}>
                  {formatCurrency(totalClDebit)} / {formatCurrency(totalClCredit)}
                </span>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Table */}
      {loading ? (
        <div className="loading-spinner">{t('loading', 'Calculating trial balance…')}</div>
      ) : trialBalance ? (
        <div className="table-responsive">
          <table className="data-table">
            <thead>
              <tr>
                <th rowSpan={2} style={{ verticalAlign: 'middle' }}>{t('accounting.coa.code', 'Account Code')}</th>
                <th rowSpan={2} style={{ verticalAlign: 'middle' }}>{t('accounting.coa.name', 'Account Name')}</th>
                <th rowSpan={2} style={{ verticalAlign: 'middle' }}>{t('accounting.coa.type', 'Classification')}</th>
                <th colSpan={2} className="text-center" style={{ borderBottom: '1px solid #e5e7eb' }}>
                  {t('accounting.ledger.openingBalance', 'Opening Balance')}
                </th>
                <th colSpan={2} className="text-center" style={{ borderBottom: '1px solid #e5e7eb' }}>
                  {t('accounting.trialBalance.periodMovement', 'Period Movement')}
                </th>
                <th colSpan={2} className="text-center" style={{ borderBottom: '1px solid #e5e7eb' }}>
                  {t('accounting.ledger.closingBalance', 'Closing Balance')}
                </th>
              </tr>
              <tr>
                <th className="text-right" style={{ fontSize: '0.8rem' }}>{t('accounting.trialBalance.openingDebit', 'Debit')}</th>
                <th className="text-right" style={{ fontSize: '0.8rem' }}>{t('accounting.trialBalance.openingCredit', 'Credit')}</th>
                <th className="text-right" style={{ fontSize: '0.8rem' }}>{t('accounting.trialBalance.periodDebit', 'Debit')}</th>
                <th className="text-right" style={{ fontSize: '0.8rem' }}>{t('accounting.trialBalance.periodCredit', 'Credit')}</th>
                <th className="text-right" style={{ fontSize: '0.8rem' }}>{t('accounting.trialBalance.closingDebit', 'Debit')}</th>
                <th className="text-right" style={{ fontSize: '0.8rem' }}>{t('accounting.trialBalance.closingCredit', 'Credit')}</th>
              </tr>
            </thead>
            <tbody>
              {trialBalance.accounts.map((item) => {
                const opDeb = item.openingDebit ?? 0;
                const opCred = item.openingCredit ?? 0;
                const perDeb = item.periodDebit ?? 0;
                const perCred = item.periodCredit ?? 0;
                const clDeb = item.closingDebit ?? item.debitBalance ?? 0;
                const clCred = item.closingCredit ?? item.creditBalance ?? 0;

                return (
                  <tr
                    key={item.accountId}
                    onClick={() => onNavigateToLedger && onNavigateToLedger(item.accountId)}
                    style={{ cursor: onNavigateToLedger ? 'pointer' : 'default' }}
                    title={onNavigateToLedger ? t('accounting.reports.drillDownHint', 'Click to view General Ledger') : undefined}
                  >
                    <td className="font-mono font-bold" style={{ color: '#FF6600' }}>
                      {item.accountCode}
                    </td>
                    <td>{item.accountName}</td>
                    <td>
                      <span className={`badge badge-type-${item.accountType.toLowerCase()}`}>
                        {item.accountType}
                      </span>
                    </td>
                    <td className="text-right font-mono text-muted">
                      {opDeb > 0 ? formatCurrency(opDeb) : '—'}
                    </td>
                    <td className="text-right font-mono text-muted">
                      {opCred > 0 ? formatCurrency(opCred) : '—'}
                    </td>
                    <td className="text-right font-mono">
                      {perDeb > 0 ? formatCurrency(perDeb) : '—'}
                    </td>
                    <td className="text-right font-mono">
                      {perCred > 0 ? formatCurrency(perCred) : '—'}
                    </td>
                    <td className="text-right font-mono font-bold">
                      {clDeb > 0 ? formatCurrency(clDeb) : '—'}
                    </td>
                    <td className="text-right font-mono font-bold">
                      {clCred > 0 ? formatCurrency(clCred) : '—'}
                    </td>
                  </tr>
                );
              })}
            </tbody>
            <tfoot>
              <tr className="font-bold row-totals" style={{ backgroundColor: '#fff7ed', borderTop: '2px solid #FF6600' }}>
                <td colSpan={3} className="text-right">
                  {t('total', 'Totals')}:
                </td>
                <td className="text-right font-mono text-muted">
                  {formatCurrency(totalOpDebit)}
                </td>
                <td className="text-right font-mono text-muted">
                  {formatCurrency(totalOpCredit)}
                </td>
                <td className="text-right font-mono">
                  {formatCurrency(totalPerDebit)}
                </td>
                <td className="text-right font-mono">
                  {formatCurrency(totalPerCredit)}
                </td>
                <td className="text-right font-mono" style={{ color: '#FF6600', fontSize: '1.05rem' }}>
                  {formatCurrency(totalClDebit)}
                </td>
                <td className="text-right font-mono" style={{ color: '#FF6600', fontSize: '1.05rem' }}>
                  {formatCurrency(totalClCredit)}
                </td>
              </tr>
            </tfoot>
          </table>
        </div>
      ) : null}
    </div>
  );
};
