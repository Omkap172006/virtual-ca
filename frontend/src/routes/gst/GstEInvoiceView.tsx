import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useEInvoiceApi } from '../../hooks/useEInvoiceApi';
import {
  GstComplianceConfigResponse,
  GstDocumentResponse,
  GstDocumentType,
  GstEInvoiceAttemptResponse,
  GstEInvoiceResponse,
  GstEInvoiceStatus,
} from '../../types/gst';

const SALES_TYPES: GstDocumentType[] = ['SALES_INVOICE', 'SALES_CREDIT_NOTE', 'SALES_DEBIT_NOTE'];

const EINV_STATUSES: GstEInvoiceStatus[] = [
  'NOT_GENERATED',
  'PENDING',
  'GENERATED',
  'FAILED',
  'UNKNOWN',
  'CANCEL_PENDING',
  'CANCELLED',
];

const CANCEL_REASONS = [
  { code: '1', key: 'einvoice.cancelReasons.1', fallback: '1 - Duplicate' },
  { code: '2', key: 'einvoice.cancelReasons.2', fallback: '2 - Data Entry Mistake' },
  { code: '3', key: 'einvoice.cancelReasons.3', fallback: '3 - Order Cancelled' },
  { code: '4', key: 'einvoice.cancelReasons.4', fallback: '4 - Others' },
];

const formatInr = (val?: number | null) =>
  new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(Number(val || 0));

const statusBadgeStyle = (status: GstEInvoiceStatus): React.CSSProperties => {
  switch (status) {
    case 'GENERATED':
      return { backgroundColor: '#dcfce7', color: '#166534' };
    case 'FAILED':
      return { backgroundColor: '#fee2e2', color: '#991b1b' };
    case 'UNKNOWN':
      return { backgroundColor: '#fef3c7', color: '#92400e' };
    case 'PENDING':
    case 'CANCEL_PENDING':
      return { backgroundColor: '#ffedd5', color: '#9a3412' };
    case 'CANCELLED':
      return { backgroundColor: '#f1f5f9', color: '#475569' };
    default:
      return { backgroundColor: '#f8fafc', color: '#334155' };
  }
};

