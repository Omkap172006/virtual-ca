import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useApi } from '../../hooks/useApi';
import { GstReturnPeriodGenerator } from './GstReturnPeriodGenerator';
import {
  Gstr1ReportResponse,
  GstReturnPeriod,
  GstReturnSubmission,
} from '../../types/gst';

export const Gstr1View: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId, userOrganizations } = useAuth();
  const { request } = useApi();

  const currentOrg = userOrganizations.find((o) => o.id === activeOrgId);
  const canManage =
    !currentOrg?.currentRole ||
    currentOrg.currentRole.toUpperCase() === 'OWNER' ||
    currentOrg.currentRole.toUpperCase() === 'ADMIN';

  const [periods, setPeriods] = useState<GstReturnPeriod[]>([]);
  const [selectedPeriodId, setSelectedPeriodId] = useState('');
  const [report, setReport] = useState<Gstr1ReportResponse | null>(null);
  const [submissions, setSubmissions] = useState<GstReturnSubmission[]>([]);
  const [filingRef, setFilingRef] = useState('');

  const [loading, setLoading] = useState(false);
  const [mutating, setMutating] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const loadPeriods = useCallback(async () => {
    if (!activeOrgId) return;
    try {
      const res: GstReturnPeriod[] = await request(
        'GET',
        `/api/gst/returns/periods?organizationId=${activeOrgId}`
      );
      const list = Array.isArray(res) ? res : [];
      setPeriods(list);
      setSelectedPeriodId((prev) =>
        prev && list.some((p) => p.id === prev) ? prev : list[0]?.id || ''
      );
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load GST return periods');
    }
  }, [activeOrgId, request]);

  const loadGstr1Data = useCallback(async () => {
    if (!activeOrgId || !selectedPeriodId) {
      setReport(null);
      setSubmissions([]);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const [repRes, histRes]: [Gstr1ReportResponse, GstReturnSubmission[]] =
        await Promise.all([
          request(
            'GET',
            `/api/gst/returns/gstr1?organizationId=${activeOrgId}&returnPeriodId=${selectedPeriodId}`
          ),
          request(
            'GET',
            `/api/gst/returns/history?organizationId=${activeOrgId}&returnPeriodId=${selectedPeriodId}`
          ),
        ]);
      setReport(repRes || null);
      const gstr1Subs = Array.isArray(histRes)
        ? histRes.filter((s) => s.returnType === 'GSTR1')
        : [];
      setSubmissions(gstr1Subs);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load GSTR-1 data');
    } finally {
      setLoading(false);
    }
  }, [activeOrgId, selectedPeriodId, request]);

  useEffect(() => {
    loadPeriods();
  }, [loadPeriods]);

  useEffect(() => {
    loadGstr1Data();
  }, [loadGstr1Data]);

  const latestSub = submissions[0] || null;
  const isFinalized =
    latestSub?.status === 'FINALIZED' || latestSub?.status === 'FILED';
  const hasDraft = latestSub?.status === 'DRAFT';

  const handleLifecycleAction = async (action: 'generate' | 'recalculate' | 'finalize') => {
    if (!activeOrgId || !selectedPeriodId) return;
    if (
      action === 'finalize' &&
      !window.confirm(
        t(
          'gstReturns.confirmFinalize',
          'Finalize this return snapshot? Once finalized, it becomes immutable and cannot be recalculated.'
        )
      )
    ) {
      return;
    }
    setMutating(true);
    setError(null);
    setSuccess(null);
    try {
      const url = `/api/gst/returns/gstr1/${action}?organizationId=${activeOrgId}&returnPeriodId=${selectedPeriodId}`;
      const body = action === 'finalize' && filingRef.trim() ? { filingReference: filingRef.trim() } : undefined;
      const res: GstReturnSubmission = await request('POST', url, body);
      setSuccess(`GSTR-1 rev ${res.revisionNumber} ${res.status}`);
      await loadGstr1Data();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : `Failed to ${action} GSTR-1`);
    } finally {
      setMutating(false);
    }
  };

  return (
    <div>
      <div className="content-card" style={{ marginBottom: '20px' }}>
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            flexWrap: 'wrap',
            gap: '12px',
          }}
        >
          <div>
            <h3 style={{ marginBottom: '4px' }}>
              {t('gstReturns.gstr1Title', 'GSTR-1 Outward Supplies Preparation')}
            </h3>
            <div style={{ display: 'flex', gap: '8px', alignItems: 'center', flexWrap: 'wrap' }}>
              <span className={`badge ${isFinalized ? 'badge-posted' : ''}`}>
                {isFinalized
                  ? t('gstReturns.finalizedSnapshotBadge', 'Finalized Immutable Snapshot')
                  : t('gstReturns.livePreviewBadge', 'Live Preview / Draft')}
              </span>
              {latestSub && (
                <span style={{ fontSize: '0.88em', color: '#555' }}>
                  Rev #{latestSub.revisionNumber} ({latestSub.status})
                  {latestSub.filingReference ? ` • Ref: ${latestSub.filingReference}` : ''}
                </span>
              )}
            </div>
          </div>

          {canManage && selectedPeriodId && (
            <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', alignItems: 'center' }}>
              <button
                type="button"
                className="btn-secondary"
                disabled={mutating || isFinalized}
                onClick={() => handleLifecycleAction('generate')}
              >
                {t('gstReturns.generateDraft', 'Generate Draft')}
              </button>
              <button
                type="button"
                className="btn-secondary"
                disabled={mutating || isFinalized || !hasDraft}
                onClick={() => handleLifecycleAction('recalculate')}
              >
                {t('gstReturns.recalculateDraft', 'Recalculate Draft')}
              </button>
              <input
                type="text"
                value={filingRef}
                disabled={mutating || isFinalized || !hasDraft}
                onChange={(e) => setFilingRef(e.target.value)}
                placeholder={t('gstReturns.filingRefPlaceholder', 'Optional reference / ARN...')}
                style={{ width: '190px' }}
              />
              <button
                type="button"
                className="btn-primary"
                disabled={mutating || isFinalized || !hasDraft}
                onClick={() => handleLifecycleAction('finalize')}
              >
                {t('gstReturns.finalizeReturn', 'Finalize Internal Return')}
              </button>
            </div>
          )}
        </div>

        <p style={{ fontSize: '0.85em', color: '#666', marginTop: '8px', marginBottom: '12px' }}>
          {t(
            'gstReturns.finalizeNotice',
            'Internal finalization locks this return snapshot for audit. It does not file with the government GST portal.'
          )}
        </p>

        <div className="form-row">
          <div className="form-group">
            <label htmlFor="gstr1-period-select">
              {t('gstItc.periodLabel', 'Return Period')}
            </label>
            <select
              id="gstr1-period-select"
              value={selectedPeriodId}
              onChange={(e) => setSelectedPeriodId(e.target.value)}
            >
              {periods.length === 0 && <option value="">--</option>}
              {periods.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.periodCode} ({p.filingFrequency})
                </option>
              ))}
            </select>
            <GstReturnPeriodGenerator
              onPeriodsGenerated={(list) => {
                setPeriods(list);
                if (list.length > 0 && !selectedPeriodId) {
                  setSelectedPeriodId(list[0].id);
                }
              }}
            />
          </div>
        </div>
      </div>

      {error && (
        <div className="message error" role="alert" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <span>{error}</span>
          <button type="button" className="btn-secondary btn-sm" onClick={loadGstr1Data}>
            {t('gstReturns.retry', 'Retry')}
          </button>
        </div>
      )}
      {success && (
        <div className="message success" role="status">
          {success}
        </div>
      )}

      {periods.length === 0 ? (
        <div className="content-card">
          <p className="empty-state">
            {t('gstItc.noPeriods', 'No GST return periods found. Generate return periods for a financial year first.')}
          </p>
        </div>
      ) : loading ? (
        <div className="content-card">
          <p>{t('gstReturns.loading', 'Loading GST return data...')}</p>
        </div>
      ) : report ? (
        <>
          <div
            style={{
              display: 'grid',
              gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))',
              gap: '12px',
              marginBottom: '20px',
            }}
          >
            <div className="content-card" style={{ borderLeft: '4px solid #FF6600' }}>
              <div style={{ fontSize: '0.85em', color: '#666' }}>{t('gstDocs.taxable', 'Taxable Amount')}</div>
              <strong style={{ fontSize: '1.2em', color: '#FF6600' }}>₹{Number(report.totalTaxableValue || 0).toFixed(2)}</strong>
            </div>
            <div className="content-card">
              <div style={{ fontSize: '0.85em', color: '#666' }}>CGST</div>
              <strong>₹{Number(report.totalCgst || 0).toFixed(2)}</strong>
            </div>
            <div className="content-card">
              <div style={{ fontSize: '0.85em', color: '#666' }}>SGST</div>
              <strong>₹{Number(report.totalSgst || 0).toFixed(2)}</strong>
            </div>
            <div className="content-card">
              <div style={{ fontSize: '0.85em', color: '#666' }}>IGST</div>
              <strong>₹{Number(report.totalIgst || 0).toFixed(2)}</strong>
            </div>
            <div className="content-card">
              <div style={{ fontSize: '0.85em', color: '#666' }}>Cess</div>
              <strong>₹{Number(report.totalCess || 0).toFixed(2)}</strong>
            </div>
          </div>

          {report.unsupportedOrIncompleteSupplies.length > 0 && (
            <div className="content-card" style={{ marginBottom: '20px', borderLeft: '4px solid #d97706' }}>
              <h4 style={{ color: '#b45309' }}>
                {t('gstReturns.unsupportedWarning', 'Unsupported or Incomplete Supply Categories')}
              </h4>
              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>{t('gstDocs.docNumber', 'Document #')}</th>
                      <th>{t('gstDocs.docType', 'Document Type')}</th>
                      <th>Category</th>
                      <th>{t('gstItc.reason', 'Reason')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {report.unsupportedOrIncompleteSupplies.map((u) => (
                      <tr key={u.documentId}>
                        <td><strong>{u.documentNumber}</strong></td>
                        <td>{u.documentType}</td>
                        <td><span className="badge">{u.supplyCategory}</span></td>
                        <td>{u.reason}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          <div className="content-card" style={{ marginBottom: '20px' }}>
            <h4>{t('gstReturns.b2b', 'B2B Supplies (Registered)')} ({report.b2bSupplies.length})</h4>
            {report.b2bSupplies.length === 0 ? (
              <p className="empty-state">--</p>
            ) : (
              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>{t('gstDocs.docNumber', 'Document #')}</th>
                      <th>{t('gstDocs.docDate', 'Date')}</th>
                      <th>GSTIN</th>
                      <th>Receiver</th>
                      <th>POS</th>
                      <th>{t('gstDocs.taxable', 'Taxable Amount')}</th>
                      <th>CGST</th>
                      <th>SGST</th>
                      <th>IGST</th>
                      <th>Total</th>
                    </tr>
                  </thead>
                  <tbody>
                    {report.b2bSupplies.map((row) => (
                      <tr key={row.documentId}>
                        <td><strong>{row.documentNumber}</strong></td>
                        <td>{row.documentDate}</td>
                        <td>{row.receiverGstin}</td>
                        <td>{row.receiverName}</td>
                        <td>{row.placeOfSupplyStateCode}</td>
                        <td>₹{Number(row.taxableValue).toFixed(2)}</td>
                        <td>₹{Number(row.cgst).toFixed(2)}</td>
                        <td>₹{Number(row.sgst).toFixed(2)}</td>
                        <td>₹{Number(row.igst).toFixed(2)}</td>
                        <td><strong>₹{Number(row.invoiceValue).toFixed(2)}</strong></td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="content-card" style={{ marginBottom: '20px' }}>
            <h4>{t('gstReturns.b2cLarge', 'B2C Large Supplies')} ({report.b2cLargeSupplies.length})</h4>
            {report.b2cLargeSupplies.length === 0 ? (
              <p className="empty-state">--</p>
            ) : (
              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>{t('gstDocs.docNumber', 'Document #')}</th>
                      <th>{t('gstDocs.docDate', 'Date')}</th>
                      <th>POS</th>
                      <th>{t('gstDocs.taxable', 'Taxable Amount')}</th>
                      <th>IGST</th>
                      <th>Total</th>
                    </tr>
                  </thead>
                  <tbody>
                    {report.b2cLargeSupplies.map((row) => (
                      <tr key={row.documentId}>
                        <td><strong>{row.documentNumber}</strong></td>
                        <td>{row.documentDate}</td>
                        <td>{row.placeOfSupplyStateCode}</td>
                        <td>₹{Number(row.taxableValue).toFixed(2)}</td>
                        <td>₹{Number(row.igst).toFixed(2)}</td>
                        <td><strong>₹{Number(row.invoiceValue).toFixed(2)}</strong></td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="content-card" style={{ marginBottom: '20px' }}>
            <h4>{t('gstReturns.b2cSmall', 'B2C Small Supplies')} ({report.b2cSmallSupplies.length})</h4>
            {report.b2cSmallSupplies.length === 0 ? (
              <p className="empty-state">--</p>
            ) : (
              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>POS</th>
                      <th>Supply Type</th>
                      <th>Docs</th>
                      <th>{t('gstDocs.taxable', 'Taxable Amount')}</th>
                      <th>CGST</th>
                      <th>SGST</th>
                      <th>IGST</th>
                    </tr>
                  </thead>
                  <tbody>
                    {report.b2cSmallSupplies.map((row, i) => (
                      <tr key={`${row.placeOfSupplyStateCode}-${i}`}>
                        <td>{row.placeOfSupplyStateCode}</td>
                        <td>{row.supplyType}</td>
                        <td>{row.documentCount}</td>
                        <td>₹{Number(row.taxableValue).toFixed(2)}</td>
                        <td>₹{Number(row.cgst).toFixed(2)}</td>
                        <td>₹{Number(row.sgst).toFixed(2)}</td>
                        <td>₹{Number(row.igst).toFixed(2)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="content-card" style={{ marginBottom: '20px' }}>
            <h4>{t('gstReturns.notes', 'Credit / Debit Notes')} ({report.creditDebitNotes.length})</h4>
            {report.creditDebitNotes.length === 0 ? (
              <p className="empty-state">--</p>
            ) : (
              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>{t('gstDocs.docNumber', 'Document #')}</th>
                      <th>{t('gstDocs.docType', 'Document Type')}</th>
                      <th>Receiver</th>
                      <th>{t('gstDocs.taxable', 'Taxable Amount')}</th>
                      <th>CGST</th>
                      <th>SGST</th>
                      <th>IGST</th>
                      <th>Total</th>
                    </tr>
                  </thead>
                  <tbody>
                    {report.creditDebitNotes.map((n) => (
                      <tr key={n.documentId}>
                        <td><strong>{n.documentNumber}</strong></td>
                        <td>{n.documentType}</td>
                        <td>{n.receiverName}</td>
                        <td>₹{Number(n.taxableValue).toFixed(2)}</td>
                        <td>₹{Number(n.cgst).toFixed(2)}</td>
                        <td>₹{Number(n.sgst).toFixed(2)}</td>
                        <td>₹{Number(n.igst).toFixed(2)}</td>
                        <td><strong>₹{Number(n.noteValue).toFixed(2)}</strong></td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="content-card" style={{ marginBottom: '20px' }}>
            <h4>{t('gstReturns.hsnSummary', 'HSN / SAC Summary')} ({report.hsnSummary.length})</h4>
            {report.hsnSummary.length === 0 ? (
              <p className="empty-state">--</p>
            ) : (
              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>HSN / SAC</th>
                      <th>Rate %</th>
                      <th>Qty</th>
                      <th>{t('gstDocs.taxable', 'Taxable Amount')}</th>
                      <th>CGST</th>
                      <th>SGST</th>
                      <th>IGST</th>
                    </tr>
                  </thead>
                  <tbody>
                    {report.hsnSummary.map((h, i) => (
                      <tr key={`${h.hsnSacCode}-${i}`}>
                        <td><strong>{h.hsnSacCode}</strong></td>
                        <td>{Number(h.taxRatePercent).toFixed(2)}%</td>
                        <td>{h.totalQuantity}</td>
                        <td>₹{Number(h.taxableValue).toFixed(2)}</td>
                        <td>₹{Number(h.cgst).toFixed(2)}</td>
                        <td>₹{Number(h.sgst).toFixed(2)}</td>
                        <td>₹{Number(h.igst).toFixed(2)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="content-card">
            <h4>{t('gstReturns.docSummary', 'Document Summary')}</h4>
            {report.documentSummary.length === 0 ? (
              <p className="empty-state">--</p>
            ) : (
              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>{t('gstDocs.docType', 'Document Type')}</th>
                      <th>Issued</th>
                      <th>Posted</th>
                      <th>Cancelled</th>
                      <th>Reversed</th>
                      <th>Range</th>
                    </tr>
                  </thead>
                  <tbody>
                    {report.documentSummary.map((ds) => (
                      <tr key={ds.documentType}>
                        <td>{ds.documentType}</td>
                        <td>{ds.totalIssuedCount}</td>
                        <td>{ds.postedCount}</td>
                        <td>{ds.cancelledCount}</td>
                        <td>{ds.reversedCount}</td>
                        <td>{ds.minDocumentNumber || '--'} → {ds.maxDocumentNumber || '--'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </>
      ) : null}
    </div>
  );
};
