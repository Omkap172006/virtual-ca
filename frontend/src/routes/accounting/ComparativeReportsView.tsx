import React, { useCallback, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useApi } from '../../hooks/useApi';
import { FinancialYear } from '../../types/accounting';

interface VarianceMetric {
  currentValue: number;
  comparisonValue: number;
  absoluteVariance: number;
  percentageVariance: number | null;
  percentageNotApplicable: boolean;
  direction: 'POSITIVE' | 'NEGATIVE' | 'ZERO';
  favorability: 'FAVORABLE' | 'UNFAVORABLE' | 'NEUTRAL';
}

interface ComparativeAccountRow {
  accountId: string;
  accountCode: string;
  accountName: string;
  accountType: string;
  metric: VarianceMetric;
}

interface ComparativeProfitLossResponse {
  currentStartDate: string;
  currentEndDate: string;
  comparisonStartDate: string;
  comparisonEndDate: string;
  unequalPeriodLengths: boolean;
  rangesOverlap: boolean;
  totalIncome: VarianceMetric;
  totalExpenses: VarianceMetric;
  netProfit: VarianceMetric;
  accountRows: ComparativeAccountRow[];
}

interface ComparativeBalanceSheetResponse {
  currentAsOfDate: string;
  comparisonAsOfDate: string;
  currentBalanced: boolean;
  comparisonBalanced: boolean;
  totalAssets: VarianceMetric;
  totalLiabilities: VarianceMetric;
  totalEquity: VarianceMetric;
  assetRows: ComparativeAccountRow[];
  liabilityRows: ComparativeAccountRow[];
  equityRows: ComparativeAccountRow[];
}

interface ComparativeTrialBalanceResponse {
  currentBalanced: boolean;
  comparisonBalanced: boolean;
  totalDebit: VarianceMetric;
  totalCredit: VarianceMetric;
  rows: Array<{
    accountId: string;
    accountCode: string;
    accountName: string;
    accountType: string;
    currentClosingBalance: number;
    comparisonClosingBalance: number;
    closingVariance: VarianceMetric;
  }>;
}

interface ComparativeCashFlowResponse {
  currentReconciled: boolean;
  comparisonReconciled: boolean;
  operatingActivities: VarianceMetric;
  investingActivities: VarianceMetric;
  financingActivities: VarianceMetric;
  netCashFlow: VarianceMetric;
  openingCashBalance: VarianceMetric;
  closingCashBalance: VarianceMetric;
}

interface ComparativeReportsViewProps {
  financialYears: FinancialYear[];
  currencySymbol?: string;
}

