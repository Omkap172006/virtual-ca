import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useHrApi } from '../../hooks/useHrApi';
import { DepartmentResponse, EmployeeResponse } from '../../types/hr';
import AttendanceStage15EPanels from './AttendanceStage15EPanels';
import PayrollAttendancePanel from './PayrollAttendancePanel';

interface AttendanceManagementViewProps {
  employees: EmployeeResponse[];
  departments: DepartmentResponse[];
  onError: (msg: string | null) => void;
  onSuccess: (msg: string | null) => void;
}

const WEEK_DAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];
const STATUS_LIST = ['PRESENT', 'ABSENT', 'HALF_DAY', 'PAID_LEAVE', 'UNPAID_LEAVE', 'HOLIDAY', 'WEEKLY_OFF'];

const statusStyle = (status: string): React.CSSProperties => {
  switch (status) {
    case 'PRESENT':
      return { backgroundColor: '#dcfce7', color: '#166534' };
    case 'ABSENT':
      return { backgroundColor: '#fee2e2', color: '#991b1b' };
    case 'HALF_DAY':
      return { backgroundColor: '#fef3c7', color: '#92400e' };
    case 'PAID_LEAVE':
    case 'HOLIDAY':
      return { backgroundColor: '#ffedd5', color: '#9a3412' };
    case 'UNPAID_LEAVE':
      return { backgroundColor: '#f3e8ff', color: '#6b21a8' };
    default:
      return { backgroundColor: '#f1f5f9', color: '#475569' };
  }
};