export const GstEInvoiceView: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId, userOrganizations } = useAuth();
  const {
    listComplianceConfigs,
    listEligibleSalesDocuments,
    getEInvoice,
    getEInvoiceHistory,
    generateIrn,
    checkIrnStatus,
    cancelIrn,
  } = useEInvoiceApi();

  const currentOrg = userOrganizations.find((o) => o.id === activeOrgId);
  const canManage =
    !currentOrg?.currentRole ||
    currentOrg.currentRole.toUpperCase() === 'OWNER' ||
    currentOrg.currentRole.toUpperCase() === 'ADMIN';

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const [documents, setDocuments] = useState<GstDocumentResponse[]>([]);
  const [eInvoicesByDocId, setEInvoicesByDocId] = useState<Record<string, GstEInvoiceResponse | null>>({});
  const [configs, setConfigs] = useState<GstComplianceConfigResponse[]>([]);
  const [selectedConfigId, setSelectedConfigId] = useState<string>('');

  const [page, setPage] = useState(0);
  const [size] = useState(20);
  const [totalPages, setTotalPages] = useState(0);

  const [typeFilter, setTypeFilter] = useState<'' | GstDocumentType>('');
  const [statusFilter, setStatusFilter] = useState<'' | GstEInvoiceStatus>('');
  const [search, setSearch] = useState('');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');

  const [busyDocId, setBusyDocId] = useState<string | null>(null);
  const [selectedDoc, setSelectedDoc] = useState<GstDocumentResponse | null>(null);
  const [selectedHistory, setSelectedHistory] = useState<GstEInvoiceAttemptResponse[]>([]);
  const [historyLoading, setHistoryLoading] = useState(false);

  const [cancelTargetDoc, setCancelTargetDoc] = useState<GstDocumentResponse | null>(null);
  const [cancelReasonCode, setCancelReasonCode] = useState('1');
  const [cancelRemark, setCancelRemark] = useState('');

  const loadData = useCallback(async () => {
    if (!activeOrgId) return;
    setLoading(true);
    setError(null);
    try {
      const [docsPage, cfgList] = await Promise.all([
        listEligibleSalesDocuments(activeOrgId, {
          type: typeFilter,
          status: 'POSTED',
          startDate,
          endDate,
          search,
          page,
          size,
        }),
        listComplianceConfigs(activeOrgId).catch(() => []),
      ]);

      const salesDocs = (docsPage.content || []).filter(
        (d) => SALES_TYPES.includes(d.documentType) && !d.reversalOfDocumentId && !d.reversedByDocumentId
      );
      setDocuments(salesDocs);
      setTotalPages(docsPage.totalPages || 0);
      setConfigs(cfgList);
      const activeMock = cfgList.find((c) => c.active && c.environment === 'MOCK' && c.einvoiceEnabled);
      if (!selectedConfigId && activeMock) {
        setSelectedConfigId(activeMock.id);
      }

      const entries = await Promise.all(
        salesDocs.map(async (d) => {
          try {
            const einv = await getEInvoice(activeOrgId, d.id);
            return [d.id, einv] as const;
          } catch {
            return [d.id, null] as const;
          }
        })
      );
      const map: Record<string, GstEInvoiceResponse | null> = {};
      for (const [docId, einv] of entries) {
        map[docId] = einv;
      }
      setEInvoicesByDocId(map);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('einvoice.errors.loadFailed', 'Failed to load E-Invoice records'));
    } finally {
      setLoading(false);
    }
  }, [
    activeOrgId,
    endDate,
    getEInvoice,
    listComplianceConfigs,
    listEligibleSalesDocuments,
    page,
    search,
    selectedConfigId,
    size,
    startDate,
    t,
    typeFilter,
  ]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const filteredDocuments = useMemo(() => {
    const q = search.trim().toLowerCase();
    return documents.filter((doc) => {
      const einv = eInvoicesByDocId[doc.id];
      const effStatus: GstEInvoiceStatus = einv?.status || 'NOT_GENERATED';
      if (statusFilter && effStatus !== statusFilter) return false;
      if (q) {
        const hay = `${doc.documentNumber} ${doc.partyName} ${doc.partyGstin || ''} ${einv?.irn || ''}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }, [documents, eInvoicesByDocId, search, statusFilter]);

  const summary = useMemo(() => {
    let generated = 0;
    let pending = 0;
    let failed = 0;
    let unknown = 0;
    let cancelled = 0;
    for (const doc of documents) {
      const st = eInvoicesByDocId[doc.id]?.status || 'NOT_GENERATED';
      if (st === 'GENERATED') generated++;
      else if (st === 'PENDING' || st === 'CANCEL_PENDING') pending++;
      else if (st === 'FAILED') failed++;
      else if (st === 'UNKNOWN') unknown++;
      else if (st === 'CANCELLED') cancelled++;
    }
    return { total: documents.length, generated, pending, failed, unknown, cancelled };
  }, [documents, eInvoicesByDocId]);

  const openDetails = async (doc: GstDocumentResponse) => {
    if (!activeOrgId) return;
    setSelectedDoc(doc);
    setHistoryLoading(true);
    try {
      const hist = await getEInvoiceHistory(activeOrgId, doc.id);
      setSelectedHistory(hist);
    } catch {
      setSelectedHistory([]);
    } finally {
      setHistoryLoading(false);
    }
  };

  const handleGenerate = async (doc: GstDocumentResponse) => {
    if (!activeOrgId || !canManage || busyDocId) return;
    const confirmed = window.confirm(
      t('einvoice.confirmGenerate', 'Generate E-Invoice IRN for document {{docNumber}}?', {
        docNumber: doc.documentNumber,
      })
    );
    if (!confirmed) return;

    setBusyDocId(doc.id);
    setError(null);
    setSuccessMsg(null);
    try {
      const res = await generateIrn(activeOrgId, doc.id, {
        complianceConfigId: selectedConfigId || undefined,
      });
      setEInvoicesByDocId((prev) => ({ ...prev, [doc.id]: res }));
      if (res.status === 'GENERATED') {
        setSuccessMsg(
          t('einvoice.messages.generated', 'E-Invoice IRN generated: {{irn}}', { irn: res.irn || '' })
        );
      } else if (res.status === 'UNKNOWN') {
        setError(
          t(
            'einvoice.messages.unknownWarn',
            'Outcome is UNKNOWN due to provider timeout. Run status reconciliation before retrying.'
          )
        );
      } else if (res.status === 'FAILED') {
        setError(res.lastErrorMessage || t('einvoice.messages.failed', 'E-Invoice generation failed'));
      }
      if (selectedDoc?.id === doc.id) {
        const hist = await getEInvoiceHistory(activeOrgId, doc.id);
        setSelectedHistory(hist);
      }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('einvoice.errors.generateFailed', 'Failed to generate IRN'));
    } finally {
      setBusyDocId(null);
    }
  };

  const handleStatusCheck = async (doc: GstDocumentResponse) => {
    if (!activeOrgId || !canManage || busyDocId) return;
    setBusyDocId(doc.id);
    setError(null);
    setSuccessMsg(null);
    try {
      const res = await checkIrnStatus(activeOrgId, doc.id);
      setEInvoicesByDocId((prev) => ({ ...prev, [doc.id]: res }));
      setSuccessMsg(
        t('einvoice.messages.reconciled', 'E-Invoice status checked: {{status}}', { status: res.status })
      );
      if (selectedDoc?.id === doc.id) {
        const hist = await getEInvoiceHistory(activeOrgId, doc.id);
        setSelectedHistory(hist);
      }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('einvoice.errors.statusFailed', 'Failed to check IRN status'));
    } finally {
      setBusyDocId(null);
    }
  };

  const handleConfirmCancel = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !cancelTargetDoc || !canManage || busyDocId) return;
    if (!cancelRemark.trim()) {
      setError(t('einvoice.errors.cancelRemarkRequired', 'Cancellation remark is required'));
      return;
    }

    setBusyDocId(cancelTargetDoc.id);
    setError(null);
    setSuccessMsg(null);
    try {
      const res = await cancelIrn(activeOrgId, cancelTargetDoc.id, {
        cancelReasonCode,
        cancelRemark: cancelRemark.trim(),
      });
      setEInvoicesByDocId((prev) => ({ ...prev, [cancelTargetDoc.id]: res }));
      if (res.status === 'CANCELLED') {
        setSuccessMsg(
          t('einvoice.messages.cancelled', 'E-Invoice IRN cancelled for {{docNumber}}', {
            docNumber: cancelTargetDoc.documentNumber,
          })
        );
      } else if (res.status === 'UNKNOWN') {
        setError(
          t(
            'einvoice.messages.unknownWarn',
            'Outcome is UNKNOWN due to provider timeout. Run status reconciliation before retrying.'
          )
        );
      } else {
        setError(res.lastErrorMessage || t('einvoice.errors.cancelFailed', 'Failed to cancel IRN'));
      }
      if (selectedDoc?.id === cancelTargetDoc.id) {
        const hist = await getEInvoiceHistory(activeOrgId, cancelTargetDoc.id);
        setSelectedHistory(hist);
      }
      setCancelTargetDoc(null);
      setCancelRemark('');
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('einvoice.errors.cancelFailed', 'Failed to cancel IRN'));
    } finally {
      setBusyDocId(null);
    }
  };

  return (
    <div>
      <div className="content-card" style={{ marginBottom: '16px', borderTop: '3px solid #FF6600' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px' }}>
          <div>
            <h2 style={{ margin: 0 }}>{t('einvoice.title', 'GST E-Invoice Management')}</h2>
            <p style={{ margin: '4px 0 0', color: '#64748b' }}>
              {t('einvoice.subtitle', 'Generate, reconcile, and manage IRNs for posted GST sales documents.')}
            </p>
          </div>
          {configs.length > 0 && (
            <div>
              <label htmlFor="einv-config-select" style={{ marginRight: '8px', fontWeight: 600 }}>
                {t('einvoice.providerConfig', 'Registration / Provider')}:
              </label>
              <select
                id="einv-config-select"
                value={selectedConfigId}
                onChange={(e) => setSelectedConfigId(e.target.value)}
              >
                {configs.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.gstin} ({c.environment} - {c.providerCode})
                  </option>
                ))}
              </select>
            </div>
          )}
        </div>

        <div
          style={{
            display: 'grid',
            gridTemplateColumns: 'repeat(auto-fit, minmax(140px, 1fr))',
            gap: '12px',
            marginTop: '16px',
          }}
        >
          <div style={{ padding: '12px', background: '#fff7ed', borderRadius: '8px', border: '1px solid #fed7aa' }}>
            <div style={{ fontSize: '0.82em', color: '#9a3412' }}>{t('einvoice.cards.eligible', 'Eligible Docs')}</div>
            <div style={{ fontSize: '1.4em', fontWeight: 700, color: '#FF6600' }}>{summary.total}</div>
          </div>
          <div style={{ padding: '12px', background: '#f0fdf4', borderRadius: '8px', border: '1px solid #bbf7d0' }}>
            <div style={{ fontSize: '0.82em', color: '#166534' }}>{t('einvoice.cards.generated', 'Generated')}</div>
            <div style={{ fontSize: '1.4em', fontWeight: 700, color: '#15803d' }}>{summary.generated}</div>
          </div>
          <div style={{ padding: '12px', background: '#fff7ed', borderRadius: '8px', border: '1px solid #fed7aa' }}>
            <div style={{ fontSize: '0.82em', color: '#9a3412' }}>{t('einvoice.cards.pending', 'Pending')}</div>
            <div style={{ fontSize: '1.4em', fontWeight: 700, color: '#c2410c' }}>{summary.pending}</div>
          </div>
          <div style={{ padding: '12px', background: '#fef2f2', borderRadius: '8px', border: '1px solid #fecaca' }}>
            <div style={{ fontSize: '0.82em', color: '#991b1b' }}>{t('einvoice.cards.failed', 'Failed')}</div>
            <div style={{ fontSize: '1.4em', fontWeight: 700, color: '#b91c1c' }}>{summary.failed}</div>
          </div>
          <div style={{ padding: '12px', background: '#fffbeb', borderRadius: '8px', border: '1px solid #fde68a' }}>
            <div style={{ fontSize: '0.82em', color: '#92400e' }}>{t('einvoice.cards.unknown', 'Unknown')}</div>
            <div style={{ fontSize: '1.4em', fontWeight: 700, color: '#b45309' }}>{summary.unknown}</div>
          </div>
          <div style={{ padding: '12px', background: '#f8fafc', borderRadius: '8px', border: '1px solid #e2e8f0' }}>
            <div style={{ fontSize: '0.82em', color: '#475569' }}>{t('einvoice.cards.cancelled', 'Cancelled')}</div>
            <div style={{ fontSize: '1.4em', fontWeight: 700, color: '#334155' }}>{summary.cancelled}</div>
          </div>
        </div>
      </div>

      {!loading && !configs.some((c) => c.active && c.environment === 'MOCK' && c.einvoiceEnabled) && (
        <div className="message" role="status" style={{ backgroundColor: '#fffbeb', color: '#92400e', border: '1px solid #fde68a', marginBottom: '12px' }}>
          {t('complianceSettings.warnings.einvMissing', 'No active MOCK E-Invoice compliance configuration found. Configure it under Compliance Settings.')}
        </div>
      )}

      {error && (
        <div className="message error" role="alert">
          {error}
        </div>
      )}
      {successMsg && (
        <div className="message success" role="status">
          {successMsg}
        </div>
      )}

      <div className="content-card" style={{ marginBottom: '16px' }}>
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: '10px', alignItems: 'center' }}>
          <input
            type="text"
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
            placeholder={t('einvoice.filters.searchPlaceholder', 'Search doc #, party, GSTIN, IRN...')}
            aria-label={t('einvoice.filters.searchPlaceholder', 'Search doc #, party, GSTIN, IRN...')}
            style={{ minWidth: '220px', flex: '1 1 220px' }}
          />
          <select
            value={typeFilter}
            onChange={(e) => {
              setTypeFilter(e.target.value as '' | GstDocumentType);
              setPage(0);
            }}
            aria-label={t('einvoice.filters.docType', 'Document Type')}
          >
            <option value="">{t('einvoice.filters.allTypes', 'All Sales Types')}</option>
            {SALES_TYPES.map((dt) => (
              <option key={dt} value={dt}>
                {t(`gstDocs.types.${dt}`, dt)}
              </option>
            ))}
          </select>
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value as '' | GstEInvoiceStatus)}
            aria-label={t('einvoice.filters.status', 'E-Invoice Status')}
          >
            <option value="">{t('einvoice.filters.allStatuses', 'All E-Invoice Statuses')}</option>
            {EINV_STATUSES.map((st) => (
              <option key={st} value={st}>
                {t(`einvoice.status.${st}`, st)}
              </option>
            ))}
          </select>
          <input
            type="date"
            value={startDate}
            onChange={(e) => {
              setStartDate(e.target.value);
              setPage(0);
            }}
            aria-label={t('einvoice.filters.startDate', 'From Date')}
          />
          <input
            type="date"
            value={endDate}
            onChange={(e) => {
              setEndDate(e.target.value);
              setPage(0);
            }}
            aria-label={t('einvoice.filters.endDate', 'To Date')}
          />
          <button type="button" className="btn-secondary btn-sm" onClick={loadData} disabled={loading}>
            {t('einvoice.actions.refresh', 'Refresh')}
          </button>
        </div>
      </div>

      {cancelTargetDoc && (
        <div className="content-card" style={{ marginBottom: '16px', border: '2px solid #FF6600' }}>
          <h3 style={{ marginTop: 0 }}>
            {t('einvoice.cancelModal.title', 'Cancel E-Invoice IRN')} — {cancelTargetDoc.documentNumber}
          </h3>
          <form onSubmit={handleConfirmCancel} style={{ display: 'flex', flexWrap: 'wrap', gap: '12px', alignItems: 'flex-end' }}>
            <div>
              <label htmlFor="einv-cancel-reason">{t('einvoice.cancelModal.reason', 'Reason Code')}</label>
              <select
                id="einv-cancel-reason"
                value={cancelReasonCode}
                onChange={(e) => setCancelReasonCode(e.target.value)}
              >
                {CANCEL_REASONS.map((r) => (
                  <option key={r.code} value={r.code}>
                    {t(r.key, r.fallback)}
                  </option>
                ))}
              </select>
            </div>
            <div style={{ flex: '1 1 260px' }}>
              <label htmlFor="einv-cancel-remark">{t('einvoice.cancelModal.remark', 'Cancellation Remark')}</label>
              <input
                id="einv-cancel-remark"
                type="text"
                value={cancelRemark}
                onChange={(e) => setCancelRemark(e.target.value)}
                required
                placeholder={t('einvoice.cancelModal.remarkPlaceholder', 'Enter reason for cancelling IRN')}
                style={{ width: '100%' }}
              />
            </div>
            <div style={{ display: 'flex', gap: '8px' }}>
              <button type="submit" className="btn-primary" disabled={busyDocId === cancelTargetDoc.id}>
                {t('einvoice.cancelModal.confirm', 'Confirm Cancel IRN')}
              </button>
              <button
                type="button"
                className="btn-secondary"
                onClick={() => {
                  setCancelTargetDoc(null);
                  setCancelRemark('');
                }}
              >
                {t('cancel', 'Cancel')}
              </button>
            </div>
          </form>
        </div>
      )}

      {selectedDoc && (
        <div className="content-card" style={{ marginBottom: '16px', border: '2px solid #FF6600' }}>
          {(() => {
            const einv = eInvoicesByDocId[selectedDoc.id] || null;
            const st: GstEInvoiceStatus = einv?.status || 'NOT_GENERATED';
            return (
              <>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '8px' }}>
                  <div>
                    <h3 style={{ margin: 0 }}>
                      {selectedDoc.documentNumber} — {t('einvoice.details.heading', 'E-Invoice Details')}
                    </h3>
                    <div style={{ display: 'flex', gap: '8px', alignItems: 'center', marginTop: '6px' }}>
                      <span className="badge" style={statusBadgeStyle(st)}>
                        {t(`einvoice.status.${st}`, st)}
                      </span>
                      {einv?.simulated && (
                        <span className="badge" style={{ backgroundColor: '#fff7ed', color: '#c2410c' }}>
                          {t('einvoice.simulatedBadge', 'MOCK (Simulated)')}
                        </span>
                      )}
                    </div>
                  </div>
                  <button type="button" className="btn-secondary btn-sm" onClick={() => setSelectedDoc(null)}>
                    {t('einvoice.actions.close', 'Close')}
                  </button>
                </div>

                {st === 'UNKNOWN' && (
                  <div className="message error" role="alert" style={{ marginTop: '12px' }}>
                    {t(
                      'einvoice.messages.unknownGuard',
                      'Provider outcome is UNKNOWN. You must reconcile status via Check Status before attempting another operation.'
                    )}
                  </div>
                )}

                <div
                  style={{
                    display: 'grid',
                    gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))',
                    gap: '10px',
                    marginTop: '12px',
                    fontSize: '0.92em',
                  }}
                >
                  <div><strong>{t('einvoice.details.party', 'Party')}:</strong> {selectedDoc.partyName}</div>
                  <div><strong>{t('einvoice.details.buyerGstin', 'Buyer GSTIN')}:</strong> {selectedDoc.partyGstin || '—'}</div>
                  <div><strong>{t('einvoice.details.sellerGstin', 'Seller GSTIN')}:</strong> {einv?.sellerGstin || '—'}</div>
                  <div><strong>{t('einvoice.details.grandTotal', 'Grand Total')}:</strong> {formatInr(selectedDoc.grandTotal)}</div>
                  <div><strong>{t('einvoice.details.irn', 'IRN')}:</strong> <code>{einv?.irn || '—'}</code></div>
                  <div><strong>{t('einvoice.details.ackNo', 'Ack No')}:</strong> {einv?.ackNo || '—'}</div>
                  <div><strong>{t('einvoice.details.ackDate', 'Ack Date')}:</strong> {einv?.ackDate || '—'}</div>
                  <div><strong>{t('einvoice.details.attempts', 'Attempts')}:</strong> {einv?.attemptCount ?? 0}</div>
                </div>

                {einv?.lastErrorMessage && (
                  <div className="message error" style={{ marginTop: '12px' }}>
                    <strong>{einv.lastErrorCode || 'ERROR'}:</strong> {einv.lastErrorMessage}
                  </div>
                )}

                {einv?.signedQrCode && (
                  <div style={{ marginTop: '12px', padding: '10px', background: '#fffaf5', borderRadius: '6px' }}>
                    <strong>{t('einvoice.details.signedQr', 'Signed QR Payload')}:</strong>
                    <div style={{ wordBreak: 'break-all', fontSize: '0.85em', marginTop: '4px' }}>
                      <code>{einv.signedQrCode}</code>
                    </div>
                  </div>
                )}

                {einv?.signedInvoice && (
                  <div style={{ marginTop: '10px', padding: '10px', background: '#f8fafc', borderRadius: '6px' }}>
                    <strong>{t('einvoice.details.signedInvoice', 'Signed Invoice Data')}:</strong>
                    <pre style={{ margin: '4px 0 0', fontSize: '0.8em', whiteSpace: 'pre-wrap' }}>
                      {einv.signedInvoice}
                    </pre>
                  </div>
                )}

                <h4 style={{ marginTop: '16px', marginBottom: '8px' }}>
                  {t('einvoice.history.title', 'Attempt & Operation History')}
                </h4>
                {historyLoading ? (
                  <p>{t('einvoice.history.loading', 'Loading history...')}</p>
                ) : selectedHistory.length === 0 ? (
                  <p style={{ color: '#64748b' }}>{t('einvoice.history.empty', 'No E-Invoice attempts recorded yet.')}</p>
                ) : (
                  <div className="table-responsive">
                    <table className="data-table">
                      <thead>
                        <tr>
                          <th>{t('einvoice.history.operation', 'Operation')}</th>
                          <th>{t('einvoice.history.outcome', 'Outcome')}</th>
                          <th>{t('einvoice.history.httpStatus', 'HTTP')}</th>
                          <th>{t('einvoice.history.irn', 'IRN')}</th>
                          <th>{t('einvoice.history.error', 'Error / Message')}</th>
                          <th>{t('einvoice.history.actor', 'Actor')}</th>
                          <th>{t('einvoice.history.timestamp', 'Timestamp')}</th>
                        </tr>
                      </thead>
                      <tbody>
                        {selectedHistory.map((att) => (
                          <tr key={att.id}>
                            <td>{att.operationType}</td>
                            <td>
                              {att.outcome} {att.simulated ? `(${t('einvoice.mockTag', 'Mock')})` : ''}
                            </td>
                            <td>{att.httpStatus ?? '—'}</td>
                            <td><code>{att.irn || '—'}</code></td>
                            <td>{att.errorCode ? `${att.errorCode}: ${att.errorMessage || ''}` : (att.errorMessage || '—')}</td>
                            <td>{att.actorEmail || '—'}</td>
                            <td>{att.createdAt || '—'}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </>
            );
          })()}
        </div>
      )}

      <div className="content-card">
        {loading ? (
          <p>{t('einvoice.loading', 'Loading E-Invoice eligible documents...')}</p>
        ) : filteredDocuments.length === 0 ? (
          <p style={{ color: '#64748b' }}>
            {t('einvoice.empty', 'No posted GST sales documents match your filters.')}
          </p>
        ) : (
          <div className="table-responsive">
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('einvoice.table.docNumber', 'Document #')}</th>
                  <th>{t('einvoice.table.type', 'Type')}</th>
                  <th>{t('einvoice.table.date', 'Date')}</th>
                  <th>{t('einvoice.table.party', 'Party & GSTIN')}</th>
                  <th>{t('einvoice.table.total', 'Grand Total')}</th>
                  <th>{t('einvoice.table.status', 'E-Invoice Status')}</th>
                  <th>{t('einvoice.table.irn', 'IRN / Ack')}</th>
                  <th>{t('einvoice.table.actions', 'Actions')}</th>
                </tr>
              </thead>
              <tbody>
                {filteredDocuments.map((doc) => {
                  const einv = eInvoicesByDocId[doc.id] || null;
                  const st: GstEInvoiceStatus = einv?.status || 'NOT_GENERATED';
                  const isBusy = busyDocId === doc.id;
                  const canGenerate = canManage && (st === 'NOT_GENERATED' || st === 'FAILED');
                  const canReconcile =
                    canManage &&
                    (st === 'UNKNOWN' || st === 'GENERATED' || st === 'FAILED' || st === 'CANCELLED');
                  const canCancel = canManage && st === 'GENERATED';

                  return (
                    <tr key={doc.id}>
                      <td><strong>{doc.documentNumber}</strong></td>
                      <td>{t(`gstDocs.types.${doc.documentType}`, doc.documentType)}</td>
                      <td>{doc.documentDate}</td>
                      <td>
                        <div>{doc.partyName}</div>
                        <small style={{ color: '#64748b' }}>{doc.partyGstin || '—'}</small>
                      </td>
                      <td>{formatInr(doc.grandTotal)}</td>
                      <td>
                        <span className="badge" style={statusBadgeStyle(st)}>
                          {t(`einvoice.status.${st}`, st)}
                        </span>
                      </td>
                      <td>
                        {einv?.irn ? (
                          <div>
                            <code style={{ fontSize: '0.82em' }}>{einv.irn}</code>
                            {einv.ackNo && (
                              <div><small>{t('einvoice.details.ackNo', 'Ack No')}: {einv.ackNo}</small></div>
                            )}
                          </div>
                        ) : (
                          '—'
                        )}
                      </td>
                      <td>
                        <div style={{ display: 'flex', flexWrap: 'wrap', gap: '6px' }}>
                          <button
                            type="button"
                            className="btn-secondary btn-sm"
                            onClick={() => openDetails(doc)}
                          >
                            {t('einvoice.actions.viewDetails', 'Details')}
                          </button>
                          {canGenerate && (
                            <button
                              type="button"
                              className="btn-primary btn-sm"
                              disabled={isBusy}
                              onClick={() => handleGenerate(doc)}
                            >
                              {isBusy
                                ? t('einvoice.actions.working', 'Working...')
                                : t('einvoice.actions.generate', 'Generate IRN')}
                            </button>
                          )}
                          {canReconcile && (
                            <button
                              type="button"
                              className="btn-secondary btn-sm"
                              disabled={isBusy}
                              onClick={() => handleStatusCheck(doc)}
                            >
                              {st === 'UNKNOWN'
                                ? t('einvoice.actions.reconcile', 'Reconcile Status')
                                : t('einvoice.actions.checkStatus', 'Check Status')}
                            </button>
                          )}
                          {canCancel && (
                            <button
                              type="button"
                              className="btn-secondary btn-sm"
                              disabled={isBusy}
                              onClick={() => {
                                setCancelTargetDoc(doc);
                                setCancelReasonCode('1');
                                setCancelRemark('');
                              }}
                            >
                              {t('einvoice.actions.cancelIrn', 'Cancel IRN')}
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}

        {totalPages > 1 && (
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '12px' }}>
            <button
              type="button"
              className="btn-secondary btn-sm"
              disabled={page === 0}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
            >
              {t('einvoice.pagination.prev', 'Previous')}
            </button>
            <span>
              {t('einvoice.pagination.pageOf', 'Page {{page}} of {{total}}', {
                page: page + 1,
                total: totalPages,
              })}
            </span>
            <button
              type="button"
              className="btn-secondary btn-sm"
              disabled={page + 1 >= totalPages}
              onClick={() => setPage((p) => p + 1)}
            >
              {t('einvoice.pagination.next', 'Next')}
            </button>
          </div>
        )}
      </div>
    </div>
  );
};

export default GstEInvoiceView;
