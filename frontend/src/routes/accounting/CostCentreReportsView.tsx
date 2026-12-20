import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useApi } from '../../hooks/useApi';
import { CostCentre, FinancialYear } from '../../types/accounting';

interface CostCentreAccountLine {
  accountId: string;
  accountCode: string;
  accountName: string;
  accountType: string;
  amount: number;
}

interface CostCentreBucket {
  costCentreId: string | null;
  costCentreCode: string;
  costCentreName: string;
  unallocated: boolean;
  active: boolean;
  income: number;
  expenses: number;
  netProfit: number;
  accounts: CostCentreAccountLine[];
}

interface CostCentreProfitLossResponse {
  startDate?: string;
  endDate?: string;
  financialYearId?: string;
  financialYearName?: string;
  totalIncome: number;
  totalExpenses: number;
  netProfit: number;
  buckets: CostCentreBucket[];
}

interface CostCentreAccountSummaryItem {
  costCentreId: string | null;
  costCentreCode: string;
  costCentreName: string;
  unallocated: boolean;
  costCentreActive: boolean;
  accountId: string;
  accountCode: string;
  accountName: string;
  accountType: string;
  debitTotal: number;
  creditTotal: number;
  netBalance: number;
}

interface CostCentreComparisonRow {
  costCentreId: string | null;
  costCentreCode: string;
  costCentreName: string;
  unallocated: boolean;
  active: boolean;
  income: number;
  expenses: number;
  netProfit: number;
}

interface CostCentreComparisonResponse {
  totalIncome: number;
  totalExpenses: number;
  netProfit: number;
  rows: CostCentreComparisonRow[];
}

interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

interface CostCentreReportsViewProps {
  financialYears: FinancialYear[];
  currencySymbol?: string;
}

