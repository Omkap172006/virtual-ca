import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useHrApi } from '../../hooks/useHrApi';
import {
  EmployeeJoiningExitRow,
  EmployeeSalaryStatementResponse,
  PayrollAuditActivityRow,
  PayrollComponentSummaryRow,
  PayrollGroupSummaryRow,
  PayrollRegisterRowResponse,
  PayrollReportSummaryResponse,
  PayrollRunResponse,
  PayrollTdsReportRow,
} from '../../types/hr';

interface PayrollReportsViewProps {
  onError: (msg: string | null) => void;
  onSuccess: (msg: string | null) => void;
}

const formatInr = (value?: number | null): string => {
  const num = Number(value ?? 0);
  return `₹${num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
};

export const PayrollReportsView: React.FC<PayrollReportsViewProps> = ({ onError, onSuccess }) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const hrApi = useHrApi();

  const [financialYear, setFinancialYear] = useState('2026-27');
  const [runs, setRuns] = useState<PayrollRunResponse[]>([]);
  const [selectedRunId, setSelectedRunId] = useState('');
  const [summary, setSummary] = useState<PayrollReportSummaryResponse | null>(null);
  const [registerRows, setRegisterRows] = useState<PayrollRegisterRowResponse[]>([]);
  const [regPage, setRegPage] = useState(0);
  const [regTotalPages, setRegTotalPages] = useState(0);
  const [deptRows, setDeptRows] = useState<PayrollGroupSummaryRow[]>([]);
  const [compRows, setCompRows] = useState<PayrollComponentSummaryRow[]>([]);
  const [tdsRows, setTdsRows] = useState<PayrollTdsReportRow[]>([]);
  const [joinExitRows, setJoinExitRows] = useState<EmployeeJoiningExitRow[]>([]);
  const [auditRows, setAuditRows] = useState<PayrollAuditActivityRow[]>([]);
  const [statement, setStatement] = useState<EmployeeSalaryStatementResponse | null>(null);
  const [loading, setLoading] = useState(false);

  const loadSummaryAndRuns = useCallback(async () => {
    if (!activeOrgId) return;
    setLoading(true);
    try {
      const [sum, runList, tds, je, audit] = await Promise.all([
        hrApi.getPayrollReportSummary(activeOrgId, financialYear),
        hrApi.listPayrollRuns(activeOrgId),
        hrApi.getPayrollTdsReport(activeOrgId, financialYear),
        hrApi.getJoiningsExitsReport(activeOrgId),
        hrApi.getPayrollAuditActivity(activeOrgId),
      ]);
      setSummary(sum);
      setRuns(runList);
      setTdsRows(tds);
      setJoinExitRows(je);
      setAuditRows(audit);
      if (!selectedRunId && runList.length > 0) {
        setSelectedRunId(runList[0].id);
      }
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payrollReports.errors.loadFailed', 'Failed to load payroll reports'));
    } finally {
      setLoading(false);
    }
  }, [activeOrgId, financialYear, hrApi, onError, selectedRunId, t]);

  const loadRunReports = useCallback(async () => {
    if (!activeOrgId || !selectedRunId) {
      setRegisterRows([]);
      setDeptRows([]);
      setCompRows([]);
      return;
    }
    try {
      const [reg, depts, comps] = await Promise.all([
        hrApi.getPayrollRegister(activeOrgId, selectedRunId, regPage, 20),
        hrApi.getPayrollDepartmentSummary(activeOrgId, selectedRunId),
        hrApi.getPayrollComponentSummary(activeOrgId, selectedRunId),
      ]);
      setRegisterRows(reg.content || []);
      setRegTotalPages(reg.totalPages || 0);
      setDeptRows(depts);
      setCompRows(comps);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payrollReports.errors.loadRunFailed', 'Failed to load run report details'));
    }
  }, [activeOrgId, hrApi, onError, regPage, selectedRunId, t]);

  useEffect(() => {
    loadSummaryAndRuns();
  }, [loadSummaryAndRuns]);

  useEffect(() => {
    loadRunReports();
  }, [loadRunReports]);

  const handleExport = async (reportType: string, format: 'CSV' | 'XLSX' | 'PDF') => {
    if (!activeOrgId) return;
    onError(null);
    onSuccess(null);
    try {
      const q = new URLSearchParams({ organizationId: activeOrgId, format, financialYear });
      if (selectedRunId) q.set('payrollRunId', selectedRunId);
      const blob = await hrApi.downloadPayrollExport(activeOrgId, `/api/hr/payroll/reports/export/${reportType}?${q.toString()}`);
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `payroll-${reportType.toLowerCase()}.${format.toLowerCase()}`;
      a.click();
      URL.revokeObjectURL(url);
      onSuccess(t('payrollReports.messages.exported', 'Export downloaded.'));
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payrollReports.errors.exportFailed', 'Export failed'));
    }
  };

  const handleViewStatement = async (empId: string) => {
    if (!activeOrgId || !selectedRunId) return;
    onError(null);
    try {
      const stmt = await hrApi.getEmployeeSalaryStatement(activeOrgId, selectedRunId, empId);
      setStatement(stmt);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('payrollReports.errors.statementFailed', 'Failed to load salary statement'));
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
      {/* Filters & Export Bar */}
      <div className="content-card" style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '12px', alignItems: 'end' }}>
        <div style={{ display: 'flex', gap: '12px', flexWrap: 'wrap' }}>
          <div>
            <label htmlFor="rep-fy">{t('tds.fields.financialYear', 'Financial Year')}</label>
            <input id="rep-fy" type="text" value={financialYear} onChange={(e) => setFinancialYear(e.target.value)} />
          </div>
          <div>
            <label htmlFor="rep-run">{t('payrollReports.selectRun', 'Payroll Run')}</label>
            <select id="rep-run" value={selectedRunId} onChange={(e) => { setSelectedRunId(e.target.value); setRegPage(0); }}>
              <option value="">{t('select', 'Select...')}</option>
              {runs.map((r) => (
                <option key={r.id} value={r.id}>{r.periodName} (#{r.runNumber} · {r.status})</option>
              ))}
            </select>
          </div>
        </div>
        {selectedRunId && (
          <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
            <button type="button" className="btn-secondary btn-sm" onClick={() => handleExport('REGISTER', 'CSV')}>Register CSV</button>
            <button type="button" className="btn-secondary btn-sm" onClick={() => handleExport('REGISTER', 'XLSX')}>Register XLSX</button>
            <button type="button" className="btn-secondary btn-sm" onClick={() => handleExport('REGISTER', 'PDF')}>Register PDF</button>
            <button type="button" className="btn-secondary btn-sm" onClick={() => handleExport('RECONCILIATION', 'CSV')}>Recon CSV</button>
            <button type="button" className="btn-secondary btn-sm" onClick={() => handleExport('TDS', 'CSV')}>TDS CSV</button>
          </div>
        )}
      </div>

      {/* FY Summary KPIs */}
      {loading && !summary ? (
        <p>{t('loading', 'Loading...')}</p>
      ) : summary && (
        <div className="content-card">
          <h2 style={{ marginTop: 0 }}>{t('payrollReports.summaryTitle', 'Financial Year Payroll Summary')} ({summary.financialYear})</h2>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(155px, 1fr))', gap: '10px' }}>
            <div style={{ padding: '10px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
              <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('payrollReports.finalizedGross', 'Finalized Gross')}</div>
              <div style={{ fontWeight: 700 }}>{formatInr(summary.totalGrossEarnings)}</div>
            </div>
            <div style={{ padding: '10px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
              <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('payrollReports.netPayable', 'Finalized Net Payable')}</div>
              <div style={{ fontWeight: 700 }}>{formatInr(summary.totalNetPayable)}</div>
            </div>
            <div style={{ padding: '10px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
              <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('payrollReports.postedPayments', 'Posted Payments')}</div>
              <div style={{ fontWeight: 700 }}>{formatInr(summary.totalPostedPayments)}</div>
            </div>
            <div style={{ padding: '10px', backgroundColor: '#fff7ed', borderRadius: '6px' }}>
              <div style={{ fontSize: '0.8rem', color: '#9a3412' }}>{t('payrollReports.outstanding', 'Outstanding Payable')}</div>
              <div style={{ fontWeight: 700, color: '#9a3412' }}>{formatInr(summary.outstandingSalaryPayable)}</div>
            </div>
            <div style={{ padding: '10px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
              <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('payrollReports.actualTds', 'Actual TDS Deducted')}</div>
              <div style={{ fontWeight: 700 }}>{formatInr(summary.totalActualTdsDeducted)}</div>
            </div>
            <div style={{ padding: '10px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
              <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('payrollReports.estimatedTds', 'Estimated Annual TDS')}</div>
              <div style={{ fontWeight: 700 }}>{formatInr(summary.totalEstimatedAnnualTds)}</div>
            </div>
          </div>
        </div>
      )}

      {/* Paginated Salary Register */}
      <div className="content-card">
        <h2 style={{ marginTop: 0 }}>{t('payrollReports.registerTitle', 'Employee Salary Register')}</h2>
        {registerRows.length === 0 ? (
          <p style={{ color: '#64748b' }}>{t('payrollReports.empty', 'No payroll register entries for the selected run.')}</p>
        ) : (
          <>
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('hr.fields.employeeCode', 'Code')}</th>
                  <th>{t('hr.fields.name', 'Employee')}</th>
                  <th>{t('hr.fields.department', 'Department')}</th>
                  <th>{t('payroll.runs.earnings', 'Earnings')}</th>
                  <th>{t('payroll.runs.deductions', 'Deductions')}</th>
                  <th>{t('payrollReports.actualTds', 'TDS')}</th>
                  <th>{t('payroll.runs.netPayable', 'Net Payable')}</th>
                  <th>{t('actions', 'Actions')}</th>
                </tr>
              </thead>
              <tbody>
                {registerRows.map((r) => (
                  <tr key={r.payrollRunItemId}>
                    <td>{r.employeeCode}</td>
                    <td>{r.employeeName}</td>
                    <td>{r.departmentName || '—'}</td>
                    <td>{formatInr(r.totalEarnings)}</td>
                    <td>{formatInr(r.totalDeductions)}</td>
                    <td>{formatInr(r.actualTdsDeducted)}</td>
                    <td><strong>{formatInr(r.netPayable)}</strong></td>
                    <td>
                      {r.runStatus === 'FINALIZED' && (
                        <button type="button" className="btn-secondary btn-sm" onClick={() => handleViewStatement(r.employeeId)}>
                          {t('payrollReports.statementBtn', 'Salary Statement')}
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {regTotalPages > 1 && (
              <div style={{ display: 'flex', gap: '8px', marginTop: '10px', alignItems: 'center' }}>
                <button type="button" className="btn-secondary btn-sm" disabled={regPage === 0} onClick={() => setRegPage(regPage - 1)}>Prev</button>
                <span>Page {regPage + 1} / {regTotalPages}</span>
                <button type="button" className="btn-secondary btn-sm" disabled={regPage + 1 >= regTotalPages} onClick={() => setRegPage(regPage + 1)}>Next</button>
              </div>
            )}
          </>
        )}
      </div>

      {/* Salary Statement Modal/Panel */}
      {statement && (
        <div className="content-card" style={{ border: '2px solid #FF6600' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <h3 style={{ margin: 0 }}>{statement.organizationName} — {t('payrollReports.statementTitle', 'Official Salary Statement')} ({statement.periodName})</h3>
            <button type="button" className="btn-secondary btn-sm" onClick={() => setStatement(null)}>{t('close', 'Close')}</button>
          </div>
          <p style={{ color: '#64748b' }}>
            {statement.employeeCode} · {statement.employeeName} · {statement.departmentName || '—'} · {statement.eligibleDays}/{statement.totalPeriodDays} days · Status: {statement.runStatus}
          </p>
          <p>
            <strong>{t('payrollReports.finalizedGross', 'Gross')}:</strong> {formatInr(statement.grossEarnings)} ·{' '}
            <strong>{t('payroll.runs.deductions', 'Deductions')}:</strong> {formatInr(statement.totalDeductions)} ·{' '}
            <strong>{t('payrollReports.actualTds', 'TDS')}:</strong> {formatInr(statement.tdsDeducted)} ·{' '}
            <strong>{t('payroll.runs.netPayable', 'Net Salary')}:</strong> {formatInr(statement.netSalary)}
          </p>
        </div>
      )}

      {/* Department & Component Summaries */}
      {(deptRows.length > 0 || compRows.length > 0) && (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(300px, 1fr))', gap: '16px' }}>
          <div className="content-card">
            <h3 style={{ marginTop: 0 }}>{t('payrollReports.deptTitle', 'Department Summary')}</h3>
            <table className="data-table">
              <thead><tr><th>Department</th><th>Employees</th><th>Net Payable</th></tr></thead>
              <tbody>
                {deptRows.map((d, i) => (
                  <tr key={i}><td>{d.groupName}</td><td>{d.employeeCount}</td><td>{formatInr(d.totalNetPayable)}</td></tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="content-card">
            <h3 style={{ marginTop: 0 }}>{t('payrollReports.compTitle', 'Component Breakdown')}</h3>
            <table className="data-table">
              <thead><tr><th>Component</th><th>Category</th><th>Amount</th></tr></thead>
              <tbody>
                {compRows.map((c, i) => (
                  <tr key={i}><td>{c.componentCode} · {c.componentName}</td><td>{c.category}</td><td>{formatInr(c.totalAmount)}</td></tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* TDS & Joinings/Exits & Audit */}
      {tdsRows.length > 0 && (
        <div className="content-card">
          <h3 style={{ marginTop: 0 }}>{t('payrollReports.tdsTitle', 'TDS & Tax Summary')}</h3>
          <table className="data-table">
            <thead><tr><th>Employee</th><th>Regime</th><th>Annual Est. Tax</th><th>Suggested Monthly</th><th>Actual Run TDS</th></tr></thead>
            <tbody>
              {tdsRows.map((tr) => (
                <tr key={tr.employeeId}>
                  <td>{tr.employeeCode} · {tr.employeeName}</td>
                  <td>{tr.regime || '—'}</td>
                  <td>{formatInr(tr.annualEstimatedTax)}</td>
                  <td>{formatInr(tr.suggestedMonthlyTds)}</td>
                  <td>{formatInr(tr.actualRunTdsDeducted)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {joinExitRows.length > 0 && (
        <div className="content-card">
          <h3 style={{ marginTop: 0 }}>{t('payrollReports.joinExitTitle', 'Employee Joining & Exit Summary')}</h3>
          <table className="data-table">
            <thead><tr><th>Employee</th><th>Joining Date</th><th>Exit Date</th><th>Status</th></tr></thead>
            <tbody>
              {joinExitRows.map((j) => (
                <tr key={j.employeeId}>
                  <td>{j.employeeCode} · {j.employeeName}</td>
                  <td>{j.joiningDate || '—'}</td>
                  <td>{j.exitDate || '—'}</td>
                  <td>{j.employmentStatus}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {auditRows.length > 0 && (
        <div className="content-card">
          <h3 style={{ marginTop: 0 }}>{t('payrollReports.auditTitle', 'Recent HR & Payroll Activity')}</h3>
          <table className="data-table">
            <thead><tr><th>Event</th><th>Description</th><th>Actor</th></tr></thead>
            <tbody>
              {auditRows.slice(0, 15).map((a) => (
                <tr key={a.id}><td>{a.eventType}</td><td>{a.description}</td><td>{a.actorEmail || '—'}</td></tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};

export default PayrollReportsView;