export const AttendanceManagementView: React.FC<AttendanceManagementViewProps> = ({
  employees,
  departments,
  onError,
  onSuccess,
}) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const hrApi = useHrApi();

  const [subTab, setSubTab] = useState<'daily' | 'summary' | 'shifts' | 'assignments' | 'sync' | 'import' | 'corrections' | 'reports' | 'lopPolicy'>('daily');
  const [saving, setSaving] = useState(false);

  const [shifts, setShifts] = useState<Record<string, unknown>[]>([]);
  const [assignments, setAssignments] = useState<Record<string, unknown>[]>([]);
  const [dailyRecords, setDailyRecords] = useState<Record<string, unknown>[]>([]);
  const [summaries, setSummaries] = useState<Record<string, unknown>[]>([]);

  // Daily filter & manual entry
  const [dailyDate, setDailyDate] = useState(new Date().toISOString().slice(0, 10));
  const [dailyDept, setDailyDept] = useState('');
  const [attEmpId, setAttEmpId] = useState('');
  const [attShiftId, setAttShiftId] = useState('');
  const [attStatus, setAttStatus] = useState('PRESENT');
  const [attCheckIn, setAttCheckIn] = useState('');
  const [attCheckOut, setAttCheckOut] = useState('');
  const [attDerive, setAttDerive] = useState(false);
  const [attRemarks, setAttRemarks] = useState('');

  // Monthly summary
  const [sumYear, setSumYear] = useState(new Date().getFullYear());
  const [sumMonth, setSumMonth] = useState(new Date().getMonth() + 1);
  const [sumDept, setSumDept] = useState('');

  // Shift form
  const [shiftCode, setShiftCode] = useState('');
  const [shiftName, setShiftName] = useState('');
  const [shiftStart, setShiftStart] = useState('09:30');
  const [shiftEnd, setShiftEnd] = useState('18:30');
  const [shiftOvernight, setShiftOvernight] = useState(false);
  const [shiftTimezone, setShiftTimezone] = useState('Asia/Kolkata');
  const [shiftGrace, setShiftGrace] = useState('10');
  const [shiftEarly, setShiftEarly] = useState('10');
  const [shiftFullMin, setShiftFullMin] = useState('480');
  const [shiftHalfMin, setShiftHalfMin] = useState('240');
  const [shiftWeeklyOffs, setShiftWeeklyOffs] = useState<string[]>(['SUNDAY']);

  // Assignment form
  const [assignEmpId, setAssignEmpId] = useState('');
  const [assignShiftId, setAssignShiftId] = useState('');
  const [assignFrom, setAssignFrom] = useState(new Date().toISOString().slice(0, 10));
  const [assignTo, setAssignTo] = useState('');
  const [assignEndPrev, setAssignEndPrev] = useState(true);

  // Sync form
  const [syncFrom, setSyncFrom] = useState(new Date().toISOString().slice(0, 10));
  const [syncTo, setSyncTo] = useState(new Date().toISOString().slice(0, 10));
  const [syncEmpId, setSyncEmpId] = useState('');
  const [syncResult, setSyncResult] = useState<Record<string, unknown> | null>(null);

  const loadAll = useCallback(async () => {
    if (!activeOrgId) return;
    try {
      if (subTab === 'shifts') {
        setShifts(await hrApi.listWorkShifts(activeOrgId));
      } else if (subTab === 'assignments') {
        const [sList, aList] = await Promise.all([
          hrApi.listWorkShifts(activeOrgId, true),
          hrApi.listShiftAssignments(activeOrgId),
        ]);
        setShifts(sList);
        setAssignments(aList);
      } else if (subTab === 'daily') {
        const [sList, dList] = await Promise.all([
          hrApi.listWorkShifts(activeOrgId, true),
          hrApi.getDailyAttendance(activeOrgId, dailyDate, dailyDept || undefined),
        ]);
        setShifts(sList);
        setDailyRecords(dList);
      } else if (subTab === 'summary') {
        setSummaries(await hrApi.getMonthlyAttendanceSummary(activeOrgId, sumYear, sumMonth, undefined, sumDept || undefined));
      }
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('attendance.errors.loadFailed', 'Failed to load attendance data'));
    }
  }, [activeOrgId, dailyDate, dailyDept, hrApi, onError, subTab, sumDept, sumMonth, sumYear, t]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const toggleWeeklyOff = (day: string) => {
    setShiftWeeklyOffs((prev) => (prev.includes(day) ? prev.filter((d) => d !== day) : [...prev, day]));
  };

  const handleCreateShift = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setSaving(true); onError(null); onSuccess(null);
    try {
      await hrApi.createWorkShift(activeOrgId, {
        code: shiftCode,
        name: shiftName,
        startTime: `${shiftStart}:00`,
        endTime: `${shiftEnd}:00`,
        overnight: shiftOvernight,
        timezone: shiftTimezone,
        gracePeriodMinutes: Number(shiftGrace),
        earlyDepartureThresholdMinutes: Number(shiftEarly),
        fullDayMinMinutes: Number(shiftFullMin),
        halfDayMinMinutes: Number(shiftHalfMin),
        weeklyOffDays: shiftWeeklyOffs,
        active: true,
      });
      setShiftCode('');
      setShiftName('');
      onSuccess(t('attendance.messages.shiftCreated', 'Work shift created.'));
      await loadAll();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('attendance.errors.saveFailed', 'Operation failed'));
    } finally {
      setSaving(false);
    }
  };

  const handleAssignShift = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setSaving(true); onError(null); onSuccess(null);
    try {
      await hrApi.assignWorkShift(activeOrgId, {
        employeeId: assignEmpId,
        shiftId: assignShiftId,
        effectiveFrom: assignFrom,
        effectiveTo: assignTo || null,
        endPreviousAssignment: assignEndPrev,
      });
      onSuccess(t('attendance.messages.shiftAssigned', 'Shift assigned to employee.'));
      await loadAll();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('attendance.errors.saveFailed', 'Operation failed'));
    } finally {
      setSaving(false);
    }
  };

  const handleRecordAttendance = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setSaving(true); onError(null); onSuccess(null);
    try {
      await hrApi.createAttendanceRecord(activeOrgId, {
        employeeId: attEmpId,
        attendanceDate: dailyDate,
        shiftId: attShiftId || null,
        status: attStatus,
        checkInAt: attCheckIn ? new Date(attCheckIn).toISOString() : null,
        checkOutAt: attCheckOut ? new Date(attCheckOut).toISOString() : null,
        deriveStatusFromHours: attDerive,
        remarks: attRemarks || null,
      });
      setAttCheckIn('');
      setAttCheckOut('');
      setAttRemarks('');
      onSuccess(t('attendance.messages.recorded', 'Attendance record saved.'));
      await loadAll();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('attendance.errors.saveFailed', 'Operation failed'));
    } finally {
      setSaving(false);
    }
  };

  const handleSync = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setSaving(true); onError(null); onSuccess(null);
    try {
      const res = await hrApi.syncAttendanceLeaveHolidays(activeOrgId, syncFrom, syncTo, syncEmpId || undefined);
      setSyncResult(res);
      onSuccess(t('attendance.messages.synced', 'Leave and holiday attendance synchronization complete.'));
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('attendance.errors.saveFailed', 'Synchronization failed'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div>
      <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '12px' }}>
        {(['daily', 'summary', 'shifts', 'assignments', 'sync', 'import', 'corrections', 'reports', 'lopPolicy'] as const).map((tab) => (
          <button
            key={tab}
            type="button"
            className={subTab === tab ? 'btn-primary btn-sm' : 'btn-secondary btn-sm'}
            onClick={() => setSubTab(tab)}
          >
            {tab === 'daily' && t('attendance.tabs.daily', 'Daily Attendance')}
            {tab === 'summary' && t('attendance.tabs.summary', 'Monthly Summary')}
            {tab === 'shifts' && t('attendance.tabs.shifts', 'Work Shifts')}
            {tab === 'assignments' && t('attendance.tabs.assignments', 'Shift Assignments')}
            {tab === 'sync' && t('attendance.tabs.sync', 'Leave & Holiday Sync')}
            {tab === 'import' && t('attendance.tabs.import', 'CSV Import')}
            {tab === 'corrections' && t('attendance.tabs.corrections', 'Corrections')}
            {tab === 'reports' && t('attendance.tabs.reports', 'Reports & Exports')}
            {tab === 'lopPolicy' && t('payrollLop.tabs.lopPolicy', 'Payroll LOP & Snapshots')}
          </button>
        ))}
      </div>

      {subTab === 'daily' && (
        <div className="content-card">
          <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '8px', marginBottom: '12px' }}>
            <h2 style={{ margin: 0 }}>{t('attendance.daily.title', 'Daily Attendance Grid')}</h2>
            <div style={{ display: 'flex', gap: '8px' }}>
              <input type="date" aria-label="Attendance Date" value={dailyDate} onChange={(e) => setDailyDate(e.target.value)} />
              <select aria-label="Department Filter" value={dailyDept} onChange={(e) => setDailyDept(e.target.value)}>
                <option value="">{t('attendance.filters.allDepartments', 'All Departments')}</option>
                {departments.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
              </select>
            </div>
          </div>

          <form onSubmit={handleRecordAttendance} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: '8px', marginBottom: '16px', alignItems: 'end' }}>
            <select aria-label="Employee" value={attEmpId} onChange={(e) => setAttEmpId(e.target.value)} required>
              <option value="">{t('attendance.fields.employee', 'Select Employee...')}</option>
              {employees.map((emp) => <option key={emp.id} value={emp.id}>{emp.employeeCode} · {emp.fullName}</option>)}
            </select>
            <select aria-label="Shift" value={attShiftId} onChange={(e) => setAttShiftId(e.target.value)}>
              <option value="">{t('attendance.fields.assignedShift', 'Assigned Shift')}</option>
              {shifts.map((s) => <option key={String(s.id)} value={String(s.id)}>{String(s.code)} - {String(s.name)}</option>)}
            </select>
            <select aria-label="Status" value={attStatus} onChange={(e) => setAttStatus(e.target.value)}>
              {STATUS_LIST.map((st) => <option key={st} value={st}>{st}</option>)}
            </select>
            <input type="datetime-local" aria-label="Check-in" value={attCheckIn} onChange={(e) => setAttCheckIn(e.target.value)} />
            <input type="datetime-local" aria-label="Check-out" value={attCheckOut} onChange={(e) => setAttCheckOut(e.target.value)} />
            <input type="text" placeholder={t('attendance.fields.remarks', 'Remarks')} value={attRemarks} onChange={(e) => setAttRemarks(e.target.value)} />
            <label style={{ display: 'flex', alignItems: 'center', gap: '4px', fontSize: '0.85rem' }}>
              <input type="checkbox" checked={attDerive} onChange={(e) => setAttDerive(e.target.checked)} />
              {t('attendance.fields.autoStatus', 'Derive from hours')}
            </label>
            <button type="submit" className="btn-primary btn-sm" disabled={saving}>
              {t('attendance.actions.record', 'Record Attendance')}
            </button>
          </form>

          {dailyRecords.length === 0 ? (
            <p style={{ color: '#64748b' }}>{t('attendance.daily.empty', 'No attendance records found for this date.')}</p>
          ) : (
            <table className="data-table">
              <thead>
                <tr>
                  <th>Employee</th>
                  <th>Shift</th>
                  <th>Status</th>
                  <th>Worked (m)</th>
                  <th>Late (m)</th>
                  <th>Early (m)</th>
                  <th>Source</th>
                  <th>Remarks</th>
                </tr>
              </thead>
              <tbody>
                {dailyRecords.map((r) => (
                  <tr key={String(r.id)}>
                    <td>{String(r.employeeCode || '')} · {String(r.employeeName || '')}</td>
                    <td>{String(r.shiftCode || '—')}</td>
                    <td>
                      <span style={{ padding: '2px 8px', borderRadius: '12px', fontSize: '0.8rem', fontWeight: 600, ...statusStyle(String(r.status)) }}>
                        {String(r.status)}
                      </span>
                    </td>
                    <td>{String(r.workedMinutes ?? 0)}</td>
                    <td>{String(r.lateMinutes ?? 0)}</td>
                    <td>{String(r.earlyDepartureMinutes ?? 0)}</td>
                    <td>{String(r.source)}</td>
                    <td>{String(r.remarks || '—')}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {subTab === 'summary' && (
        <div className="content-card">
          <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '8px', marginBottom: '12px' }}>
            <h2 style={{ margin: 0 }}>{t('attendance.summary.title', 'Monthly Attendance Summary')}</h2>
            <div style={{ display: 'flex', gap: '8px' }}>
              <input type="number" min={2000} max={2100} value={sumYear} onChange={(e) => setSumYear(Number(e.target.value))} style={{ width: '90px' }} />
              <input type="number" min={1} max={12} value={sumMonth} onChange={(e) => setSumMonth(Number(e.target.value))} style={{ width: '70px' }} />
              <select value={sumDept} onChange={(e) => setSumDept(e.target.value)}>
                <option value="">{t('attendance.filters.allDepartments', 'All Departments')}</option>
                {departments.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
              </select>
            </div>
          </div>
          {summaries.length === 0 ? (
            <p style={{ color: '#64748b' }}>{t('attendance.summary.empty', 'No attendance summary rows for this month.')}</p>
          ) : (
            <table className="data-table">
              <thead>
                <tr>
                  <th>Employee</th>
                  <th>Present</th>
                  <th>Absent</th>
                  <th>Half Day</th>
                  <th>Paid Leave</th>
                  <th>Unpaid Leave</th>
                  <th>Holiday</th>
                  <th>Weekly Off</th>
                  <th>Worked (m)</th>
                  <th>Late (m)</th>
                </tr>
              </thead>
              <tbody>
                {summaries.map((s) => (
                  <tr key={String(s.employeeId)}>
                    <td>{String(s.employeeCode)} · {String(s.employeeName)}</td>
                    <td>{String(s.presentDays ?? 0)}</td>
                    <td>{String(s.absentDays ?? 0)}</td>
                    <td>{String(s.halfDays ?? 0)}</td>
                    <td>{String(s.paidLeaveDays ?? 0)}</td>
                    <td>{String(s.unpaidLeaveDays ?? 0)}</td>
                    <td>{String(s.holidayDays ?? 0)}</td>
                    <td>{String(s.weeklyOffDays ?? 0)}</td>
                    <td>{String(s.totalWorkedMinutes ?? 0)}</td>
                    <td>{String(s.totalLateMinutes ?? 0)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {subTab === 'shifts' && (
        <div className="content-card">
          <h2 style={{ marginTop: 0 }}>{t('attendance.shifts.title', 'Work Shifts')}</h2>
          <form onSubmit={handleCreateShift} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(140px, 1fr))', gap: '8px', marginBottom: '12px', alignItems: 'end' }}>
            <input type="text" placeholder="Code (e.g. GEN)" value={shiftCode} onChange={(e) => setShiftCode(e.target.value)} required />
            <input type="text" placeholder="Shift Name" value={shiftName} onChange={(e) => setShiftName(e.target.value)} required />
            <input type="time" aria-label="Start Time" value={shiftStart} onChange={(e) => setShiftStart(e.target.value)} required />
            <input type="time" aria-label="End Time" value={shiftEnd} onChange={(e) => setShiftEnd(e.target.value)} required />
            <input type="text" placeholder="Timezone" value={shiftTimezone} onChange={(e) => setShiftTimezone(e.target.value)} required />
            <input type="number" min={0} max={240} placeholder="Grace (m)" value={shiftGrace} onChange={(e) => setShiftGrace(e.target.value)} />
            <input type="number" min={0} max={240} placeholder="Early (m)" value={shiftEarly} onChange={(e) => setShiftEarly(e.target.value)} />
            <input type="number" min={1} max={1440} placeholder="Full Day (m)" value={shiftFullMin} onChange={(e) => setShiftFullMin(e.target.value)} required />
            <input type="number" min={1} max={1440} placeholder="Half Day (m)" value={shiftHalfMin} onChange={(e) => setShiftHalfMin(e.target.value)} required />
            <label style={{ display: 'flex', alignItems: 'center', gap: '4px', fontSize: '0.85rem' }}>
              <input type="checkbox" checked={shiftOvernight} onChange={(e) => setShiftOvernight(e.target.checked)} />
              {t('attendance.shifts.overnight', 'Overnight')}
            </label>
            <button type="submit" className="btn-primary btn-sm" disabled={saving}>
              {t('attendance.actions.createShift', 'Create Shift')}
            </button>
          </form>
          <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '12px', fontSize: '0.85rem' }}>
            <strong>{t('attendance.shifts.weeklyOffs', 'Weekly Offs:')}</strong>
            {WEEK_DAYS.map((day) => (
              <label key={day} style={{ display: 'flex', alignItems: 'center', gap: '4px' }}>
                <input type="checkbox" checked={shiftWeeklyOffs.includes(day)} onChange={() => toggleWeeklyOff(day)} />
                {day.slice(0, 3)}
              </label>
            ))}
          </div>

          {shifts.length === 0 ? (
            <p style={{ color: '#64748b' }}>{t('attendance.shifts.empty', 'No work shifts configured.')}</p>
          ) : (
            <table className="data-table">
              <thead><tr><th>Code</th><th>Name</th><th>Timing</th><th>Timezone</th><th>Full/Half (m)</th><th>Weekly Offs</th><th>Status</th><th>Action</th></tr></thead>
              <tbody>
                {shifts.map((s) => (
                  <tr key={String(s.id)}>
                    <td>{String(s.code)}</td>
                    <td>{String(s.name)}</td>
                    <td>{String(s.startTime)} – {String(s.endTime)} {s.overnight ? '(Overnight)' : ''}</td>
                    <td>{String(s.timezone)}</td>
                    <td>{String(s.fullDayMinMinutes)} / {String(s.halfDayMinMinutes)}</td>
                    <td>{Array.isArray(s.weeklyOffDays) && s.weeklyOffDays.length > 0 ? (s.weeklyOffDays as string[]).join(', ') : 'None'}</td>
                    <td>{s.active ? 'ACTIVE' : 'INACTIVE'}</td>
                    <td>
                      <button
                        type="button"
                        className="btn-secondary btn-sm"
                        onClick={async () => {
                          if (!activeOrgId) return;
                          try {
                            await hrApi.setWorkShiftActive(activeOrgId, String(s.id), !s.active);
                            await loadAll();
                          } catch (err: unknown) {
                            onError(err instanceof Error ? err.message : 'Failed to update shift status');
                          }
                        }}
                      >
                        {s.active ? 'Deactivate' : 'Activate'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {subTab === 'assignments' && (
        <div className="content-card">
          <h2 style={{ marginTop: 0 }}>{t('attendance.assignments.title', 'Employee Shift Assignments')}</h2>
          <form onSubmit={handleAssignShift} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: '8px', marginBottom: '12px', alignItems: 'end' }}>
            <select aria-label="Assign Employee" value={assignEmpId} onChange={(e) => setAssignEmpId(e.target.value)} required>
              <option value="">Select Employee...</option>
              {employees.map((emp) => <option key={emp.id} value={emp.id}>{emp.employeeCode} · {emp.fullName}</option>)}
            </select>
            <select aria-label="Assign Shift" value={assignShiftId} onChange={(e) => setAssignShiftId(e.target.value)} required>
              <option value="">Select Shift...</option>
              {shifts.map((s) => <option key={String(s.id)} value={String(s.id)}>{String(s.code)} - {String(s.name)}</option>)}
            </select>
            <input type="date" aria-label="Effective From" value={assignFrom} onChange={(e) => setAssignFrom(e.target.value)} required />
            <input type="date" aria-label="Effective To" value={assignTo} onChange={(e) => setAssignTo(e.target.value)} />
            <label style={{ display: 'flex', alignItems: 'center', gap: '4px', fontSize: '0.85rem' }}>
              <input type="checkbox" checked={assignEndPrev} onChange={(e) => setAssignEndPrev(e.target.checked)} />
              End previous assignment
            </label>
            <button type="submit" className="btn-primary btn-sm" disabled={saving}>Assign Shift</button>
          </form>

          {assignments.length === 0 ? (
            <p style={{ color: '#64748b' }}>{t('attendance.assignments.empty', 'No shift assignments found.')}</p>
          ) : (
            <table className="data-table">
              <thead><tr><th>Employee</th><th>Shift</th><th>From</th><th>To</th><th>Weekly Offs</th></tr></thead>
              <tbody>
                {assignments.map((a) => (
                  <tr key={String(a.id)}>
                    <td>{String(a.employeeCode)} · {String(a.employeeName)}</td>
                    <td>{String(a.shiftCode)} – {String(a.shiftName)}</td>
                    <td>{String(a.effectiveFrom)}</td>
                    <td>{String(a.effectiveTo || 'Open')}</td>
                    <td>{Array.isArray(a.weeklyOffDays) && a.weeklyOffDays.length > 0 ? (a.weeklyOffDays as string[]).join(', ') : 'None'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {subTab === 'sync' && (
        <div className="content-card">
          <h2 style={{ marginTop: 0 }}>{t('attendance.sync.title', 'Synchronize Approved Leave & Holidays')}</h2>
          <form onSubmit={handleSync} style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', alignItems: 'end', marginBottom: '12px' }}>
            <input type="date" aria-label="Sync From" value={syncFrom} onChange={(e) => setSyncFrom(e.target.value)} required />
            <input type="date" aria-label="Sync To" value={syncTo} onChange={(e) => setSyncTo(e.target.value)} required />
            <select aria-label="Sync Employee" value={syncEmpId} onChange={(e) => setSyncEmpId(e.target.value)}>
              <option value="">All Employees</option>
              {employees.map((emp) => <option key={emp.id} value={emp.id}>{emp.employeeCode} · {emp.fullName}</option>)}
            </select>
            <button type="submit" className="btn-primary btn-sm" disabled={saving}>Run Sync</button>
          </form>
          {syncResult && (
            <div style={{ padding: '12px', background: '#fff7ed', border: '1px solid #fdba74', borderRadius: '6px' }}>
              <strong>Sync Result:</strong>{' '}
              Created: {String(syncResult.createdCount ?? 0)} | Updated: {String(syncResult.updatedCount ?? 0)} |
              Removed Stale: {String(syncResult.removedStaleCount ?? 0)} |
              Manual Conflicts Skipped: {String(syncResult.skippedManualConflictCount ?? 0)} |
              Partial Leave Skipped: {String(syncResult.skippedPartialLeaveCount ?? 0)}
            </div>
          )}
        </div>
      )}

      {(subTab === 'import' || subTab === 'corrections' || subTab === 'reports') && (
        <AttendanceStage15EPanels
          mode={subTab}
          departments={departments}
          onError={onError}
          onSuccess={onSuccess}
        />
      )}
      {subTab === 'lopPolicy' && (
        <PayrollAttendancePanel onError={onError} onSuccess={onSuccess} />
      )}
    </div>
  );
};

export default AttendanceManagementView;
