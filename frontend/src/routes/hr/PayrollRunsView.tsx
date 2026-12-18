import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useHrApi } from '../../hooks/useHrApi';
import {
  PayrollPeriodResponse,
  PayrollRunItemResponse,
  PayrollRunResponse,
  PayrollRunStatus,
} from '../../types/hr';

interface PayrollRunsViewProps {
  onError: (msg: string | null) => void;
  onSuccess: (msg: string | null) => void;
}

const formatInr = (value?: number | null): string => {
  const num = Number(value ?? 0);
  return `₹${num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
};

const runStatusStyle = (status: PayrollRunStatus): React.CSSProperties => {
  switch (status) {
    case 'DRAFT':
      return { backgroundColor: '#f1f5f9', color: '#334155' };
    case 'CALCULATED':
      return { backgroundColor: '#fef3c7', color: '#92400e' };
    case 'SUBMITTED':
      return { backgroundColor: '#ffedd5', color: '#9a3412' };
    case 'APPROVED':
      return { backgroundColor: '#dcfce7', color: '#166534' };
    case 'FINALIZED':
      return { backgroundColor: '#166534', color: '#ffffff' };
    case 'CANCELLED':
      return { backgroundColor: '#fee2e2', color: '#991b1b' };
  }
};

export const PayrollRunsView: React.FC<PayrollRunsViewProps> = ({ onError, onSuccess }) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const hrApi = useHrApi();

  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);

  const [periods, setPeriods] = useState<PayrollPeriodResponse[]>([]);
  const [runs, setRuns] = useState<PayrollRunResponse[]>([]);
  const [selectedRun, setSelectedRun] = useState<PayrollRunResponse | null>(null);
  const [runItems, setRunItems] = useState<PayrollRunItemResponse[]>([]);
  const [selectedItem, setSelectedItem] = useState<PayrollRunItemResponse | null>(null);

  // Create Period form
  const now = new Date();
  const [periodYear, setPeriodYear] = useState(String(now.getFullYear()));
  const [periodMonth, setPeriodMonth] = useState(String(now.getMonth() + 1));
  const [periodName, setPeriodName] = useState('');

  // Action prompts
  const [showRejectBox, setShowRejectBox] = useState(false);
  const [rejectReason, setRejectReason] = useState('');
  const [showCancelBox, setShowCancelBox] = useState(false);
  const [cancelReason, setCancelReason] = useState('');
  const [showFinalizeConfirm, setShowFinalizeConfirm] = useState(false);

  const loadData = useCallback(async () => {
    if (!activeOrgId) return;
    setLoading(true);
    try {
      const [pList, rList] = await Promise.all([
        hrApi.listPayrollPeriods(activeOrgId),
        hrApi.listPayrollRuns(activeOrgId),
      ]);
      setPeriods(pList);
      setRuns(rList);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payroll.errors.loadFailed', 'Failed to load payroll data'));
    } finally {
      setLoading(false);
    }
  }, [activeOrgId, hrApi, onError, t]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const loadRunDetails = useCallback(
    async (runId: string) => {
      if (!activeOrgId) return;
      try {
        const [run, items] = await Promise.all([
          hrApi.getPayrollRun(activeOrgId, runId),
          hrApi.listPayrollRunItems(activeOrgId, runId),
        ]);
        setSelectedRun(run);
        setRunItems(items);
        setSelectedItem(null);
      } catch (err: unknown) {
        onError(err instanceof Error ? err.message : t('payroll.errors.loadRunFailed', 'Failed to load payroll run details'));
      }
    },
    [activeOrgId, hrApi, onError, t]
  );

  const refreshRunAndList = useCallback(
    async (run: PayrollRunResponse, successMessage: string) => {
      onSuccess(successMessage);
      setSelectedRun(run);
      setShowRejectBox(false);
      setRejectReason('');
      setShowCancelBox(false);
      setCancelReason('');
      setShowFinalizeConfirm(false);
      await loadData();
      if (activeOrgId) {
        const items = await hrApi.listPayrollRunItems(activeOrgId, run.id);
        setRunItems(items);
      }
    },
    [activeOrgId, hrApi, loadData, onSuccess]
  );

  const handleCreatePeriod = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.createPayrollPeriod(activeOrgId, {
        payrollYear: Number(periodYear),
        payrollMonth: Number(periodMonth),
        periodName: periodName.trim() || undefined,
      });
      setPeriodName('');
      onSuccess(t('payroll.messages.periodCreated', 'Payroll period created.'));
      await loadData();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payroll.errors.createPeriodFailed', 'Failed to create payroll period'));
    } finally {
      setSaving(false);
    }
  };

  const handleClosePeriod = async (periodId: string) => {
    if (!activeOrgId) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.closePayrollPeriod(activeOrgId, periodId);
      onSuccess(t('payroll.messages.periodClosed', 'Payroll period closed.'));
      await loadData();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payroll.errors.closePeriodFailed', 'Failed to close payroll period'));
    } finally {
      setSaving(false);
    }
  };

  const handleCreateRun = async (payrollPeriodId: string) => {
    if (!activeOrgId) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      const created = await hrApi.createPayrollRun(activeOrgId, { payrollPeriodId });
      await refreshRunAndList(created, t('payroll.messages.runCreated', 'Payroll run created.'));
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payroll.errors.createRunFailed', 'Failed to create payroll run'));
    } finally {
      setSaving(false);
    }
  };

  const handleCalculate = async (recalculate: boolean) => {
    if (!activeOrgId || !selectedRun) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      const updated = recalculate
        ? await hrApi.recalculatePayrollRun(activeOrgId, selectedRun.id)
        : await hrApi.calculatePayrollRun(activeOrgId, selectedRun.id);
      await refreshRunAndList(updated, t('payroll.messages.runCalculated', 'Payroll run calculated.'));
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payroll.errors.calculateFailed', 'Failed to calculate payroll run'));
    } finally {
      setSaving(false);
    }
  };

  const handleSubmit = async () => {
    if (!activeOrgId || !selectedRun) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      const updated = await hrApi.submitPayrollRun(activeOrgId, selectedRun.id);
      await refreshRunAndList(updated, t('payroll.messages.runSubmitted', 'Payroll run submitted for approval.'));
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payroll.errors.submitFailed', 'Failed to submit payroll run'));
    } finally {
      setSaving(false);
    }
  };

  const handleApprove = async () => {
    if (!activeOrgId || !selectedRun) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      const updated = await hrApi.approvePayrollRun(activeOrgId, selectedRun.id);
      await refreshRunAndList(updated, t('payroll.messages.runApproved', 'Payroll run approved.'));
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payroll.errors.approveFailed', 'Failed to approve payroll run'));
    } finally {
      setSaving(false);
    }
  };

  const handleReject = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !selectedRun) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      const updated = await hrApi.rejectPayrollRun(activeOrgId, selectedRun.id, { reason: rejectReason });
      await refreshRunAndList(updated, t('payroll.messages.runRejected', 'Payroll run rejected back to CALCULATED.'));
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payroll.errors.rejectFailed', 'Failed to reject payroll run'));
    } finally {
      setSaving(false);
    }
  };

  const handleFinalize = async () => {
    if (!activeOrgId || !selectedRun) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      const updated = await hrApi.finalizePayrollRun(activeOrgId, selectedRun.id);
      await refreshRunAndList(updated, t('payroll.messages.runFinalized', 'Payroll run finalized and locked.'));
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payroll.errors.finalizeFailed', 'Failed to finalize payroll run'));
    } finally {
      setSaving(false);
    }
  };

  const handleCancel = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !selectedRun) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      const updated = await hrApi.cancelPayrollRun(activeOrgId, selectedRun.id, { reason: cancelReason });
      await refreshRunAndList(updated, t('payroll.messages.runCancelled', 'Payroll run cancelled.'));
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payroll.errors.cancelFailed', 'Failed to cancel payroll run'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
      {/* Payroll Periods */}
      <div className="content-card">
        <h2 style={{ marginTop: 0 }}>{t('payroll.periods.title', 'Payroll Periods')}</h2>
        <form
          onSubmit={handleCreatePeriod}
          style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(170px, 1fr))', gap: '10px', marginBottom: '16px', alignItems: 'end' }}
        >
          <div>
            <label htmlFor="payroll-year">{t('payroll.periods.year', 'Year')}</label>
            <input
              id="payroll-year"
              type="number"
              min={2000}
              max={2100}
              value={periodYear}
              onChange={(e) => setPeriodYear(e.target.value)}
              required
            />
          </div>
          <div>
            <label htmlFor="payroll-month">{t('payroll.periods.month', 'Month (1-12)')}</label>
            <input
              id="payroll-month"
              type="number"
              min={1}
              max={12}
              value={periodMonth}
              onChange={(e) => setPeriodMonth(e.target.value)}
              required
            />
          </div>
          <div>
            <label htmlFor="payroll-period-name">{t('payroll.periods.nameOptional', 'Period Name (Optional)')}</label>
            <input
              id="payroll-period-name"
              type="text"
              placeholder="e.g. April 2026"
              value={periodName}
              onChange={(e) => setPeriodName(e.target.value)}
            />
          </div>
          <div>
            <button type="submit" className="btn-primary" disabled={saving}>
              {t('payroll.periods.create', 'Create Period')}
            </button>
          </div>
        </form>

        {loading && periods.length === 0 ? (
          <p>{t('loading', 'Loading...')}</p>
        ) : periods.length === 0 ? (
          <p style={{ color: '#64748b' }}>{t('payroll.periods.empty', 'No payroll periods yet. Create one to start a payroll run.')}</p>
        ) : (
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('payroll.periods.name', 'Period')}</th>
                <th>{t('payroll.periods.dates', 'Date Range')}</th>
                <th>{t('status', 'Status')}</th>
                <th>{t('actions', 'Actions')}</th>
              </tr>
            </thead>
            <tbody>
              {periods.map((p) => (
                <tr key={p.id}>
                  <td>{p.periodName}</td>
                  <td>{p.periodStart} – {p.periodEnd}</td>
                  <td>
                    <span
                      style={{
                        padding: '2px 8px',
                        borderRadius: '999px',
                        fontSize: '0.8rem',
                        fontWeight: 600,
                        backgroundColor: p.status === 'OPEN' ? '#dcfce7' : '#e2e8f0',
                        color: p.status === 'OPEN' ? '#166534' : '#334155',
                      }}
                    >
                      {p.status}
                    </span>
                  </td>
                  <td>
                    <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
                      {p.status === 'OPEN' && (
                        <>
                          <button
                            type="button"
                            className="btn-primary btn-sm"
                            disabled={saving}
                            onClick={() => handleCreateRun(p.id)}
                          >
                            {t('payroll.runs.createRun', 'Create Run')}
                          </button>
                          <button
                            type="button"
                            className="btn-secondary btn-sm"
                            disabled={saving}
                            onClick={() => handleClosePeriod(p.id)}
                          >
                            {t('payroll.periods.close', 'Close Period')}
                          </button>
                        </>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      {/* Payroll Runs List */}
      <div className="content-card">
        <h2 style={{ marginTop: 0 }}>{t('payroll.runs.title', 'Payroll Runs')}</h2>
        {runs.length === 0 ? (
          <p style={{ color: '#64748b' }}>{t('payroll.runs.empty', 'No payroll runs created yet.')}</p>
        ) : (
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('payroll.runs.period', 'Period')}</th>
                <th>{t('payroll.runs.runNumber', 'Run #')}</th>
                <th>{t('status', 'Status')}</th>
                <th>{t('payroll.runs.employees', 'Employees')}</th>
                <th>{t('payroll.runs.earnings', 'Earnings')}</th>
                <th>{t('payroll.runs.deductions', 'Deductions')}</th>
                <th>{t('payroll.runs.netPayable', 'Net Payable')}</th>
                <th>{t('actions', 'Actions')}</th>
              </tr>
            </thead>
            <tbody>
              {runs.map((r) => (
                <tr key={r.id} style={selectedRun?.id === r.id ? { backgroundColor: '#fff7ed' } : undefined}>
                  <td>{r.periodName}</td>
                  <td>#{r.runNumber}</td>
                  <td>
                    <span style={{ ...runStatusStyle(r.status), padding: '2px 8px', borderRadius: '999px', fontSize: '0.8rem', fontWeight: 600 }}>
                      {r.status}
                    </span>
                  </td>
                  <td>
                    {r.employeeCount}
                    {r.failedCount > 0 && (
                      <span style={{ marginLeft: '6px', color: '#b91c1c', fontWeight: 600 }}>
                        ({r.failedCount} {t('payroll.runs.failed', 'failed')})
                      </span>
                    )}
                  </td>
                  <td>{formatInr(r.totalEarnings)}</td>
                  <td>{formatInr(r.totalDeductions)}</td>
                  <td><strong>{formatInr(r.totalNetPayable)}</strong></td>
                  <td>
                    <button type="button" className="btn-secondary btn-sm" onClick={() => loadRunDetails(r.id)}>
                      {t('payroll.runs.open', 'Open')}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      {/* Selected Run Workbench */}
      {selectedRun && (
        <div className="content-card" style={{ border: '2px solid #FF6600' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px', marginBottom: '12px' }}>
            <div>
              <h2 style={{ margin: 0 }}>
                {selectedRun.periodName} — {t('payroll.runs.runNumber', 'Run #')}{selectedRun.runNumber}
              </h2>
              <div style={{ color: '#64748b', fontSize: '0.9rem' }}>
                {selectedRun.periodStart} – {selectedRun.periodEnd} ·{' '}
                <span style={{ ...runStatusStyle(selectedRun.status), padding: '2px 8px', borderRadius: '999px', fontSize: '0.8rem', fontWeight: 600 }}>
                  {selectedRun.status}
                </span>
              </div>
            </div>

            <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
              {selectedRun.status === 'DRAFT' && (
                <button type="button" className="btn-primary" disabled={saving} onClick={() => handleCalculate(false)}>
                  {t('payroll.actions.calculate', 'Calculate')}
                </button>
              )}
              {selectedRun.status === 'CALCULATED' && (
                <>
                  <button type="button" className="btn-secondary" disabled={saving} onClick={() => handleCalculate(true)}>
                    {t('payroll.actions.recalculate', 'Recalculate')}
                  </button>
                  <button type="button" className="btn-primary" disabled={saving || selectedRun.failedCount > 0} onClick={handleSubmit}>
                    {t('payroll.actions.submit', 'Submit for Approval')}
                  </button>
                </>
              )}
              {selectedRun.status === 'SUBMITTED' && (
                <>
                  <button type="button" className="btn-primary" disabled={saving} onClick={handleApprove}>
                    {t('payroll.actions.approve', 'Approve')}
                  </button>
                  <button type="button" className="btn-secondary" disabled={saving} onClick={() => { setShowRejectBox(true); setShowCancelBox(false); }}>
                    {t('payroll.actions.reject', 'Reject')}
                  </button>
                </>
              )}
              {selectedRun.status === 'APPROVED' && (
                <button type="button" className="btn-primary" disabled={saving} onClick={() => setShowFinalizeConfirm(true)}>
                  {t('payroll.actions.finalize', 'Finalize')}
                </button>
              )}
              {selectedRun.status !== 'FINALIZED' && selectedRun.status !== 'CANCELLED' && (
                <button type="button" className="btn-secondary" disabled={saving} onClick={() => { setShowCancelBox(true); setShowRejectBox(false); }}>
                  {t('payroll.actions.cancelRun', 'Cancel Run')}
                </button>
              )}
            </div>
          </div>

          {selectedRun.rejectionReason && (
            <div className="message error" style={{ marginBottom: '12px' }}>
              <strong>{t('payroll.runs.rejectionReason', 'Rejection Reason')}:</strong> {selectedRun.rejectionReason}
            </div>
          )}
          {selectedRun.cancellationReason && (
            <div className="message error" style={{ marginBottom: '12px' }}>
              <strong>{t('payroll.runs.cancellationReason', 'Cancellation Reason')}:</strong> {selectedRun.cancellationReason}
            </div>
          )}

          {showFinalizeConfirm && (
            <div style={{ padding: '12px', backgroundColor: '#fff7ed', border: '1px solid #FF6600', borderRadius: '6px', marginBottom: '12px' }}>
              <p style={{ margin: '0 0 8px' }}>
                {t('payroll.confirmFinalize', 'Finalizing locks this payroll run permanently and cannot be undone. Proceed?')}
              </p>
              <div style={{ display: 'flex', gap: '8px' }}>
                <button type="button" className="btn-primary btn-sm" disabled={saving} onClick={handleFinalize}>
                  {t('payroll.actions.confirmFinalize', 'Confirm Finalize')}
                </button>
                <button type="button" className="btn-secondary btn-sm" onClick={() => setShowFinalizeConfirm(false)}>
                  {t('cancel', 'Cancel')}
                </button>
              </div>
            </div>
          )}

          {showRejectBox && (
            <form onSubmit={handleReject} style={{ padding: '12px', backgroundColor: '#fef2f2', borderRadius: '6px', marginBottom: '12px' }}>
              <label htmlFor="reject-reason">{t('payroll.runs.rejectReasonPrompt', 'Reason for rejection')}</label>
              <div style={{ display: 'flex', gap: '8px', marginTop: '6px' }}>
                <input
                  id="reject-reason"
                  type="text"
                  value={rejectReason}
                  onChange={(e) => setRejectReason(e.target.value)}
                  required
                  style={{ flex: 1 }}
                />
                <button type="submit" className="btn-primary btn-sm" disabled={saving}>
                  {t('payroll.actions.confirmReject', 'Confirm Reject')}
                </button>
                <button type="button" className="btn-secondary btn-sm" onClick={() => setShowRejectBox(false)}>
                  {t('cancel', 'Cancel')}
                </button>
              </div>
            </form>
          )}

          {showCancelBox && (
            <form onSubmit={handleCancel} style={{ padding: '12px', backgroundColor: '#fef2f2', borderRadius: '6px', marginBottom: '12px' }}>
              <label htmlFor="cancel-reason">{t('payroll.runs.cancelReasonPrompt', 'Reason for cancellation')}</label>
              <div style={{ display: 'flex', gap: '8px', marginTop: '6px' }}>
                <input
                  id="cancel-reason"
                  type="text"
                  value={cancelReason}
                  onChange={(e) => setCancelReason(e.target.value)}
                  required
                  style={{ flex: 1 }}
                />
                <button type="submit" className="btn-primary btn-sm" disabled={saving}>
                  {t('payroll.actions.confirmCancel', 'Confirm Cancel')}
                </button>
                <button type="button" className="btn-secondary btn-sm" onClick={() => setShowCancelBox(false)}>
                  {t('cancel', 'Cancel')}
                </button>
              </div>
            </form>
          )}

          {/* Summary KPI Strip */}
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: '10px', marginBottom: '16px' }}>
            <div style={{ padding: '10px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
              <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('payroll.runs.earnings', 'Total Earnings')}</div>
              <div style={{ fontWeight: 700, fontSize: '1.05rem' }}>{formatInr(selectedRun.totalEarnings)}</div>
            </div>
            <div style={{ padding: '10px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
              <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('payroll.runs.deductions', 'Total Deductions')}</div>
              <div style={{ fontWeight: 700, fontSize: '1.05rem' }}>{formatInr(selectedRun.totalDeductions)}</div>
            </div>
            <div style={{ padding: '10px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
              <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('payroll.runs.employerContrib', 'Employer Contributions')}</div>
              <div style={{ fontWeight: 700, fontSize: '1.05rem' }}>{formatInr(selectedRun.totalEmployerContributions)}</div>
            </div>
            <div style={{ padding: '10px', backgroundColor: '#fff7ed', borderRadius: '6px' }}>
              <div style={{ fontSize: '0.8rem', color: '#9a3412' }}>{t('payroll.runs.netPayable', 'Total Net Payable')}</div>
              <div style={{ fontWeight: 700, fontSize: '1.05rem', color: '#9a3412' }}>{formatInr(selectedRun.totalNetPayable)}</div>
            </div>
            <div style={{ padding: '10px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
              <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('payroll.runs.taxableEarnings', 'Taxable Earnings')}</div>
              <div style={{ fontWeight: 700, fontSize: '1.05rem' }}>{formatInr(selectedRun.totalTaxableEarnings)}</div>
            </div>
          </div>

          {/* Employee-wise items */}
          <h3>{t('payroll.items.title', 'Employee Calculations')}</h3>
          {runItems.length === 0 ? (
            <p style={{ color: '#64748b' }}>{t('payroll.items.empty', 'Run calculation to populate employee-wise payroll items.')}</p>
          ) : (
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('hr.fields.employeeCode', 'Code')}</th>
                  <th>{t('hr.fields.name', 'Employee')}</th>
                  <th>{t('payroll.items.structure', 'Structure')}</th>
                  <th>{t('payroll.items.days', 'Days')}</th>
                  <th>{t('payroll.runs.earnings', 'Earnings')}</th>
                  <th>{t('payroll.runs.deductions', 'Deductions')}</th>
                  <th>{t('payroll.runs.netPayable', 'Net Payable')}</th>
                  <th>{t('status', 'Status')}</th>
                  <th>{t('actions', 'Actions')}</th>
                </tr>
              </thead>
              <tbody>
                {runItems.map((item) => (
                  <tr key={item.id} style={item.calculationStatus === 'FAILED' ? { backgroundColor: '#fef2f2' } : undefined}>
                    <td>{item.employeeCode}</td>
                    <td>
                      <div>{item.employeeName}</div>
                      {item.calculationStatus === 'FAILED' && item.errorMessage && (
                        <div style={{ color: '#b91c1c', fontSize: '0.82rem', marginTop: '4px' }}>
                          {item.errorMessage}
                        </div>
                      )}
                    </td>
                    <td>{item.structureCode || '—'}</td>
                    <td>{item.eligibleDays}/{item.totalPeriodDays}</td>
                    <td>{formatInr(item.totalEarnings)}</td>
                    <td>{formatInr(item.totalDeductions)}</td>
                    <td><strong>{formatInr(item.netPayable)}</strong></td>
                    <td>
                      <span
                        style={{
                          padding: '2px 8px',
                          borderRadius: '999px',
                          fontSize: '0.8rem',
                          fontWeight: 600,
                          backgroundColor: item.calculationStatus === 'CALCULATED' ? '#dcfce7' : '#fee2e2',
                          color: item.calculationStatus === 'CALCULATED' ? '#166534' : '#991b1b',
                        }}
                      >
                        {item.calculationStatus}
                      </span>
                    </td>
                    <td>
                      {item.lines && item.lines.length > 0 && (
                        <button type="button" className="btn-secondary btn-sm" onClick={() => setSelectedItem(item)}>
                          {t('payroll.items.breakdown', 'Breakdown')}
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}

          {/* Component-level breakdown */}
          {selectedItem && (
            <div style={{ marginTop: '16px', padding: '12px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '8px' }}>
                <h4 style={{ margin: 0 }}>
                  {t('payroll.items.breakdownFor', 'Component Breakdown')}: {selectedItem.employeeCode} – {selectedItem.employeeName}
                </h4>
                <button type="button" className="btn-secondary btn-sm" onClick={() => setSelectedItem(null)}>
                  {t('close', 'Close')}
                </button>
              </div>
              <table className="data-table">
                <thead>
                  <tr>
                    <th>{t('payroll.lines.segment', 'Segment')}</th>
                    <th>{t('payroll.lines.component', 'Component')}</th>
                    <th>{t('payroll.lines.category', 'Category')}</th>
                    <th>{t('payroll.lines.method', 'Method')}</th>
                    <th>{t('payroll.lines.taxable', 'Taxable')}</th>
                    <th>{t('payroll.lines.amount', 'Calculated')}</th>
                  </tr>
                </thead>
                <tbody>
                  {selectedItem.lines.map((line) => (
                    <tr key={line.id}>
                      <td>{line.segmentStart} – {line.segmentEnd} ({line.segmentDays}d)</td>
                      <td>{line.componentCode} · {line.componentName}</td>
                      <td>{line.category}</td>
                      <td>{line.calculationMethod}</td>
                      <td>{line.taxable ? t('yes', 'Yes') : t('no', 'No')}</td>
                      <td><strong>{formatInr(line.calculatedAmount)}</strong></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </div>
  );
};

export default PayrollRunsView;
