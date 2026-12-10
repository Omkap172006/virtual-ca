import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useApi } from '../../hooks/useApi';
import { ExportButtons, ExportFormat } from '../../components/ExportButtons';
import {
  DepreciationScheduleStatus,
  FixedAssetCategoryResponse,
  FixedAssetDepreciationReportItem,
  FixedAssetDisposalResponse,
  FixedAssetMovementReportItem,
  FixedAssetResponse,
  FixedAssetSummaryReportResponse,
  PaginatedReportResponse,
} from '../../types/fixedAssets';

interface FixedAssetReportsViewProps {
  organizationId: string;
  currencySymbol: string;
  categories: FixedAssetCategoryResponse[];
}

type ReportType = 'register' | 'depreciation' | 'movements' | 'disposals';

const formatCurrency = (val: number | undefined | null, symbol = '₹') => {
  const num = typeof val === 'number' && !Number.isNaN(val) ? val : 0;
  return `${symbol}${num.toLocaleString('en-IN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })}`;
};

export const FixedAssetReportsView: React.FC<FixedAssetReportsViewProps> = ({
  organizationId,
  currencySymbol,
  categories,
}) => {
  const { t } = useTranslation();
  const { request, downloadFile } = useApi();

  const [reportType, setReportType] = useState<ReportType>('register');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [assetStatus, setAssetStatus] = useState('');
  const [deprStatus, setDeprStatus] = useState('');
  const [movementType, setMovementType] = useState('');
  const [sortBy, setSortBy] = useState('assetCode');
  const [sortDir, setSortDir] = useState<'asc' | 'desc'>('asc');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [summary, setSummary] = useState<FixedAssetSummaryReportResponse | null>(null);
  const [registerPage, setRegisterPage] = useState<PaginatedReportResponse<FixedAssetResponse> | null>(null);
  const [deprPage, setDeprPage] = useState<PaginatedReportResponse<FixedAssetDepreciationReportItem> | null>(null);
  const [movementPage, setMovementPage] = useState<PaginatedReportResponse<FixedAssetMovementReportItem> | null>(null);
  const [disposalPage, setDisposalPage] = useState<PaginatedReportResponse<FixedAssetDisposalResponse> | null>(null);

  const buildQueryParams = useCallback(
    (includePaging: boolean) => {
      const p = new URLSearchParams({ organizationId });
      if (fromDate) p.set('fromDate', fromDate);
      if (toDate) p.set('toDate', toDate);
      if (reportType === 'register') {
        if (categoryId) p.set('categoryId', categoryId);
        if (assetStatus) p.set('status', assetStatus);
        p.set('sortBy', sortBy);
        p.set('sortDir', sortDir);
      } else if (reportType === 'depreciation') {
        if (categoryId) p.set('categoryId', categoryId);
        if (deprStatus) p.set('status', deprStatus);
      } else if (reportType === 'movements') {
        if (movementType) p.set('movementType', movementType);
      }
      if (includePaging) {
        p.set('page', String(page));
        p.set('size', '20');
      }
      return p;
    },
    [organizationId, fromDate, toDate, reportType, categoryId, assetStatus, deprStatus, movementType, sortBy, sortDir, page]
  );

  const loadSummaryAndReport = useCallback(async () => {
    if (!organizationId) return;
    setLoading(true);
    setError(null);
    try {
      const sumParams = new URLSearchParams({ organizationId });
      if (fromDate) sumParams.set('fromDate', fromDate);
      if (toDate) sumParams.set('toDate', toDate);

      const q = buildQueryParams(true).toString();
      const [sumRes, repRes] = await Promise.all([
        request('GET', `/api/accounting/fixed-assets/reports/summary?${sumParams.toString()}`),
        request('GET', `/api/accounting/fixed-assets/reports/${reportType}?${q}`),
      ]);
      setSummary(sumRes || null);
      if (reportType === 'register') setRegisterPage(repRes || null);
      else if (reportType === 'depreciation') setDeprPage(repRes || null);
      else if (reportType === 'movements') setMovementPage(repRes || null);
      else setDisposalPage(repRes || null);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.fixedAssets.messages.loadError'));
    } finally {
      setLoading(false);
    }
  }, [organizationId, fromDate, toDate, reportType, buildQueryParams, request, t]);

  useEffect(() => {
    loadSummaryAndReport();
  }, [loadSummaryAndReport]);

  const handleExport = async (format: ExportFormat) => {
    setError(null);
    try {
      const params = buildQueryParams(false);
      params.set('format', format);
      await downloadFile(
        `/api/accounting/fixed-assets/reports/${reportType}/export?${params.toString()}`,
        `fixed_asset_${reportType}.${format}`
      );
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.fixedAssets.messages.loadError'));
    }
  };

  const activePageObj =
    reportType === 'register'
      ? registerPage
      : reportType === 'depreciation'
        ? deprPage
        : reportType === 'movements'
          ? movementPage
          : disposalPage;

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '14px' }}>
      {error && (
        <div role="alert" style={{ padding: '10px 14px', borderRadius: '8px', backgroundColor: '#fef2f2', border: '1px solid #fecaca', color: '#991b1b', fontSize: '0.875rem' }}>
          {error}
        </div>
      )}

      {/* Summary Cards */}
      {summary && (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '10px' }}>
          <div style={{ padding: '12px', borderRadius: '8px', border: '1px solid #e5e7eb', backgroundColor: '#ffffff' }}>
            <div style={{ fontSize: '0.78rem', color: '#6b7280' }}>{t('accounting.fixedAssets.reports.summaryCost')}</div>
            <strong style={{ fontSize: '1.05rem', color: '#111827' }}>{formatCurrency(summary.totalAssetCost, currencySymbol)}</strong>
          </div>
          <div style={{ padding: '12px', borderRadius: '8px', border: '1px solid #e5e7eb', backgroundColor: '#ffffff' }}>
            <div style={{ fontSize: '0.78rem', color: '#6b7280' }}>{t('accounting.fixedAssets.reports.summaryAccum')}</div>
            <strong style={{ fontSize: '1.05rem', color: '#111827' }}>{formatCurrency(summary.totalAccumulatedDepreciation, currencySymbol)}</strong>
          </div>
          <div style={{ padding: '12px', borderRadius: '8px', border: '1px solid #fdba74', backgroundColor: '#fff7ed' }}>
            <div style={{ fontSize: '0.78rem', color: '#9a3412' }}>{t('accounting.fixedAssets.reports.summaryNbv')}</div>
            <strong style={{ fontSize: '1.05rem', color: '#c2410c' }}>{formatCurrency(summary.totalNetBookValue, currencySymbol)}</strong>
          </div>
          <div style={{ padding: '12px', borderRadius: '8px', border: '1px solid #e5e7eb', backgroundColor: '#ffffff' }}>
            <div style={{ fontSize: '0.78rem', color: '#6b7280' }}>{t('accounting.fixedAssets.reports.summaryCounts')}</div>
            <strong style={{ fontSize: '0.95rem' }}>
              {summary.activeCount} / {summary.fullyDepreciatedCount} / {summary.disposedCount} / {summary.writtenOffCount}
            </strong>
          </div>
          <div style={{ padding: '12px', borderRadius: '8px', border: '1px solid #e5e7eb', backgroundColor: '#ffffff' }}>
            <div style={{ fontSize: '0.78rem', color: '#6b7280' }}>{t('accounting.fixedAssets.reports.summaryPeriodDepr')}</div>
            <strong style={{ fontSize: '1.05rem' }}>{formatCurrency(summary.periodDepreciationPosted, currencySymbol)}</strong>
          </div>
          <div style={{ padding: '12px', borderRadius: '8px', border: '1px solid #e5e7eb', backgroundColor: '#ffffff' }}>
            <div style={{ fontSize: '0.78rem', color: '#6b7280' }}>{t('accounting.fixedAssets.reports.summaryDisposalGl')}</div>
            <strong style={{ fontSize: '1.05rem' }}>{formatCurrency(summary.periodDisposalGainLoss, currencySymbol)}</strong>
          </div>
        </div>
      )}

      {/* Report Type Tabs + Export Buttons */}
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '10px' }}>
        <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
          {(['register', 'depreciation', 'movements', 'disposals'] as ReportType[]).map((rt) => (
            <button
              key={rt}
              type="button"
              className={`tab-btn ${reportType === rt ? 'active' : ''}`}
              style={
                reportType === rt
                  ? { backgroundColor: '#FF6600', color: '#ffffff', borderColor: '#FF6600' }
                  : undefined
              }
              onClick={() => {
                setReportType(rt);
                setPage(0);
              }}
            >
              {t(`accounting.fixedAssets.reports.type.${rt}`)}
            </button>
          ))}
        </div>
        <ExportButtons onExport={handleExport} disabled={loading} compact />
      </div>

      {/* Filters */}
      <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', alignItems: 'flex-end' }}>
        <label style={{ display: 'flex', flexDirection: 'column', gap: '4px', fontSize: '0.8rem' }}>
          <span>{t('accounting.fixedAssets.reports.fromDate')}</span>
          <input type="date" value={fromDate} onChange={(e) => { setFromDate(e.target.value); setPage(0); }} />
        </label>
        <label style={{ display: 'flex', flexDirection: 'column', gap: '4px', fontSize: '0.8rem' }}>
          <span>{t('accounting.fixedAssets.reports.toDate')}</span>
          <input type="date" value={toDate} onChange={(e) => { setToDate(e.target.value); setPage(0); }} />
        </label>

        {(reportType === 'register' || reportType === 'depreciation') && (
          <select
            aria-label={t('accounting.fixedAssets.fields.category')}
            value={categoryId}
            onChange={(e) => { setCategoryId(e.target.value); setPage(0); }}
            style={{ padding: '8px 10px', borderRadius: '6px', border: '1px solid #d1d5db' }}
          >
            <option value="">{t('accounting.fixedAssets.filters.allCategories')}</option>
            {categories.map((c) => (
              <option key={c.id} value={c.id}>{c.code} — {c.name}</option>
            ))}
          </select>
        )}

        {reportType === 'register' && (
          <>
            <select
              aria-label={t('accounting.fixedAssets.fields.status')}
              value={assetStatus}
              onChange={(e) => { setAssetStatus(e.target.value); setPage(0); }}
              style={{ padding: '8px 10px', borderRadius: '6px', border: '1px solid #d1d5db' }}
            >
              <option value="">{t('accounting.fixedAssets.filters.allStatuses')}</option>
              {['DRAFT', 'ACTIVE', 'FULLY_DEPRECIATED', 'DISPOSED', 'WRITTEN_OFF'].map((s) => (
                <option key={s} value={s}>{t(`accounting.fixedAssets.status.${s}`)}</option>
              ))}
            </select>
            <select
              aria-label={t('accounting.fixedAssets.reports.sortBy')}
              value={`${sortBy}:${sortDir}`}
              onChange={(e) => {
                const [sb, sd] = e.target.value.split(':');
                setSortBy(sb);
                setSortDir(sd as 'asc' | 'desc');
                setPage(0);
              }}
              style={{ padding: '8px 10px', borderRadius: '6px', border: '1px solid #d1d5db' }}
            >
              <option value="assetCode:asc">{t('accounting.fixedAssets.fields.assetCode')} ↑</option>
              <option value="cost:desc">{t('accounting.fixedAssets.fields.cost')} ↓</option>
              <option value="acquisitionDate:desc">{t('accounting.fixedAssets.fields.acquisitionDate')} ↓</option>
            </select>
          </>
        )}

        {reportType === 'depreciation' && (
          <select
            aria-label={t('accounting.fixedAssets.fields.status')}
            value={deprStatus}
            onChange={(e) => { setDeprStatus(e.target.value); setPage(0); }}
            style={{ padding: '8px 10px', borderRadius: '6px', border: '1px solid #d1d5db' }}
          >
            <option value="">{t('accounting.fixedAssets.filters.allStatuses')}</option>
            {(['PLANNED', 'POSTED', 'REVERSED', 'SUPERSEDED'] as DepreciationScheduleStatus[]).map((s) => (
              <option key={s} value={s}>{t(`accounting.fixedAssets.schedule.status.${s}`)}</option>
            ))}
          </select>
        )}

        {reportType === 'movements' && (
          <select
            aria-label={t('accounting.fixedAssets.reports.movementType')}
            value={movementType}
            onChange={(e) => { setMovementType(e.target.value); setPage(0); }}
            style={{ padding: '8px 10px', borderRadius: '6px', border: '1px solid #d1d5db' }}
          >
            <option value="">{t('accounting.fixedAssets.reports.allMovements')}</option>
            <option value="CAPITALIZATION">CAPITALIZATION</option>
            <option value="DEPRECIATION_POSTED">DEPRECIATION_POSTED</option>
            <option value="DEPRECIATION_REVERSED">DEPRECIATION_REVERSED</option>
            <option value="DISPOSAL_SALE">DISPOSAL_SALE</option>
            <option value="DISPOSAL_WRITE_OFF">DISPOSAL_WRITE_OFF</option>
            <option value="DISPOSAL_REVERSED">DISPOSAL_REVERSED</option>
          </select>
        )}
      </div>

      {/* Report Table */}
      {loading ? (
        <div style={{ padding: '20px', textAlign: 'center', color: '#6b7280' }}>{t('accounting.fixedAssets.loading')}</div>
      ) : !activePageObj || activePageObj.content.length === 0 ? (
        <div style={{ padding: '24px', textAlign: 'center', color: '#6b7280', backgroundColor: '#f9fafb', borderRadius: '8px', border: '1px solid #e5e7eb' }}>
          {t('accounting.fixedAssets.reports.empty')}
        </div>
      ) : (
        <>
          <div style={{ overflowX: 'auto', border: '1px solid #e5e7eb', borderRadius: '8px' }}>
            {reportType === 'register' && registerPage && (
              <table className="data-table" style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.85rem' }}>
                <thead>
                  <tr style={{ backgroundColor: '#f9fafb', textAlign: 'left' }}>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.fields.assetCode')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.fields.name')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.fields.category')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.fields.method')}</th>
                    <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.fields.cost')}</th>
                    <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.fields.accumDepr')}</th>
                    <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.fields.netBookValue')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.fields.status')}</th>
                  </tr>
                </thead>
                <tbody>
                  {registerPage.content.map((a) => (
                    <tr key={a.id} style={{ borderTop: '1px solid #e5e7eb' }}>
                      <td style={{ padding: '8px 10px', fontWeight: 600 }}>{a.assetCode}</td>
                      <td style={{ padding: '8px 10px' }}>{a.name}</td>
                      <td style={{ padding: '8px 10px' }}>{a.categoryName || '—'}</td>
                      <td style={{ padding: '8px 10px' }}>{a.depreciationMethod}</td>
                      <td style={{ padding: '8px 10px', textAlign: 'right' }}>{formatCurrency(a.cost, currencySymbol)}</td>
                      <td style={{ padding: '8px 10px', textAlign: 'right' }}>{formatCurrency(a.accumulatedDepreciation, currencySymbol)}</td>
                      <td style={{ padding: '8px 10px', textAlign: 'right', fontWeight: 600 }}>{formatCurrency(a.netBookValue, currencySymbol)}</td>
                      <td style={{ padding: '8px 10px' }}>{t(`accounting.fixedAssets.status.${a.status}`)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}

            {reportType === 'depreciation' && deprPage && (
              <table className="data-table" style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.85rem' }}>
                <thead>
                  <tr style={{ backgroundColor: '#f9fafb', textAlign: 'left' }}>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.fields.assetCode')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.schedule.period')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.fields.method')}</th>
                    <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.reports.scheduled')}</th>
                    <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.reports.posted')}</th>
                    <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.schedule.remainingNbv')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.fields.status')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.posting.journalRef')}</th>
                  </tr>
                </thead>
                <tbody>
                  {deprPage.content.map((d) => (
                    <tr key={d.scheduleLineId} style={{ borderTop: '1px solid #e5e7eb' }}>
                      <td style={{ padding: '8px 10px', fontWeight: 600 }}>{d.assetCode} — {d.assetName}</td>
                      <td style={{ padding: '8px 10px' }}>#{d.periodNumber} ({d.periodStartDate}..{d.periodEndDate})</td>
                      <td style={{ padding: '8px 10px' }}>{d.method}</td>
                      <td style={{ padding: '8px 10px', textAlign: 'right' }}>{formatCurrency(d.scheduledAmount, currencySymbol)}</td>
                      <td style={{ padding: '8px 10px', textAlign: 'right' }}>{formatCurrency(d.postedAmount, currencySymbol)}</td>
                      <td style={{ padding: '8px 10px', textAlign: 'right' }}>{formatCurrency(d.remainingBookValue, currencySymbol)}</td>
                      <td style={{ padding: '8px 10px' }}>{t(`accounting.fixedAssets.schedule.status.${d.status}`)}</td>
                      <td style={{ padding: '8px 10px' }}>{d.journalEntryNumber || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}

            {reportType === 'movements' && movementPage && (
              <table className="data-table" style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.85rem' }}>
                <thead>
                  <tr style={{ backgroundColor: '#f9fafb', textAlign: 'left' }}>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.disposal.date')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.reports.movementType')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.fields.assetCode')}</th>
                    <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.capitalization.amount')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.fields.status')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.posting.journalRef')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.fields.description')}</th>
                  </tr>
                </thead>
                <tbody>
                  {movementPage.content.map((m, idx) => (
                    <tr key={`${m.movementType}-${m.assetId}-${idx}`} style={{ borderTop: '1px solid #e5e7eb' }}>
                      <td style={{ padding: '8px 10px' }}>{m.transactionDate}</td>
                      <td style={{ padding: '8px 10px', fontWeight: 600 }}>{m.movementType}</td>
                      <td style={{ padding: '8px 10px' }}>{m.assetCode} — {m.assetName}</td>
                      <td style={{ padding: '8px 10px', textAlign: 'right' }}>{formatCurrency(m.amount, currencySymbol)}</td>
                      <td style={{ padding: '8px 10px' }}>{m.status}</td>
                      <td style={{ padding: '8px 10px' }}>{m.journalEntryNumber || '—'}</td>
                      <td style={{ padding: '8px 10px' }}>{m.description || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}

            {reportType === 'disposals' && disposalPage && (
              <table className="data-table" style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.85rem' }}>
                <thead>
                  <tr style={{ backgroundColor: '#f9fafb', textAlign: 'left' }}>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.disposal.date')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.disposal.type')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.fields.assetCode')}</th>
                    <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.disposal.nbv')}</th>
                    <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.disposal.proceeds')}</th>
                    <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.disposal.gainLoss')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.fields.status')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.posting.journalRef')}</th>
                  </tr>
                </thead>
                <tbody>
                  {disposalPage.content.map((d) => (
                    <tr key={d.id} style={{ borderTop: '1px solid #e5e7eb' }}>
                      <td style={{ padding: '8px 10px' }}>{d.disposalDate}</td>
                      <td style={{ padding: '8px 10px' }}>{t(`accounting.fixedAssets.disposal.type.${d.disposalType}`)}</td>
                      <td style={{ padding: '8px 10px', fontWeight: 600 }}>{d.assetCode} — {d.assetName}</td>
                      <td style={{ padding: '8px 10px', textAlign: 'right' }}>{formatCurrency(d.netBookValue, currencySymbol)}</td>
                      <td style={{ padding: '8px 10px', textAlign: 'right' }}>{formatCurrency(d.proceedsAmount, currencySymbol)}</td>
                      <td style={{ padding: '8px 10px', textAlign: 'right' }}>{formatCurrency(d.gainLossAmount, currencySymbol)}</td>
                      <td style={{ padding: '8px 10px' }}>{t(`accounting.fixedAssets.schedule.status.${d.status}`)}</td>
                      <td style={{ padding: '8px 10px' }}>{d.journalEntryNumber || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>

          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: '0.85rem', color: '#4b5563' }}>
            <span>
              {t('accounting.fixedAssets.paginationSummary', {
                page: activePageObj.page + 1,
                totalPages: Math.max(1, activePageObj.totalPages),
                total: activePageObj.totalElements,
              })}
            </span>
            <div style={{ display: 'flex', gap: '8px' }}>
              <button type="button" className="btn-secondary" disabled={activePageObj.page <= 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>
                {t('accounting.fixedAssets.actions.prevPage')}
              </button>
              <button type="button" className="btn-secondary" disabled={activePageObj.last} onClick={() => setPage((p) => p + 1)}>
                {t('accounting.fixedAssets.actions.nextPage')}
              </button>
            </div>
          </div>
        </>
      )}
    </div>
  );
};
