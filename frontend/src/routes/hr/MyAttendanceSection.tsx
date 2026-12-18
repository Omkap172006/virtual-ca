import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useHrApi } from '../../hooks/useHrApi';

export const MyAttendanceSection: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const hrApi = useHrApi();

  const now = new Date();
  const [year, setYear] = useState(now.getFullYear());
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [shift, setShift] = useState<Record<string, unknown> | null>(null);
  const [summary, setSummary] = useState<Record<string, unknown> | null>(null);
  const [history, setHistory] = useState<Record<string, unknown>[]>([]);

  const loadData = useCallback(async () => {
    if (!activeOrgId) return;
    const start = `${year}-${String(month).padStart(2, '0')}-01`;
    const lastDay = new Date(year, month, 0).getDate();
    const end = `${year}-${String(month).padStart(2, '0')}-${String(lastDay).padStart(2, '0')}`;
    try {
      const [sh, sum, hist] = await Promise.all([
        hrApi.getMyAssignedShift(activeOrgId),
        hrApi.getMyAttendanceSummary(activeOrgId, year, month),
        hrApi.getMyAttendanceHistory(activeOrgId, start, end),
      ]);
      setShift(sh);
      setSummary(sum);
      setHistory(hist);
    } catch {
      // Employee may not have attendance records yet
    }
  }, [activeOrgId, hrApi, month, year]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  return (
    <div className="content-card" style={{ marginTop: '16px' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '8px', alignItems: 'center' }}>
        <h3 style={{ margin: 0 }}>{t('attendance.selfService.title', 'My Attendance & Shift')}</h3>
        <div style={{ display: 'flex', gap: '8px' }}>
          <input type="number" min={2000} max={2100} value={year} onChange={(e) => setYear(Number(e.target.value))} style={{ width: '80px' }} />
          <input type="number" min={1} max={12} value={month} onChange={(e) => setMonth(Number(e.target.value))} style={{ width: '60px' }} />
        </div>
      </div>

      {shift && shift.shiftCode ? (
        <p style={{ marginTop: '8px', fontSize: '0.9rem', color: '#334155' }}>
          <strong>{t('attendance.selfService.assignedShift', 'Assigned Shift')}:</strong>{' '}
          {String(shift.shiftCode)} – {String(shift.shiftName)} ({String(shift.shiftStartTime)}–{String(shift.shiftEndTime)} {String(shift.shiftTimezone)})
        </p>
      ) : (
        <p style={{ marginTop: '8px', fontSize: '0.9rem', color: '#64748b' }}>
          {t('attendance.selfService.noShift', 'No active shift assigned.')}
        </p>
      )}

      {summary && (
        <div style={{ display: 'flex', gap: '12px', flexWrap: 'wrap', marginBottom: '12px', fontSize: '0.85rem' }}>
          <span><strong>Present:</strong> {String(summary.presentDays ?? 0)}</span>
          <span><strong>Absent:</strong> {String(summary.absentDays ?? 0)}</span>
          <span><strong>Half Day:</strong> {String(summary.halfDays ?? 0)}</span>
          <span><strong>Paid Leave:</strong> {String(summary.paidLeaveDays ?? 0)}</span>
          <span><strong>Unpaid Leave:</strong> {String(summary.unpaidLeaveDays ?? 0)}</span>
          <span><strong>Holiday:</strong> {String(summary.holidayDays ?? 0)}</span>
          <span><strong>Weekly Off:</strong> {String(summary.weeklyOffDays ?? 0)}</span>
        </div>
      )}

      {history.length === 0 ? (
        <p style={{ color: '#64748b', marginBottom: 0 }}>{t('attendance.selfService.empty', 'No attendance records for this month.')}</p>
      ) : (
        <table className="data-table">
          <thead><tr><th>Date</th><th>Status</th><th>Shift</th><th>Worked (m)</th><th>Late (m)</th><th>Source</th></tr></thead>
          <tbody>
            {history.map((h) => (
              <tr key={String(h.id)}>
                <td>{String(h.attendanceDate)}</td>
                <td>{String(h.status)}</td>
                <td>{String(h.shiftCode || '—')}</td>
                <td>{String(h.workedMinutes ?? 0)}</td>
                <td>{String(h.lateMinutes ?? 0)}</td>
                <td>{String(h.source)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  );
};

export default MyAttendanceSection;
