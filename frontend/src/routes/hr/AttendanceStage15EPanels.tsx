import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useHrApi } from '../../hooks/useHrApi';
import { DepartmentResponse } from '../../types/hr';

interface AttendanceStage15EPanelsProps {
  mode: 'import' | 'corrections' | 'reports';
  departments: DepartmentResponse[];
  onError: (msg: string | null) => void;
  onSuccess: (msg: string | null) => void;
}

const STATUS_OPTIONS = ['PRESENT', 'ABSENT', 'HALF_DAY', 'PAID_LEAVE', 'UNPAID_LEAVE', 'HOLIDAY', 'WEEKLY_OFF'];

export const AttendanceStage15EPanels: React.FC<AttendanceStage15EPanelsProps> = ({
  mode,
  departments,
  onError,
  onSuccess,
}) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const hrApi = useHrApi();

  const [saving, setSaving] = useState(false);

  // Import state
  const [fileName, setFileName] = useState('attendance.csv');
  const [csvContent, setCsvContent] = useState('');
  const [previewResult, setPreviewResult] = useState<Record<string, unknown> | null>(null);
  const [batches, setBatches] = useState<Record<string, unknown>[]>([]);
  const [selectedBatchRows, setSelectedBatchRows] = useState<Record<string, unknown>[]>([]);

  // Corrections state
  const [corrRecordId, setCorrRecordId] = useState('');
  const [corrStatus, setCorrStatus] = useState('PRESENT');
  const [corrCheckIn, setCorrCheckIn] = useState('');
  const [corrCheckOut, setCorrCheckOut] = useState('');
  const [corrRemarks, setCorrRemarks] = useState('');
  const [corrReason, setCorrReason] = useState('');
  const [corrections, setCorrections] = useState<Record<string, unknown>[]>([]);

  // Reports state
  const today = new Date().toISOString().slice(0, 10);
  const firstOfMonth = `${today.slice(0, 7)}-01`;
  const [repStart, setRepStart] = useState(firstOfMonth);
  const [repEnd, setRepEnd] = useState(today);
  const [repDept, setRepDept] = useState('');
  const [repType, setRepType] = useState<'departments' | 'absences' | 'late-early' | 'missing-punch'>('departments');
  const [reportRows, setReportRows] = useState<Record<string, unknown>[]>([]);

  const loadData = useCallback(async () => {
    if (!activeOrgId) return;
    try {
      if (mode === 'import') {
        setBatches(await hrApi.listAttendanceImportBatches(activeOrgId));
      } else if (mode === 'corrections') {
        setCorrections(await hrApi.listAttendanceCorrections(activeOrgId));
      } else {
        setReportRows(await hrApi.getAttendanceReport(activeOrgId, repType, repStart, repEnd, repDept || undefined));
      }
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('attendance.errors.loadFailed', 'Failed to load data'));
    }
  }, [activeOrgId, hrApi, mode, onError, repDept, repEnd, repStart, repType, t]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const downloadFile = async (path: string, downloadName: string) => {
    if (!activeOrgId) return;
    try {
      const blob = await hrApi.downloadPayrollExport(activeOrgId, path);
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = downloadName;
      document.body.appendChild(a);
      a.click();
      document.body.removeChild(a);
      URL.revokeObjectURL(url);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : 'Download failed');
    }
  };

  if (mode === 'import') {
    const previewRows = Array.isArray(previewResult?.rows) ? (previewResult.rows as Record<string, unknown>[]) : [];
    return (
      <div className="content-card">
        <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '8px', marginBottom: '12px' }}>
          <h2 style={{ margin: 0 }}>{t('attendance.import.title', 'Bulk CSV Attendance Import')}</h2>
          <button
            type="button"
            className="btn-secondary btn-sm"
            onClick={() => activeOrgId && downloadFile(`/api/hr/attendance/import/template?organizationId=${activeOrgId}`, 'attendance-template.csv')}
          >
            {t('attendance.import.downloadTemplate', 'Download CSV Template')}
          </button>
        </div>

        <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '8px' }}>
          <input
            type="file"
            accept=".csv,text/csv"
            aria-label="CSV File"
            onChange={(e) => {
              const file = e.target.files?.[0];
              if (!file) return;
              setFileName(file.name);
              const reader = new FileReader();
              reader.onload = () => setCsvContent(String(reader.result || ''));
              reader.readAsText(file);
            }}
          />
          <button
            type="button"
            className="btn-secondary btn-sm"
            disabled={saving || !csvContent.trim()}
            onClick={async () => {
              if (!activeOrgId) return;
              setSaving(true); onError(null);
              try {
                setPreviewResult(await hrApi.previewAttendanceCsv(activeOrgId, fileName, csvContent));
              } catch (err: unknown) {
                onError(err instanceof Error ? err.message : 'Preview failed');
              } finally { setSaving(false); }
            }}
          >
            {t('attendance.import.preview', 'Preview & Validate')}
          </button>
          <button
            type="button"
            className="btn-primary btn-sm"
            disabled={saving || !csvContent.trim()}
            onClick={async () => {
              if (!activeOrgId) return;
              setSaving(true); onError(null); onSuccess(null);
              try {
                const res = await hrApi.commitAttendanceCsv(activeOrgId, fileName, csvContent);
                setPreviewResult(res);
                onSuccess(t('attendance.import.success', 'CSV attendance import completed.'));
                await loadData();
              } catch (err: unknown) {
                onError(err instanceof Error ? err.message : 'Import failed');
              } finally { setSaving(false); }
            }}
          >
            {t('attendance.import.commit', 'Import Valid Rows')}
          </button>
        </div>

        <textarea
          rows={5}
          placeholder="Paste CSV content here or upload a file..."
          value={csvContent}
          onChange={(e) => setCsvContent(e.target.value)}
          style={{ width: '100%', fontFamily: 'monospace', marginBottom: '12px' }}
        />

        {previewResult && (
          <div style={{ padding: '10px', background: '#fff7ed', border: '1px solid #fdba74', borderRadius: '6px', marginBottom: '12px' }}>
            <strong>Summary:</strong> Total: {String(previewResult.totalRows ?? 0)} | Accepted: {String(previewResult.acceptedRows ?? 0)} |
            Rejected: {String(previewResult.rejectedRows ?? 0)} | Skipped: {String(previewResult.skippedRows ?? 0)} |
            Duplicate: {String(previewResult.duplicateRows ?? 0)}
            {Boolean(previewResult.duplicateFileDetected) && (
              <span style={{ color: '#9a3412', marginLeft: '8px', fontWeight: 600 }}>(Duplicate file hash detected)</span>
            )}
          </div>
        )}

        {previewRows.length > 0 && (
          <table className="data-table" style={{ marginBottom: '16px' }}>
            <thead><tr><th>Row</th><th>Employee</th><th>Date</th><th>Status</th><th>Result</th><th>Error / Note</th></tr></thead>
            <tbody>
              {previewRows.map((r, i) => (
                <tr key={i}>
                  <td>{String(r.rowNumber)}</td>
                  <td>{String(r.employeeCode)}</td>
                  <td>{String(r.attendanceDate)}</td>
                  <td>{String(r.status)}</td>
                  <td>{String(r.rowStatus)}</td>
                  <td>{String(r.errorMessage || '—')}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}

        <h3>{t('attendance.import.history', 'Import Batch History')}</h3>
        {batches.length === 0 ? (
          <p style={{ color: '#64748b' }}>No import batches recorded yet.</p>
        ) : (
          <table className="data-table">
            <thead><tr><th>File</th><th>Total</th><th>Accepted</th><th>Rejected</th><th>Skipped</th><th>Duplicate</th><th>Action</th></tr></thead>
            <tbody>
              {batches.map((b) => (
                <tr key={String(b.id)}>
                  <td>{String(b.fileName)}</td>
                  <td>{String(b.totalRows)}</td>
                  <td>{String(b.acceptedRows)}</td>
                  <td>{String(b.rejectedRows)}</td>
                  <td>{String(b.skippedRows)}</td>
                  <td>{String(b.duplicateRows)}</td>
                  <td>
                    <button
                      type="button"
                      className="btn-secondary btn-sm"
                      onClick={async () => {
                        if (!activeOrgId) return;
                        setSelectedBatchRows(await hrApi.listAttendanceImportBatchRows(activeOrgId, String(b.id), 'REJECTED'));
                      }}
                    >
                      View Rejected
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}

        {selectedBatchRows.length > 0 && (
          <div style={{ marginTop: '12px' }}>
            <h4>Rejected Rows</h4>
            <table className="data-table">
              <thead><tr><th>Row</th><th>Employee</th><th>Date</th><th>Error</th></tr></thead>
              <tbody>
                {selectedBatchRows.map((r) => (
                  <tr key={String(r.id)}>
                    <td>{String(r.rowNumber)}</td>
                    <td>{String(r.employeeCode)}</td>
                    <td>{String(r.attendanceDate)}</td>
                    <td>{String(r.errorMessage)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    );
  }

  if (mode === 'corrections') {
    return (
      <div className="content-card">
        <h2 style={{ marginTop: 0 }}>{t('attendance.corrections.title', 'Immutable Attendance Corrections')}</h2>
        <form
          onSubmit={async (e) => {
            e.preventDefault();
            if (!activeOrgId) return;
            setSaving(true); onError(null); onSuccess(null);
            try {
              await hrApi.correctAttendanceRecord(activeOrgId, corrRecordId.trim(), {
                status: corrStatus,
                checkInAt: corrCheckIn ? new Date(corrCheckIn).toISOString() : null,
                checkOutAt: corrCheckOut ? new Date(corrCheckOut).toISOString() : null,
                remarks: corrRemarks || null,
                reason: corrReason,
              });
              setCorrRecordId(''); setCorrReason(''); setCorrRemarks(''); setCorrCheckIn(''); setCorrCheckOut('');
              onSuccess(t('attendance.corrections.success', 'Attendance correction recorded in immutable history.'));
              await loadData();
            } catch (err: unknown) {
              onError(err instanceof Error ? err.message : 'Correction failed');
            } finally { setSaving(false); }
          }}
          style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))', gap: '8px', marginBottom: '16px', alignItems: 'end' }}
        >
          <input type="text" placeholder="Attendance Record ID" value={corrRecordId} onChange={(e) => setCorrRecordId(e.target.value)} required />
          <select value={corrStatus} onChange={(e) => setCorrStatus(e.target.value)}>
            {STATUS_OPTIONS.map((s) => <option key={s} value={s}>{s}</option>)}
          </select>
          <input type="datetime-local" aria-label="Corrected Check-in" value={corrCheckIn} onChange={(e) => setCorrCheckIn(e.target.value)} />
          <input type="datetime-local" aria-label="Corrected Check-out" value={corrCheckOut} onChange={(e) => setCorrCheckOut(e.target.value)} />
          <input type="text" placeholder="Remarks" value={corrRemarks} onChange={(e) => setCorrRemarks(e.target.value)} />
          <input type="text" placeholder="Mandatory Reason (min 5 chars)" value={corrReason} onChange={(e) => setCorrReason(e.target.value)} required minLength={5} />
          <button type="submit" className="btn-primary btn-sm" disabled={saving}>Apply Correction</button>
        </form>

        <h3>{t('attendance.corrections.history', 'Correction History (Append-Only)')}</h3>
        {corrections.length === 0 ? (
          <p style={{ color: '#64748b' }}>No attendance corrections recorded yet.</p>
        ) : (
          <table className="data-table">
            <thead><tr><th>Date</th><th>Employee</th><th>Original → Corrected</th><th>Worked (m)</th><th>Reason</th><th>Actor</th></tr></thead>
            <tbody>
              {corrections.map((c) => (
                <tr key={String(c.id)}>
                  <td>{String(c.attendanceDate)}</td>
                  <td>{String(c.employeeCode)} · {String(c.employeeName)}</td>
                  <td>{String(c.originalStatus)} → <strong>{String(c.correctedStatus)}</strong></td>
                  <td>{String(c.originalWorkedMinutes)} → {String(c.correctedWorkedMinutes)}</td>
                  <td>{String(c.reason)}</td>
                  <td>{String(c.correctedByEmail || '')}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    );
  }

  const exportTypeMap: Record<typeof repType, string> = {
    departments: 'DEPARTMENTS',
    absences: 'ABSENCES',
    'late-early': 'LATE_EARLY',
    'missing-punch': 'MISSING_PUNCH',
  };

  return (
    <div className="content-card">
      <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '8px', marginBottom: '12px' }}>
        <h2 style={{ margin: 0 }}>{t('attendance.reports.title', 'Attendance Reports & Exports')}</h2>
        <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
          <button
            type="button"
            className="btn-secondary btn-sm"
            onClick={() => activeOrgId && downloadFile(`/api/hr/attendance/reports/export/${exportTypeMap[repType]}?organizationId=${activeOrgId}&format=CSV&startDate=${repStart}&endDate=${repEnd}${repDept ? `&departmentId=${repDept}` : ''}`, `attendance-${repType}.csv`)}
          >
            Export CSV
          </button>
          <button
            type="button"
            className="btn-primary btn-sm"
            onClick={() => activeOrgId && downloadFile(`/api/hr/attendance/reports/export/${exportTypeMap[repType]}?organizationId=${activeOrgId}&format=XLSX&startDate=${repStart}&endDate=${repEnd}${repDept ? `&departmentId=${repDept}` : ''}`, `attendance-${repType}.xlsx`)}
          >
            Export XLSX
          </button>
        </div>
      </div>

      <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '12px' }}>
        <select value={repType} onChange={(e) => setRepType(e.target.value as typeof repType)}>
          <option value="departments">Department Summary</option>
          <option value="absences">Absences & Half-Days</option>
          <option value="late-early">Late Arrivals & Early Departures</option>
          <option value="missing-punch">Missing Check-in / Check-out</option>
        </select>
        <input type="date" value={repStart} onChange={(e) => setRepStart(e.target.value)} />
        <input type="date" value={repEnd} onChange={(e) => setRepEnd(e.target.value)} />
        <select value={repDept} onChange={(e) => setRepDept(e.target.value)}>
          <option value="">All Departments</option>
          {departments.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
        </select>
      </div>

      {reportRows.length === 0 ? (
        <p style={{ color: '#64748b' }}>No report records found for the selected period.</p>
      ) : (
        <table className="data-table">
          <thead>
            <tr>
              {Object.keys(reportRows[0]).map((k) => <th key={k}>{k}</th>)}
            </tr>
          </thead>
          <tbody>
            {reportRows.map((row, i) => (
              <tr key={i}>
                {Object.keys(reportRows[0]).map((k) => <td key={k}>{String(row[k] ?? '—')}</td>)}
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  );
};

export default AttendanceStage15EPanels;