export const ComparativeReportsView: React.FC<ComparativeReportsViewProps> = ({
  financialYears,
  currencySymbol = '₹',
}) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const { request, downloadFile } = useApi();

  const [tab, setTab] = useState<'pnl' | 'bs' | 'tb' | 'cf'>('pnl');
  const [preset, setPreset] = useState<'PREVIOUS_PERIOD' | 'PREVIOUS_FINANCIAL_YEAR' | 'SAME_PERIOD_LAST_YEAR' | 'CUSTOM'>('PREVIOUS_PERIOD');
  const [fyId, setFyId] = useState('');
  const [startDate, setStartDate] = useState('2026-04-01');
  const [endDate, setEndDate] = useState('2026-06-30');
  const [cmpStartDate, setCmpStartDate] = useState('2026-01-01');
  const [cmpEndDate, setCmpEndDate] = useState('2026-03-31');

  const [pnl, setPnl] = useState<ComparativeProfitLossResponse | null>(null);
  const [bs, setBs] = useState<ComparativeBalanceSheetResponse | null>(null);
  const [tb, setTb] = useState<ComparativeTrialBalanceResponse | null>(null);
  const [cf, setCf] = useState<ComparativeCashFlowResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');

  const fmt = (val: number | undefined | null) =>
    `${currencySymbol} ${(val || 0).toLocaleString('en-IN', {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })}`;

  const fmtPct = (m: VarianceMetric) =>
    m.percentageNotApplicable || m.percentageVariance === null
      ? t('compReports.notApplicable')
      : `${m.percentageVariance > 0 ? '+' : ''}${m.percentageVariance.toFixed(2)}%`;

  const favBadge = (m: VarianceMetric) => {
    if (m.favorability === 'FAVORABLE') return <span className="badge badge-posted">FAVORABLE</span>;
    if (m.favorability === 'UNFAVORABLE') return <span className="badge badge-reversed">UNFAVORABLE</span>;
    return <span className="badge badge-draft">NEUTRAL</span>;
  };

  const buildQuery = useCallback(() => {
    const p = new URLSearchParams({ organizationId: activeOrgId || '', preset });
    if (fyId) p.set('financialYearId', fyId);
    if (startDate) p.set('startDate', startDate);
    if (endDate) p.set('endDate', endDate);
    if (preset === 'CUSTOM') {
      if (cmpStartDate) p.set('comparisonStartDate', cmpStartDate);
      if (cmpEndDate) p.set('comparisonEndDate', cmpEndDate);
    }
    return p;
  }, [activeOrgId, preset, fyId, startDate, endDate, cmpStartDate, cmpEndDate]);

  const handleLoad = async () => {
    if (!activeOrgId) return;
    setLoading(true);
    setErrorMsg('');
    try {
      if (tab === 'pnl') {
        const res = (await request('GET', `/api/accounting/reports/comparative/profit-loss?${buildQuery().toString()}`)) as ComparativeProfitLossResponse;
        setPnl(res);
      } else if (tab === 'bs') {
        const p = new URLSearchParams({
          organizationId: activeOrgId,
          asOfDate: endDate,
          comparisonAsOfDate: cmpEndDate,
        });
        const res = (await request('GET', `/api/accounting/reports/comparative/balance-sheet?${p.toString()}`)) as ComparativeBalanceSheetResponse;
        setBs(res);
      } else if (tab === 'tb') {
        const res = (await request('GET', `/api/accounting/reports/comparative/trial-balance?${buildQuery().toString()}`)) as ComparativeTrialBalanceResponse;
        setTb(res);
      } else {
        const res = (await request('GET', `/api/accounting/reports/comparative/cash-flow?${buildQuery().toString()}`)) as ComparativeCashFlowResponse;
        setCf(res);
      }
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to load comparative report');
    } finally {
      setLoading(false);
    }
  };

  const renderMetricRow = (label: string, m: VarianceMetric) => (
    <tr key={label}>
      <td><strong>{label}</strong></td>
      <td className="text-right font-mono">{fmt(m.currentValue)}</td>
      <td className="text-right font-mono">{fmt(m.comparisonValue)}</td>
      <td className="text-right font-mono">{fmt(m.absoluteVariance)}</td>
      <td className="text-right font-mono">{fmtPct(m)}</td>
      <td>{favBadge(m)}</td>
    </tr>
  );

  return (
    <div className="comparative-reports-view">
      <div className="view-header">
        <div>
          <h2>{t('compReports.title')}</h2>
          <p className="subtitle">{t('compReports.subtitle')}</p>
        </div>
        <div className="header-actions" style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
          {(['pnl', 'bs', 'tb', 'cf'] as const).map((k) => (
            <button
              key={k}
              type="button"
              className={`btn btn-sm ${tab === k ? 'btn-primary' : 'btn-outline'}`}
              style={tab === k ? { backgroundColor: '#FF6600', borderColor: '#FF6600' } : undefined}
              onClick={() => setTab(k)}
            >
              {k === 'pnl'
                ? t('compReports.tabs.pnl')
                : k === 'bs'
                ? t('compReports.tabs.balanceSheet')
                : k === 'tb'
                ? t('compReports.tabs.trialBalance')
                : t('compReports.tabs.cashFlow')}
            </button>
          ))}
        </div>
      </div>

      <div className="section-card mb-3" style={{ display: 'flex', gap: '12px', flexWrap: 'wrap', alignItems: 'flex-end' }}>
        {tab !== 'bs' && (
          <>
            <div className="form-group" style={{ marginBottom: 0 }}>
              <label htmlFor="cmp-preset">{t('compReports.preset.label')}</label>
              <select
                id="cmp-preset"
                className="form-control"
                value={preset}
                onChange={(e) => setPreset(e.target.value as typeof preset)}
              >
                <option value="PREVIOUS_PERIOD">{t('compReports.preset.previousPeriod')}</option>
                <option value="PREVIOUS_FINANCIAL_YEAR">{t('compReports.preset.previousFy')}</option>
                <option value="SAME_PERIOD_LAST_YEAR">{t('compReports.preset.samePeriodLastYear')}</option>
                <option value="CUSTOM">{t('compReports.preset.custom')}</option>
              </select>
            </div>
            <div className="form-group" style={{ marginBottom: 0 }}>
              <label htmlFor="cmp-fy">{t('ccReports.filters.financialYear')}</label>
              <select id="cmp-fy" className="form-control" value={fyId} onChange={(e) => setFyId(e.target.value)}>
                <option value="">{t('ccReports.filters.allYears')}</option>
                {financialYears.map((fy) => (
                  <option key={fy.id} value={fy.id}>{fy.yearName}</option>
                ))}
              </select>
            </div>
            <div className="form-group" style={{ marginBottom: 0 }}>
              <label htmlFor="cmp-start">{t('ccReports.filters.startDate')}</label>
              <input id="cmp-start" type="date" className="form-control" value={startDate} onChange={(e) => setStartDate(e.target.value)} />
            </div>
          </>
        )}
        <div className="form-group" style={{ marginBottom: 0 }}>
          <label htmlFor="cmp-end">{tab === 'bs' ? 'Current As-Of Date' : t('ccReports.filters.endDate')}</label>
          <input id="cmp-end" type="date" className="form-control" value={endDate} onChange={(e) => setEndDate(e.target.value)} />
        </div>
        {(preset === 'CUSTOM' || tab === 'bs') && (
          <>
            {tab !== 'bs' && (
              <div className="form-group" style={{ marginBottom: 0 }}>
                <label htmlFor="cmp-pstart">Comparison Start</label>
                <input id="cmp-pstart" type="date" className="form-control" value={cmpStartDate} onChange={(e) => setCmpStartDate(e.target.value)} />
              </div>
            )}
            <div className="form-group" style={{ marginBottom: 0 }}>
              <label htmlFor="cmp-pend">{tab === 'bs' ? 'Comparison As-Of Date' : 'Comparison End'}</label>
              <input id="cmp-pend" type="date" className="form-control" value={cmpEndDate} onChange={(e) => setCmpEndDate(e.target.value)} />
            </div>
          </>
        )}
        <button
          type="button"
          className="btn btn-primary"
          style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
          onClick={handleLoad}
          disabled={loading}
        >
          {t('ccReports.filters.apply')}
        </button>
        {tab === 'pnl' && pnl && (
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => downloadFile(`/api/accounting/reports/comparative/profit-loss/export?${buildQuery().toString()}`, 'comparative-profit-loss.csv')}
          >
            {t('compReports.exportCsv')}
          </button>
        )}
        {tab === 'bs' && bs && (
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => {
              const p = new URLSearchParams({
                organizationId: activeOrgId || '',
                asOfDate: endDate,
                comparisonAsOfDate: cmpEndDate,
              });
              downloadFile(`/api/accounting/reports/comparative/balance-sheet/export?${p.toString()}`, 'comparative-balance-sheet.csv');
            }}
          >
            {t('compReports.exportCsv')}
          </button>
        )}
        {tab === 'tb' && tb && (
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => downloadFile(`/api/accounting/reports/comparative/trial-balance/export?${buildQuery().toString()}`, 'comparative-trial-balance.csv')}
          >
            {t('compReports.exportCsv')}
          </button>
        )}
        {tab === 'cf' && cf && (
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => downloadFile(`/api/accounting/reports/comparative/cash-flow/export?${buildQuery().toString()}`, 'comparative-cash-flow.csv')}
          >
            {t('compReports.exportCsv')}
          </button>
        )}
      </div>

      {errorMsg && <div className="alert alert-danger mb-3" role="alert">{errorMsg}</div>}
      {loading && <div className="loading-spinner">{t('loading', 'Loading…')}</div>}

      {!loading && tab === 'pnl' && pnl && (
        <div className="section-card">
          {pnl.unequalPeriodLengths && <div className="alert alert-warning mb-2">{t('compReports.unequalWarning')}</div>}
          {pnl.rangesOverlap && <div className="alert alert-warning mb-2">{t('compReports.overlapWarning')}</div>}
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('compReports.columns.metric')}</th>
                <th className="text-right">{t('compReports.columns.current')}</th>
                <th className="text-right">{t('compReports.columns.comparison')}</th>
                <th className="text-right">{t('compReports.columns.variance')}</th>
                <th className="text-right">{t('compReports.columns.variancePct')}</th>
                <th>{t('compReports.columns.status')}</th>
              </tr>
            </thead>
            <tbody>
              {renderMetricRow('Total Income', pnl.totalIncome)}
              {renderMetricRow('Total Expenses', pnl.totalExpenses)}
              {renderMetricRow('Net Profit / (Loss)', pnl.netProfit)}
              {pnl.accountRows.map((r) => renderMetricRow(`${r.accountCode} - ${r.accountName}`, r.metric))}
            </tbody>
          </table>
        </div>
      )}

      {!loading && tab === 'bs' && bs && (
        <div className="section-card">
          <div className="mb-2">
            <span className={`badge ${bs.currentBalanced ? 'badge-posted' : 'badge-reversed'} mr-2`}>
              Current: {bs.currentBalanced ? t('compReports.balanced') : t('compReports.imbalanced')}
            </span>
            <span className={`badge ${bs.comparisonBalanced ? 'badge-posted' : 'badge-reversed'}`}>
              Comparison: {bs.comparisonBalanced ? t('compReports.balanced') : t('compReports.imbalanced')}
            </span>
          </div>
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('compReports.columns.metric')}</th>
                <th className="text-right">{t('compReports.columns.current')}</th>
                <th className="text-right">{t('compReports.columns.comparison')}</th>
                <th className="text-right">{t('compReports.columns.variance')}</th>
                <th className="text-right">{t('compReports.columns.variancePct')}</th>
                <th>{t('compReports.columns.status')}</th>
              </tr>
            </thead>
            <tbody>
              {renderMetricRow('Total Assets', bs.totalAssets)}
              {renderMetricRow('Total Liabilities', bs.totalLiabilities)}
              {renderMetricRow('Total Equity', bs.totalEquity)}
            </tbody>
          </table>
        </div>
      )}

      {!loading && tab === 'tb' && tb && (
        <div className="section-card">
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('compReports.columns.metric')}</th>
                <th className="text-right">{t('compReports.columns.current')}</th>
                <th className="text-right">{t('compReports.columns.comparison')}</th>
                <th className="text-right">{t('compReports.columns.variance')}</th>
                <th className="text-right">{t('compReports.columns.variancePct')}</th>
                <th>{t('compReports.columns.status')}</th>
              </tr>
            </thead>
            <tbody>
              {renderMetricRow('Total Debit', tb.totalDebit)}
              {renderMetricRow('Total Credit', tb.totalCredit)}
              {tb.rows.map((r) => renderMetricRow(`${r.accountCode} - ${r.accountName}`, r.closingVariance))}
            </tbody>
          </table>
        </div>
      )}

      {!loading && tab === 'cf' && cf && (
        <div className="section-card">
          <div className="mb-2">
            <span className={`badge ${cf.currentReconciled ? 'badge-posted' : 'badge-reversed'} mr-2`}>
              Current: {cf.currentReconciled ? t('compReports.balanced') : t('compReports.imbalanced')}
            </span>
            <span className={`badge ${cf.comparisonReconciled ? 'badge-posted' : 'badge-reversed'}`}>
              Comparison: {cf.comparisonReconciled ? t('compReports.balanced') : t('compReports.imbalanced')}
            </span>
          </div>
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('compReports.columns.metric')}</th>
                <th className="text-right">{t('compReports.columns.current')}</th>
                <th className="text-right">{t('compReports.columns.comparison')}</th>
                <th className="text-right">{t('compReports.columns.variance')}</th>
                <th className="text-right">{t('compReports.columns.variancePct')}</th>
                <th>{t('compReports.columns.status')}</th>
              </tr>
            </thead>
            <tbody>
              {renderMetricRow('Opening Cash', cf.openingCashBalance)}
              {renderMetricRow('Operating Activities', cf.operatingActivities)}
              {renderMetricRow('Investing Activities', cf.investingActivities)}
              {renderMetricRow('Financing Activities', cf.financingActivities)}
              {renderMetricRow('Net Cash Flow', cf.netCashFlow)}
              {renderMetricRow('Closing Cash', cf.closingCashBalance)}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};
