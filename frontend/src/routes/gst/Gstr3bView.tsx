import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useApi } from '../../hooks/useApi';
import { GstReturnPeriodGenerator } from './GstReturnPeriodGenerator';
import {
  Gstr3bReportResponse,
  GstReturnPeriod,
  GstReturnSubmission,
} from '../../types/gst';

export const Gstr3bView: React.FC = () => {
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
  const [report, setReport] = useState<Gstr3bReportResponse | null>(null);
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

  const loadGstr3bData = useCallback(async () => {
    if (!activeOrgId || !selectedPeriodId) {
      setReport(null);
      setSubmissions([]);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const [repRes, histRes]: [Gstr3bReportResponse, GstReturnSubmission[]] =
        await Promise.all([
          request(
            'GET',
            `/api/gst/returns/gstr3b?organizationId=${activeOrgId}&returnPeriodId=${selectedPeriodId}`
          ),
          request(
            'GET',
            `/api/gst/returns/history?organizationId=${activeOrgId}&returnPeriodId=${selectedPeriodId}`
          ),
        ]);
      setReport(repRes || null);
      const gstr3bSubs = Array.isArray(histRes)
        ? histRes.filter((s) => s.returnType === 'GSTR3B')
        : [];
      setSubmissions(gstr3bSubs);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load GSTR-3B data');
    } finally {
      setLoading(false);
    }
  }, [activeOrgId, selectedPeriodId, request]);

  useEffect(() => {
    loadPeriods();
  }, [loadPeriods]);

  useEffect(() => {
    loadGstr3bData();
  }, [loadGstr3bData]);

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
      const url = `/api/gst/returns/gstr3b/${action}?organizationId=${activeOrgId}&returnPeriodId=${selectedPeriodId}`;
      const body = action === 'finalize' && filingRef.trim() ? { filingReference: filingRef.trim() } : undefined;
      const res: GstReturnSubmission = await request('POST', url, body);
      setSuccess(`GSTR-3B rev ${res.revisionNumber} ${res.status}`);
      await loadGstr3bData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : `Failed to ${action} GSTR-3B`);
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
              {t('gstReturns.gstr3bTitle', 'GSTR-3B Summary & Tax Utilization')}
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
            <label htmlFor="gstr3b-period-select">
              {t('gstItc.periodLabel', 'Return Period')}
            </label>
            <select
              id="gstr3b-period-select"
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
          <button type="button" className="btn-secondary btn-sm" onClick={loadGstr3bData}>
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
          {!report.statutoryReviewComplete && (
            <div className="message error" role="status" style={{ background: '#fffbeb', color: '#92400e', borderColor: '#f59e0b' }}>
              {t(
                'gstReturns.pendingReviewWarning',
                'Statutory ITC review is incomplete for this period. Pending-review ITC is excluded from claimable ITC.'
              )}
            </div>
          )}

          <div className="content-card" style={{ marginBottom: '20px' }}>
            <h4>{t('gstReturns.table31', 'Table 3.1 — Outward Supplies & Inward RCM')}</h4>
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Nature of Supplies</th>
                    <th>Taxable Value</th>
                    <th>IGST</th>
                    <th>CGST</th>
                    <th>SGST</th>
                    <th>Cess</th>
                  </tr>
                </thead>
                <tbody>
                  {[
                    { label: '(a) Outward Taxable Supplies', row: report.table31.outwardTaxableSupplies },
                    { label: '(b) Outward Zero-Rated Supplies', row: report.table31.outwardZeroRatedSupplies },
                    { label: '(c) Nil-Rated / Exempt / Non-GST Outward', row: report.table31.outwardNilExemptNonGstSupplies },
                    { label: '(d) Inward Supplies (Reverse Charge)', row: report.table31.inwardReverseChargeSupplies },
                  ].map((item) => (
                    <tr key={item.label}>
                      <td><strong>{item.label}</strong></td>
                      <td>₹{Number(item.row.taxableValue).toFixed(2)}</td>
                      <td>₹{Number(item.row.igst).toFixed(2)}</td>
                      <td>₹{Number(item.row.cgst).toFixed(2)}</td>
                      <td>₹{Number(item.row.sgst).toFixed(2)}</td>
                      <td>₹{Number(item.row.cess).toFixed(2)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          <div className="content-card" style={{ marginBottom: '20px' }}>
            <h4>{t('gstReturns.table32', 'Table 3.2 — Inter-State Unregistered Supplies')}</h4>
            <p style={{ margin: 0 }}>
              Taxable Value: <strong>₹{Number(report.table32.unregisteredInterStateTaxableValue).toFixed(2)}</strong>
              {' • '}
              IGST: <strong>₹{Number(report.table32.unregisteredInterStateIgst).toFixed(2)}</strong>
            </p>
          </div>

          <div className="content-card" style={{ marginBottom: '20px' }}>
            <h4>{t('gstReturns.table4', 'Table 4 — Eligible, Reversed, Pending & Ineligible ITC')}</h4>
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Details</th>
                    <th>IGST</th>
                    <th>CGST</th>
                    <th>SGST</th>
                    <th>Cess</th>
                  </tr>
                </thead>
                <tbody>
                  <tr>
                    <td>(A)(3) Inward RCM Eligible ITC</td>
                    <td>₹{Number(report.table4.rcmEligibleItcIgst).toFixed(2)}</td>
                    <td>₹{Number(report.table4.rcmEligibleItcCgst).toFixed(2)}</td>
                    <td>₹{Number(report.table4.rcmEligibleItcSgst).toFixed(2)}</td>
                    <td>₹{Number(report.table4.rcmEligibleItcCess).toFixed(2)}</td>
                  </tr>
                  <tr>
                    <td>(A)(5) All Other Eligible ITC</td>
                    <td>₹{Number(report.table4.otherEligibleItcIgst).toFixed(2)}</td>
                    <td>₹{Number(report.table4.otherEligibleItcCgst).toFixed(2)}</td>
                    <td>₹{Number(report.table4.otherEligibleItcSgst).toFixed(2)}</td>
                    <td>₹{Number(report.table4.otherEligibleItcCess).toFixed(2)}</td>
                  </tr>
                  <tr>
                    <td>(B) ITC Reversed</td>
                    <td>₹{Number(report.table4.reversedItcIgst).toFixed(2)}</td>
                    <td>₹{Number(report.table4.reversedItcCgst).toFixed(2)}</td>
                    <td>₹{Number(report.table4.reversedItcSgst).toFixed(2)}</td>
                    <td>₹{Number(report.table4.reversedItcCess).toFixed(2)}</td>
                  </tr>
                  <tr style={{ background: '#fff7ed' }}>
                    <td><strong>(C) Net Claimable ITC</strong></td>
                    <td><strong>₹{Number(report.table4.netClaimableItcIgst).toFixed(2)}</strong></td>
                    <td><strong>₹{Number(report.table4.netClaimableItcCgst).toFixed(2)}</strong></td>
                    <td><strong>₹{Number(report.table4.netClaimableItcSgst).toFixed(2)}</strong></td>
                    <td><strong>₹{Number(report.table4.netClaimableItcCess).toFixed(2)}</strong></td>
                  </tr>
                  <tr>
                    <td>Pending-Review ITC (Excluded)</td>
                    <td>₹{Number(report.table4.pendingReviewItcIgst).toFixed(2)}</td>
                    <td>₹{Number(report.table4.pendingReviewItcCgst).toFixed(2)}</td>
                    <td>₹{Number(report.table4.pendingReviewItcSgst).toFixed(2)}</td>
                    <td>₹{Number(report.table4.pendingReviewItcCess).toFixed(2)}</td>
                  </tr>
                  <tr>
                    <td>(D) Ineligible ITC</td>
                    <td>₹{Number(report.table4.ineligibleItcIgst).toFixed(2)}</td>
                    <td>₹{Number(report.table4.ineligibleItcCgst).toFixed(2)}</td>
                    <td>₹{Number(report.table4.ineligibleItcSgst).toFixed(2)}</td>
                    <td>₹{Number(report.table4.ineligibleItcCess).toFixed(2)}</td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>

          <div className="content-card" style={{ marginBottom: '20px' }}>
            <h4>{t('gstReturns.table5', 'Table 5 — Exempt, Nil-Rated & Non-GST Inward Supplies')}</h4>
            <p style={{ margin: 0 }}>
              Exempt: <strong>₹{Number(report.table5.inwardExemptSupplies).toFixed(2)}</strong>
              {' • '}
              Nil-Rated: <strong>₹{Number(report.table5.inwardNilRatedSupplies).toFixed(2)}</strong>
              {' • '}
              Non-GST: <strong>₹{Number(report.table5.inwardNonGstSupplies).toFixed(2)}</strong>
            </p>
          </div>

          <div className="content-card" style={{ borderLeft: '4px solid #FF6600' }}>
            <h4>{t('gstReturns.table61', 'Table 6.1 — Tax Payable, ITC Utilization & Cash Payable')}</h4>
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Tax Head</th>
                    <th>Paid via IGST ITC</th>
                    <th>Paid via CGST ITC</th>
                    <th>Paid via SGST ITC</th>
                    <th>Paid via Cess ITC</th>
                    <th>Output Cash</th>
                    <th>RCM Cash</th>
                  </tr>
                </thead>
                <tbody>
                  <tr>
                    <td><strong>IGST</strong></td>
                    <td>₹{Number(report.table61Utilization.igstPaidByIgstItc).toFixed(2)}</td>
                    <td>₹{Number(report.table61Utilization.igstPaidByCgstItc).toFixed(2)}</td>
                    <td>₹{Number(report.table61Utilization.igstPaidBySgstItc).toFixed(2)}</td>
                    <td>--</td>
                    <td>₹{Number(report.table61Utilization.cashPayableOutputIgst).toFixed(2)}</td>
                    <td>₹{Number(report.table61Utilization.cashPayableRcmIgst).toFixed(2)}</td>
                  </tr>
                  <tr>
                    <td><strong>CGST</strong></td>
                    <td>₹{Number(report.table61Utilization.cgstPaidByIgstItc).toFixed(2)}</td>
                    <td>₹{Number(report.table61Utilization.cgstPaidByCgstItc).toFixed(2)}</td>
                    <td>--</td>
                    <td>--</td>
                    <td>₹{Number(report.table61Utilization.cashPayableOutputCgst).toFixed(2)}</td>
                    <td>₹{Number(report.table61Utilization.cashPayableRcmCgst).toFixed(2)}</td>
                  </tr>
                  <tr>
                    <td><strong>SGST</strong></td>
                    <td>₹{Number(report.table61Utilization.sgstPaidByIgstItc).toFixed(2)}</td>
                    <td>--</td>
                    <td>₹{Number(report.table61Utilization.sgstPaidBySgstItc).toFixed(2)}</td>
                    <td>--</td>
                    <td>₹{Number(report.table61Utilization.cashPayableOutputSgst).toFixed(2)}</td>
                    <td>₹{Number(report.table61Utilization.cashPayableRcmSgst).toFixed(2)}</td>
                  </tr>
                  <tr>
                    <td><strong>Cess</strong></td>
                    <td>--</td>
                    <td>--</td>
                    <td>--</td>
                    <td>₹{Number(report.table61Utilization.cessPaidByCessItc).toFixed(2)}</td>
                    <td>₹{Number(report.table61Utilization.cashPayableOutputCess).toFixed(2)}</td>
                    <td>₹{Number(report.table61Utilization.cashPayableRcmCess).toFixed(2)}</td>
                  </tr>
                </tbody>
              </table>
            </div>
            <div style={{ display: 'flex', gap: '24px', marginTop: '12px', flexWrap: 'wrap' }}>
              <span>
                Total ITC Utilized: <strong>₹{Number(report.table61Utilization.totalItcUtilized).toFixed(2)}</strong>
              </span>
              <span>
                Total Cash Payable: <strong style={{ color: '#FF6600' }}>₹{Number(report.table61Utilization.totalCashPayable).toFixed(2)}</strong>
              </span>
            </div>
          </div>
        </>
      ) : null}
    </div>
  );
};
