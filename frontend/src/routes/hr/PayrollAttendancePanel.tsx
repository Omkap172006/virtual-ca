import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useHrApi } from '../../hooks/useHrApi';

interface PayrollAttendancePanelProps {
  onError: (msg: string | null) => void;
  onSuccess: (msg: string | null) => void;
}

export const PayrollAttendancePanel: React.FC<PayrollAttendancePanelProps> = ({ onError, onSuccess }) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const hrApi = useHrApi();

  const [saving, setSaving] = useState(false);
  const [enabled, setEnabled] = useState(false);
  const [deductUnpaidLeave, setDeductUnpaidLeave] = useState(true);
  const [deductAbsent, setDeductAbsent] = useState(true);
  const [halfDayFactor, setHalfDayFactor] = useState('0.50');
  const [missingTreatment, setMissingTreatment] = useState<'IGNORE' | 'WARN_ONLY' | 'TREAT_AS_ABSENT'>('IGNORE');

  const [runId, setRunId] = useState('');
  const [snapshots, setSnapshots] = useState<Record<string, unknown>[]>([]);

  const loadPolicy = useCallback(async () => {
    if (!activeOrgId) return;
    try {
      const p = await hrApi.getPayrollAttendancePolicy(activeOrgId);
      setEnabled(Boolean(p.enabled));
      setDeductUnpaidLeave(p.deductUnpaidLeave !== false);
      setDeductAbsent(p.deductAbsent !== false);
      setHalfDayFactor(String(p.halfDayLopFactor ?? '0.50'));
      setMissingTreatment((String(p.missingAttendanceTreatment || 'IGNORE') as typeof missingTreatment));
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payrollLop.errors.loadFailed', 'Failed to load policy'));
    }
  }, [activeOrgId, hrApi, onError, t]);

  useEffect(() => {
    loadPolicy();
  }, [loadPolicy]);

  const handleSavePolicy = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setSaving(true); onError(null); onSuccess(null);
    try {
      await hrApi.savePayrollAttendancePolicy(activeOrgId, {
        enabled,
        deductUnpaidLeave,
        deductAbsent,
        halfDayLopFactor: Number(halfDayFactor),
        missingAttendanceTreatment: missingTreatment,
      });
      onSuccess(t('payrollLop.messages.policySaved', 'Payroll attendance LOP policy saved.'));
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : 'Failed to save policy');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="content-card">
      <h2 style={{ marginTop: 0 }}>{t('payrollLop.title', 'Payroll Attendance & LOP Policy')}</h2>
      <p style={{ color: '#64748b', fontSize: '0.9rem' }}>
        {t('payrollLop.subtitle', 'Configure how attendance and approved unpaid leave derive actual Loss of Pay (LOP) deductions applied to payroll net payable, taxable earnings, and GL salary expense accrual. Defaults preserve existing payroll behavior until enabled.')}
      </p>

      <form onSubmit={handleSavePolicy} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '12px', marginBottom: '20px', alignItems: 'end' }}>
        <label style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
          <input type="checkbox" checked={enabled} onChange={(e) => setEnabled(e.target.checked)} />
          <strong>{t('payrollLop.fields.enabled', 'Enable LOP Integration')}</strong>
        </label>
        <label style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
          <input type="checkbox" checked={deductUnpaidLeave} onChange={(e) => setDeductUnpaidLeave(e.target.checked)} />
          {t('payrollLop.fields.deductUnpaidLeave', 'Deduct Unpaid Leave')}
        </label>
        <label style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
          <input type="checkbox" checked={deductAbsent} onChange={(e) => setDeductAbsent(e.target.checked)} />
          {t('payrollLop.fields.deductAbsent', 'Deduct Full-Day Absent')}
        </label>
        <div>
          <label htmlFor="half-day-factor">{t('payrollLop.fields.halfDayFactor', 'Half-Day LOP Factor')}</label>
          <input id="half-day-factor" type="number" step="0.05" min="0" max="1" value={halfDayFactor} onChange={(e) => setHalfDayFactor(e.target.value)} />
        </div>
        <div>
          <label htmlFor="missing-treatment">{t('payrollLop.fields.missingTreatment', 'Missing Attendance')}</label>
          <select id="missing-treatment" value={missingTreatment} onChange={(e) => setMissingTreatment(e.target.value as typeof missingTreatment)}>
            <option value="IGNORE">IGNORE (Preserve Existing)</option>
            <option value="WARN_ONLY">WARN_ONLY</option>
            <option value="TREAT_AS_ABSENT">TREAT_AS_ABSENT</option>
          </select>
        </div>
        <button type="submit" className="btn-primary btn-sm" disabled={saving}>
          {t('payrollLop.actions.savePolicy', 'Save Policy')}
        </button>
      </form>

      <h3>{t('payrollLop.snapshots.title', 'Payroll Run Attendance Snapshots')}</h3>
      <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '12px' }}>
        <input
          type="text"
          placeholder="Payroll Run ID (UUID)"
          value={runId}
          onChange={(e) => setRunId(e.target.value)}
          style={{ minWidth: '280px' }}
        />
        <button
          type="button"
          className="btn-secondary btn-sm"
          disabled={!runId.trim() || saving}
          onClick={async () => {
            if (!activeOrgId) return;
            onError(null);
            try {
              setSnapshots(await hrApi.listPayrollAttendanceSnapshots(activeOrgId, runId.trim()));
            } catch (err: unknown) {
              onError(err instanceof Error ? err.message : 'Failed to load snapshots');
            }
          }}
        >
          Load Snapshots
        </button>
        <button
          type="button"
          className="btn-primary btn-sm"
          disabled={!runId.trim() || saving}
          onClick={async () => {
            if (!activeOrgId) return;
            setSaving(true); onError(null); onSuccess(null);
            try {
              setSnapshots(await hrApi.refreshPayrollAttendanceSnapshots(activeOrgId, runId.trim()));
              onSuccess(t('payrollLop.messages.refreshed', 'Draft attendance snapshots refreshed.'));
            } catch (err: unknown) {
              onError(err instanceof Error ? err.message : 'Refresh failed');
            } finally { setSaving(false); }
          }}
        >
          Refresh Draft Snapshots
        </button>
      </div>

      {snapshots.length === 0 ? (
        <p style={{ color: '#64748b' }}>No attendance snapshots loaded for this payroll run.</p>
      ) : (
        <table className="data-table">
          <thead>
            <tr>
              <th>Employee</th>
              <th>Present</th>
              <th>Absent</th>
              <th>Paid / Unpaid Leave</th>
              <th>Half / Hol / Off</th>
              <th>LOP Days</th>
              <th>Gross Before → After LOP</th>
              <th>Applied LOP Deduction</th>
              <th>Lock</th>
            </tr>
          </thead>
          <tbody>
            {snapshots.map((s) => (
              <tr key={String(s.id)}>
                <td>{String(s.employeeCode)} · {String(s.employeeName)}</td>
                <td>{String(s.presentDays)}</td>
                <td>{String(s.absentDays)}</td>
                <td>{String(s.paidLeaveDays)} / {String(s.unpaidLeaveDays)}</td>
                <td>{String(s.halfDays)} / {String(s.holidayDays)} / {String(s.weeklyOffDays)}</td>
                <td><strong>{String(s.lopDays)}</strong></td>
                <td>₹{String(s.grossBeforeLop)} → ₹{String(s.grossAfterLop)}</td>
                <td><strong>₹{String(s.lopAmount)}</strong></td>
                <td>{s.locked ? 'LOCKED' : 'DRAFT'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  );
};

export default PayrollAttendancePanel;