export const CostCentreReportsView: React.FC<CostCentreReportsViewProps> = ({
  financialYears,
  currencySymbol = '₹',
}) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const { request } = useApi();

  const [tab, setTab] = useState<'pnl' | 'summary' | 'comparison'>('pnl');
  const [costCentres, setCostCentres] = useState<CostCentre[]>([]);
  const [selectedFyId, setSelectedFyId] = useState('');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [ccFilter, setCcFilter] = useState(''); // '', 'UNALLOCATED', or UUID
  const [page, setPage] = useState(0);

  const [pnl, setPnl] = useState<CostCentreProfitLossResponse | null>(null);
  const [summaryPage, setSummaryPage] = useState<PageResponse<CostCentreAccountSummaryItem> | null>(null);
  const [comparison, setComparison] = useState<CostCentreComparisonResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');

  const fmt = (val: number | undefined | null) =>
    `${currencySymbol} ${(val || 0).toLocaleString('en-IN', {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })}`;

  useEffect(() => {
    if (!activeOrgId) return;
    (request('GET', `/api/accounting/cost-centres?organizationId=${activeOrgId}&page=0&size=100`) as Promise<PageResponse<CostCentre>>)
      .then((res) => setCostCentres(res?.content || []))
      .catch(() => setCostCentres([]));
  }, [activeOrgId, request]);

  const buildParams = useCallback(() => {
    const params = new URLSearchParams({ organizationId: activeOrgId || '' });
    if (selectedFyId) params.set('financialYearId', selectedFyId);
    if (startDate) params.set('startDate', startDate);
    if (endDate) params.set('endDate', endDate);
    if (ccFilter === 'UNALLOCATED') {
      params.set('unallocatedOnly', 'true');
    } else if (ccFilter) {
      params.set('costCentreId', ccFilter);
    }
    return params;
  }, [activeOrgId, selectedFyId, startDate, endDate, ccFilter]);

  const loadReport = useCallback(async () => {
    if (!activeOrgId) return;
    if (startDate && endDate && startDate > endDate) {
      setErrorMsg(t('ccReports.invalidDateRange'));
      return;
    }
    setLoading(true);
    setErrorMsg('');
    try {
      const params = buildParams();
      if (tab === 'pnl') {
        const res = (await request(
          'GET',
          `/api/accounting/reports/cost-centres/profit-loss?${params.toString()}`
        )) as CostCentreProfitLossResponse;
        setPnl(res);
      } else if (tab === 'summary') {
        params.set('page', String(page));
        params.set('size', '20');
        const res = (await request(
          'GET',
          `/api/accounting/reports/cost-centres/account-summary?${params.toString()}`
        )) as PageResponse<CostCentreAccountSummaryItem>;
        setSummaryPage(res);
      } else {
        const cmpParams = new URLSearchParams({ organizationId: activeOrgId });
        if (selectedFyId) cmpParams.set('financialYearId', selectedFyId);
        if (startDate) cmpParams.set('startDate', startDate);
        if (endDate) cmpParams.set('endDate', endDate);
        const res = (await request(
          'GET',
          `/api/accounting/reports/cost-centres/comparison?${cmpParams.toString()}`
        )) as CostCentreComparisonResponse;
        setComparison(res);
      }
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to load cost centre report');
    } finally {
      setLoading(false);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [activeOrgId, tab, page, startDate, endDate, selectedFyId, buildParams, request]);

  useEffect(() => {
    loadReport();
  }, [loadReport]);

  return (
    <div className="cost-centre-reports-view">
      <div className="view-header">
        <div>
          <h2>{t('ccReports.title')}</h2>
          <p className="subtitle">{t('ccReports.subtitle')}</p>
        </div>
        <div className="header-actions" style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
          {(['pnl', 'summary', 'comparison'] as const).map((key) => (
            <button
              key={key}
              type="button"
              className={`btn btn-sm ${tab === key ? 'btn-primary' : 'btn-outline'}`}
              style={tab === key ? { backgroundColor: '#FF6600', borderColor: '#FF6600' } : undefined}
              onClick={() => {
                setTab(key);
                setPage(0);
              }}
            >
              {key === 'pnl'
                ? t('ccReports.tabs.pnl')
                : key === 'summary'
                ? t('ccReports.tabs.accountSummary')
                : t('ccReports.tabs.comparison')}
            </button>
          ))}
        </div>
      </div>

      {/* Filters */}
      <div className="section-card mb-3" style={{ display: 'flex', gap: '12px', flexWrap: 'wrap', alignItems: 'flex-end' }}>
        <div className="form-group" style={{ marginBottom: 0, minWidth: '180px' }}>
          <label htmlFor="ccr-fy">{t('ccReports.filters.financialYear')}</label>
          <select
            id="ccr-fy"
            className="form-control"
            value={selectedFyId}
            onChange={(e) => {
              setSelectedFyId(e.target.value);
              setPage(0);
            }}
          >
            <option value="">{t('ccReports.filters.allYears')}</option>
            {financialYears.map((fy) => (
              <option key={fy.id} value={fy.id}>
                {fy.yearName}
              </option>
            ))}
          </select>
        </div>

        <div className="form-group" style={{ marginBottom: 0 }}>
          <label htmlFor="ccr-start">{t('ccReports.filters.startDate')}</label>
          <input
            id="ccr-start"
            type="date"
            className="form-control"
            value={startDate}
            onChange={(e) => {
              setStartDate(e.target.value);
              setPage(0);
            }}
          />
        </div>

        <div className="form-group" style={{ marginBottom: 0 }}>
          <label htmlFor="ccr-end">{t('ccReports.filters.endDate')}</label>
          <input
            id="ccr-end"
            type="date"
            className="form-control"
            value={endDate}
            onChange={(e) => {
              setEndDate(e.target.value);
              setPage(0);
            }}
          />
        </div>

        {tab !== 'comparison' && (
          <div className="form-group" style={{ marginBottom: 0, minWidth: '200px' }}>
            <label htmlFor="ccr-cc">{t('ccReports.filters.costCentre')}</label>
            <select
              id="ccr-cc"
              className="form-control"
              value={ccFilter}
              onChange={(e) => {
                setCcFilter(e.target.value);
                setPage(0);
              }}
            >
              <option value="">{t('ccReports.filters.allCostCentres')}</option>
              <option value="UNALLOCATED">{t('ccReports.filters.unallocated')}</option>
              {costCentres.map((cc) => (
                <option key={cc.id} value={cc.id}>
                  {cc.code} - {cc.name} {!cc.active ? `(${t('ccReports.badge.inactiveHistorical')})` : ''}
                </option>
              ))}
            </select>
          </div>
        )}

        <button
          type="button"
          className="btn btn-primary"
          style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
          onClick={loadReport}
        >
          {t('ccReports.filters.apply')}
        </button>
      </div>

      {errorMsg && (
        <div className="alert alert-danger mb-3" role="alert">
          {errorMsg}
        </div>
      )}

      {loading ? (
        <div className="loading-spinner">{t('loading', 'Loading…')}</div>
      ) : tab === 'pnl' && pnl ? (
        <>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(190px, 1fr))', gap: '12px', marginBottom: '16px' }}>
            <div className="section-card">
              <div className="text-xs text-muted">{t('ccReports.summary.totalIncome')}</div>
              <div className="font-bold" style={{ fontSize: '1.25rem' }}>{fmt(pnl.totalIncome)}</div>
            </div>
            <div className="section-card">
              <div className="text-xs text-muted">{t('ccReports.summary.totalExpenses')}</div>
              <div className="font-bold" style={{ fontSize: '1.25rem' }}>{fmt(pnl.totalExpenses)}</div>
            </div>
            <div className="section-card" style={{ borderColor: '#fed7aa', backgroundColor: '#fff7ed' }}>
              <div className="text-xs text-muted">{t('ccReports.summary.netProfit')}</div>
              <div className="font-bold" style={{ fontSize: '1.25rem', color: '#9a3412' }}>{fmt(pnl.netProfit)}</div>
            </div>
          </div>

          {pnl.buckets.length === 0 ? (
            <div className="section-card empty-state">
              <p>{t('ccReports.empty')}</p>
            </div>
          ) : (
            pnl.buckets.map((bucket) => (
              <div key={bucket.costCentreId || 'UNALLOCATED'} className="section-card mb-3">
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '8px', marginBottom: '8px' }}>
                  <div>
                    <strong>
                      {bucket.unallocated ? t('ccReports.badge.unallocated') : `${bucket.costCentreCode} - ${bucket.costCentreName}`}
                    </strong>
                    {!bucket.unallocated && !bucket.active && (
                      <span className="badge badge-reversed ml-2">{t('ccReports.badge.inactiveHistorical')}</span>
                    )}
                  </div>
                  <div className="text-sm">
                    {t('ccReports.columns.income')}: <strong>{fmt(bucket.income)}</strong> |{' '}
                    {t('ccReports.columns.expenses')}: <strong>{fmt(bucket.expenses)}</strong> |{' '}
                    {t('ccReports.columns.netProfit')}: <strong>{fmt(bucket.netProfit)}</strong>
                  </div>
                </div>
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>{t('ccReports.columns.account')}</th>
                      <th>{t('ccReports.columns.type')}</th>
                      <th className="text-right">{t('ccReports.columns.netBalance')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {bucket.accounts.map((acc) => (
                      <tr key={acc.accountId}>
                        <td><strong>{acc.accountCode}</strong> — {acc.accountName}</td>
                        <td>{acc.accountType}</td>
                        <td className="text-right font-mono">{fmt(acc.amount)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ))
          )}
        </>
      ) : tab === 'summary' && summaryPage ? (
        <div className="section-card">
          {summaryPage.content.length === 0 ? (
            <div className="empty-state">
              <p>{t('ccReports.empty')}</p>
            </div>
          ) : (
            <>
              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>{t('ccReports.columns.costCentre')}</th>
                      <th>{t('ccReports.columns.account')}</th>
                      <th>{t('ccReports.columns.type')}</th>
                      <th className="text-right">{t('ccReports.columns.debit')}</th>
                      <th className="text-right">{t('ccReports.columns.credit')}</th>
                      <th className="text-right">{t('ccReports.columns.netBalance')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {summaryPage.content.map((row, idx) => (
                      <tr key={`${row.costCentreId || 'UNALLOCATED'}-${row.accountId}-${idx}`}>
                        <td>
                          {row.unallocated ? (
                            <span className="badge badge-draft">{t('ccReports.badge.unallocated')}</span>
                          ) : (
                            <>
                              <strong>{row.costCentreCode}</strong> — {row.costCentreName}
                              {!row.costCentreActive && (
                                <span className="badge badge-reversed ml-1">{t('ccReports.badge.inactiveHistorical')}</span>
                              )}
                            </>
                          )}
                        </td>
                        <td><strong>{row.accountCode}</strong> — {row.accountName}</td>
                        <td>{row.accountType}</td>
                        <td className="text-right font-mono">{fmt(row.debitTotal)}</td>
                        <td className="text-right font-mono">{fmt(row.creditTotal)}</td>
                        <td className="text-right font-mono">{fmt(row.netBalance)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              {summaryPage.totalPages > 1 && (
                <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '8px', marginTop: '12px' }}>
                  <button type="button" className="btn btn-xs btn-outline" disabled={page === 0} onClick={() => setPage((p) => Math.max(p - 1, 0))}>
                    {t('previous', 'Previous')}
                  </button>
                  <span className="text-sm text-muted">{page + 1} / {summaryPage.totalPages}</span>
                  <button type="button" className="btn btn-xs btn-outline" disabled={page + 1 >= summaryPage.totalPages} onClick={() => setPage((p) => p + 1)}>
                    {t('next', 'Next')}
                  </button>
                </div>
              )}
            </>
          )}
        </div>
      ) : tab === 'comparison' && comparison ? (
        <div className="section-card">
          {comparison.rows.length === 0 ? (
            <div className="empty-state">
              <p>{t('ccReports.empty')}</p>
            </div>
          ) : (
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>{t('ccReports.columns.costCentre')}</th>
                    <th className="text-right">{t('ccReports.columns.income')}</th>
                    <th className="text-right">{t('ccReports.columns.expenses')}</th>
                    <th className="text-right">{t('ccReports.columns.netProfit')}</th>
                  </tr>
                </thead>
                <tbody>
                  {comparison.rows.map((r) => (
                    <tr key={r.costCentreId || 'UNALLOCATED'}>
                      <td>
                        {r.unallocated ? (
                          <span className="badge badge-draft">{t('ccReports.badge.unallocated')}</span>
                        ) : (
                          <>
                            <strong>{r.costCentreCode}</strong> — {r.costCentreName}
                            {!r.active && (
                              <span className="badge badge-reversed ml-1">{t('ccReports.badge.inactiveHistorical')}</span>
                            )}
                          </>
                        )}
                      </td>
                      <td className="text-right font-mono">{fmt(r.income)}</td>
                      <td className="text-right font-mono">{fmt(r.expenses)}</td>
                      <td className="text-right font-mono">{fmt(r.netProfit)}</td>
                    </tr>
                  ))}
                </tbody>
                <tfoot>
                  <tr className="font-bold">
                    <td>{t('total', 'Total')}</td>
                    <td className="text-right font-mono">{fmt(comparison.totalIncome)}</td>
                    <td className="text-right font-mono">{fmt(comparison.totalExpenses)}</td>
                    <td className="text-right font-mono">{fmt(comparison.netProfit)}</td>
                  </tr>
                </tfoot>
              </table>
            </div>
          )}
        </div>
      ) : null}
    </div>
  );
};
