import React, { useState, useEffect, useCallback } from 'react';
import { useTranslation } from 'react-i18next';
import {
  ProfitLossResponse,
  BalanceSheetResponse,
  CashFlowResponse,
  ReportLineItem,
  FinancialYear,
  AccountingPeriod,
} from '../../types/accounting';
import { ExportButtons, ExportFormat } from '../../components/ExportButtons';

export interface ProfitLossFilterParams {
  startDate?: string;
  endDate?: string;
  financialYearId?: string;
  accountingPeriodId?: string;
  comparisonStartDate?: string;
  comparisonEndDate?: string;
}

export interface BalanceSheetFilterParams {
  asOfDate?: string;
  financialYearId?: string;
  accountingPeriodId?: string;
}

export interface CashFlowFilterParams {
  startDate?: string;
  endDate?: string;
  financialYearId?: string;
  accountingPeriodId?: string;
}

interface FinancialReportsViewProps {
  currencySymbol: string;
  financialYears?: FinancialYear[];
  onFetchProfitLoss: (
    params?: ProfitLossFilterParams | string,
    endDate?: string
  ) => Promise<ProfitLossResponse>;
  onFetchBalanceSheet: (
    params?: BalanceSheetFilterParams | string
  ) => Promise<BalanceSheetResponse>;
  onFetchCashFlow: (
    params?: CashFlowFilterParams | string,
    endDate?: string
  ) => Promise<CashFlowResponse>;
  onNavigateToLedger?: (accountId: string) => void;
  onExport?: (dataset: string, format: ExportFormat, params?: Record<string, string | boolean | undefined>) => Promise<void>;
}

