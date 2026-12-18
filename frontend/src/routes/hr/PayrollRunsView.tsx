import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useHrApi } from '../../hooks/useHrApi';
import {
  CoaAccountOption,
  PayrollAccountingRecordResponse,
  PayrollEmployeePayableResponse,
  PayrollPaymentAllocationResponse,
  PayrollPeriodResponse,
  PayrollReconciliationResponse,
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

  // Stage 13E: Accounting, Disbursements & Reconciliation
  const [coaAccounts, setCoaAccounts] = useState<CoaAccountOption[]>([]);
  const [accrual, setAccrual] = useState<PayrollAccountingRecordResponse | null>(null);
  const [payables, setPayables] = useState<PayrollEmployeePayableResponse[]>([]);
  const [allocations, setAllocations] = useState<PayrollPaymentAllocationResponse[]>([]);
  const [reconciliation, setReconciliation] = useState<PayrollReconciliationResponse | null>(null);

  const [accrualDate, setAccrualDate] = useState(new Date().toISOString().slice(0, 10));
  const [netPayableAcctId, setNetPayableAcctId] = useState('');
  const [empContribPayAcctId, setEmpContribPayAcctId] = useState('');
  const [empContribExpAcctId, setEmpContribExpAcctId] = useState('');
  const [accrualNarration, setAccrualNarration] = useState('');
  const [showPostAccrualConfirm, setShowPostAccrualConfirm] = useState(false);
  const [showReverseAccrualBox, setShowReverseAccrualBox] = useState(false);
  const [reverseAccrualReason, setReverseAccrualReason] = useState('');

  const [payingItem, setPayingItem] = useState<PayrollEmployeePayableResponse | null>(null);
  const [payAccountId, setPayAccountId] = useState('');
  const [payAmount, setPayAmount] = useState('');
  const [payDate, setPayDate] = useState(new Date().toISOString().slice(0, 10));
  const [payRef, setPayRef] = useState('');
  const [reversingAllocId, setReversingAllocId] = useState<string | null>(null);
  const [reverseAllocReason, setReverseAllocReason] = useState('');

  const loadRunFinance = useCallback(
    async (run: PayrollRunResponse) => {
      if (!activeOrgId || run.status !== 'FINALIZED') {
        setAccrual(null);
        setPayables([]);
        setAllocations([]);
        setReconciliation(null);
        return;
      }
      const [accRes, payRes, allocRes, reconRes] = await Promise.all([
        hrApi.getPayrollAccrualByRun(activeOrgId, run.id).catch(() => null),
        hrApi.getPayrollRunPayables(activeOrgId, run.id).catch(() => []),
        hrApi.listPayrollRunAllocations(activeOrgId, run.id).catch(() => []),
        hrApi.getPayrollReconciliation(activeOrgId, run.id).catch(() => null),
      ]);
      setAccrual(accRes);
      setPayables(payRes);
      setAllocations(allocRes);
      setReconciliation(reconRes);
    },
    [activeOrgId, hrApi]
  );

  const loadData = useCallback(async () => {
    if (!activeOrgId) return;
    setLoading(true);
    try {
      const [pList, rList, coaList] = await Promise.all([
        hrApi.listPayrollPeriods(activeOrgId),
        hrApi.listPayrollRuns(activeOrgId),
        hrApi.listCoaAccounts(activeOrgId).catch(() => []),
      ]);
      setPeriods(pList);
      setRuns(rList);
      setCoaAccounts(coaList.filter((a) => a.active !== false && a.isActive !== false));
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
        await loadRunFinance(run);
      } catch (err: unknown) {
        onError(err instanceof Error ? err.message : t('payroll.errors.loadRunFailed', 'Failed to load payroll run details'));
      }
    },
    [activeOrgId, hrApi, loadRunFinance, onError, t]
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
        await loadRunFinance(run);
      }
    },
    [activeOrgId, hrApi, loadData, loadRunFinance, onSuccess]
  );

  const handlePostAccrual = async () => {
    if (!activeOrgId || !selectedRun || !netPayableAcctId) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.postPayrollAccrual(activeOrgId, selectedRun.id, {
        postingDate: accrualDate || undefined,
        netSalaryPayableAccountId: netPayableAcctId,
        employerContributionPayableAccountId: empContribPayAcctId || undefined,
        employerContributionExpenseAccountId: empContribExpAcctId || undefined,
        narration: accrualNarration.trim() || undefined,
      });
      setShowPostAccrualConfirm(false);
      onSuccess(t('payroll.accounting.accrualPosted', 'Payroll accrual posted to General Ledger.'));
      await loadRunFinance(selectedRun);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payroll.accounting.accrualError', 'Failed to post payroll accrual'));
    } finally {
      setSaving(false);
    }
  };

  const handleReverseAccrual = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !selectedRun) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.reversePayrollAccrual(activeOrgId, selectedRun.id, { reason: reverseAccrualReason });
      setShowReverseAccrualBox(false);
      setReverseAccrualReason('');
      onSuccess(t('payroll.accounting.accrualReversed', 'Payroll accrual reversed.'));
      await loadRunFinance(selectedRun);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payroll.accounting.reverseAccrualError', 'Failed to reverse payroll accrual'));
    } finally {
      setSaving(false);
    }
  };

  const handleDisburse = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !selectedRun || !payingItem || !payAccountId) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.disbursePayrollSalary(activeOrgId, {
        payrollRunId: selectedRun.id,
        payrollRunItemId: payingItem.payrollRunItemId,
        paymentAccountId: payAccountId,
        paymentAmount: Number(payAmount),
        paymentDate: payDate,
        paymentReference: payRef.trim() || undefined,
      });
      setPayingItem(null);
      setPayAmount('');
      setPayRef('');
      onSuccess(t('payroll.disbursements.posted', 'Salary payment voucher posted.'));
      await loadRunFinance(selectedRun);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payroll.disbursements.error', 'Failed to post salary payment'));
    } finally {
      setSaving(false);
    }
  };

  const handleReverseAllocation = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !selectedRun || !reversingAllocId) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.reversePayrollDisbursement(activeOrgId, reversingAllocId, { reason: reverseAllocReason });
      setReversingAllocId(null);
      setReverseAllocReason('');
      onSuccess(t('payroll.disbursements.reversed', 'Salary payment reversed and payable restored.'));
      await loadRunFinance(selectedRun);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payroll.disbursements.reverseError', 'Failed to reverse salary payment'));
    } finally {
      setSaving(false);
    }
  };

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

          {/* Stage 13E: Accounting Accrual, Disbursements & Reconciliation (FINALIZED runs) */}
          {selectedRun.status === 'FINALIZED' && (
            <div style={{ marginTop: '20px', display: 'flex', flexDirection: 'column', gap: '16px', borderTop: '2px solid #e2e8f0', paddingTop: '16px' }}>
              {/* Accounting Accrual */}
              <div style={{ padding: '12px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
                <h3 style={{ marginTop: 0 }}>{t('payroll.accounting.title', 'Accounting Accrual')}</h3>
                {!accrual ? (
                  <div style={{ display: 'flex', flexDirection: 'column', gap: '10px' }}>
                    <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '10px' }}>
                      <div>
                        <label htmlFor="accrual-date">{t('payroll.accounting.postingDate', 'Posting Date')}</label>
                        <input id="accrual-date" type="date" value={accrualDate} onChange={(e) => setAccrualDate(e.target.value)} required />
                      </div>
                      <div>
                        <label htmlFor="net-payable-acct">{t('payroll.accounting.netPayableAccount', 'Net Salary Payable Account')}</label>
                        <select id="net-payable-acct" value={netPayableAcctId} onChange={(e) => setNetPayableAcctId(e.target.value)}>
                          <option value="">{t('select', 'Select...')}</option>
                          {coaAccounts.filter((a) => a.accountType === 'LIABILITY').map((a) => (
                            <option key={a.id} value={a.id}>{a.accountCode} - {a.accountName}</option>
                          ))}
                        </select>
                      </div>
                      <div>
                        <label htmlFor="emp-contrib-pay-acct">{t('payroll.accounting.empContribPayableAccount', 'Employer Contrib. Payable (Optional)')}</label>
                        <select id="emp-contrib-pay-acct" value={empContribPayAcctId} onChange={(e) => setEmpContribPayAcctId(e.target.value)}>
                          <option value="">{t('none', 'None')}</option>
                          {coaAccounts.filter((a) => a.accountType === 'LIABILITY').map((a) => (
                            <option key={a.id} value={a.id}>{a.accountCode} - {a.accountName}</option>
                          ))}
                        </select>
                      </div>
                      <div>
                        <label htmlFor="emp-contrib-exp-acct">{t('payroll.accounting.empContribExpenseAccount', 'Employer Contrib. Expense (Optional)')}</label>
                        <select id="emp-contrib-exp-acct" value={empContribExpAcctId} onChange={(e) => setEmpContribExpAcctId(e.target.value)}>
                          <option value="">{t('none', 'None')}</option>
                          {coaAccounts.filter((a) => a.accountType === 'EXPENSE').map((a) => (
                            <option key={a.id} value={a.id}>{a.accountCode} - {a.accountName}</option>
                          ))}
                        </select>
                      </div>
                      <div>
                        <label htmlFor="accrual-narration">{t('payroll.accounting.narration', 'Narration')}</label>
                        <input id="accrual-narration" type="text" value={accrualNarration} onChange={(e) => setAccrualNarration(e.target.value)} />
                      </div>
                    </div>
                    {!showPostAccrualConfirm ? (
                      <div>
                        <button type="button" className="btn-primary" disabled={saving || !netPayableAcctId} onClick={() => setShowPostAccrualConfirm(true)}>
                          {t('payroll.accounting.postAccrual', 'Post Accrual to GL')}
                        </button>
                      </div>
                    ) : (
                      <div style={{ padding: '10px', backgroundColor: '#fff7ed', border: '1px solid #FF6600', borderRadius: '6px' }}>
                        <p style={{ margin: '0 0 8px' }}>{t('payroll.accounting.confirmPost', 'Post payroll accrual journal entry to General Ledger?')}</p>
                        <div style={{ display: 'flex', gap: '8px' }}>
                          <button type="button" className="btn-primary btn-sm" disabled={saving} onClick={handlePostAccrual}>
                            {t('payroll.accounting.confirmPostBtn', 'Confirm Post Accrual')}
                          </button>
                          <button type="button" className="btn-secondary btn-sm" onClick={() => setShowPostAccrualConfirm(false)}>
                            {t('cancel', 'Cancel')}
                          </button>
                        </div>
                      </div>
                    )}
                  </div>
                ) : (
                  <div>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '10px' }}>
                      <div>
                        <strong>{t('payroll.accounting.journalEntry', 'Journal Entry')}:</strong> {accrual.journalEntryNumber || accrual.journalEntryId} ·{' '}
                        <strong>{t('payroll.accounting.postingDate', 'Posting Date')}:</strong> {accrual.postingDate} ·{' '}
                        <span style={{ padding: '2px 8px', borderRadius: '999px', fontSize: '0.8rem', fontWeight: 600, backgroundColor: accrual.postingStatus === 'POSTED' ? '#dcfce7' : '#fee2e2', color: accrual.postingStatus === 'POSTED' ? '#166534' : '#991b1b' }}>
                          {accrual.postingStatus}
                        </span>
                      </div>
                      {accrual.postingStatus === 'POSTED' && (
                        <button type="button" className="btn-secondary btn-sm" disabled={saving} onClick={() => setShowReverseAccrualBox(true)}>
                          {t('payroll.accounting.reverseAccrual', 'Reverse Accrual')}
                        </button>
                      )}
                    </div>
                    {accrual.reversalReason && (
                      <div className="message error" style={{ marginTop: '8px' }}>
                        <strong>{t('payroll.accounting.reversalReason', 'Reversal Reason')}:</strong> {accrual.reversalReason}
                      </div>
                    )}
                    {showReverseAccrualBox && (
                      <form onSubmit={handleReverseAccrual} style={{ marginTop: '10px', padding: '10px', backgroundColor: '#fef2f2', borderRadius: '6px' }}>
                        <label htmlFor="reverse-accrual-reason">{t('payroll.accounting.reverseAccrualPrompt', 'Reason for reversing accrual')}</label>
                        <div style={{ display: 'flex', gap: '8px', marginTop: '6px' }}>
                          <input id="reverse-accrual-reason" type="text" value={reverseAccrualReason} onChange={(e) => setReverseAccrualReason(e.target.value)} required style={{ flex: 1 }} />
                          <button type="submit" className="btn-primary btn-sm" disabled={saving}>
                            {t('payroll.accounting.confirmReverseAccrual', 'Confirm Reverse Accrual')}
                          </button>
                          <button type="button" className="btn-secondary btn-sm" onClick={() => setShowReverseAccrualBox(false)}>
                            {t('cancel', 'Cancel')}
                          </button>
                        </div>
                      </form>
                    )}
                  </div>
                )}
              </div>

              {/* Disbursements */}
              {accrual && accrual.postingStatus === 'POSTED' && (
                <div style={{ padding: '12px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
                  <h3 style={{ marginTop: 0 }}>{t('payroll.disbursements.title', 'Salary Disbursements')}</h3>
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>{t('hr.fields.employeeCode', 'Code')}</th>
                        <th>{t('hr.fields.name', 'Employee')}</th>
                        <th>{t('payroll.runs.netPayable', 'Net Payable')}</th>
                        <th>{t('payroll.disbursements.paid', 'Paid')}</th>
                        <th>{t('payroll.disbursements.reversed', 'Reversed')}</th>
                        <th>{t('payroll.disbursements.outstanding', 'Outstanding')}</th>
                        <th>{t('actions', 'Actions')}</th>
                      </tr>
                    </thead>
                    <tbody>
                      {payables.map((p) => (
                        <tr key={p.payrollRunItemId}>
                          <td>{p.employeeCode}</td>
                          <td>{p.employeeName}</td>
                          <td>{formatInr(p.netPayable)}</td>
                          <td>{formatInr(p.paidAmount)}</td>
                          <td>{formatInr(p.reversedAmount)}</td>
                          <td><strong>{formatInr(p.outstandingPayable)}</strong></td>
                          <td>
                            {!p.fullyPaid ? (
                              <button
                                type="button"
                                className="btn-primary btn-sm"
                                disabled={saving}
                                onClick={() => {
                                  setPayingItem(p);
                                  setPayAmount(String(p.outstandingPayable));
                                }}
                              >
                                {t('payroll.disbursements.pay', 'Pay Salary')}
                              </button>
                            ) : (
                              <span style={{ color: '#166534', fontWeight: 600 }}>{t('payroll.disbursements.fullyPaid', 'Paid')}</span>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>

                  {payingItem && (
                    <form onSubmit={handleDisburse} style={{ marginTop: '12px', padding: '12px', backgroundColor: '#fff7ed', border: '1px solid #FF6600', borderRadius: '6px' }}>
                      <h4 style={{ margin: '0 0 8px' }}>
                        {t('payroll.disbursements.payFor', 'Pay Salary')}: {payingItem.employeeCode} – {payingItem.employeeName}
                      </h4>
                      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))', gap: '8px', alignItems: 'end' }}>
                        <div>
                          <label htmlFor="pay-acct">{t('payroll.disbursements.bankCashAccount', 'Bank / Cash Account')}</label>
                          <select id="pay-acct" value={payAccountId} onChange={(e) => setPayAccountId(e.target.value)} required>
                            <option value="">{t('select', 'Select...')}</option>
                            {coaAccounts.filter((a) => a.accountType === 'ASSET').map((a) => (
                              <option key={a.id} value={a.id}>{a.accountCode} - {a.accountName}</option>
                            ))}
                          </select>
                        </div>
                        <div>
                          <label htmlFor="pay-amt">{t('payroll.disbursements.amount', 'Payment Amount')}</label>
                          <input id="pay-amt" type="number" step="0.01" min="0.01" max={payingItem.outstandingPayable} value={payAmount} onChange={(e) => setPayAmount(e.target.value)} required />
                        </div>
                        <div>
                          <label htmlFor="pay-date">{t('payroll.disbursements.date', 'Payment Date')}</label>
                          <input id="pay-date" type="date" value={payDate} onChange={(e) => setPayDate(e.target.value)} required />
                        </div>
                        <div>
                          <label htmlFor="pay-ref">{t('payroll.disbursements.reference', 'Reference')}</label>
                          <input id="pay-ref" type="text" value={payRef} onChange={(e) => setPayRef(e.target.value)} placeholder="UTR / Cheque #" />
                        </div>
                        <div style={{ display: 'flex', gap: '8px' }}>
                          <button type="submit" className="btn-primary btn-sm" disabled={saving}>
                            {t('payroll.disbursements.postPayment', 'Post Payment')}
                          </button>
                          <button type="button" className="btn-secondary btn-sm" onClick={() => setPayingItem(null)}>
                            {t('cancel', 'Cancel')}
                          </button>
                        </div>
                      </div>
                    </form>
                  )}

                  {/* Payment History */}
                  {allocations.length > 0 && (
                    <div style={{ marginTop: '14px' }}>
                      <h4>{t('payroll.disbursements.history', 'Payment History')}</h4>
                      <table className="data-table">
                        <thead>
                          <tr>
                            <th>{t('payroll.disbursements.date', 'Date')}</th>
                            <th>{t('hr.fields.name', 'Employee')}</th>
                            <th>{t('payroll.disbursements.voucher', 'Voucher')}</th>
                            <th>{t('payroll.disbursements.amount', 'Amount')}</th>
                            <th>{t('payroll.disbursements.reference', 'Reference')}</th>
                            <th>{t('status', 'Status')}</th>
                            <th>{t('actions', 'Actions')}</th>
                          </tr>
                        </thead>
                        <tbody>
                          {allocations.map((a) => (
                            <tr key={a.id} style={a.status === 'REVERSED' ? { backgroundColor: '#fef2f2' } : undefined}>
                              <td>{a.paymentDate}</td>
                              <td>{a.employeeCode} · {a.employeeName}</td>
                              <td>{a.paymentVoucherNumber || a.paymentVoucherId}</td>
                              <td>{formatInr(a.paymentAmount)}</td>
                              <td>{a.paymentReference || '—'}</td>
                              <td>
                                <span style={{ padding: '2px 8px', borderRadius: '999px', fontSize: '0.8rem', fontWeight: 600, backgroundColor: a.status === 'POSTED' ? '#dcfce7' : '#fee2e2', color: a.status === 'POSTED' ? '#166534' : '#991b1b' }}>
                                  {a.status}
                                </span>
                              </td>
                              <td>
                                {a.status === 'POSTED' ? (
                                  <button type="button" className="btn-secondary btn-sm" disabled={saving} onClick={() => setReversingAllocId(a.id)}>
                                    {t('payroll.disbursements.reverse', 'Reverse Payment')}
                                  </button>
                                ) : (
                                  <span style={{ color: '#991b1b', fontSize: '0.82rem' }}>{a.reversalReason}</span>
                                )}
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                      {reversingAllocId && (
                        <form onSubmit={handleReverseAllocation} style={{ marginTop: '8px', padding: '10px', backgroundColor: '#fef2f2', borderRadius: '6px' }}>
                          <label htmlFor="reverse-alloc-reason">{t('payroll.disbursements.reversePrompt', 'Reason for reversing payment')}</label>
                          <div style={{ display: 'flex', gap: '8px', marginTop: '6px' }}>
                            <input id="reverse-alloc-reason" type="text" value={reverseAllocReason} onChange={(e) => setReverseAllocReason(e.target.value)} required style={{ flex: 1 }} />
                            <button type="submit" className="btn-primary btn-sm" disabled={saving}>
                              {t('payroll.disbursements.confirmReverse', 'Confirm Reverse Payment')}
                            </button>
                            <button type="button" className="btn-secondary btn-sm" onClick={() => setReversingAllocId(null)}>
                              {t('cancel', 'Cancel')}
                            </button>
                          </div>
                        </form>
                      )}
                    </div>
                  )}
                </div>
              )}

              {/* Payroll-to-GL Reconciliation */}
              {reconciliation && (
                <div style={{ padding: '12px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
                  <h3 style={{ marginTop: 0 }}>{t('payroll.reconciliation.title', 'Payroll-to-GL Reconciliation')}</h3>
                  <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: '10px' }}>
                    <div style={{ padding: '8px', backgroundColor: '#ffffff', borderRadius: '6px' }}>
                      <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('payroll.reconciliation.finalizedTotal', 'Finalized Payroll')}</div>
                      <div style={{ fontWeight: 700 }}>{formatInr(reconciliation.finalizedPayrollTotal)}</div>
                    </div>
                    <div style={{ padding: '8px', backgroundColor: '#ffffff', borderRadius: '6px' }}>
                      <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('payroll.reconciliation.accruedNet', 'Accrued Net Payable')}</div>
                      <div style={{ fontWeight: 700 }}>{formatInr(reconciliation.accruedNetSalaryPayable)}</div>
                    </div>
                    <div style={{ padding: '8px', backgroundColor: '#ffffff', borderRadius: '6px' }}>
                      <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('payroll.reconciliation.effectivePaid', 'Effective Payments')}</div>
                      <div style={{ fontWeight: 700 }}>{formatInr(reconciliation.totalPayments)}</div>
                    </div>
                    <div style={{ padding: '8px', backgroundColor: '#ffffff', borderRadius: '6px' }}>
                      <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('payroll.reconciliation.reversedPayments', 'Reversed Payments')}</div>
                      <div style={{ fontWeight: 700 }}>{formatInr(reconciliation.reversedPayments)}</div>
                    </div>
                    <div style={{ padding: '8px', backgroundColor: '#fff7ed', borderRadius: '6px' }}>
                      <div style={{ fontSize: '0.8rem', color: '#9a3412' }}>{t('payroll.reconciliation.outstanding', 'Outstanding Payable')}</div>
                      <div style={{ fontWeight: 700, color: '#9a3412' }}>{formatInr(reconciliation.outstandingSalaryPayable)}</div>
                    </div>
                    <div style={{ padding: '8px', backgroundColor: '#ffffff', borderRadius: '6px' }}>
                      <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('payroll.reconciliation.difference', 'Reconciliation Diff')}</div>
                      <div style={{ fontWeight: 700 }}>{formatInr(reconciliation.reconciliationDifference)}</div>
                    </div>
                  </div>
                </div>
              )}
            </div>
          )}
        </div>
      )}
    </div>
  );
};

export default PayrollRunsView;
