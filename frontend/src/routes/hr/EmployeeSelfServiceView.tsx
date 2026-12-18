import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useHrApi } from '../../hooks/useHrApi';
import {
  EmployeeResponse,
  EmployeeSalaryAssignmentResponse,
  EmployeeSalaryStatementResponse,
  EmployeeTaxDeclarationResponse,
  EmployeeTaxRegimeSelectionResponse,
  PayrollRunResponse,
  PayrollTdsCalculationResponse,
  TaxDeclarationCategoryType,
  TaxRegime,
} from '../../types/hr';

const formatInr = (value?: number | null): string => {
  const num = Number(value ?? 0);
  return `₹${num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
};

export const EmployeeSelfServiceView: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const hrApi = useHrApi();

  const [financialYear, setFinancialYear] = useState('2026-27');
  const [loading, setLoading] = useState(false);
  const [unlinked, setUnlinked] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const [profile, setProfile] = useState<EmployeeResponse | null>(null);
  const [assignments, setAssignments] = useState<EmployeeSalaryAssignmentResponse[]>([]);
  const [payslips, setPayslips] = useState<PayrollRunResponse[]>([]);
  const [statement, setStatement] = useState<EmployeeSalaryStatementResponse | null>(null);
  const [regimes, setRegimes] = useState<EmployeeTaxRegimeSelectionResponse[]>([]);
  const [declarations, setDeclarations] = useState<EmployeeTaxDeclarationResponse[]>([]);
  const [tdsSummaries, setTdsSummaries] = useState<PayrollTdsCalculationResponse[]>([]);

  const [selectedRegime, setSelectedRegime] = useState<TaxRegime>('NEW_REGIME');
  const [declCode, setDeclCode] = useState('80C');
  const [declType, setDeclType] = useState<TaxDeclarationCategoryType>('DEDUCTION');
  const [declAmount, setDeclAmount] = useState('');
  const [declDesc, setDeclDesc] = useState('');

  const loadSelfService = useCallback(async () => {
    if (!activeOrgId) return;
    setLoading(true);
    setError(null);
    try {
      const prof = await hrApi.getMySelfServiceProfile(activeOrgId);
      setProfile(prof);
      setUnlinked(false);
      const [sal, slips, regs, decls, tds] = await Promise.all([
        hrApi.getMySelfServiceSalary(activeOrgId),
        hrApi.listMySelfServicePayslips(activeOrgId),
        hrApi.getMySelfServiceRegimes(activeOrgId),
        hrApi.listMySelfServiceDeclarations(activeOrgId, financialYear),
        hrApi.listMySelfServiceTds(activeOrgId, financialYear),
      ]);
      setAssignments(sal);
      setPayslips(slips);
      setRegimes(regs);
      setDeclarations(decls);
      setTdsSummaries(tds);
    } catch {
      setUnlinked(true);
    } finally {
      setLoading(false);
    }
  }, [activeOrgId, financialYear, hrApi]);

  useEffect(() => {
    loadSelfService();
  }, [loadSelfService]);

  const handleSaveRegime = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setError(null);
    setSuccessMsg(null);
    try {
      await hrApi.selectMySelfServiceRegime(activeOrgId, financialYear, selectedRegime);
      setSuccessMsg(t('tds.messages.regimeSaved', 'Employee tax regime selection saved.'));
      await loadSelfService();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save regime');
    }
  };

  const handleCreateDeclaration = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setError(null);
    setSuccessMsg(null);
    try {
      await hrApi.createMySelfServiceDeclaration(activeOrgId, {
        financialYear,
        categoryCode: declCode,
        categoryType: declType,
        declaredAmount: Number(declAmount || 0),
        description: declDesc.trim() || undefined,
      });
      setDeclAmount('');
      setDeclDesc('');
      setSuccessMsg(t('tds.messages.declCreated', 'Tax declaration created as DRAFT.'));
      await loadSelfService();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to create declaration');
    }
  };

  const handleSubmitDeclaration = async (id: string) => {
    if (!activeOrgId) return;
    setError(null);
    try {
      await hrApi.submitMySelfServiceDeclaration(activeOrgId, id);
      setSuccessMsg(t('tds.messages.declSubmitted', 'Declaration submitted for review.'));
      await loadSelfService();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to submit declaration');
    }
  };

  const handleViewStatement = async (runId: string) => {
    if (!activeOrgId) return;
    try {
      const stmt = await hrApi.getMySelfServiceStatement(activeOrgId, runId);
      setStatement(stmt);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load statement');
    }
  };

  if (loading && !profile) {
    return <div className="content-card"><p>{t('loading', 'Loading...')}</p></div>;
  }

  if (unlinked || !profile) {
    return (
      <div className="content-card" style={{ borderTop: '3px solid #FF6600' }}>
        <h1 style={{ marginTop: 0 }}>{t('selfService.title', 'Employee Self-Service')}</h1>
        <div className="message error" role="alert">
          {t('hr.restricted', 'Access restricted: Only organization OWNER and ADMIN users can view or manage employee records.')}{' '}
          {t('selfService.unlinkedNote', 'No linked employee profile was found for your account in this organization.')}
        </div>
      </div>
    );
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
      <div className="content-card" style={{ borderTop: '3px solid #FF6600' }}>
        <h1 style={{ margin: 0 }}>{t('selfService.title', 'Employee Self-Service')}</h1>
        <p style={{ margin: '4px 0 0', color: '#64748b' }}>
          {profile.employeeCode} · {profile.fullName} · {profile.departmentName || '—'} · {profile.designationName || '—'}
        </p>
      </div>

      {error && <div className="message error" role="alert">{error}</div>}
      {successMsg && <div className="message success" role="status">{successMsg}</div>}

      {/* Finalized Payslips */}
      <div className="content-card">
        <h2 style={{ marginTop: 0 }}>{t('selfService.payslipsTitle', 'My Finalized Salary Statements')}</h2>
        {payslips.length === 0 ? (
          <p style={{ color: '#64748b' }}>{t('selfService.noPayslips', 'No finalized payslips available yet.')}</p>
        ) : (
          <table className="data-table">
            <thead>
              <tr><th>Period</th><th>Gross</th><th>Deductions</th><th>Net Salary</th><th>Actions</th></tr>
            </thead>
            <tbody>
              {payslips.map((p) => (
                <tr key={p.id}>
                  <td>{p.periodName}</td>
                  <td>{formatInr(p.totalEarnings)}</td>
                  <td>{formatInr(p.totalDeductions)}</td>
                  <td><strong>{formatInr(p.totalNetPayable)}</strong></td>
                  <td>
                    <button type="button" className="btn-secondary btn-sm" onClick={() => handleViewStatement(p.id)}>
                      {t('payrollReports.statementBtn', 'Salary Statement')}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}

        {statement && (
          <div style={{ marginTop: '12px', padding: '12px', backgroundColor: '#fff7ed', border: '1px solid #FF6600', borderRadius: '6px' }}>
            <h4 style={{ margin: '0 0 6px' }}>{statement.organizationName} — {statement.periodName} ({statement.runStatus})</h4>
            <p style={{ margin: 0 }}>
              Gross: {formatInr(statement.grossEarnings)} · Deductions: {formatInr(statement.totalDeductions)} · TDS: {formatInr(statement.tdsDeducted)} · Net: <strong>{formatInr(statement.netSalary)}</strong>
            </p>
          </div>
        )}
      </div>

      {/* Salary Structure */}
      {assignments.length > 0 && (
        <div className="content-card">
          <h2 style={{ marginTop: 0 }}>{t('selfService.salaryTitle', 'My Salary Structure')}</h2>
          <p>{assignments[0].structureCode} · {assignments[0].structureName} (Effective {assignments[0].effectiveFrom})</p>
        </div>
      )}

      {/* Tax Regime & Declarations */}
      <div className="content-card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px' }}>
          <h2 style={{ margin: 0 }}>{t('selfService.taxTitle', 'My Tax Regime & Declarations')}</h2>
          <input type="text" value={financialYear} onChange={(e) => setFinancialYear(e.target.value)} style={{ width: '110px' }} aria-label="Financial Year" />
        </div>

        <form onSubmit={handleSaveRegime} style={{ display: 'flex', gap: '8px', alignItems: 'center', marginBottom: '14px', flexWrap: 'wrap' }}>
          <select value={selectedRegime} onChange={(e) => setSelectedRegime(e.target.value as TaxRegime)} aria-label="Tax Regime">
            <option value="NEW_REGIME">NEW_REGIME</option>
            <option value="OLD_REGIME">OLD_REGIME</option>
          </select>
          <button type="submit" className="btn-primary btn-sm">{t('tds.declarations.saveRegime', 'Save Regime Selection')}</button>
          {regimes[0] && <span>Active: <strong>{regimes[0].regime}</strong></span>}
        </form>

        <form onSubmit={handleCreateDeclaration} style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '12px' }}>
          <input type="text" value={declCode} onChange={(e) => setDeclCode(e.target.value)} placeholder="80C" required />
          <select value={declType} onChange={(e) => setDeclType(e.target.value as TaxDeclarationCategoryType)}>
            <option value="DEDUCTION">DEDUCTION</option>
            <option value="EXEMPTION">EXEMPTION</option>
          </select>
          <input type="number" min="0" value={declAmount} onChange={(e) => setDeclAmount(e.target.value)} placeholder="Amount" required />
          <input type="text" value={declDesc} onChange={(e) => setDeclDesc(e.target.value)} placeholder="Description" />
          <button type="submit" className="btn-primary btn-sm">{t('tds.declarations.add', 'Add Declaration')}</button>
        </form>

        {declarations.length > 0 && (
          <table className="data-table">
            <thead><tr><th>Category</th><th>Declared</th><th>Approved</th><th>Status</th><th>Feedback</th><th>Actions</th></tr></thead>
            <tbody>
              {declarations.map((d) => (
                <tr key={d.id}>
                  <td>{d.categoryCode}</td>
                  <td>{formatInr(d.declaredAmount)}</td>
                  <td>{d.approvedAmount != null ? formatInr(d.approvedAmount) : '—'}</td>
                  <td>{d.status}</td>
                  <td>{d.rejectionReason || '—'}</td>
                  <td>
                    {d.status === 'DRAFT' && (
                      <button type="button" className="btn-secondary btn-sm" onClick={() => handleSubmitDeclaration(d.id)}>
                        {t('tds.declarations.submit', 'Submit')}
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}

        {tdsSummaries[0] && (
          <div style={{ marginTop: '12px', padding: '10px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
            <strong>{t('tds.calc.annualTax', 'Annual Estimated Tax')}:</strong> {formatInr(tdsSummaries[0].annualEstimatedTax)} ·{' '}
            <strong>{t('tds.calc.suggestedMonthly', 'Suggested Monthly TDS')}:</strong> {formatInr(tdsSummaries[0].suggestedMonthlyTds)}
          </div>
        )}
      </div>
    </div>
  );
};

export default EmployeeSelfServiceView;