export const FinancialReportsView: React.FC<FinancialReportsViewProps> = ({
  currencySymbol,
  financialYears = [],
  onFetchProfitLoss,
  onFetchBalanceSheet,
  onFetchCashFlow,
  onNavigateToLedger,
  onExport,
}) => {
  const { t } = useTranslation();
  const [activeReport, setActiveReport] = useState<'PL' | 'BS' | 'CF'>('PL');

  // Filter mode: 'fiscal' | 'custom'
  const [filterMode, setFilterMode] = useState<'fiscal' | 'custom'>('fiscal');

  // Selected Financial Year and Period
  const [selectedFyId, setSelectedFyId] = useState<string>(() => {
    return financialYears.find((fy) => !fy.isClosed)?.id || financialYears[0]?.id || '';
  });
  const [selectedPeriodId, setSelectedPeriodId] = useState<string>('');

  // Dates for custom range
  const [asOfDate, setAsOfDate] = useState<string>(new Date().toISOString().split('T')[0]);
  const [startDate, setStartDate] = useState<string>(() => {
    const d = new Date();
    const year = d.getMonth() >= 3 ? d.getFullYear() : d.getFullYear() - 1;
    return `${year}-04-01`;
  });
  const [endDate, setEndDate] = useState<string>(new Date().toISOString().split('T')[0]);

  // Comparison toggle & dates for P&L
  const [enableComparison, setEnableComparison] = useState<boolean>(false);
  const [comparisonStartDate, setComparisonStartDate] = useState<string>(() => {
    const d = new Date();
    const year = (d.getMonth() >= 3 ? d.getFullYear() : d.getFullYear() - 1) - 1;
    return `${year}-04-01`;
  });
  const [comparisonEndDate, setComparisonEndDate] = useState<string>(() => {
    const d = new Date();
    const year = (d.getMonth() >= 3 ? d.getFullYear() : d.getFullYear() - 1);
    return `${year}-03-31`;
  });

  // Data states
  const [plData, setPlData] = useState<ProfitLossResponse | null>(null);
  const [bsData, setBsData] = useState<BalanceSheetResponse | null>(null);
  const [cfData, setCfData] = useState<CashFlowResponse | null>(null);
  const [loading, setLoading] = useState(false);

  // Derive available periods from selected FY
  const activeFy = financialYears.find((fy) => fy.id === selectedFyId);
  const periods: AccountingPeriod[] = activeFy?.periods || [];

  // Update selected FY if loaded later
  useEffect(() => {
    if (!selectedFyId && financialYears.length > 0) {
      const openFy = financialYears.find((fy) => !fy.isClosed) || financialYears[0];
      setSelectedFyId(openFy.id);
    }
  }, [financialYears, selectedFyId]);

  const formatCurrency = (val: number | undefined | null) => {
    const num = val || 0;
    return `${currencySymbol} ${num.toLocaleString('en-IN', {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })}`;
  };

  const loadCurrentReport = useCallback(async () => {
    setLoading(true);
    try {
      if (activeReport === 'PL') {
        const params: ProfitLossFilterParams = {};
        if (filterMode === 'fiscal') {
          if (selectedFyId) params.financialYearId = selectedFyId;
          if (selectedPeriodId) params.accountingPeriodId = selectedPeriodId;
        } else {
          params.startDate = startDate;
          params.endDate = endDate;
        }
        if (enableComparison && comparisonStartDate && comparisonEndDate) {
          params.comparisonStartDate = comparisonStartDate;
          params.comparisonEndDate = comparisonEndDate;
        }
        const data = await onFetchProfitLoss(params);
        setPlData(data);
      } else if (activeReport === 'BS') {
        const params: BalanceSheetFilterParams = {};
        if (filterMode === 'fiscal') {
          if (selectedFyId) params.financialYearId = selectedFyId;
          if (selectedPeriodId) params.accountingPeriodId = selectedPeriodId;
        } else {
          params.asOfDate = asOfDate;
        }
        const data = await onFetchBalanceSheet(params);
        setBsData(data);
      } else if (activeReport === 'CF') {
        const params: CashFlowFilterParams = {};
        if (filterMode === 'fiscal') {
          if (selectedFyId) params.financialYearId = selectedFyId;
          if (selectedPeriodId) params.accountingPeriodId = selectedPeriodId;
        } else {
          params.startDate = startDate;
          params.endDate = endDate;
        }
        const data = await onFetchCashFlow(params);
        setCfData(data);
      }
    } catch (err) {
      console.error('Failed to load financial report:', err);
    } finally {
      setLoading(false);
    }
  }, [
    activeReport,
    filterMode,
    selectedFyId,
    selectedPeriodId,
    startDate,
    endDate,
    asOfDate,
    enableComparison,
    comparisonStartDate,
    comparisonEndDate,
    onFetchProfitLoss,
    onFetchBalanceSheet,
    onFetchCashFlow,
  ]);

  useEffect(() => {
    loadCurrentReport();
  }, [loadCurrentReport]);

  const handlePrint = () => {
    window.print();
  };

  const handleExportCSV = () => {
    if (activeReport === 'PL' && plData) {
      const headers = ['Category', 'Account Code', 'Account Name', 'Current Amount'];
      if (plData.hasComparison) {
        headers.push('Comparison Amount', 'Variance', 'Variance %');
      }

      const rows: string[][] = [];
      const addSection = (sectionName: string, items: ReportLineItem[], subtotal: number) => {
        items.forEach((item) => {
          const row = [
            `"${sectionName}"`,
            `"${item.accountCode}"`,
            `"${item.accountName.replace(/"/g, '""')}"`,
            item.amount.toFixed(2),
          ];
          if (plData.hasComparison) {
            row.push(
              (item.previousAmount ?? 0).toFixed(2),
              (item.variance ?? 0).toFixed(2),
              `${(item.variancePercentage ?? 0).toFixed(1)}%`
            );
          }
          rows.push(row);
        });
        const subtotalRow = [`"${sectionName} Subtotal"`, '""', '""', subtotal.toFixed(2)];
        if (plData.hasComparison) subtotalRow.push('""', '""', '""');
        rows.push(subtotalRow);
      };

      addSection('Revenue from Operations', plData.revenueItems, plData.totalRevenue);
      addSection('Cost of Goods Sold', plData.cogsItems, plData.costOfGoodsSold);
      rows.push(['"Gross Profit"', '""', '""', plData.grossProfit.toFixed(2)]);
      addSection('Operating Expenses', plData.operatingExpenseItems, plData.operatingExpenses);
      rows.push(['"Operating Profit"', '""', '""', plData.operatingProfit.toFixed(2)]);
      if (plData.otherIncomeItems.length > 0) {
        addSection('Other Income', plData.otherIncomeItems, plData.otherIncome);
      }
      if (plData.otherExpenseItems.length > 0) {
        addSection('Other Expenses', plData.otherExpenseItems, plData.otherExpenses);
      }
      const netRow = ['"NET PROFIT / (LOSS)"', '""', '""', plData.netProfit.toFixed(2)];
      if (plData.hasComparison) {
        netRow.push(
          (plData.comparisonNetProfit ?? 0).toFixed(2),
          (plData.netProfitVariance ?? 0).toFixed(2),
          `${(plData.netProfitVariancePercentage ?? 0).toFixed(1)}%`
        );
      }
      rows.push(netRow);

      downloadCsvFile(headers, rows, `profit_loss_${plData.startDate}_to_${plData.endDate}.csv`);
    } else if (activeReport === 'BS' && bsData) {
      const headers = ['Category', 'Account Code', 'Account Name', 'Amount'];
      const rows: string[][] = [];
      const addSection = (sectionName: string, items: ReportLineItem[], subtotal: number) => {
        items.forEach((item) => {
          rows.push([
            `"${sectionName}"`,
            `"${item.accountCode}"`,
            `"${item.accountName.replace(/"/g, '""')}"`,
            item.amount.toFixed(2),
          ]);
        });
        rows.push([`"${sectionName} Subtotal"`, '""', '""', subtotal.toFixed(2)]);
      };

      addSection('Current Assets', bsData.currentAssetItems, bsData.currentAssetsTotal);
      addSection('Fixed Assets', bsData.fixedAssetItems, bsData.fixedAssetsTotal);
      rows.push(['"TOTAL ASSETS"', '""', '""', bsData.totalAssets.toFixed(2)]);
      addSection('Current Liabilities', bsData.currentLiabilityItems, bsData.currentLiabilitiesTotal);
      addSection('Long-Term Liabilities', bsData.longTermLiabilityItems, bsData.longTermLiabilitiesTotal);
      rows.push(['"TOTAL LIABILITIES"', '""', '""', bsData.totalLiabilities.toFixed(2)]);
      addSection('Capital & Equity', bsData.equityItems, bsData.capitalEquity ?? (bsData.totalEquity - bsData.retainedEarnings));
      rows.push(['"Prior Retained Earnings"', '""', '""', (bsData.priorRetainedEarnings ?? 0).toFixed(2)]);
      rows.push(['"Current Period Net Profit"', '""', '""', (bsData.currentPeriodProfit ?? 0).toFixed(2)]);
      rows.push(['"TOTAL EQUITY"', '""', '""', bsData.totalEquity.toFixed(2)]);
      rows.push(['"TOTAL LIABILITIES & EQUITY"', '""', '""', (bsData.totalLiabilitiesAndEquity ?? (bsData.totalLiabilities + bsData.totalEquity)).toFixed(2)]);

      downloadCsvFile(headers, rows, `balance_sheet_${bsData.asOfDate}.csv`);
    } else if (activeReport === 'CF' && cfData) {
      const headers = ['Category', 'Account Code', 'Account Name', 'Cash Flow Amount'];
      const rows: string[][] = [];
      const addSection = (sectionName: string, items: ReportLineItem[], subtotal: number) => {
        items.forEach((item) => {
          rows.push([
            `"${sectionName}"`,
            `"${item.accountCode}"`,
            `"${item.accountName.replace(/"/g, '""')}"`,
            item.amount.toFixed(2),
          ]);
        });
        rows.push([`"${sectionName} Subtotal"`, '""', '""', subtotal.toFixed(2)]);
      };

      addSection('Operating Activities', cfData.operatingItems, cfData.operatingActivitiesTotal);
      addSection('Investing Activities', cfData.investingItems, cfData.investingActivitiesTotal);
      addSection('Financing Activities', cfData.financingItems, cfData.financingActivitiesTotal);
      if (cfData.unclassifiedItems && cfData.unclassifiedItems.length > 0) {
        addSection('Unclassified Activities', cfData.unclassifiedItems, cfData.unclassifiedActivitiesTotal ?? 0);
      }
      rows.push(['"Opening Cash Balance"', '""', '""', (cfData.openingCashBalance ?? cfData.beginningCashBalance ?? 0).toFixed(2)]);
      rows.push(['"Net Increase/(Decrease) in Cash"', '""', '""', cfData.netCashFlow.toFixed(2)]);
      rows.push(['"Ending Cash & Equivalents"', '""', '""', (cfData.closingCashBalance ?? cfData.endingCashBalance ?? 0).toFixed(2)]);
      rows.push(['"GL Ledger Closing Cash"', '""', '""', (cfData.ledgerClosingCashBalance ?? 0).toFixed(2)]);

      downloadCsvFile(headers, rows, `cash_flow_${cfData.startDate}_to_${cfData.endDate}.csv`);
    }
  };

  const downloadCsvFile = (headers: string[], rows: string[][], filename: string) => {
    const csvContent =
      'data:text/csv;charset=utf-8,' +
      [headers.join(','), ...rows.map((r) => r.join(','))].join('\n');
    const encodedUri = encodeURI(csvContent);
    const link = document.createElement('a');
    link.setAttribute('href', encodedUri);
    link.setAttribute('download', filename);
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
  };

  const renderLineItems = (
    items: ReportLineItem[],
    title: string,
    subtotal: number,
    showComparison: boolean = false
  ) => {
    return (
      <div className="report-section mb-4">
        <h4 className="section-title" style={{ color: '#374151', borderBottom: '1px solid #e5e7eb', paddingBottom: '6px' }}>
          {title}
        </h4>
        <table className="data-table">
          <thead>
            {showComparison && (
              <tr>
                <th style={{ width: '15%' }}>{t('accounting.coa.code', 'Account Code')}</th>
                <th style={{ width: '35%' }}>{t('accounting.coa.name', 'Account Name')}</th>
                <th style={{ width: '15%' }} className="text-right">{t('accounting.reports.currentPeriod', 'Current')}</th>
                <th style={{ width: '15%' }} className="text-right">{t('accounting.reports.comparisonPeriod', 'Comparison')}</th>
                <th style={{ width: '10%' }} className="text-right">{t('accounting.reports.variance', 'Variance')}</th>
                <th style={{ width: '10%' }} className="text-right">{t('accounting.reports.variancePercentage', 'Var %')}</th>
              </tr>
            )}
          </thead>
          <tbody>
            {items.map((item) => (
              <tr
                key={item.accountId}
                onClick={() => onNavigateToLedger && onNavigateToLedger(item.accountId)}
                style={{ cursor: onNavigateToLedger ? 'pointer' : 'default' }}
                title={onNavigateToLedger ? t('accounting.reports.drillDownHint', 'Click to view General Ledger') : undefined}
              >
                <td style={{ width: '15%', color: '#FF6600', fontWeight: 'bold' }} className="font-mono">
                  {item.accountCode}
                </td>
                <td style={{ width: showComparison ? '35%' : '55%' }}>{item.accountName}</td>
                <td style={{ width: showComparison ? '15%' : '30%' }} className="text-right font-mono">
                  {formatCurrency(item.amount)}
                </td>
                {showComparison && (
                  <>
                    <td style={{ width: '15%' }} className="text-right font-mono text-muted">
                      {item.previousAmount !== undefined ? formatCurrency(item.previousAmount) : '—'}
                    </td>
                    <td
                      style={{ width: '10%' }}
                      className={`text-right font-mono ${
                        (item.variance ?? 0) >= 0 ? 'text-success' : 'text-danger'
                      }`}
                    >
                      {item.variance !== undefined ? formatCurrency(item.variance) : '—'}
                    </td>
                    <td
                      style={{ width: '10%' }}
                      className={`text-right font-mono ${
                        (item.variancePercentage ?? 0) >= 0 ? 'text-success' : 'text-danger'
                      }`}
                    >
                      {item.variancePercentage !== undefined ? `${item.variancePercentage.toFixed(1)}%` : '—'}
                    </td>
                  </>
                )}
              </tr>
            ))}
            <tr className="subtotal-row" style={{ backgroundColor: '#f9fafb', fontWeight: 'bold' }}>
              <td colSpan={2}>
                {title} {t('subtotal', 'Subtotal')}
              </td>
              <td className="text-right font-mono font-bold" style={{ color: '#111827' }}>
                {formatCurrency(subtotal)}
              </td>
              {showComparison && <td colSpan={3} />}
            </tr>
          </tbody>
        </table>
      </div>
    );
  };

  return (
    <div className="financial-reports-view">
      <div className="view-header">
        <div>
          <h2>{t('accounting.reports.title', 'Financial Statements')}</h2>
          <p className="subtitle">
            {t(
              'accounting.reports.subtitle',
              'GAAP and Indian AS-compliant financial reporting generated from double-entry ledger records.'
            )}
          </p>
        </div>
        <div className="header-actions" style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', alignItems: 'center' }}>
          <button className="btn btn-outline" onClick={handlePrint}>
            🖨️ {t('accounting.reports.print', 'Print Statement')}
          </button>
          {onExport ? (
            <ExportButtons
              onExport={(fmt) => {
                const dataset =
                  activeReport === 'PL' ? 'profit-loss' : activeReport === 'BS' ? 'balance-sheet' : 'cash-flow';
                const params: Record<string, string | boolean | undefined> =
                  filterMode === 'fiscal'
                    ? {
                        financialYearId: selectedFyId || undefined,
                        accountingPeriodId: selectedPeriodId || undefined,
                      }
                    : activeReport === 'BS'
                    ? { asOfDate: asOfDate || undefined }
                    : { startDate: startDate || undefined, endDate: endDate || undefined };
                return onExport(dataset, fmt, params);
              }}
            />
          ) : (
            <button className="btn btn-outline" onClick={handleExportCSV}>
              📥 {t('accounting.reports.export', 'Export CSV')}
            </button>
          )}
        </div>
      </div>

      {/* Report Sub-Tabs */}
      <div className="filter-bar">
        <div className="type-pills">
          <button
            className={`pill-btn ${activeReport === 'PL' ? 'active' : ''}`}
            onClick={() => setActiveReport('PL')}
          >
            📈 {t('accounting.reports.profitLoss', 'Profit & Loss Statement')}
          </button>
          <button
            className={`pill-btn ${activeReport === 'BS' ? 'active' : ''}`}
            onClick={() => setActiveReport('BS')}
          >
            ⚖️ {t('accounting.reports.balanceSheet', 'Balance Sheet')}
          </button>
          <button
            className={`pill-btn ${activeReport === 'CF' ? 'active' : ''}`}
            onClick={() => setActiveReport('CF')}
          >
            💵 {t('accounting.reports.cashFlow', 'Cash Flow Statement')}
          </button>
        </div>
      </div>

      {/* Scope / Filter Bar */}
      <div className="filter-bar filter-mode-bar">
        <div className="type-pills">
          <button
            className={`pill-btn ${filterMode === 'fiscal' ? 'active' : ''}`}
            onClick={() => setFilterMode('fiscal')}
          >
            📅 {t('accounting.trialBalance.financialYear', 'Financial Year & Period')}
          </button>
          <button
            className={`pill-btn ${filterMode === 'custom' ? 'active' : ''}`}
            onClick={() => setFilterMode('custom')}
          >
            📆 {t('accounting.trialBalance.customDateRange', 'Custom Date Range')}
          </button>
        </div>

        {/* Comparison toggle for P&L */}
        {activeReport === 'PL' && (
          <label className="checkbox-label" style={{ marginLeft: 'auto', display: 'flex', alignItems: 'center', gap: '8px', cursor: 'pointer' }}>
            <input
              type="checkbox"
              checked={enableComparison}
              onChange={(e) => setEnableComparison(e.target.checked)}
            />
            <span style={{ fontSize: '0.9rem' }}>
              📊 {t('accounting.reports.enableComparison', 'Compare with Prior Period')}
            </span>
          </label>
        )}
      </div>

      {/* Date & Period Controls */}
      <div className="filter-bar date-bar" style={{ flexWrap: 'wrap', gap: '12px' }}>
        {filterMode === 'fiscal' ? (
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
        ) : (
          <>
            {activeReport === 'BS' ? (
              <div className="filter-item">
                <label>{t('accounting.trialBalance.asOfDate', 'As of Date')}:</label>
                <input
                  type="date"
                  className="form-control"
                  value={asOfDate}
                  onChange={(e) => setAsOfDate(e.target.value)}
                />
              </div>
            ) : (
              <>
                <div className="filter-item">
                  <label>{t('from', 'From')}:</label>
                  <input
                    type="date"
                    className="form-control"
                    value={startDate}
                    onChange={(e) => setStartDate(e.target.value)}
                  />
                </div>
                <div className="filter-item">
                  <label>{t('to', 'To')}:</label>
                  <input
                    type="date"
                    className="form-control"
                    value={endDate}
                    onChange={(e) => setEndDate(e.target.value)}
                  />
                </div>
              </>
            )}
          </>
        )}

        {/* Comparison Period Controls if enabled */}
        {activeReport === 'PL' && enableComparison && (
          <div style={{ display: 'flex', gap: '10px', alignItems: 'center', backgroundColor: '#fff7ed', padding: '6px 12px', borderRadius: '6px', border: '1px solid #fed7aa' }}>
            <div className="filter-item">
              <label style={{ fontSize: '0.8rem' }}>{t('accounting.reports.compStart', 'Comp From')}:</label>
              <input
                type="date"
                className="form-control"
                value={comparisonStartDate}
                onChange={(e) => setComparisonStartDate(e.target.value)}
              />
            </div>
            <div className="filter-item">
              <label style={{ fontSize: '0.8rem' }}>{t('accounting.reports.compEnd', 'Comp To')}:</label>
              <input
                type="date"
                className="form-control"
                value={comparisonEndDate}
                onChange={(e) => setComparisonEndDate(e.target.value)}
              />
            </div>
          </div>
        )}

        <button
          className="btn btn-primary"
          onClick={loadCurrentReport}
          disabled={loading}
          style={{ alignSelf: 'flex-end', minWidth: '100px' }}
        >
          {loading ? t('loading', 'Loading…') : t('apply', 'Update Report')}
        </button>
      </div>

      {loading ? (
        <div className="loading-spinner">{t('loading', 'Generating financial statement…')}</div>
      ) : (
        <>
          {/* ========================================================= */}
          {/* 1. PROFIT AND LOSS STATEMENT */}
          {/* ========================================================= */}
          {activeReport === 'PL' && plData && (
            <div className="report-card">
              <div className="report-card-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <div>
                  <h3>{t('accounting.reports.plTitle', 'Statement of Profit and Loss')}</h3>
                  <span className="text-muted">
                    {plData.startDate} {t('to', 'to')} {plData.endDate}
                    {plData.financialYearName && ` (${plData.financialYearName}${plData.periodName ? ` - ${plData.periodName}` : ''})`}
                  </span>
                </div>
                {plData.hasComparison && (
                  <span className="badge" style={{ backgroundColor: '#ffedd5', color: '#c2410c' }}>
                    {t('accounting.reports.comparison', 'Comparative')}: {plData.comparisonStartDate} to {plData.comparisonEndDate}
                  </span>
                )}
              </div>

              {renderLineItems(
                plData.revenueItems,
                '1. Revenue from Operations',
                plData.totalRevenue,
                Boolean(plData.hasComparison)
              )}
              {renderLineItems(
                plData.cogsItems,
                '2. Cost of Goods Sold (COGS)',
                plData.costOfGoodsSold,
                Boolean(plData.hasComparison)
              )}

              <div className="report-highlight-row" style={{ display: 'flex', justifyContent: 'space-between', padding: '12px 16px', backgroundColor: '#fff7ed', borderRadius: '6px', margin: '12px 0', border: '1px solid #fed7aa' }}>
                <span className="font-bold">{t('accounting.reports.grossProfit', 'Gross Profit')}</span>
                <span className="font-mono font-bold" style={{ color: '#FF6600', fontSize: '1.1rem' }}>
                  {formatCurrency(plData.grossProfit)}
                </span>
              </div>

              {renderLineItems(
                plData.operatingExpenseItems,
                '3. Operating Expenses',
                plData.operatingExpenses,
                Boolean(plData.hasComparison)
              )}

              <div className="report-highlight-row" style={{ display: 'flex', justifyContent: 'space-between', padding: '12px 16px', backgroundColor: '#f9fafb', borderRadius: '6px', margin: '12px 0' }}>
                <span className="font-bold">{t('accounting.reports.operatingProfit', 'Operating Profit')}</span>
                <span className="font-mono font-bold">{formatCurrency(plData.operatingProfit)}</span>
              </div>

              {plData.otherIncomeItems.length > 0 &&
                renderLineItems(
                  plData.otherIncomeItems,
                  '4. Other Income',
                  plData.otherIncome,
                  Boolean(plData.hasComparison)
                )}
              {plData.otherExpenseItems.length > 0 &&
                renderLineItems(
                  plData.otherExpenseItems,
                  '5. Other Expenses',
                  plData.otherExpenses,
                  Boolean(plData.hasComparison)
                )}

              {/* Total Income & Total Expenses Summary */}
              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '16px', margin: '16px 0' }}>
                <div style={{ padding: '12px', backgroundColor: '#ecfdf5', borderRadius: '6px', border: '1px solid #a7f3d0' }}>
                  <span className="text-muted" style={{ fontSize: '0.85rem' }}>{t('totalIncome', 'Total Income')}</span>
                  <div className="font-mono font-bold" style={{ color: '#065f46', fontSize: '1.15rem' }}>
                    {formatCurrency(plData.totalIncome ?? (plData.totalRevenue + plData.otherIncome))}
                  </div>
                </div>
                <div style={{ padding: '12px', backgroundColor: '#fef2f2', borderRadius: '6px', border: '1px solid #fecaca' }}>
                  <span className="text-muted" style={{ fontSize: '0.85rem' }}>{t('totalExpenses', 'Total Expenses')}</span>
                  <div className="font-mono font-bold" style={{ color: '#991b1b', fontSize: '1.15rem' }}>
                    {formatCurrency(plData.totalExpenses ?? (plData.costOfGoodsSold + plData.operatingExpenses + plData.otherExpenses))}
                  </div>
                </div>
              </div>

              {/* Net Profit Final Row */}
              <div
                className="report-final-row highlight-card"
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  padding: '16px 20px',
                  borderRadius: '8px',
                  backgroundColor: plData.netProfit >= 0 ? '#f0fdf4' : '#fef2f2',
                  border: plData.netProfit >= 0 ? '2px solid #10b981' : '2px solid #ef4444',
                }}
              >
                <div>
                  <h3 style={{ margin: 0 }}>{t('accounting.reports.netProfit', 'Net Profit / Loss')}</h3>
                  {plData.hasComparison && plData.netProfitVariance !== undefined && (
                    <span style={{ fontSize: '0.88rem', color: plData.netProfitVariance >= 0 ? '#10b981' : '#ef4444' }}>
                      {t('accounting.reports.variance', 'Variance')}: {formatCurrency(plData.netProfitVariance)} ({plData.netProfitVariancePercentage?.toFixed(1)}%)
                    </span>
                  )}
                </div>
                <h2
                  className={`font-mono ${
                    plData.netProfit >= 0 ? 'text-success' : 'text-danger'
                  }`}
                  style={{ margin: 0 }}
                >
                  {formatCurrency(plData.netProfit)}
                </h2>
              </div>
            </div>
          )}

          {/* ========================================================= */}
          {/* 2. BALANCE SHEET */}
          {/* ========================================================= */}
          {activeReport === 'BS' && bsData && (
            <div className="report-card">
              <div className="report-card-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <div>
                  <h3>{t('accounting.reports.bsTitle', 'Balance Sheet')}</h3>
                  <span className="text-muted">
                    {t('accounting.trialBalance.asOfDate', 'As of Date')}: {bsData.asOfDate}
                    {bsData.financialYearName && ` (${bsData.financialYearName}${bsData.periodName ? ` - ${bsData.periodName}` : ''})`}
                  </span>
                </div>
              </div>

              {/* Equilibrium Check */}
              <div className="equilibrium-banner mb-4">
                <div
                  className={`equilibrium-status ${
                    bsData.balanced ? 'banner-success' : 'banner-warning'
                  }`}
                  style={{
                    padding: '14px 18px',
                    borderRadius: '8px',
                    border: bsData.balanced ? '1px solid #10b981' : '1px solid #ef4444',
                    backgroundColor: bsData.balanced ? '#ecfdf5' : '#fef2f2',
                    display: 'flex',
                    alignItems: 'center',
                    gap: '10px',
                  }}
                >
                  <span
                    style={{
                      display: 'inline-block',
                      width: '12px',
                      height: '12px',
                      borderRadius: '50%',
                      backgroundColor: bsData.balanced ? '#10b981' : '#ef4444',
                    }}
                  />
                  <span
                    className="equilibrium-text font-bold"
                    style={{ color: bsData.balanced ? '#065f46' : '#991b1b' }}
                  >
                    {bsData.balanced
                      ? `${t('accounting.reports.equationBalanced', 'Accounting Equation Satisfied: Total Assets')} (${formatCurrency(
                          bsData.totalAssets
                        )}) = ${t('accounting.reports.liabilitiesAndEquity', 'Liabilities + Equity')} (${formatCurrency(
                          bsData.totalLiabilitiesAndEquity ?? (bsData.totalLiabilities + bsData.totalEquity)
                        )})`
                      : `${t('accounting.reports.equationUnbalanced', 'Warning: Balance Sheet discrepancy of')} ${formatCurrency(
                          bsData.imbalanceAmount ?? Math.abs(bsData.totalAssets - (bsData.totalLiabilities + bsData.totalEquity))
                        )}`}
                  </span>
                </div>
              </div>

              {/* ASSETS SECTION */}
              <div className="sheet-category">
                <h3 className="category-header text-primary" style={{ borderBottom: '2px solid #FF6600', paddingBottom: '4px' }}>
                  I. ASSETS
                </h3>
                {renderLineItems(bsData.currentAssetItems, 'Current Assets', bsData.currentAssetsTotal)}
                {renderLineItems(bsData.fixedAssetItems, 'Fixed Assets (Non-Current)', bsData.fixedAssetsTotal)}

                <div className="report-highlight-row" style={{ display: 'flex', justifyContent: 'space-between', padding: '12px 16px', backgroundColor: '#fff7ed', borderRadius: '6px', border: '1px solid #fed7aa', margin: '16px 0' }}>
                  <span className="font-bold">{t('accounting.reports.totalAssets', 'TOTAL ASSETS')}</span>
                  <span className="font-mono font-bold text-primary" style={{ fontSize: '1.15rem' }}>
                    {formatCurrency(bsData.totalAssets)}
                  </span>
                </div>
              </div>

              {/* LIABILITIES SECTION */}
              <div className="sheet-category mt-5">
                <h3 className="category-header text-primary" style={{ borderBottom: '2px solid #FF6600', paddingBottom: '4px' }}>
                  II. LIABILITIES
                </h3>
                {renderLineItems(
                  bsData.currentLiabilityItems,
                  'Current Liabilities',
                  bsData.currentLiabilitiesTotal
                )}
                {renderLineItems(
                  bsData.longTermLiabilityItems,
                  'Long-Term Liabilities',
                  bsData.longTermLiabilitiesTotal
                )}

                <div className="report-highlight-row" style={{ display: 'flex', justifyContent: 'space-between', padding: '12px 16px', backgroundColor: '#f9fafb', borderRadius: '6px', margin: '16px 0' }}>
                  <span className="font-bold">{t('accounting.reports.totalLiabilities', 'TOTAL LIABILITIES')}</span>
                  <span className="font-mono font-bold" style={{ fontSize: '1.15rem' }}>
                    {formatCurrency(bsData.totalLiabilities)}
                  </span>
                </div>
              </div>

              {/* EQUITY SECTION */}
              <div className="sheet-category mt-5">
                <h3 className="category-header text-primary" style={{ borderBottom: '2px solid #FF6600', paddingBottom: '4px' }}>
                  III. EQUITY
                </h3>
                {renderLineItems(
                  bsData.equityItems,
                  'Capital & Shareholder Equity',
                  bsData.capitalEquity ?? (bsData.totalEquity - bsData.retainedEarnings)
                )}

                <table className="data-table mb-4">
                  <tbody>
                    <tr className="subtotal-row" style={{ backgroundColor: '#fafafa' }}>
                      <td style={{ width: '70%' }}>
                        {t('accounting.reports.priorRetainedEarnings', 'Prior Period Retained Earnings')}
                      </td>
                      <td style={{ width: '30%' }} className="text-right font-mono">
                        {formatCurrency(bsData.priorRetainedEarnings ?? 0)}
                      </td>
                    </tr>
                    <tr className="subtotal-row" style={{ backgroundColor: '#fafafa' }}>
                      <td style={{ width: '70%' }}>
                        {t('accounting.reports.currentPeriodProfit', 'Current Period Net Profit / (Loss)')}
                      </td>
                      <td
                        style={{ width: '30%' }}
                        className={`text-right font-mono ${(bsData.currentPeriodProfit ?? 0) >= 0 ? 'text-success' : 'text-danger'}`}
                      >
                        {formatCurrency(bsData.currentPeriodProfit ?? 0)}
                      </td>
                    </tr>
                    <tr className="subtotal-row" style={{ backgroundColor: '#f3f4f6', fontWeight: 'bold' }}>
                      <td style={{ width: '70%' }}>
                        {t('accounting.reports.retainedEarnings', 'Cumulative Retained Earnings')}
                      </td>
                      <td style={{ width: '30%' }} className="text-right font-mono font-bold">
                        {formatCurrency(bsData.retainedEarnings)}
                      </td>
                    </tr>
                    <tr className="subtotal-row" style={{ backgroundColor: '#fff7ed', fontWeight: 'bold' }}>
                      <td>{t('accounting.reports.totalEquity', 'TOTAL EQUITY')}</td>
                      <td className="text-right font-mono font-bold text-primary" style={{ fontSize: '1.05rem' }}>
                        {formatCurrency(bsData.totalEquity)}
                      </td>
                    </tr>
                  </tbody>
                </table>

                <div
                  className="report-final-row highlight-card"
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    padding: '16px 20px',
                    borderRadius: '8px',
                    backgroundColor: '#fff7ed',
                    border: '2px solid #FF6600',
                    marginTop: '20px',
                  }}
                >
                  <h3 style={{ margin: 0 }}>{t('accounting.reports.totalLiabilitiesAndEquity', 'TOTAL LIABILITIES & EQUITY')}</h3>
                  <h2 className="font-mono font-bold text-primary" style={{ margin: 0 }}>
                    {formatCurrency(bsData.totalLiabilitiesAndEquity ?? (bsData.totalLiabilities + bsData.totalEquity))}
                  </h2>
                </div>
              </div>
            </div>
          )}

          {/* ========================================================= */}
          {/* 3. CASH FLOW STATEMENT */}
          {/* ========================================================= */}
          {activeReport === 'CF' && cfData && (
            <div className="report-card">
              <div className="report-card-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <div>
                  <h3>{t('accounting.reports.cfTitle', 'Cash Flow Statement')}</h3>
                  <span className="text-muted">
                    {cfData.startDate} {t('to', 'to')} {cfData.endDate}
                    {cfData.financialYearName && ` (${cfData.financialYearName}${cfData.periodName ? ` - ${cfData.periodName}` : ''})`}
                  </span>
                </div>

                {/* GL Reconciliation Status Badge */}
                {cfData.isReconciledWithLedger !== undefined && (
                  <div
                    style={{
                      padding: '6px 14px',
                      borderRadius: '6px',
                      fontSize: '0.85rem',
                      display: 'flex',
                      alignItems: 'center',
                      gap: '8px',
                      backgroundColor: cfData.isReconciledWithLedger ? '#ecfdf5' : '#fef2f2',
                      border: cfData.isReconciledWithLedger ? '1px solid #10b981' : '1px solid #ef4444',
                      color: cfData.isReconciledWithLedger ? '#065f46' : '#991b1b',
                    }}
                  >
                    <span>{cfData.isReconciledWithLedger ? '✅' : '⚠️'}</span>
                    <span>
                      {cfData.isReconciledWithLedger
                        ? t('accounting.reports.glReconciled', 'Reconciled with General Ledger Cash & Bank Balances')
                        : `${t('accounting.reports.glDiscrepancy', 'GL Discrepancy')}: ${formatCurrency(cfData.reconciliationDiscrepancy)}`}
                    </span>
                  </div>
                )}
              </div>

              {/* Opening Cash Balance Banner */}
              <div style={{ display: 'flex', justifyContent: 'space-between', padding: '12px 16px', backgroundColor: '#f9fafb', borderRadius: '6px', margin: '14px 0', border: '1px solid #e5e7eb' }}>
                <span className="font-bold">{t('accounting.reports.openingCash', 'Opening Cash & Equivalents')}</span>
                <span className="font-mono font-bold">
                  {formatCurrency(cfData.openingCashBalance ?? cfData.beginningCashBalance ?? 0)}
                </span>
              </div>

              {renderLineItems(
                cfData.operatingItems,
                t('accounting.reports.operatingActivities', 'A. Cash Flow from Operating Activities'),
                cfData.operatingActivitiesTotal
              )}
              {renderLineItems(
                cfData.investingItems,
                t('accounting.reports.investingActivities', 'B. Cash Flow from Investing Activities'),
                cfData.investingActivitiesTotal
              )}
              {renderLineItems(
                cfData.financingItems,
                t('accounting.reports.financingActivities', 'C. Cash Flow from Financing Activities'),
                cfData.financingActivitiesTotal
              )}

              {cfData.unclassifiedItems && cfData.unclassifiedItems.length > 0 && (
                renderLineItems(
                  cfData.unclassifiedItems,
                  t('accounting.reports.unclassifiedActivities', 'D. Other Cash Transactions'),
                  cfData.unclassifiedActivitiesTotal ?? 0
                )
              )}

              {/* Summary and GL Reconciliation Box */}
              <div
                className="report-final-row highlight-card"
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  padding: '16px 20px',
                  borderRadius: '8px',
                  backgroundColor: '#fff7ed',
                  border: '2px solid #FF6600',
                  marginTop: '16px',
                }}
              >
                <div>
                  <div style={{ fontSize: '0.95rem' }}>
                    <span className="label font-bold">{t('accounting.reports.netCashChange', 'Net Increase / (Decrease) in Cash')}: </span>
                    <span
                      className={`font-mono font-bold ${
                        cfData.netCashFlow >= 0 ? 'text-success' : 'text-danger'
                      }`}
                    >
                      {formatCurrency(cfData.netCashFlow)}
                    </span>
                  </div>
                  {cfData.ledgerClosingCashBalance !== undefined && (
                    <div style={{ fontSize: '0.85rem', color: '#6b7280', marginTop: '4px' }}>
                      {t('accounting.reports.glReconciliation', 'General Ledger Closing Cash')}:{' '}
                      <span className="font-mono font-bold">{formatCurrency(cfData.ledgerClosingCashBalance)}</span>
                    </div>
                  )}
                </div>

                <div style={{ textAlign: 'right' }}>
                  <div className="label font-bold text-muted" style={{ fontSize: '0.85rem' }}>
                    {t('accounting.reports.endingCash', 'Ending Cash & Equivalents')}
                  </div>
                  <h2 className="font-mono font-bold text-primary" style={{ margin: 0 }}>
                    {formatCurrency(cfData.closingCashBalance ?? cfData.endingCashBalance ?? 0)}
                  </h2>
                </div>
              </div>
            </div>
          )}
        </>
      )}
    </div>
  );
};
