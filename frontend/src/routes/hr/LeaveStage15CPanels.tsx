import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useHrApi } from '../../hooks/useHrApi';
import { LeaveApplicationResponse } from '../../types/hr';

interface LeaveStage15CPanelsProps {
  mode: 'approvals' | 'holidays' | 'reports';
  onError: (msg: string | null) => void;
  onSuccess: (msg: string | null) => void;
}

export const LeaveStage15CPanels: React.FC<LeaveStage15CPanelsProps> = ({ mode, onError, onSuccess }) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const hrApi = useHrApi();

  const [saving, setSaving] = useState(false);
  const [submitted, setSubmitted] = useState<LeaveApplicationResponse[]>([]);
  const [rejectingId, setRejectingId] = useState<string | null>(null);
  const [rejectReason, setRejectReason] = useState('');

  const [calendars, setCalendars] = useState<Record<string, unknown>[]>([]);
  const [calCode, setCalCode] = useState('');
  const [calName, setCalName] = useState('');
  const [calFrom, setCalFrom] = useState(new Date().toISOString().slice(0, 10));
  const [entryCalId, setEntryCalId] = useState('');
  const [entryDate, setEntryDate] = useState(new Date().toISOString().slice(0, 10));
  const [entryName, setEntryName] = useState('');
  const [entryType, setEntryType] = useState<'PUBLIC' | 'OPTIONAL' | 'COMPANY'>('PUBLIC');

  const [leaveYear, setLeaveYear] = useState(new Date().getFullYear());
  const [balSummary, setBalSummary] = useState<Record<string, unknown>[]>([]);
  const [deptReport, setDeptReport] = useState<Record<string, unknown>[]>([]);
  const [empReport, setEmpReport] = useState<Record<string, unknown>[]>([]);

  const loadData = useCallback(async () => {
    if (!activeOrgId) return;
    try {
      if (mode === 'approvals') {
        const res = await hrApi.searchLeaveApplications(activeOrgId, { status: 'SUBMITTED', page: 0, size: 100 });
        setSubmitted(res.content || []);
      } else if (mode === 'holidays') {
        const list = await hrApi.listHolidayCalendars(activeOrgId);
        setCalendars(list);
      } else {
        const [bs, dr, er] = await Promise.all([
          hrApi.getLeaveBalanceSummaryReport(activeOrgId, leaveYear),
          hrApi.getLeaveDepartmentReport(activeOrgId),
          hrApi.getLeaveEmployeeReport(activeOrgId),
        ]);
        setBalSummary(bs);
        setDeptReport(dr);
        setEmpReport(er);
      }
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('leave.errors.loadFailed', 'Failed to load leave data'));
    }
  }, [activeOrgId, hrApi, leaveYear, mode, onError, t]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleExport = async (type: 'BALANCES' | 'DEPARTMENTS' | 'EMPLOYEES', fmt: 'CSV' | 'XLSX' | 'PDF') => {
    if (!activeOrgId) return;
    try {
      const q = new URLSearchParams({ organizationId: activeOrgId, format: fmt, leaveYear: String(leaveYear) });
      const blob = await hrApi.downloadPayrollExport(activeOrgId, `/api/hr/leave/reports/export/${type}?${q.toString()}`);
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `leave-${type.toLowerCase()}.${fmt.toLowerCase()}`;
      document.body.appendChild(a);
      a.click();
      document.body.removeChild(a);
      URL.revokeObjectURL(url);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : 'Export failed');
    }
  };

  if (mode === 'approvals') {
    return (
      <div className="content-card">
        <h2 style={{ marginTop: 0 }}>{t('leave.approvals.title', 'Leave Approval Queue')}</h2>
        {submitted.length === 0 ? (
          <p style={{ color: '#64748b' }}>{t('leave.approvals.empty', 'No submitted leave applications awaiting approval.')}</p>
        ) : (
          <table className="data-table">
            <thead><tr><th>App #</th><th>Employee</th><th>Type</th><th>Dates</th><th>Days</th><th>Actions</th></tr></thead>
            <tbody>
              {submitted.map((a) => (
                <React.Fragment key={a.id}>
                  <tr>
                    <td>{a.applicationNumber}</td>
                    <td>{a.employeeCode} · {a.employeeName}</td>
                    <td>{a.leaveTypeCode}</td>
                    <td>{a.startDate} → {a.endDate}</td>
                    <td><strong>{a.totalDays}</strong></td>
                    <td>
                      <div style={{ display: 'flex', gap: '6px' }}>
                        <button
                          type="button"
                          className="btn-primary btn-sm"
                          disabled={saving}
                          onClick={async () => {
                            if (!activeOrgId) return;
                            setSaving(true); onError(null); onSuccess(null);
                            try {
                              await hrApi.approveLeaveApplication(activeOrgId, a.id);
                              onSuccess(t('leave.messages.approved', 'Leave application approved.'));
                              await loadData();
                            } catch (err: unknown) {
                              onError(err instanceof Error ? err.message : 'Approval failed');
                            } finally { setSaving(false); }
                          }}
                        >
                          {t('leave.approvals.approve', 'Approve')}
                        </button>
                        <button
                          type="button"
                          className="btn-secondary btn-sm"
                          disabled={saving}
                          onClick={() => { setRejectingId(a.id); setRejectReason(''); }}
                        >
                          {t('leave.approvals.reject', 'Reject')}
                        </button>
                      </div>
                    </td>
                  </tr>
                  {rejectingId === a.id && (
                    <tr>
                      <td colSpan={6} style={{ backgroundColor: '#fff7ed' }}>
                        <div style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
                          <input
                            type="text"
                            aria-label="Leave Rejection Reason"
                            placeholder={t('leave.approvals.reasonPlaceholder', 'Enter mandatory rejection reason...')}
                            value={rejectReason}
                            onChange={(e) => setRejectReason(e.target.value)}
                            style={{ flex: 1 }}
                          />
                          <button
                            type="button"
                            className="btn-primary btn-sm"
                            disabled={saving}
                            onClick={async () => {
                              if (!activeOrgId) return;
                              if (!rejectReason.trim()) {
                                onError(t('leave.errors.rejectionReasonRequired', 'Rejection reason is required.'));
                                return;
                              }
                              setSaving(true); onError(null); onSuccess(null);
                              try {
                                await hrApi.rejectLeaveApplication(activeOrgId, a.id, rejectReason.trim());
                                setRejectingId(null); setRejectReason('');
                                onSuccess(t('leave.messages.rejected', 'Leave application rejected.'));
                                await loadData();
                              } catch (err: unknown) {
                                onError(err instanceof Error ? err.message : 'Rejection failed');
                              } finally { setSaving(false); }
                            }}
                          >
                            {t('leave.approvals.confirmReject', 'Confirm Reject')}
                          </button>
                          <button type="button" className="btn-secondary btn-sm" onClick={() => setRejectingId(null)}>
                            {t('cancel', 'Cancel')}
                          </button>
                        </div>
                      </td>
                    </tr>
                  )}
                </React.Fragment>
              ))}
            </tbody>
          </table>
        )}
      </div>
    );
  }

  if (mode === 'holidays') {
    return (
      <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
        <div className="content-card">
          <h2 style={{ marginTop: 0 }}>{t('leave.holidays.title', 'Holiday Calendars')}</h2>
          <form
            onSubmit={async (e) => {
              e.preventDefault();
              if (!activeOrgId) return;
              setSaving(true); onError(null); onSuccess(null);
              try {
                await hrApi.createHolidayCalendar(activeOrgId, { code: calCode, name: calName, effectiveFrom: calFrom, active: true });
                setCalCode(''); setCalName('');
                onSuccess(t('leave.messages.calendarCreated', 'Holiday calendar created.'));
                await loadData();
              } catch (err: unknown) {
                onError(err instanceof Error ? err.message : 'Failed to create calendar');
              } finally { setSaving(false); }
            }}
            style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: '8px', alignItems: 'end' }}
          >
            <input placeholder="Code (e.g. IN-2026)" aria-label="Calendar Code" value={calCode} onChange={(e) => setCalCode(e.target.value)} required />
            <input placeholder="Calendar Name" aria-label="Calendar Name" value={calName} onChange={(e) => setCalName(e.target.value)} required />
            <input type="date" aria-label="Calendar Effective From" value={calFrom} onChange={(e) => setCalFrom(e.target.value)} required />
            <button type="submit" className="btn-primary btn-sm" disabled={saving}>{t('leave.holidays.createCal', 'Create Calendar')}</button>
          </form>
        </div>

        <div className="content-card">
          <h3 style={{ marginTop: 0 }}>{t('leave.holidays.addEntryTitle', 'Add Holiday Entry')}</h3>
          <form
            onSubmit={async (e) => {
              e.preventDefault();
              if (!activeOrgId || !entryCalId) return;
              setSaving(true); onError(null); onSuccess(null);
              try {
                await hrApi.addHolidayEntry(activeOrgId, entryCalId, { holidayDate: entryDate, holidayName: entryName, holidayType: entryType });
                setEntryName('');
                onSuccess(t('leave.messages.holidayAdded', 'Holiday entry added.'));
                await loadData();
              } catch (err: unknown) {
                onError(err instanceof Error ? err.message : 'Failed to add holiday');
              } finally { setSaving(false); }
            }}
            style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: '8px', alignItems: 'end', marginBottom: '12px' }}
          >
            <select aria-label="Holiday Calendar" value={entryCalId} onChange={(e) => setEntryCalId(e.target.value)} required>
              <option value="">Select Calendar...</option>
              {calendars.map((c) => <option key={String(c.id)} value={String(c.id)}>{String(c.code)} - {String(c.name)}</option>)}
            </select>
            <input type="date" aria-label="Holiday Date" value={entryDate} onChange={(e) => setEntryDate(e.target.value)} required />
            <input placeholder="Holiday Name" aria-label="Holiday Name" value={entryName} onChange={(e) => setEntryName(e.target.value)} required />
            <select aria-label="Holiday Type" value={entryType} onChange={(e) => setEntryType(e.target.value as 'PUBLIC' | 'OPTIONAL' | 'COMPANY')}>
              <option value="PUBLIC">PUBLIC</option>
              <option value="OPTIONAL">OPTIONAL</option>
              <option value="COMPANY">COMPANY</option>
            </select>
            <button type="submit" className="btn-primary btn-sm" disabled={saving}>{t('leave.holidays.addBtn', 'Add Holiday')}</button>
          </form>

          {calendars.map((cal) => {
            const entries = (cal.entries as Record<string, unknown>[]) || [];
            return (
              <div key={String(cal.id)} style={{ marginTop: '12px' }}>
                <h4 style={{ margin: '0 0 6px 0' }}>{String(cal.code)} — {String(cal.name)}</h4>
                {entries.length === 0 ? (
                  <p style={{ color: '#64748b', margin: 0 }}>No holidays added.</p>
                ) : (
                  <table className="data-table">
                    <thead><tr><th>Date</th><th>Name</th><th>Type</th></tr></thead>
                    <tbody>
                      {entries.map((en) => (
                        <tr key={String(en.id)}>
                          <td>{String(en.holidayDate)}</td>
                          <td>{String(en.holidayName)}</td>
                          <td>{String(en.holidayType)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                )}
              </div>
            );
          })}
        </div>
      </div>
    );
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
      <div className="content-card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '8px', marginBottom: '10px' }}>
          <h2 style={{ margin: 0 }}>{t('leave.reports.balanceTitle', 'Leave Balance Summary')}</h2>
          <div style={{ display: 'flex', gap: '6px', alignItems: 'center' }}>
            <input type="number" aria-label="Report Leave Year" value={leaveYear} onChange={(e) => setLeaveYear(Number(e.target.value))} style={{ width: '90px' }} />
            {(['CSV', 'XLSX', 'PDF'] as const).map((fmt) => (
              <button key={fmt} type="button" className="btn-secondary btn-sm" onClick={() => handleExport('BALANCES', fmt)}>{fmt}</button>
            ))}
          </div>
        </div>
        {balSummary.length === 0 ? <p style={{ color: '#64748b' }}>No leave balance data.</p> : (
          <table className="data-table">
            <thead><tr><th>Code</th><th>Type</th><th>Employees</th><th>Opening</th><th>Accrued</th><th>Used</th><th>Pending</th><th>Available</th></tr></thead>
            <tbody>
              {balSummary.map((r) => (
                <tr key={String(r.leaveTypeCode)}>
                  <td>{String(r.leaveTypeCode)}</td><td>{String(r.leaveTypeName)}</td><td>{String(r.employeeCount)}</td>
                  <td>{String(r.openingDays)}</td><td>{String(r.accruedDays)}</td><td>{String(r.usedDays)}</td>
                  <td>{String(r.pendingDays)}</td><td><strong>{String(r.availableDays)}</strong></td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      <div className="content-card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '8px' }}>
          <h3 style={{ margin: 0 }}>{t('leave.reports.deptTitle', 'Department Leave Utilization')}</h3>
          <div style={{ display: 'flex', gap: '6px' }}>
            {(['CSV', 'XLSX', 'PDF'] as const).map((fmt) => (
              <button key={fmt} type="button" className="btn-secondary btn-sm" onClick={() => handleExport('DEPARTMENTS', fmt)}>{fmt}</button>
            ))}
          </div>
        </div>
        {deptReport.length === 0 ? <p style={{ color: '#64748b' }}>No data.</p> : (
          <table className="data-table">
            <thead><tr><th>Department</th><th>Employees</th><th>Approved Apps</th><th>Approved Days</th><th>Pending Days</th></tr></thead>
            <tbody>
              {deptReport.map((r) => (
                <tr key={String(r.departmentCode)}>
                  <td>{String(r.departmentName)}</td><td>{String(r.employeeCount)}</td>
                  <td>{String(r.approvedCount)}</td><td>{String(r.approvedDays)}</td><td>{String(r.pendingDays)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      <div className="content-card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '8px' }}>
          <h3 style={{ margin: 0 }}>{t('leave.reports.empTitle', 'Employee Leave Utilization')}</h3>
          <div style={{ display: 'flex', gap: '6px' }}>
            {(['CSV', 'XLSX', 'PDF'] as const).map((fmt) => (
              <button key={fmt} type="button" className="btn-secondary btn-sm" onClick={() => handleExport('EMPLOYEES', fmt)}>{fmt}</button>
            ))}
          </div>
        </div>
        {empReport.length === 0 ? <p style={{ color: '#64748b' }}>No data.</p> : (
          <table className="data-table">
            <thead><tr><th>Employee</th><th>Department</th><th>Approved Apps</th><th>Approved Days</th><th>Pending Days</th></tr></thead>
            <tbody>
              {empReport.map((r) => (
                <tr key={String(r.employeeCode)}>
                  <td>{String(r.employeeCode)} · {String(r.employeeName)}</td><td>{String(r.departmentName)}</td>
                  <td>{String(r.approvedCount)}</td><td>{String(r.approvedDays)}</td><td>{String(r.pendingDays)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
};

export default LeaveStage15CPanels;
