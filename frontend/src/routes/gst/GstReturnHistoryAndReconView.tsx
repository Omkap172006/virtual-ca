import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useApi } from '../../hooks/useApi';
import {
  GstGlReconciliationResponse,
  GstReturnPeriod,
  GstReturnSubmission,
} from '../../types/gst';

export const GstReturnHistoryAndReconView: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const { request } = useApi();

  const [periods, setPeriods] = useState<GstReturnPeriod[]>([]);
  const [selectedPeriodId, setSelectedPeriodId] = useState('');
  const [recon, setRecon] = useState<GstGlReconciliationResponse | null>(null);
  const [history, setHistory] = useState<GstReturnSubmission[]>([]);
  const [reconStatusFilter, setReconStatusFilter] = useState<'ALL' | 'MATCHED' | 'MISMATCH' | 'UNMAPPED'>('ALL');
  const [inspectedSnapshot, setInspectedSnapshot] = useState<GstReturnSubmission | null>(null);

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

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

  const loadReconAndHistory = useCallback(async () => {
    if (!activeOrgId || !selectedPeriodId) {
      setRecon(null);
      setHistory([]);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const [reconRes, histRes]: [GstGlReconciliationResponse, GstReturnSubmission[]] =
        await Promise.all([
          request(
            'GET',
            `/api/gst/returns/reconciliation?organizationId=${activeOrgId}&returnPeriodId=${selectedPeriodId}`
          ),
          request(
            'GET',
            `/api/gst/returns/history?organizationId=${activeOrgId}&returnPeriodId=${selectedPeriodId}`
          ),
        ]);
      setRecon(reconRes || null);
      setHistory(Array.isArray(histRes) ? histRes : []);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load reconciliation & history');
    } finally {
      setLoading(false);
    }
  }, [activeOrgId, selectedPeriodId, request]);

  useEffect(() => {
    loadPeriods();
  }, [loadPeriods]);

  useEffect(() => {
    loadReconAndHistory();
  }, [loadReconAndHistory]);

  const filteredReconLines = useMemo(() => {
    const lines = recon?.lines || [];
    if (reconStatusFilter === 'ALL') return lines;
    return lines.filter((l) => l.status === reconStatusFilter);
  }, [recon, reconStatusFilter]);

  return (
    <div>
      <div className="content-card" style={{ marginBottom: '20px' }}>
        <h3>{t('gstReturns.reconTitle', 'General Ledger vs. Statutory Return Reconciliation')}</h3>
        <div className="form-row" style={{ marginTop: '12px' }}>
          <div className="form-group">
            <label htmlFor="recon-period-select">
              {t('gstItc.periodLabel', 'Return Period')}
            </label>
            <select
              id="recon-period-select"
              value={selectedPeriodId}
              onChange={(e) => {
                setSelectedPeriodId(e.target.value);
                setInspectedSnapshot(null);
              }}
            >
              {periods.length === 0 && <option value="">--</option>}
              {periods.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.periodCode} ({p.filingFrequency} — {p.status})
                </option>
              ))}
            </select>
          </div>
          <div className="form-group">
            <label htmlFor="recon-status-filter">{t('gst.common.status', 'Status')}</label>
            <select
              id="recon-status-filter"
              value={reconStatusFilter}
              onChange={(e) =>
                setReconStatusFilter(
                  e.target.value as 'ALL' | 'MATCHED' | 'MISMATCH' | 'UNMAPPED'
                )
              }
            >
              <option value="ALL">ALL</option>
              <option value="MATCHED">MATCHED</option>
              <option value="MISMATCH">MISMATCH</option>
              <option value="UNMAPPED">UNMAPPED</option>
            </select>
          </div>
        </div>
      </div>

      {error && (
        <div className="message error" role="alert" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <span>{error}</span>
          <button type="button" className="btn-secondary btn-sm" onClick={loadReconAndHistory}>
            {t('gstReturns.retry', 'Retry')}
          </button>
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
      ) : (
        <>
          {recon && (
            <div className="content-card" style={{ marginBottom: '20px' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px' }}>
                <span className={`badge ${recon.allMatched ? 'badge-posted' : 'badge-reversed'}`}>
                  {recon.allMatched ? 'All Mapped Heads Matched' : 'Discrepancies Found'}
                </span>
              </div>
              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>Tax Head</th>
                      <th>GL Ledger Balance</th>
                      <th>Statutory Return Amount</th>
                      <th>Difference</th>
                      <th>{t('gst.common.status', 'Status')}</th>
                      <th>Source Docs</th>
                    </tr>
                  </thead>
                  <tbody>
                    {filteredReconLines.map((line) => (
                      <tr key={line.taxHead}>
                        <td><strong>{line.taxHead}</strong></td>
                        <td>₹{Number(line.accountingLedgerBalance).toFixed(2)}</td>
                        <td>₹{Number(line.statutoryReturnAmount).toFixed(2)}</td>
                        <td style={{ color: Number(line.difference) !== 0 ? '#b91c1c' : '#15803d' }}>
                          <strong>₹{Number(line.difference).toFixed(2)}</strong>
                        </td>
                        <td>
                          <span
                            className={`badge ${
                              line.status === 'MATCHED'
                                ? 'badge-posted'
                                : line.status === 'MISMATCH'
                                  ? 'badge-reversed'
                                  : ''
                            }`}
                          >
                            {line.status}
                          </span>
                        </td>
                        <td>{line.sourceDocumentIds?.length || 0}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          <div className="content-card" style={{ marginBottom: '20px' }}>
            <h4>{t('gstReturns.historyTitle', 'GST Return Revision History & Snapshots')}</h4>
            {history.length === 0 ? (
              <p className="empty-state">
                {t('gstReturns.noHistory', 'No return submissions recorded yet.')}
              </p>
            ) : (
              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>Return Type</th>
                      <th>Revision</th>
                      <th>{t('gst.common.status', 'Status')}</th>
                      <th>Reference</th>
                      <th>Generated At</th>
                      <th>Finalized At</th>
                      <th>{t('gst.common.actions', 'Actions')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {history.map((sub) => (
                      <tr key={sub.id}>
                        <td><strong>{sub.returnType}</strong></td>
                        <td>Rev #{sub.revisionNumber}</td>
                        <td>
                          <span
                            className={`badge ${
                              sub.status === 'FINALIZED' || sub.status === 'FILED'
                                ? 'badge-posted'
                                : sub.status === 'SUPERSEDED'
                                  ? 'badge-reversed'
                                  : ''
                            }`}
                          >
                            {sub.status}
                          </span>
                        </td>
                        <td>{sub.filingReference || '--'}</td>
                        <td>{sub.generatedAt || '--'}</td>
                        <td>{sub.finalizedAt || '--'}</td>
                        <td>
                          {sub.payloadJson && (
                            <button
                              type="button"
                              className="btn-secondary btn-sm"
                              onClick={() => setInspectedSnapshot(sub)}
                            >
                              {t('gstReturns.viewSnapshot', 'Inspect Snapshot')}
                            </button>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          {inspectedSnapshot && (
            <div className="content-card">
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '8px' }}>
                <h4 style={{ margin: 0 }}>
                  {inspectedSnapshot.returnType} Rev #{inspectedSnapshot.revisionNumber} ({inspectedSnapshot.status})
                </h4>
                <button
                  type="button"
                  className="btn-secondary btn-sm"
                  onClick={() => setInspectedSnapshot(null)}
                >
                  Close
                </button>
              </div>
              <pre
                style={{
                  background: '#f8fafc',
                  padding: '12px',
                  borderRadius: '6px',
                  overflowX: 'auto',
                  fontSize: '0.82em',
                  maxHeight: '320px',
                }}
              >
                {inspectedSnapshot.payloadJson}
              </pre>
            </div>
          )}
        </>
      )}
    </div>
  );
};
