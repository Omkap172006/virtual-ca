import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useApi } from '../../hooks/useApi';
import { Customer, Supplier } from '../../types/accounting';
import {
  ArApAccountStatementDto,
  ArApAgingBucket,
  ArApAgingSummaryDto,
  ArApCreditExposureReportDto,
  ArApMsmeReportDto,
  ArApOutstandingDocumentDto,
  ArApPartyAgingDetailDto,
  ArApPartyAgingRowDto,
  ArApPartyType,
  ArApReconciliationReportDto,
  PaginatedResponse,
} from '../../types/arap';

interface ArApReportsViewProps {
  organizationId: string;
  currencySymbol: string;
  canManage?: boolean;
  customers?: Customer[];
  suppliers?: Supplier[];
}

type ReportSection = 'receivables' | 'payables' | 'msme' | 'credit-exposure' | 'statements' | 'reconciliation';

const todayIso = () => new Date().toISOString().slice(0, 10);

const formatInr = (val: number | undefined | null, symbol = '₹') => {
  const num = typeof val === 'number' && !Number.isNaN(val) ? val : 0;
  return `${symbol}${num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
};

export const ArApReportsView: React.FC<ArApReportsViewProps> = ({
  organizationId,
  currencySymbol,
  canManage = false,
  customers = [],
  suppliers = [],
}) => {
  const { t } = useTranslation();
  const { request, downloadFile } = useApi();

  const [section, setSection] = useState<ReportSection>('receivables');
  const [asOfDate, setAsOfDate] = useState<string>(todayIso());
  const [search, setSearch] = useState<string>('');
  const [overdueOnly, setOverdueOnly] = useState<boolean>(false);
  const [msmeOnly, setMsmeOnly] = useState<boolean>(false);
  const [agingBucket, setAgingBucket] = useState<ArApAgingBucket | ''>('');
  const [msmeFilter, setMsmeFilter] = useState<'ALL' | 'MSME_ONLY' | 'NON_MSME'>('ALL');
  const [alertThresholdDays, setAlertThresholdDays] = useState<number>(0);

  const [partyPage, setPartyPage] = useState<number>(0);
  const [docPage, setDocPage] = useState<number>(0);
  const [msmePage, setMsmePage] = useState<number>(0);
  const [exposurePage, setExposurePage] = useState<number>(0);
  const [exceededOnly, setExceededOnly] = useState<boolean>(false);
  const [reconPage, setReconPage] = useState<number>(0);
  const [discrepanciesOnly, setDiscrepanciesOnly] = useState<boolean>(false);
  const [stmtPartyType, setStmtPartyType] = useState<ArApPartyType>('CUSTOMER');
  const [stmtPartyId, setStmtPartyId] = useState<string>('');
  const [stmtFromDate, setStmtFromDate] = useState<string>('');
  const [stmtToDate, setStmtToDate] = useState<string>(todayIso());

  const [loading, setLoading] = useState<boolean>(false);
  const [exporting, setExporting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const [summary, setSummary] = useState<ArApAgingSummaryDto | null>(null);
  const [parties, setParties] = useState<PaginatedResponse<ArApPartyAgingRowDto> | null>(null);
  const [documents, setDocuments] = useState<PaginatedResponse<ArApOutstandingDocumentDto> | null>(null);
  const [msmeReport, setMsmeReport] = useState<ArApMsmeReportDto | null>(null);
  const [creditExposure, setCreditExposure] = useState<ArApCreditExposureReportDto | null>(null);
  const [statement, setStatement] = useState<ArApAccountStatementDto | null>(null);
  const [reconciliation, setReconciliation] = useState<ArApReconciliationReportDto | null>(null);

  const [selectedPartyDetail, setSelectedPartyDetail] = useState<ArApPartyAgingDetailDto | null>(null);
  const [detailPage, setDetailPage] = useState<number>(0);
  const [detailLoading, setDetailLoading] = useState<boolean>(false);

  const stmtPartyOptions = stmtPartyType === 'CUSTOMER' ? customers : suppliers;
  useEffect(() => {
    if (stmtPartyOptions.length > 0 && !stmtPartyOptions.some((p) => p.id === stmtPartyId)) {
      setStmtPartyId(stmtPartyOptions[0].id);
    } else if (stmtPartyOptions.length === 0) {
      setStmtPartyId('');
    }
  }, [stmtPartyType, stmtPartyOptions, stmtPartyId]);

  const loadData = useCallback(async () => {
    if (!organizationId) return;
    setLoading(true);
    setError(null);
    try {
      if (section === 'msme') {
        const params = new URLSearchParams({
          organizationId,
          asOfDate,
          msmeFilter,
          overdueOnly: String(overdueOnly),
          alertThresholdDays: String(Math.max(0, alertThresholdDays)),
          page: String(msmePage),
          size: '10',
        });
        if (search.trim()) params.set('search', search.trim());
        const res = await request('GET', `/api/accounting/ar-ap/reports/msme-suppliers?${params.toString()}`);
        setMsmeReport(res);
      } else if (section === 'credit-exposure') {
        const params = new URLSearchParams({
          organizationId,
          asOfDate,
          exceededOnly: String(exceededOnly),
          page: String(exposurePage),
          size: '10',
        });
        if (search.trim()) params.set('search', search.trim());
        const res = await request('GET', `/api/accounting/ar-ap/reports/credit-exposure?${params.toString()}`);
        setCreditExposure(res);
      } else if (section === 'statements') {
        if (!stmtPartyId) {
          setStatement(null);
        } else {
          const params = new URLSearchParams({
            organizationId,
            partyType: stmtPartyType,
            partyId: stmtPartyId,
            toDate: stmtToDate || asOfDate,
          });
          if (stmtFromDate) params.set('fromDate', stmtFromDate);
          const res = await request('GET', `/api/accounting/ar-ap/reports/statement?${params.toString()}`);
          setStatement(res);
        }
      } else if (section === 'reconciliation') {
        if (canManage) {
          const params = new URLSearchParams({
            organizationId,
            discrepanciesOnly: String(discrepanciesOnly),
            page: String(reconPage),
            size: '10',
          });
          const res = await request('GET', `/api/accounting/ar-ap/reports/reconciliation?${params.toString()}`);
          setReconciliation(res);
        }
      } else {
        const partyType: ArApPartyType = section === 'receivables' ? 'CUSTOMER' : 'SUPPLIER';
        const summaryPath =
          section === 'receivables'
            ? `/api/accounting/ar-ap/reports/receivables/summary?organizationId=${organizationId}&asOfDate=${asOfDate}`
            : `/api/accounting/ar-ap/reports/payables/summary?organizationId=${organizationId}&asOfDate=${asOfDate}`;

        const partyParams = new URLSearchParams({
          organizationId,
          asOfDate,
          overdueOnly: String(overdueOnly),
          page: String(partyPage),
          size: '10',
        });
        if (search.trim()) partyParams.set('search', search.trim());
        if (partyType === 'SUPPLIER') partyParams.set('msmeOnly', String(msmeOnly));

        const partyPath =
          section === 'receivables'
            ? `/api/accounting/ar-ap/reports/customers/aging?${partyParams.toString()}`
            : `/api/accounting/ar-ap/reports/suppliers/aging?${partyParams.toString()}`;

        const docParams = new URLSearchParams({
          organizationId,
          partyType,
          asOfDate,
          overdueOnly: String(overdueOnly),
          msmeOnly: String(partyType === 'SUPPLIER' && msmeOnly),
          page: String(docPage),
          size: '10',
        });
        if (search.trim()) docParams.set('search', search.trim());
        if (agingBucket) docParams.set('agingBucket', agingBucket);

        const [sumRes, partyRes, docRes] = await Promise.all([
          request('GET', summaryPath),
          request('GET', partyPath),
          request('GET', `/api/accounting/ar-ap/reports/outstanding-documents?${docParams.toString()}`),
        ]);
        setSummary(sumRes);
        setParties(partyRes);
        setDocuments(docRes);
      }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.arAp.loadError', 'Failed to load AR/AP aging report.'));
    } finally {
      setLoading(false);
    }
  }, [
    organizationId,
    section,
    asOfDate,
    search,
    overdueOnly,
    msmeOnly,
    agingBucket,
    msmeFilter,
    alertThresholdDays,
    partyPage,
    docPage,
    msmePage,
    exposurePage,
    exceededOnly,
    reconPage,
    discrepanciesOnly,
    stmtPartyType,
    stmtPartyId,
    stmtFromDate,
    stmtToDate,
    canManage,
    request,
    t,
  ]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleOpenPartyDetail = async (partyType: ArApPartyType, partyId: string, page = 0) => {
    setDetailLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({
        organizationId,
        partyType,
        partyId,
        asOfDate,
        page: String(page),
        size: '5',
      });
      const detail = await request('GET', `/api/accounting/ar-ap/reports/party-aging?${params.toString()}`);
      setSelectedPartyDetail(detail);
      setDetailPage(page);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.arAp.loadError', 'Failed to load party details.'));
    } finally {
      setDetailLoading(false);
    }
  };

  const handleExport = async (
    reportType: 'receivables-aging' | 'payables-aging' | 'outstanding-documents' | 'msme-suppliers' | 'party-statement',
    format: 'csv' | 'xlsx' | 'pdf'
  ) => {
    setExporting(true);
    setError(null);
    try {
      const params = new URLSearchParams({
        organizationId,
        format,
        asOfDate,
        overdueOnly: String(overdueOnly),
        msmeOnly: String(section === 'payables' && msmeOnly),
        msmeFilter,
        alertThresholdDays: String(Math.max(0, alertThresholdDays)),
      });
      if (reportType === 'party-statement') {
        params.set('partyType', stmtPartyType);
        params.set('partyId', stmtPartyId);
        if (stmtFromDate) params.set('fromDate', stmtFromDate);
        if (stmtToDate) params.set('toDate', stmtToDate);
      } else if (section !== 'msme') {
        params.set('partyType', section === 'receivables' ? 'CUSTOMER' : 'SUPPLIER');
      }
      if (search.trim()) params.set('search', search.trim());
      if (agingBucket) params.set('agingBucket', agingBucket);
      await downloadFile(
        `/api/accounting/ar-ap/reports/export/${reportType}?${params.toString()}`,
        `${reportType}-${asOfDate}.${format}`
      );
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.arAp.exportError', 'Failed to export AR/AP report.'));
    } finally {
      setExporting(false);
    }
  };

  const bucketLabel = (bucket: ArApAgingBucket) => {
    switch (bucket) {
      case 'CURRENT':
        return t('accounting.arAp.buckets.current', 'Current');
      case 'DAYS_1_30':
        return t('accounting.arAp.buckets.d1_30', '1–30 Days');
      case 'DAYS_31_60':
        return t('accounting.arAp.buckets.d31_60', '31–60 Days');
      case 'DAYS_61_90':
        return t('accounting.arAp.buckets.d61_90', '61–90 Days');
      case 'DAYS_OVER_90':
        return t('accounting.arAp.buckets.over90', '90+ Days');
    }
  };

  const totalOut = summary?.totalOutstanding || 0;
  const bucketShares = [
    { key: 'CURRENT' as ArApAgingBucket, label: bucketLabel('CURRENT'), amount: summary?.currentAmount || 0, color: '#10B981' },
    { key: 'DAYS_1_30' as ArApAgingBucket, label: bucketLabel('DAYS_1_30'), amount: summary?.days1To30Amount || 0, color: '#FF9933' },
    { key: 'DAYS_31_60' as ArApAgingBucket, label: bucketLabel('DAYS_31_60'), amount: summary?.days31To60Amount || 0, color: '#FF6600' },
    { key: 'DAYS_61_90' as ArApAgingBucket, label: bucketLabel('DAYS_61_90'), amount: summary?.days61To90Amount || 0, color: '#EA580C' },
    { key: 'DAYS_OVER_90' as ArApAgingBucket, label: bucketLabel('DAYS_OVER_90'), amount: summary?.daysOver90Amount || 0, color: '#DC2626' },
  ];

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '1.25rem' }}>
      {/* Header & Section Switcher */}
      <div style={{ display: 'flex', flexWrap: 'wrap', justifyContent: 'space-between', alignItems: 'center', gap: '1rem' }}>
        <div>
          <h2 style={{ margin: 0, fontSize: '1.35rem', color: '#111827' }}>
            {t('accounting.arAp.title', 'AR/AP Aging & Outstanding Reports')}
          </h2>
          <p style={{ margin: '0.25rem 0 0', fontSize: '0.875rem', color: '#6B7280' }}>
            {t('accounting.arAp.subtitle', 'Track customer receivables, supplier payables, overdue aging buckets, and informational MSME balances.')}
          </p>
        </div>

        <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
          <button
            type="button"
            onClick={() => { setSection('receivables'); setPartyPage(0); setDocPage(0); }}
            style={{
              padding: '0.5rem 1rem',
              borderRadius: '8px',
              border: '1px solid #FF6600',
              background: section === 'receivables' ? '#FF6600' : '#FFFFFF',
              color: section === 'receivables' ? '#FFFFFF' : '#FF6600',
              fontWeight: 600,
              cursor: 'pointer',
            }}
          >
            {t('accounting.arAp.tabs.receivables', 'Receivables Aging')}
          </button>
          <button
            type="button"
            onClick={() => { setSection('payables'); setPartyPage(0); setDocPage(0); }}
            style={{
              padding: '0.5rem 1rem',
              borderRadius: '8px',
              border: '1px solid #FF6600',
              background: section === 'payables' ? '#FF6600' : '#FFFFFF',
              color: section === 'payables' ? '#FFFFFF' : '#FF6600',
              fontWeight: 600,
              cursor: 'pointer',
            }}
          >
            {t('accounting.arAp.tabs.payables', 'Payables Aging')}
          </button>
          <button
            type="button"
            onClick={() => { setSection('msme'); setMsmePage(0); }}
            style={{
              padding: '0.5rem 1rem',
              borderRadius: '8px',
              border: '1px solid #FF6600',
              background: section === 'msme' ? '#FF6600' : '#FFFFFF',
              color: section === 'msme' ? '#FFFFFF' : '#FF6600',
              fontWeight: 600,
              cursor: 'pointer',
            }}
          >
            {t('accounting.arAp.tabs.msme', 'MSME Suppliers')}
          </button>
          <button
            type="button"
            onClick={() => { setSection('credit-exposure'); setExposurePage(0); }}
            style={{
              padding: '0.5rem 1rem',
              borderRadius: '8px',
              border: '1px solid #FF6600',
              background: section === 'credit-exposure' ? '#FF6600' : '#FFFFFF',
              color: section === 'credit-exposure' ? '#FFFFFF' : '#FF6600',
              fontWeight: 600,
              cursor: 'pointer',
            }}
          >
            {t('accounting.arAp.tabs.creditExposure', 'Credit Exposure')}
          </button>
          <button
            type="button"
            onClick={() => setSection('statements')}
            style={{
              padding: '0.5rem 1rem',
              borderRadius: '8px',
              border: '1px solid #FF6600',
              background: section === 'statements' ? '#FF6600' : '#FFFFFF',
              color: section === 'statements' ? '#FFFFFF' : '#FF6600',
              fontWeight: 600,
              cursor: 'pointer',
            }}
          >
            {t('accounting.arAp.tabs.statements', 'Account Statements')}
          </button>
          {canManage && (
            <button
              type="button"
              onClick={() => { setSection('reconciliation'); setReconPage(0); }}
              style={{
                padding: '0.5rem 1rem',
                borderRadius: '8px',
                border: '1px solid #FF6600',
                background: section === 'reconciliation' ? '#FF6600' : '#FFFFFF',
                color: section === 'reconciliation' ? '#FFFFFF' : '#FF6600',
                fontWeight: 600,
                cursor: 'pointer',
              }}
            >
              {t('accounting.arAp.tabs.reconciliation', 'Reconciliation')}
            </button>
          )}
        </div>
      </div>

      {/* Filters & Export Bar */}
      <div style={{
        display: 'flex',
        flexWrap: 'wrap',
        gap: '0.75rem',
        alignItems: 'flex-end',
        background: '#FFFFFF',
        border: '1px solid #E5E7EB',
        borderRadius: '10px',
        padding: '1rem',
      }}>
        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem' }}>
          <label htmlFor="arap-as-of-date" style={{ fontSize: '0.75rem', fontWeight: 600, color: '#374151' }}>
            {t('accounting.arAp.filters.asOfDate', 'As-Of Date')}
          </label>
          <input
            id="arap-as-of-date"
            type="date"
            value={asOfDate}
            onChange={(e) => { setAsOfDate(e.target.value || todayIso()); setPartyPage(0); setDocPage(0); setMsmePage(0); }}
            style={{ padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
          />
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem', flex: '1 1 200px' }}>
          <label htmlFor="arap-search" style={{ fontSize: '0.75rem', fontWeight: 600, color: '#374151' }}>
            {t('accounting.arAp.filters.search', 'Search Party or Document #')}
          </label>
          <input
            id="arap-search"
            type="text"
            value={search}
            placeholder={t('accounting.arAp.filters.searchPlaceholder', 'Name, code, or invoice/bill #...')}
            onChange={(e) => { setSearch(e.target.value); setPartyPage(0); setDocPage(0); setMsmePage(0); }}
            style={{ padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
          />
        </div>

        {section !== 'msme' && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem' }}>
            <label htmlFor="arap-bucket-filter" style={{ fontSize: '0.75rem', fontWeight: 600, color: '#374151' }}>
              {t('accounting.arAp.filters.bucket', 'Aging Bucket')}
            </label>
            <select
              id="arap-bucket-filter"
              value={agingBucket}
              onChange={(e) => { setAgingBucket(e.target.value as ArApAgingBucket | ''); setDocPage(0); }}
              style={{ padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
            >
              <option value="">{t('accounting.arAp.filters.allBuckets', 'All Buckets')}</option>
              <option value="CURRENT">{bucketLabel('CURRENT')}</option>
              <option value="DAYS_1_30">{bucketLabel('DAYS_1_30')}</option>
              <option value="DAYS_31_60">{bucketLabel('DAYS_31_60')}</option>
              <option value="DAYS_61_90">{bucketLabel('DAYS_61_90')}</option>
              <option value="DAYS_OVER_90">{bucketLabel('DAYS_OVER_90')}</option>
            </select>
          </div>
        )}

        {section === 'msme' && (
          <>
            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem' }}>
              <label htmlFor="arap-msme-filter" style={{ fontSize: '0.75rem', fontWeight: 600, color: '#374151' }}>
                {t('accounting.arAp.filters.msmeClassification', 'MSME Classification')}
              </label>
              <select
                id="arap-msme-filter"
                value={msmeFilter}
                onChange={(e) => { setMsmeFilter(e.target.value as 'ALL' | 'MSME_ONLY' | 'NON_MSME'); setMsmePage(0); }}
                style={{ padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
              >
                <option value="ALL">{t('accounting.arAp.filters.allSuppliers', 'All Suppliers')}</option>
                <option value="MSME_ONLY">{t('accounting.arAp.filters.msmeOnly', 'MSME Only')}</option>
                <option value="NON_MSME">{t('accounting.arAp.filters.nonMsme', 'Non-MSME')}</option>
              </select>
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem' }}>
              <label htmlFor="arap-threshold" style={{ fontSize: '0.75rem', fontWeight: 600, color: '#374151' }}>
                {t('accounting.arAp.filters.alertThreshold', 'Alert Threshold (Days)')}
              </label>
              <input
                id="arap-threshold"
                type="number"
                min={0}
                value={alertThresholdDays}
                onChange={(e) => { setAlertThresholdDays(Math.max(0, Number(e.target.value) || 0)); setMsmePage(0); }}
                style={{ width: '100px', padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
              />
            </div>
          </>
        )}

        <label style={{ display: 'flex', alignItems: 'center', gap: '0.4rem', fontSize: '0.85rem', color: '#374151', paddingBottom: '0.35rem', cursor: 'pointer' }}>
          <input
            type="checkbox"
            checked={overdueOnly}
            onChange={(e) => { setOverdueOnly(e.target.checked); setPartyPage(0); setDocPage(0); setMsmePage(0); }}
          />
          {t('accounting.arAp.filters.overdueOnly', 'Overdue Only')}
        </label>

        {section === 'payables' && (
          <label style={{ display: 'flex', alignItems: 'center', gap: '0.4rem', fontSize: '0.85rem', color: '#374151', paddingBottom: '0.35rem', cursor: 'pointer' }}>
            <input
              type="checkbox"
              checked={msmeOnly}
              onChange={(e) => { setMsmeOnly(e.target.checked); setPartyPage(0); setDocPage(0); }}
            />
            {t('accounting.arAp.filters.msmeOnly', 'MSME Only')}
          </label>
        )}

        <div style={{ display: 'flex', gap: '0.4rem', marginLeft: 'auto' }}>
          {(['csv', 'xlsx', 'pdf'] as const).map((fmt) => {
            const reportKey =
              section === 'receivables'
                ? 'receivables-aging'
                : section === 'payables'
                ? 'payables-aging'
                : 'msme-suppliers';
            return (
              <button
                key={fmt}
                type="button"
                disabled={exporting}
                onClick={() => handleExport(reportKey, fmt)}
                style={{
                  padding: '0.45rem 0.75rem',
                  borderRadius: '6px',
                  border: '1px solid #D1D5DB',
                  background: '#FFF7ED',
                  color: '#C2410C',
                  fontWeight: 600,
                  fontSize: '0.8rem',
                  cursor: 'pointer',
                }}
              >
                {t(`accounting.arAp.export.${fmt}`, fmt.toUpperCase())}
              </button>
            );
          })}
        </div>
      </div>

      {error && (
        <div role="alert" style={{ padding: '0.75rem 1rem', borderRadius: '8px', background: '#FEF2F2', border: '1px solid #FECACA', color: '#B91C1C' }}>
          {error}
        </div>
      )}

      {loading && (
        <div style={{ padding: '1rem', textAlign: 'center', color: '#6B7280' }}>
          {t('accounting.arAp.loading', 'Loading AR/AP aging data...')}
        </div>
      )}

      {/* Receivables & Payables Views */}
      {!loading && (section === 'receivables' || section === 'payables') && summary && (
        <>
          {/* Summary KPI Cards */}
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(190px, 1fr))', gap: '0.85rem' }}>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderTop: '3px solid #FF6600', borderRadius: '10px', padding: '0.9rem' }}>
              <div style={{ fontSize: '0.78rem', color: '#6B7280', fontWeight: 600 }}>
                {section === 'receivables'
                  ? t('accounting.arAp.kpi.totalReceivables', 'Total Outstanding Receivables')
                  : t('accounting.arAp.kpi.totalPayables', 'Total Outstanding Payables')}
              </div>
              <div style={{ fontSize: '1.35rem', fontWeight: 700, color: '#111827', marginTop: '0.25rem' }}>
                {formatInr(summary.totalOutstanding, currencySymbol)}
              </div>
            </div>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderTop: '3px solid #DC2626', borderRadius: '10px', padding: '0.9rem' }}>
              <div style={{ fontSize: '0.78rem', color: '#6B7280', fontWeight: 600 }}>
                {t('accounting.arAp.kpi.totalOverdue', 'Total Overdue')}
              </div>
              <div style={{ fontSize: '1.35rem', fontWeight: 700, color: '#DC2626', marginTop: '0.25rem' }}>
                {formatInr(summary.totalOverdue, currencySymbol)}
              </div>
            </div>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '0.9rem' }}>
              <div style={{ fontSize: '0.78rem', color: '#6B7280', fontWeight: 600 }}>
                {t('accounting.arAp.kpi.openDocuments', 'Open Documents')}
              </div>
              <div style={{ fontSize: '1.35rem', fontWeight: 700, color: '#111827', marginTop: '0.25rem' }}>
                {summary.openDocumentCount} ({summary.overdueDocumentCount} {t('accounting.arAp.status.overdue', 'Overdue')})
              </div>
            </div>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '0.9rem' }}>
              <div style={{ fontSize: '0.78rem', color: '#6B7280', fontWeight: 600 }}>
                {section === 'receivables'
                  ? t('accounting.arAp.kpi.customersCount', 'Customers with Balance')
                  : t('accounting.arAp.kpi.suppliersCount', 'Suppliers with Balance')}
              </div>
              <div style={{ fontSize: '1.35rem', fontWeight: 700, color: '#111827', marginTop: '0.25rem' }}>
                {summary.partyCount}
              </div>
            </div>
          </div>

          {/* Aging Bucket Visualization */}
          <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1rem' }}>
            <div style={{ fontSize: '0.9rem', fontWeight: 600, color: '#111827', marginBottom: '0.6rem' }}>
              {t('accounting.arAp.bucketBreakdownTitle', 'Aging Bucket Breakdown')}
            </div>
            <div style={{ display: 'flex', height: '14px', borderRadius: '999px', overflow: 'hidden', background: '#F3F4F6', marginBottom: '0.75rem' }}>
              {bucketShares.map((b) => {
                const pct = totalOut > 0 ? (b.amount / totalOut) * 100 : 0;
                return pct > 0 ? (
                  <div key={b.key} title={`${b.label}: ${formatInr(b.amount, currencySymbol)}`} style={{ width: `${pct}%`, background: b.color }} />
                ) : null;
              })}
            </div>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(140px, 1fr))', gap: '0.6rem' }}>
              {bucketShares.map((b) => (
                <div key={b.key} style={{ background: '#F9FAFB', border: '1px solid #E5E7EB', borderRadius: '8px', padding: '0.55rem 0.7rem' }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '0.35rem', fontSize: '0.75rem', color: '#4B5563' }}>
                    <span style={{ width: '8px', height: '8px', borderRadius: '50%', background: b.color, display: 'inline-block' }} />
                    {b.label}
                  </div>
                  <div style={{ fontWeight: 700, color: '#111827', fontSize: '0.95rem', marginTop: '0.15rem' }}>
                    {formatInr(b.amount, currencySymbol)}
                  </div>
                </div>
              ))}
            </div>
          </div>

          {/* Party-Wise Summary Table */}
          <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1rem', overflowX: 'auto' }}>
            <h3 style={{ margin: '0 0 0.75rem', fontSize: '1rem', color: '#111827' }}>
              {section === 'receivables'
                ? t('accounting.arAp.partyTable.customerTitle', 'Customer-Wise Outstanding Summary')
                : t('accounting.arAp.partyTable.supplierTitle', 'Supplier-Wise Outstanding Summary')}
            </h3>
            {!parties || parties.content.length === 0 ? (
              <div style={{ padding: '1.25rem', textAlign: 'center', color: '#6B7280' }}>
                {t('accounting.arAp.emptyParties', 'No open party balances match the selected filters.')}
              </div>
            ) : (
              <>
                <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.85rem' }}>
                  <thead>
                    <tr style={{ borderBottom: '2px solid #E5E7EB', textAlign: 'left', color: '#374151' }}>
                      <th style={{ padding: '0.5rem' }}>{t('accounting.arAp.cols.party', 'Party')}</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.arAp.cols.outstanding', 'Outstanding')}</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.arAp.cols.overdue', 'Overdue')}</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>{bucketLabel('CURRENT')}</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>{bucketLabel('DAYS_1_30')}</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>{bucketLabel('DAYS_31_60')}</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>{bucketLabel('DAYS_61_90')}</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>{bucketLabel('DAYS_OVER_90')}</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.arAp.cols.maxDays', 'Max Days')}</th>
                      <th style={{ padding: '0.5rem' }}>{t('accounting.arAp.cols.actions', 'Details')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {parties.content.map((p) => (
                      <tr key={p.partyId} style={{ borderBottom: '1px solid #F3F4F6' }}>
                        <td style={{ padding: '0.5rem' }}>
                          <div style={{ fontWeight: 600, color: '#111827' }}>{p.partyName}</div>
                          <div style={{ fontSize: '0.75rem', color: '#6B7280' }}>
                            {p.partyCode}
                            {p.isMsme && (
                              <span style={{ marginLeft: '0.4rem', padding: '0.1rem 0.4rem', borderRadius: '999px', background: '#FFF7ED', color: '#C2410C', fontWeight: 600 }}>
                                MSME
                              </span>
                            )}
                          </div>
                        </td>
                        <td style={{ padding: '0.5rem', textAlign: 'right', fontWeight: 600 }}>{formatInr(p.totalOutstanding, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right', color: p.totalOverdue > 0 ? '#DC2626' : '#374151' }}>{formatInr(p.totalOverdue, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right' }}>{formatInr(p.currentAmount, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right' }}>{formatInr(p.days1To30Amount, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right' }}>{formatInr(p.days31To60Amount, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right' }}>{formatInr(p.days61To90Amount, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right' }}>{formatInr(p.daysOver90Amount, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right' }}>{p.maxDaysOverdue}</td>
                        <td style={{ padding: '0.5rem' }}>
                          <button
                            type="button"
                            onClick={() => handleOpenPartyDetail(p.partyType, p.partyId)}
                            style={{ padding: '0.3rem 0.6rem', borderRadius: '6px', border: '1px solid #FF6600', background: '#FFFFFF', color: '#FF6600', cursor: 'pointer', fontSize: '0.78rem', fontWeight: 600 }}
                          >
                            {t('accounting.arAp.actions.viewDetails', 'View Details')}
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '0.75rem', fontSize: '0.8rem', color: '#6B7280' }}>
                  <span>{t('accounting.arAp.pagination.showing', 'Page')} {parties.page + 1} / {Math.max(1, parties.totalPages)}</span>
                  <div style={{ display: 'flex', gap: '0.4rem' }}>
                    <button type="button" disabled={parties.page <= 0} onClick={() => setPartyPage((v) => Math.max(0, v - 1))}>
                      {t('accounting.arAp.pagination.prev', 'Previous')}
                    </button>
                    <button type="button" disabled={parties.last} onClick={() => setPartyPage((v) => v + 1)}>
                      {t('accounting.arAp.pagination.next', 'Next')}
                    </button>
                  </div>
                </div>
              </>
            )}
          </div>

          {/* Document-Level Outstanding Table */}
          <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1rem', overflowX: 'auto' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem' }}>
              <h3 style={{ margin: 0, fontSize: '1rem', color: '#111827' }}>
                {section === 'receivables'
                  ? t('accounting.arAp.docTable.receivablesTitle', 'Outstanding Invoices & Debit Notes')
                  : t('accounting.arAp.docTable.payablesTitle', 'Outstanding Bills & Debit Notes')}
              </h3>
              <button
                type="button"
                disabled={exporting}
                onClick={() => handleExport('outstanding-documents', 'csv')}
                style={{ padding: '0.35rem 0.7rem', borderRadius: '6px', border: '1px solid #D1D5DB', background: '#FFF7ED', color: '#C2410C', fontSize: '0.78rem', fontWeight: 600, cursor: 'pointer' }}
              >
                {t('accounting.arAp.export.documentsCsv', 'Export Documents CSV')}
              </button>
            </div>
            {!documents || documents.content.length === 0 ? (
              <div style={{ padding: '1.25rem', textAlign: 'center', color: '#6B7280' }}>
                {t('accounting.arAp.emptyDocs', 'No outstanding documents match the selected filters.')}
              </div>
            ) : (
              <>
                <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.84rem' }}>
                  <thead>
                    <tr style={{ borderBottom: '2px solid #E5E7EB', textAlign: 'left', color: '#374151' }}>
                      <th style={{ padding: '0.5rem' }}>{t('accounting.arAp.cols.docNumber', 'Document #')}</th>
                      <th style={{ padding: '0.5rem' }}>{t('accounting.arAp.cols.party', 'Party')}</th>
                      <th style={{ padding: '0.5rem' }}>{t('accounting.arAp.cols.dueDate', 'Due Date')}</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.arAp.cols.original', 'Original')}</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.arAp.cols.allocated', 'Allocated')}</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.arAp.cols.outstanding', 'Outstanding')}</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.arAp.cols.daysOverdue', 'Days Overdue')}</th>
                      <th style={{ padding: '0.5rem' }}>{t('accounting.arAp.cols.bucket', 'Bucket')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {documents.content.map((d) => (
                      <tr key={d.documentId} style={{ borderBottom: '1px solid #F3F4F6' }}>
                        <td style={{ padding: '0.5rem' }}>
                          <div style={{ fontWeight: 600 }}>{d.documentNumber}</div>
                          <div style={{ fontSize: '0.74rem', color: '#6B7280' }}>
                            {d.documentType}
                            {d.reverseCharge && ' • RCM'}
                          </div>
                        </td>
                        <td style={{ padding: '0.5rem' }}>{d.partyName}</td>
                        <td style={{ padding: '0.5rem' }}>
                          {d.effectiveDueDate}
                          {d.dueDateFallbackUsed && (
                            <span style={{ marginLeft: '0.35rem', fontSize: '0.72rem', color: '#9CA3AF' }}>
                              ({t('accounting.arAp.docDateFallback', 'doc date')})
                            </span>
                          )}
                        </td>
                        <td style={{ padding: '0.5rem', textAlign: 'right' }}>{formatInr(d.originalPartyAmount, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right' }}>{formatInr(d.allocatedAmount, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right', fontWeight: 600 }}>{formatInr(d.outstandingAmount, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right', color: d.daysOverdue > 0 ? '#DC2626' : '#374151' }}>{d.daysOverdue}</td>
                        <td style={{ padding: '0.5rem' }}>{bucketLabel(d.agingBucket)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '0.75rem', fontSize: '0.8rem', color: '#6B7280' }}>
                  <span>{t('accounting.arAp.pagination.showing', 'Page')} {documents.page + 1} / {Math.max(1, documents.totalPages)}</span>
                  <div style={{ display: 'flex', gap: '0.4rem' }}>
                    <button type="button" disabled={documents.page <= 0} onClick={() => setDocPage((v) => Math.max(0, v - 1))}>
                      {t('accounting.arAp.pagination.prev', 'Previous')}
                    </button>
                    <button type="button" disabled={documents.last} onClick={() => setDocPage((v) => v + 1)}>
                      {t('accounting.arAp.pagination.next', 'Next')}
                    </button>
                  </div>
                </div>
              </>
            )}
          </div>
        </>
      )}

      {/* MSME Supplier Tracking View */}
      {!loading && section === 'msme' && msmeReport && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
          <div style={{ padding: '0.9rem 1rem', borderRadius: '8px', background: '#FFFBEB', border: '1px solid #FDE68A', color: '#92400E', fontSize: '0.85rem' }}>
            <strong>{t('accounting.arAp.msme.noticeTitle', 'Informational Notice:')}</strong>{' '}
            {t('accounting.arAp.msme.disclaimer', msmeReport.statutoryDisclaimer)}
          </div>

          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(190px, 1fr))', gap: '0.85rem' }}>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderTop: '3px solid #FF6600', borderRadius: '10px', padding: '0.9rem' }}>
              <div style={{ fontSize: '0.78rem', color: '#6B7280', fontWeight: 600 }}>{t('accounting.arAp.msme.totalSuppliers', 'MSME Suppliers Open')}</div>
              <div style={{ fontSize: '1.35rem', fontWeight: 700, marginTop: '0.25rem' }}>{msmeReport.totalMsmeSuppliers}</div>
            </div>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '0.9rem' }}>
              <div style={{ fontSize: '0.78rem', color: '#6B7280', fontWeight: 600 }}>{t('accounting.arAp.msme.totalOutstanding', 'MSME Outstanding')}</div>
              <div style={{ fontSize: '1.35rem', fontWeight: 700, marginTop: '0.25rem' }}>{formatInr(msmeReport.totalMsmeOutstanding, currencySymbol)}</div>
            </div>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderTop: '3px solid #DC2626', borderRadius: '10px', padding: '0.9rem' }}>
              <div style={{ fontSize: '0.78rem', color: '#6B7280', fontWeight: 600 }}>{t('accounting.arAp.msme.totalOverdue', 'MSME Accounting Overdue')}</div>
              <div style={{ fontSize: '1.35rem', fontWeight: 700, color: '#DC2626', marginTop: '0.25rem' }}>{formatInr(msmeReport.totalMsmeOverdue, currencySymbol)}</div>
            </div>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '0.9rem' }}>
              <div style={{ fontSize: '0.78rem', color: '#6B7280', fontWeight: 600 }}>{t('accounting.arAp.msme.alertsCount', 'Informational Alerts')}</div>
              <div style={{ fontSize: '1.35rem', fontWeight: 700, color: '#C2410C', marginTop: '0.25rem' }}>{msmeReport.msmeSuppliersExceedingThreshold}</div>
            </div>
          </div>

          <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1rem', overflowX: 'auto' }}>
            {!msmeReport.suppliers.content.length ? (
              <div style={{ padding: '1.25rem', textAlign: 'center', color: '#6B7280' }}>
                {t('accounting.arAp.emptyMsme', 'No suppliers match the MSME filter criteria.')}
              </div>
            ) : (
              <>
              <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.84rem' }}>
                <thead>
                  <tr style={{ borderBottom: '2px solid #E5E7EB', textAlign: 'left', color: '#374151' }}>
                    <th style={{ padding: '0.5rem' }}>{t('accounting.arAp.cols.party', 'Supplier')}</th>
                    <th style={{ padding: '0.5rem' }}>{t('accounting.arAp.msme.udyam', 'Udyam / Metadata')}</th>
                    <th style={{ padding: '0.5rem' }}>{t('accounting.arAp.msme.statutoryCol', 'Statutory Status')}</th>
                    <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.arAp.cols.outstanding', 'Outstanding')}</th>
                    <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.arAp.cols.overdue', 'Overdue')}</th>
                    <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.arAp.cols.maxDays', 'Max Days')}</th>
                    <th style={{ padding: '0.5rem' }}>{t('accounting.arAp.msme.alertCol', 'Alert')}</th>
                  </tr>
                </thead>
                <tbody>
                  {msmeReport.suppliers.content.map((s) => (
                    <tr key={s.supplierId} style={{ borderBottom: '1px solid #F3F4F6' }}>
                      <td style={{ padding: '0.5rem' }}>
                        <div style={{ fontWeight: 600 }}>{s.supplierName}</div>
                        <div style={{ fontSize: '0.75rem', color: '#6B7280' }}>{s.supplierCode}</div>
                      </td>
                      <td style={{ padding: '0.5rem' }}>
                        <div>{s.msmeUdyamNumber || t('accounting.arAp.msme.noUdyam', 'Not recorded')}</div>
                        <div style={{ fontSize: '0.74rem', color: '#6B7280' }}>{s.msmeMetadataStatus}</div>
                      </td>
                      <td style={{ padding: '0.5rem', fontSize: '0.78rem', color: '#4B5563' }}>
                        {t('accounting.arAp.msme.statutoryUnavailable', 'Statutory determination unavailable')}
                      </td>
                      <td style={{ padding: '0.5rem', textAlign: 'right', fontWeight: 600 }}>{formatInr(s.totalOutstanding, currencySymbol)}</td>
                      <td style={{ padding: '0.5rem', textAlign: 'right', color: s.totalOverdue > 0 ? '#DC2626' : '#374151' }}>{formatInr(s.totalOverdue, currencySymbol)}</td>
                      <td style={{ padding: '0.5rem', textAlign: 'right' }}>{s.maxDaysOverdue}</td>
                      <td style={{ padding: '0.5rem' }}>
                        {s.informationalAlert ? (
                          <span style={{ padding: '0.15rem 0.5rem', borderRadius: '999px', background: '#FEF3C7', color: '#92400E', fontWeight: 600, fontSize: '0.75rem' }}>
                            {t('accounting.arAp.msme.infoAlertBadge', 'Info Alert')}
                          </span>
                        ) : (
                          <span style={{ color: '#6B7280', fontSize: '0.75rem' }}>—</span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '0.75rem', fontSize: '0.8rem', color: '#6B7280' }}>
                <span>{t('accounting.arAp.pagination.showing', 'Page')} {msmeReport.suppliers.page + 1} / {Math.max(1, msmeReport.suppliers.totalPages)}</span>
                <div style={{ display: 'flex', gap: '0.4rem' }}>
                  <button type="button" disabled={msmeReport.suppliers.page <= 0} onClick={() => setMsmePage((v) => Math.max(0, v - 1))}>
                    {t('accounting.arAp.pagination.prev', 'Previous')}
                  </button>
                  <button type="button" disabled={msmeReport.suppliers.last} onClick={() => setMsmePage((v) => v + 1)}>
                    {t('accounting.arAp.pagination.next', 'Next')}
                  </button>
                </div>
              </div>
              </>
            )}
          </div>
        </div>
      )}

      {/* Credit Exposure View */}
      {!loading && section === 'credit-exposure' && creditExposure && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem' }}>
            <label style={{ display: 'flex', alignItems: 'center', gap: '0.4rem', fontSize: '0.85rem', cursor: 'pointer' }}>
              <input type="checkbox" checked={exceededOnly} onChange={(e) => { setExceededOnly(e.target.checked); setExposurePage(0); }} />
              {t('accounting.arAp.exposure.exceededOnly', 'Limit Exceeded Only')}
            </label>
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '0.85rem' }}>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderTop: '3px solid #FF6600', borderRadius: '10px', padding: '0.9rem' }}>
              <div style={{ fontSize: '0.78rem', color: '#6B7280', fontWeight: 600 }}>{t('accounting.arAp.exposure.totalLimit', 'Total Credit Limit')}</div>
              <div style={{ fontSize: '1.25rem', fontWeight: 700, marginTop: '0.2rem' }}>{formatInr(creditExposure.totalCreditLimit, currencySymbol)}</div>
            </div>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '0.9rem' }}>
              <div style={{ fontSize: '0.78rem', color: '#6B7280', fontWeight: 600 }}>{t('accounting.arAp.exposure.totalOpenAr', 'Open Receivables')}</div>
              <div style={{ fontSize: '1.25rem', fontWeight: 700, marginTop: '0.2rem' }}>{formatInr(creditExposure.totalOpenReceivables, currencySymbol)}</div>
            </div>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderTop: '3px solid #DC2626', borderRadius: '10px', padding: '0.9rem' }}>
              <div style={{ fontSize: '0.78rem', color: '#6B7280', fontWeight: 600 }}>{t('accounting.arAp.exposure.excessCount', 'Customers Exceeding Limit')}</div>
              <div style={{ fontSize: '1.25rem', fontWeight: 700, color: '#DC2626', marginTop: '0.2rem' }}>{creditExposure.customersExceedingLimit}</div>
            </div>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '0.9rem' }}>
              <div style={{ fontSize: '0.78rem', color: '#6B7280', fontWeight: 600 }}>{t('accounting.arAp.exposure.totalExcess', 'Total Excess Exposure')}</div>
              <div style={{ fontSize: '1.25rem', fontWeight: 700, color: '#DC2626', marginTop: '0.2rem' }}>{formatInr(creditExposure.totalExcessExposure, currencySymbol)}</div>
            </div>
          </div>

          <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1rem', overflowX: 'auto' }}>
            {creditExposure.customers.content.length === 0 ? (
              <div style={{ padding: '1.25rem', textAlign: 'center', color: '#6B7280' }}>
                {t('accounting.arAp.exposure.empty', 'No customers match the credit exposure criteria.')}
              </div>
            ) : (
              <>
                <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.84rem' }}>
                  <thead>
                    <tr style={{ borderBottom: '2px solid #E5E7EB', textAlign: 'left' }}>
                      <th style={{ padding: '0.5rem' }}>{t('accounting.arAp.cols.party', 'Customer')}</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.arAp.exposure.limitCol', 'Credit Limit')}</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.arAp.exposure.openArCol', 'Open AR')}</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.arAp.exposure.utilCol', 'Utilization %')}</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.arAp.exposure.availCol', 'Available / Excess')}</th>
                      <th style={{ padding: '0.5rem' }}>{t('accounting.arAp.detail.status', 'Status')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {creditExposure.customers.content.map((c) => (
                      <tr key={c.customerId} style={{ borderBottom: '1px solid #F3F4F6' }}>
                        <td style={{ padding: '0.5rem' }}>
                          <div style={{ fontWeight: 600 }}>{c.customerName}</div>
                          <div style={{ fontSize: '0.75rem', color: '#6B7280' }}>{c.customerCode}</div>
                        </td>
                        <td style={{ padding: '0.5rem', textAlign: 'right' }}>{c.creditLimit > 0 ? formatInr(c.creditLimit, currencySymbol) : t('accounting.arAp.exposure.noLimit', 'No Limit')}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right', fontWeight: 600 }}>{formatInr(c.openReceivables, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right' }}>{c.creditLimit > 0 ? `${c.utilizationPercent}%` : '—'}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right', color: c.excessExposure > 0 ? '#DC2626' : '#059669' }}>
                          {c.excessExposure > 0 ? `-${formatInr(c.excessExposure, currencySymbol)}` : formatInr(c.availableCredit, currencySymbol)}
                        </td>
                        <td style={{ padding: '0.5rem' }}>
                          <span style={{
                            padding: '0.15rem 0.5rem',
                            borderRadius: '999px',
                            fontSize: '0.74rem',
                            fontWeight: 600,
                            background: c.warningStatus === 'EXCEEDED' ? '#FEE2E2' : c.warningStatus === 'NEAR_LIMIT' ? '#FEF3C7' : '#F3F4F6',
                            color: c.warningStatus === 'EXCEEDED' ? '#B91C1C' : c.warningStatus === 'NEAR_LIMIT' ? '#92400E' : '#374151',
                          }}>
                            {c.warningStatus}
                          </span>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '0.75rem', fontSize: '0.8rem', color: '#6B7280' }}>
                  <span>{t('accounting.arAp.pagination.showing', 'Page')} {creditExposure.customers.page + 1} / {Math.max(1, creditExposure.customers.totalPages)}</span>
                  <div style={{ display: 'flex', gap: '0.4rem' }}>
                    <button type="button" disabled={creditExposure.customers.page <= 0} onClick={() => setExposurePage((v) => Math.max(0, v - 1))}>
                      {t('accounting.arAp.pagination.prev', 'Previous')}
                    </button>
                    <button type="button" disabled={creditExposure.customers.last} onClick={() => setExposurePage((v) => v + 1)}>
                      {t('accounting.arAp.pagination.next', 'Next')}
                    </button>
                  </div>
                </div>
              </>
            )}
          </div>
        </div>
      )}

      {/* Account Statements View */}
      {!loading && section === 'statements' && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
          <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1rem', display: 'flex', flexWrap: 'wrap', gap: '0.75rem', alignItems: 'flex-end' }}>
            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.2rem' }}>
              <label style={{ fontSize: '0.75rem', fontWeight: 600 }}>{t('accounting.arAp.statement.partyType', 'Party Type')}</label>
              <select value={stmtPartyType} onChange={(e) => setStmtPartyType(e.target.value as ArApPartyType)} style={{ padding: '0.45rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}>
                <option value="CUSTOMER">{t('accounting.arAp.settlement.customerMode', 'Customer')}</option>
                <option value="SUPPLIER">{t('accounting.arAp.settlement.supplierMode', 'Supplier')}</option>
              </select>
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.2rem', flex: '1 1 200px' }}>
              <label style={{ fontSize: '0.75rem', fontWeight: 600 }}>{t('accounting.arAp.cols.party', 'Party')}</label>
              <select value={stmtPartyId} onChange={(e) => setStmtPartyId(e.target.value)} style={{ padding: '0.45rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}>
                {stmtPartyOptions.map((p) => (
                  <option key={p.id} value={p.id}>{p.name}</option>
                ))}
              </select>
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.2rem' }}>
              <label style={{ fontSize: '0.75rem', fontWeight: 600 }}>{t('accounting.arAp.statement.fromDate', 'From Date')}</label>
              <input type="date" value={stmtFromDate} onChange={(e) => setStmtFromDate(e.target.value)} style={{ padding: '0.45rem', borderRadius: '6px', border: '1px solid #D1D5DB' }} />
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.2rem' }}>
              <label style={{ fontSize: '0.75rem', fontWeight: 600 }}>{t('accounting.arAp.statement.toDate', 'To Date')}</label>
              <input type="date" value={stmtToDate} onChange={(e) => setStmtToDate(e.target.value || todayIso())} style={{ padding: '0.45rem', borderRadius: '6px', border: '1px solid #D1D5DB' }} />
            </div>
            {stmtPartyId && (
              <div style={{ display: 'flex', gap: '0.4rem' }}>
                {(['csv', 'xlsx', 'pdf'] as const).map((fmt) => (
                  <button
                    key={fmt}
                    type="button"
                    disabled={exporting}
                    onClick={() => handleExport('party-statement', fmt)}
                    style={{ padding: '0.45rem 0.75rem', borderRadius: '6px', border: '1px solid #D1D5DB', background: '#FFF7ED', color: '#C2410C', fontWeight: 600, fontSize: '0.8rem', cursor: 'pointer' }}
                  >
                    {fmt.toUpperCase()}
                  </button>
                ))}
              </div>
            )}
          </div>

          {statement && (
            <>
              <div style={{ padding: '0.65rem 0.9rem', borderRadius: '8px', background: '#F9FAFB', border: '1px solid #E5E7EB', fontSize: '0.8rem', color: '#4B5563' }}>
                {statement.runningBalanceBasisNote}
              </div>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(165px, 1fr))', gap: '0.85rem' }}>
                <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '0.85rem' }}>
                  <div style={{ fontSize: '0.75rem', color: '#6B7280' }}>{t('accounting.arAp.statement.opening', 'Opening Balance')}</div>
                  <div style={{ fontSize: '1.15rem', fontWeight: 700 }}>{formatInr(statement.openingBalance, currencySymbol)}</div>
                </div>
                <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '0.85rem' }}>
                  <div style={{ fontSize: '0.75rem', color: '#6B7280' }}>{t('accounting.arAp.statement.closing', 'Closing Balance')}</div>
                  <div style={{ fontSize: '1.15rem', fontWeight: 700, color: '#FF6600' }}>{formatInr(statement.closingBalance, currencySymbol)}</div>
                </div>
                <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '0.85rem' }}>
                  <div style={{ fontSize: '0.75rem', color: '#6B7280' }}>{t('accounting.arAp.settlement.unallocatedAdvances', 'Unallocated Advances')}</div>
                  <div style={{ fontSize: '1.15rem', fontWeight: 700, color: '#059669' }}>{formatInr(statement.unallocatedAdvances, currencySymbol)}</div>
                </div>
                <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '0.85rem' }}>
                  <div style={{ fontSize: '0.75rem', color: '#6B7280' }}>{t('accounting.arAp.settlement.availableCn', 'Available Credit Notes')}</div>
                  <div style={{ fontSize: '1.15rem', fontWeight: 700 }}>{formatInr(statement.availableCreditNotes, currencySymbol)}</div>
                </div>
              </div>

              <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1rem', overflowX: 'auto' }}>
                {statement.lines.length === 0 ? (
                  <div style={{ color: '#6B7280', textAlign: 'center', padding: '1rem' }}>{t('accounting.arAp.statement.empty', 'No posted transactions in this date range.')}</div>
                ) : (
                  <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.84rem' }}>
                    <thead>
                      <tr style={{ borderBottom: '2px solid #E5E7EB', textAlign: 'left' }}>
                        <th style={{ padding: '0.45rem' }}>{t('accounting.arAp.detail.date', 'Date')}</th>
                        <th style={{ padding: '0.45rem' }}>{t('accounting.arAp.settlement.refCol', 'Reference')}</th>
                        <th style={{ padding: '0.45rem' }}>{t('accounting.arAp.statement.typeCol', 'Type')}</th>
                        <th style={{ padding: '0.45rem', textAlign: 'right' }}>{t('accounting.arAp.statement.debitCol', 'Debit')}</th>
                        <th style={{ padding: '0.45rem', textAlign: 'right' }}>{t('accounting.arAp.statement.creditCol', 'Credit')}</th>
                        <th style={{ padding: '0.45rem', textAlign: 'right' }}>{t('accounting.arAp.statement.runningCol', 'Running Balance')}</th>
                      </tr>
                    </thead>
                    <tbody>
                      {statement.lines.map((l) => (
                        <tr key={l.referenceId} style={{ borderBottom: '1px solid #F3F4F6' }}>
                          <td style={{ padding: '0.45rem' }}>{l.transactionDate}</td>
                          <td style={{ padding: '0.45rem', fontWeight: 600 }}>{l.referenceNumber}</td>
                          <td style={{ padding: '0.45rem' }}>{l.entryType}</td>
                          <td style={{ padding: '0.45rem', textAlign: 'right' }}>{formatInr(l.debitAmount, currencySymbol)}</td>
                          <td style={{ padding: '0.45rem', textAlign: 'right' }}>{formatInr(l.creditAmount, currencySymbol)}</td>
                          <td style={{ padding: '0.45rem', textAlign: 'right', fontWeight: 600 }}>{formatInr(l.runningBalance, currencySymbol)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                )}
              </div>
            </>
          )}
        </div>
      )}

      {/* Read-Only Reconciliation Diagnostics View */}
      {!loading && section === 'reconciliation' && canManage && reconciliation && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem' }}>
            <div style={{ fontSize: '0.85rem', color: '#4B5563' }}>
              {t('accounting.arAp.recon.readOnlyNote', 'Read-only diagnostic: compares cached settlement totals against authoritative active allocation sums without modifying data.')}
            </div>
            <label style={{ display: 'flex', alignItems: 'center', gap: '0.4rem', fontSize: '0.85rem', cursor: 'pointer' }}>
              <input type="checkbox" checked={discrepanciesOnly} onChange={(e) => { setDiscrepanciesOnly(e.target.checked); setReconPage(0); }} />
              {t('accounting.arAp.recon.discrepanciesOnly', 'Discrepancies Only')}
            </label>
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '0.85rem' }}>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '0.9rem' }}>
              <div style={{ fontSize: '0.78rem', color: '#6B7280', fontWeight: 600 }}>{t('accounting.arAp.recon.totalChecked', 'Checks Run')}</div>
              <div style={{ fontSize: '1.3rem', fontWeight: 700 }}>{reconciliation.totalItemsChecked}</div>
            </div>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderTop: '3px solid #10B981', borderRadius: '10px', padding: '0.9rem' }}>
              <div style={{ fontSize: '0.78rem', color: '#6B7280', fontWeight: 600 }}>{t('accounting.arAp.recon.matched', 'Matched')}</div>
              <div style={{ fontSize: '1.3rem', fontWeight: 700, color: '#059669' }}>{reconciliation.matchedCount}</div>
            </div>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderTop: '3px solid #DC2626', borderRadius: '10px', padding: '0.9rem' }}>
              <div style={{ fontSize: '0.78rem', color: '#6B7280', fontWeight: 600 }}>{t('accounting.arAp.recon.discrepancies', 'Discrepancies')}</div>
              <div style={{ fontSize: '1.3rem', fontWeight: 700, color: reconciliation.discrepancyCount > 0 ? '#DC2626' : '#059669' }}>{reconciliation.discrepancyCount}</div>
            </div>
          </div>

          <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1rem', overflowX: 'auto' }}>
            {reconciliation.items.content.length === 0 ? (
              <div style={{ padding: '1.25rem', textAlign: 'center', color: '#6B7280' }}>
                {t('accounting.arAp.recon.empty', 'No reconciliation items found.')}
              </div>
            ) : (
              <>
                <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.82rem' }}>
                  <thead>
                    <tr style={{ borderBottom: '2px solid #E5E7EB', textAlign: 'left' }}>
                      <th style={{ padding: '0.45rem' }}>{t('accounting.arAp.recon.entityCol', 'Entity / Field')}</th>
                      <th style={{ padding: '0.45rem' }}>{t('accounting.arAp.settlement.refCol', 'Reference')}</th>
                      <th style={{ padding: '0.45rem', textAlign: 'right' }}>{t('accounting.arAp.recon.expectedCol', 'Expected')}</th>
                      <th style={{ padding: '0.45rem', textAlign: 'right' }}>{t('accounting.arAp.recon.storedCol', 'Stored')}</th>
                      <th style={{ padding: '0.45rem', textAlign: 'right' }}>{t('accounting.arAp.recon.diffCol', 'Difference')}</th>
                      <th style={{ padding: '0.45rem' }}>{t('accounting.arAp.detail.status', 'Status')}</th>
                      <th style={{ padding: '0.45rem' }}>{t('accounting.arAp.recon.diagCol', 'Diagnostic')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {reconciliation.items.content.map((item, idx) => (
                      <tr key={`${item.entityId}-${item.fieldName}-${idx}`} style={{ borderBottom: '1px solid #F3F4F6' }}>
                        <td style={{ padding: '0.45rem' }}>{item.entityType} ({item.fieldName})</td>
                        <td style={{ padding: '0.45rem', fontWeight: 600 }}>{item.referenceNumber}</td>
                        <td style={{ padding: '0.45rem', textAlign: 'right' }}>{formatInr(item.expectedAmount, currencySymbol)}</td>
                        <td style={{ padding: '0.45rem', textAlign: 'right' }}>{formatInr(item.storedAmount, currencySymbol)}</td>
                        <td style={{ padding: '0.45rem', textAlign: 'right', color: item.difference !== 0 ? '#DC2626' : '#374151' }}>{formatInr(item.difference, currencySymbol)}</td>
                        <td style={{ padding: '0.45rem' }}>
                          <span style={{
                            padding: '0.12rem 0.45rem',
                            borderRadius: '999px',
                            fontSize: '0.73rem',
                            fontWeight: 600,
                            background: item.status === 'MATCHED' ? '#ECFDF5' : '#FEE2E2',
                            color: item.status === 'MATCHED' ? '#065F46' : '#B91C1C',
                          }}>
                            {item.status}
                          </span>
                        </td>
                        <td style={{ padding: '0.45rem', color: '#4B5563' }}>{item.diagnosticExplanation}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '0.75rem', fontSize: '0.8rem', color: '#6B7280' }}>
                  <span>{t('accounting.arAp.pagination.showing', 'Page')} {reconciliation.items.page + 1} / {Math.max(1, reconciliation.items.totalPages)}</span>
                  <div style={{ display: 'flex', gap: '0.4rem' }}>
                    <button type="button" disabled={reconciliation.items.page <= 0} onClick={() => setReconPage((v) => Math.max(0, v - 1))}>
                      {t('accounting.arAp.pagination.prev', 'Previous')}
                    </button>
                    <button type="button" disabled={reconciliation.items.last} onClick={() => setReconPage((v) => v + 1)}>
                      {t('accounting.arAp.pagination.next', 'Next')}
                    </button>
                  </div>
                </div>
              </>
            )}
          </div>
        </div>
      )}

      {/* Party Detail Modal */}
      {(detailLoading || selectedPartyDetail) && (
        <div
          role="dialog"
          aria-modal="true"
          style={{
            position: 'fixed',
            inset: 0,
            background: 'rgba(17, 24, 39, 0.45)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            padding: '1rem',
            zIndex: 50,
          }}
        >
          <div style={{ background: '#FFFFFF', borderRadius: '12px', maxWidth: '780px', width: '100%', maxHeight: '85vh', overflowY: 'auto', padding: '1.25rem' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem' }}>
              <h3 style={{ margin: 0 }}>
                {selectedPartyDetail ? `${selectedPartyDetail.partyName} (${selectedPartyDetail.partyCode})` : t('accounting.arAp.loading', 'Loading...')}
              </h3>
              <button type="button" onClick={() => setSelectedPartyDetail(null)} style={{ padding: '0.3rem 0.7rem', borderRadius: '6px', border: '1px solid #D1D5DB', cursor: 'pointer' }}>
                {t('accounting.arAp.actions.close', 'Close')}
              </button>
            </div>
            {selectedPartyDetail && (
              <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem', fontSize: '0.85rem' }}>
                <div>
                  <strong>{t('accounting.arAp.cols.outstanding', 'Outstanding')}:</strong> {formatInr(selectedPartyDetail.summary.totalOutstanding, currencySymbol)} |{' '}
                  <strong>{t('accounting.arAp.cols.overdue', 'Overdue')}:</strong> {formatInr(selectedPartyDetail.summary.totalOverdue, currencySymbol)}
                </div>
                <div>
                  <h4 style={{ margin: '0 0 0.4rem' }}>{t('accounting.arAp.detail.openDocs', 'Open Documents')}</h4>
                  {selectedPartyDetail.openDocuments.content.length === 0 ? (
                    <div style={{ color: '#6B7280' }}>{t('accounting.arAp.emptyDocs', 'No outstanding documents.')}</div>
                  ) : (
                    <>
                      <table style={{ width: '100%', borderCollapse: 'collapse', marginBottom: '0.5rem' }}>
                        <thead>
                          <tr style={{ borderBottom: '1px solid #E5E7EB', textAlign: 'left' }}>
                            <th style={{ padding: '0.35rem' }}>{t('accounting.arAp.cols.docNumber', 'Document #')}</th>
                            <th style={{ padding: '0.35rem' }}>{t('accounting.arAp.cols.dueDate', 'Due Date')}</th>
                            <th style={{ padding: '0.35rem', textAlign: 'right' }}>{t('accounting.arAp.cols.outstanding', 'Outstanding')}</th>
                            <th style={{ padding: '0.35rem', textAlign: 'right' }}>{t('accounting.arAp.cols.daysOverdue', 'Days Overdue')}</th>
                          </tr>
                        </thead>
                        <tbody>
                          {selectedPartyDetail.openDocuments.content.map((d) => (
                            <tr key={d.documentId} style={{ borderBottom: '1px solid #F3F4F6' }}>
                              <td style={{ padding: '0.35rem', fontWeight: 600 }}>{d.documentNumber}</td>
                              <td style={{ padding: '0.35rem' }}>{d.effectiveDueDate}</td>
                              <td style={{ padding: '0.35rem', textAlign: 'right' }}>{formatInr(d.outstandingAmount, currencySymbol)}</td>
                              <td style={{ padding: '0.35rem', textAlign: 'right' }}>{d.daysOverdue}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: '0.78rem', color: '#6B7280' }}>
                        <span>{t('accounting.arAp.pagination.showing', 'Page')} {detailPage + 1} / {Math.max(1, selectedPartyDetail.openDocuments.totalPages)}</span>
                        <div style={{ display: 'flex', gap: '0.4rem' }}>
                          <button type="button" disabled={detailPage <= 0} onClick={() => handleOpenPartyDetail(selectedPartyDetail.partyType, selectedPartyDetail.partyId, detailPage - 1)}>
                            {t('accounting.arAp.pagination.prev', 'Previous')}
                          </button>
                          <button type="button" disabled={selectedPartyDetail.openDocuments.last} onClick={() => handleOpenPartyDetail(selectedPartyDetail.partyType, selectedPartyDetail.partyId, detailPage + 1)}>
                            {t('accounting.arAp.pagination.next', 'Next')}
                          </button>
                        </div>
                      </div>
                    </>
                  )}
                </div>
                <div>
                  <h4 style={{ margin: '0 0 0.4rem' }}>{t('accounting.arAp.detail.history', 'Settlement Allocation History')}</h4>
                  {selectedPartyDetail.settlementHistory.content.length === 0 ? (
                    <div style={{ color: '#6B7280' }}>{t('accounting.arAp.detail.noHistory', 'No allocation history recorded.')}</div>
                  ) : (
                    <table style={{ width: '100%', borderCollapse: 'collapse' }}>
                      <thead>
                        <tr style={{ borderBottom: '1px solid #E5E7EB', textAlign: 'left' }}>
                          <th style={{ padding: '0.35rem' }}>{t('accounting.arAp.detail.date', 'Date')}</th>
                          <th style={{ padding: '0.35rem' }}>{t('accounting.arAp.detail.source', 'Source')}</th>
                          <th style={{ padding: '0.35rem', textAlign: 'right' }}>{t('accounting.arAp.detail.amount', 'Amount')}</th>
                          <th style={{ padding: '0.35rem' }}>{t('accounting.arAp.detail.status', 'Status')}</th>
                        </tr>
                      </thead>
                      <tbody>
                        {selectedPartyDetail.settlementHistory.content.map((a) => (
                          <tr key={a.id} style={{ borderBottom: '1px solid #F3F4F6' }}>
                            <td style={{ padding: '0.35rem' }}>{a.allocationDate}</td>
                            <td style={{ padding: '0.35rem' }}>{a.sourceType}</td>
                            <td style={{ padding: '0.35rem', textAlign: 'right' }}>{formatInr(a.allocatedAmount, currencySymbol)}</td>
                            <td style={{ padding: '0.35rem' }}>{a.status}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  )}
                </div>
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
};
