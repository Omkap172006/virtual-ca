import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useHrApi } from '../../hooks/useHrApi';
import {
  EmployeeResponse,
  EmployeeTaxDeclarationResponse,
  EmployeeTaxRegimeSelectionResponse,
  PayrollTaxConfigResponse,
  PayrollTdsCalculationResponse,
  TaxDeclarationCategoryType,
  TaxRegime,
  TaxSlabDto,
} from '../../types/hr';

interface TaxTdsViewProps {
  employees: EmployeeResponse[];
  onError: (msg: string | null) => void;
  onSuccess: (msg: string | null) => void;
}

const formatInr = (value?: number | null): string => {
  const num = Number(value ?? 0);
  return `₹${num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
};

export const TaxTdsView: React.FC<TaxTdsViewProps> = ({ employees, onError, onSuccess }) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const hrApi = useHrApi();

  const [financialYear, setFinancialYear] = useState('2026-27');
  const [selectedEmployeeId, setSelectedEmployeeId] = useState('');
  const [saving, setSaving] = useState(false);

  const [configs, setConfigs] = useState<PayrollTaxConfigResponse[]>([]);
  const [regimeSelections, setRegimeSelections] = useState<EmployeeTaxRegimeSelectionResponse[]>([]);
  const [declarations, setDeclarations] = useState<EmployeeTaxDeclarationResponse[]>([]);
  const [calculations, setCalculations] = useState<PayrollTdsCalculationResponse[]>([]);

  // Draft Config Form
  const [cfgRegime, setCfgRegime] = useState<TaxRegime>('NEW_REGIME');
  const [cfgStdDed, setCfgStdDed] = useState('75000');
  const [cfgCess, setCfgCess] = useState('4');
  const [cfgRebateEnabled, setCfgRebateEnabled] = useState(false);
  const [cfgRebateLimit, setCfgRebateLimit] = useState('700000');
  const [cfgRebateMax, setCfgRebateMax] = useState('25000');
  const [slabs, setSlabs] = useState<TaxSlabDto[]>([
    { lowerBound: 0, upperBound: 300000, taxRatePercent: 0, displayOrder: 1 },
    { lowerBound: 300000, upperBound: null, taxRatePercent: 10, displayOrder: 2 },
  ]);

  // Regime & Declaration Form
  const [empRegime, setEmpRegime] = useState<TaxRegime>('NEW_REGIME');
  const [declCategoryCode, setDeclCategoryCode] = useState('80C');
  const [declCategoryType, setDeclCategoryType] = useState<TaxDeclarationCategoryType>('DEDUCTION');
  const [declAmount, setDeclAmount] = useState('');
  const [declPrevTds, setDeclPrevTds] = useState('');
  const [declDesc, setDeclDesc] = useState('');
  const [rejectingDeclId, setRejectingDeclId] = useState<string | null>(null);
  const [rejectDeclReason, setRejectDeclReason] = useState('');
  const [remainingPeriods, setRemainingPeriods] = useState('12');

  const loadConfigsAndDeclarations = useCallback(async () => {
    if (!activeOrgId) return;
    try {
      const [cfgList, declList] = await Promise.all([
        hrApi.listTaxConfigs(activeOrgId, financialYear),
        hrApi.listTaxDeclarations(activeOrgId, financialYear, selectedEmployeeId || undefined),
      ]);
      setConfigs(cfgList);
      setDeclarations(declList);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('tds.errors.loadFailed', 'Failed to load tax data'));
    }
  }, [activeOrgId, financialYear, hrApi, onError, selectedEmployeeId, t]);

  const loadEmployeeTaxDetails = useCallback(async () => {
    if (!activeOrgId || !selectedEmployeeId) {
      setRegimeSelections([]);
      setCalculations([]);
      return;
    }
    try {
      const [regList, calcList] = await Promise.all([
        hrApi.listRegimeSelections(activeOrgId, selectedEmployeeId),
        hrApi.listEmployeeTdsHistory(activeOrgId, selectedEmployeeId, financialYear),
      ]);
      setRegimeSelections(regList);
      setCalculations(calcList);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('tds.errors.loadEmployeeFailed', 'Failed to load employee tax history'));
    }
  }, [activeOrgId, financialYear, hrApi, onError, selectedEmployeeId, t]);

  useEffect(() => {
    loadConfigsAndDeclarations();
  }, [loadConfigsAndDeclarations]);

  useEffect(() => {
    loadEmployeeTaxDetails();
  }, [loadEmployeeTaxDetails]);

  const handleCreateDraftConfig = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.createDraftTaxConfig(activeOrgId, {
        financialYear,
        regime: cfgRegime,
        effectiveStartDate: `${financialYear.slice(0, 4)}-04-01`,
        effectiveEndDate: `${Number(financialYear.slice(0, 4)) + 1}-03-31`,
        standardDeduction: Number(cfgStdDed || 0),
        rebateEnabled: cfgRebateEnabled,
        rebateIncomeLimit: cfgRebateEnabled ? Number(cfgRebateLimit || 0) : null,
        rebateMaxAmount: cfgRebateEnabled ? Number(cfgRebateMax || 0) : null,
        surchargeEnabled: false,
        marginalReliefEnabled: false,
        cessRatePercent: Number(cfgCess || 0),
        sampleConfig: true,
        slabs,
        rules: [
          {
            ruleType: 'DEDUCTION_LIMIT',
            categoryCode: '80C',
            categoryName: 'Section 80C',
            maxLimitAmount: 150000,
            requiresApproval: true,
            displayOrder: 1,
          },
        ],
      });
      onSuccess(t('tds.messages.configCreated', 'Draft tax configuration created.'));
      await loadConfigsAndDeclarations();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('tds.errors.configCreateFailed', 'Failed to create tax configuration'));
    } finally {
      setSaving(false);
    }
  };

  const handlePublishConfig = async (configId: string) => {
    if (!activeOrgId) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.publishTaxConfig(activeOrgId, configId);
      onSuccess(t('tds.messages.configPublished', 'Tax configuration published as ACTIVE.'));
      await loadConfigsAndDeclarations();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('tds.errors.configPublishFailed', 'Failed to publish tax configuration'));
    } finally {
      setSaving(false);
    }
  };

  const handleSelectRegime = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !selectedEmployeeId) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.selectEmployeeRegime(activeOrgId, {
        employeeId: selectedEmployeeId,
        financialYear,
        regime: empRegime,
      });
      onSuccess(t('tds.messages.regimeSaved', 'Employee tax regime selection saved.'));
      await loadEmployeeTaxDetails();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('tds.errors.regimeFailed', 'Failed to select tax regime'));
    } finally {
      setSaving(false);
    }
  };

  const handleCreateDeclaration = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !selectedEmployeeId) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.createTaxDeclaration(activeOrgId, {
        employeeId: selectedEmployeeId,
        financialYear,
        categoryCode: declCategoryCode,
        categoryType: declCategoryType,
        declaredAmount: Number(declAmount || 0),
        previousEmployerTds: declPrevTds ? Number(declPrevTds) : undefined,
        description: declDesc.trim() || undefined,
      });
      setDeclAmount('');
      setDeclPrevTds('');
      setDeclDesc('');
      onSuccess(t('tds.messages.declCreated', 'Tax declaration created as DRAFT.'));
      await loadConfigsAndDeclarations();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('tds.errors.declCreateFailed', 'Failed to create tax declaration'));
    } finally {
      setSaving(false);
    }
  };

  const handleSubmitDecl = async (id: string) => {
    if (!activeOrgId) return;
    setSaving(true);
    onError(null);
    try {
      await hrApi.submitTaxDeclaration(activeOrgId, id);
      onSuccess(t('tds.messages.declSubmitted', 'Declaration submitted for review.'));
      await loadConfigsAndDeclarations();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('tds.errors.declSubmitFailed', 'Failed to submit declaration'));
    } finally {
      setSaving(false);
    }
  };

  const handleApproveDecl = async (id: string) => {
    if (!activeOrgId) return;
    setSaving(true);
    onError(null);
    try {
      await hrApi.approveTaxDeclaration(activeOrgId, id);
      onSuccess(t('tds.messages.declApproved', 'Declaration approved.'));
      await loadConfigsAndDeclarations();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('tds.errors.declApproveFailed', 'Failed to approve declaration'));
    } finally {
      setSaving(false);
    }
  };

  const handleRejectDecl = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !rejectingDeclId) return;
    setSaving(true);
    onError(null);
    try {
      await hrApi.rejectTaxDeclaration(activeOrgId, rejectingDeclId, rejectDeclReason);
      setRejectingDeclId(null);
      setRejectDeclReason('');
      onSuccess(t('tds.messages.declRejected', 'Declaration rejected.'));
      await loadConfigsAndDeclarations();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('tds.errors.declRejectFailed', 'Failed to reject declaration'));
    } finally {
      setSaving(false);
    }
  };

  const handleEstimateTds = async () => {
    if (!activeOrgId || !selectedEmployeeId) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.estimateEmployeeTds(activeOrgId, {
        employeeId: selectedEmployeeId,
        financialYear,
        remainingPeriods: Number(remainingPeriods || 12),
      });
      onSuccess(t('tds.messages.estimateComputed', 'Section 192 TDS estimate calculated and saved.'));
      await loadEmployeeTaxDetails();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('tds.errors.estimateFailed', 'Failed to calculate TDS estimate'));
    } finally {
      setSaving(false);
    }
  };

  const latestCalc = calculations[0] || null;
  const activeConfigsCount = configs.filter((c) => c.status === 'ACTIVE').length;

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
      <div className="content-card" style={{ borderLeft: '4px solid #FF6600', backgroundColor: '#fff7ed' }}>
        <strong>{t('tds.noticeTitle', 'Advisory Notice')}:</strong>{' '}
        {t('tds.noticeBody', 'Tax configurations are organization-managed rules. Verify slabs, rebates, and deductions with a qualified Indian tax professional before filing statutory returns.')}
      </div>

      {/* FY & Employee Selector */}
      <div className="content-card" style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: '12px' }}>
        <div>
          <label htmlFor="tds-fy">{t('tds.fields.financialYear', 'Financial Year')}</label>
          <input id="tds-fy" type="text" value={financialYear} onChange={(e) => setFinancialYear(e.target.value)} />
        </div>
        <div>
          <label htmlFor="tds-employee">{t('tds.fields.employee', 'Employee')}</label>
          <select id="tds-employee" value={selectedEmployeeId} onChange={(e) => setSelectedEmployeeId(e.target.value)}>
            <option value="">{t('tds.selectEmployee', 'Select Employee...')}</option>
            {employees.map((e) => (
              <option key={e.id} value={e.id}>{e.employeeCode} - {e.fullName}</option>
            ))}
          </select>
        </div>
      </div>

      {activeConfigsCount === 0 && (
        <div className="message error">
          {t('tds.warnings.noActiveConfig', 'No ACTIVE tax configuration found for this financial year. Create and publish a configuration below before running TDS estimates.')}
        </div>
      )}

      {/* Tax Configuration */}
      <div className="content-card">
        <h2 style={{ marginTop: 0 }}>{t('tds.config.title', 'Tax Configurations (Old & New Regime)')}</h2>
        <form onSubmit={handleCreateDraftConfig} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(170px, 1fr))', gap: '10px', marginBottom: '12px', alignItems: 'end' }}>
          <div>
            <label htmlFor="cfg-regime">{t('tds.fields.regime', 'Regime')}</label>
            <select id="cfg-regime" value={cfgRegime} onChange={(e) => setCfgRegime(e.target.value as TaxRegime)}>
              <option value="NEW_REGIME">NEW_REGIME</option>
              <option value="OLD_REGIME">OLD_REGIME</option>
            </select>
          </div>
          <div>
            <label htmlFor="cfg-std-ded">{t('tds.config.stdDed', 'Standard Deduction')}</label>
            <input id="cfg-std-ded" type="number" min="0" value={cfgStdDed} onChange={(e) => setCfgStdDed(e.target.value)} />
          </div>
          <div>
            <label htmlFor="cfg-cess">{t('tds.config.cess', 'Cess (%)')}</label>
            <input id="cfg-cess" type="number" min="0" max="100" step="0.01" value={cfgCess} onChange={(e) => setCfgCess(e.target.value)} />
          </div>
          <div>
            <label>
              <input type="checkbox" checked={cfgRebateEnabled} onChange={(e) => setCfgRebateEnabled(e.target.checked)} />{' '}
              {t('tds.config.rebateEnabled', 'Enable Rebate')}
            </label>
          </div>
          {cfgRebateEnabled && (
            <>
              <div>
                <label htmlFor="cfg-reb-limit">{t('tds.config.rebateLimit', 'Rebate Limit')}</label>
                <input id="cfg-reb-limit" type="number" min="0" value={cfgRebateLimit} onChange={(e) => setCfgRebateLimit(e.target.value)} />
              </div>
              <div>
                <label htmlFor="cfg-reb-max">{t('tds.config.rebateMax', 'Max Rebate')}</label>
                <input id="cfg-reb-max" type="number" min="0" value={cfgRebateMax} onChange={(e) => setCfgRebateMax(e.target.value)} />
              </div>
            </>
          )}
          <div>
            <button type="submit" className="btn-primary" disabled={saving}>
              {t('tds.config.createDraft', 'Create Draft Config')}
            </button>
          </div>
        </form>

        <div style={{ marginBottom: '12px' }}>
          <strong>{t('tds.config.slabs', 'Configured Slabs')}:</strong>{' '}
          {slabs.map((s, idx) => (
            <span key={idx} style={{ marginRight: '10px', fontSize: '0.88rem' }}>
              [{s.lowerBound} – {s.upperBound ?? '∞'}: {s.taxRatePercent}%]
            </span>
          ))}
          <button
            type="button"
            className="btn-secondary btn-sm"
            onClick={() => setSlabs([...slabs.slice(0, -1), { lowerBound: slabs[slabs.length - 1].lowerBound, upperBound: 700000, taxRatePercent: 5, displayOrder: slabs.length }, { lowerBound: 700000, upperBound: null, taxRatePercent: 10, displayOrder: slabs.length + 1 }])}
          >
            {t('tds.config.addSlab', '+ Add Slab')}
          </button>
        </div>

        {configs.length > 0 && (
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('tds.fields.financialYear', 'FY')}</th>
                <th>{t('tds.fields.regime', 'Regime')}</th>
                <th>{t('tds.config.version', 'Version')}</th>
                <th>{t('tds.config.stdDed', 'Std. Deduction')}</th>
                <th>{t('tds.config.cess', 'Cess %')}</th>
                <th>{t('status', 'Status')}</th>
                <th>{t('actions', 'Actions')}</th>
              </tr>
            </thead>
            <tbody>
              {configs.map((c) => (
                <tr key={c.id}>
                  <td>{c.financialYear}</td>
                  <td>{c.regime}</td>
                  <td>v{c.configVersion}</td>
                  <td>{formatInr(c.standardDeduction)}</td>
                  <td>{c.cessRatePercent}%</td>
                  <td>
                    <span style={{ padding: '2px 8px', borderRadius: '999px', fontSize: '0.8rem', fontWeight: 600, backgroundColor: c.status === 'ACTIVE' ? '#dcfce7' : '#f1f5f9', color: c.status === 'ACTIVE' ? '#166534' : '#334155' }}>
                      {c.status}
                    </span>
                  </td>
                  <td>
                    {c.status === 'DRAFT' && (
                      <button type="button" className="btn-primary btn-sm" disabled={saving} onClick={() => handlePublishConfig(c.id)}>
                        {t('tds.config.publish', 'Publish')}
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      {/* Employee Regime & Declarations */}
      {selectedEmployeeId && (
        <div className="content-card">
          <h2 style={{ marginTop: 0 }}>{t('tds.declarations.title', 'Employee Regime & Tax Declarations')}</h2>
          <form onSubmit={handleSelectRegime} style={{ display: 'flex', gap: '10px', alignItems: 'end', marginBottom: '16px', flexWrap: 'wrap' }}>
            <div>
              <label htmlFor="emp-regime-select">{t('tds.fields.regime', 'Selected Regime')}</label>
              <select id="emp-regime-select" value={empRegime} onChange={(e) => setEmpRegime(e.target.value as TaxRegime)}>
                <option value="NEW_REGIME">NEW_REGIME</option>
                <option value="OLD_REGIME">OLD_REGIME</option>
              </select>
            </div>
            <button type="submit" className="btn-primary" disabled={saving}>
              {t('tds.declarations.saveRegime', 'Save Regime Selection')}
            </button>
            {regimeSelections[0] && (
              <span style={{ color: '#166534', fontWeight: 600 }}>
                {t('tds.declarations.activeRegime', 'Active')}: {regimeSelections[0].regime}
              </span>
            )}
          </form>

          <form onSubmit={handleCreateDeclaration} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))', gap: '10px', marginBottom: '16px', alignItems: 'end' }}>
            <div>
              <label htmlFor="decl-cat-code">{t('tds.declarations.categoryCode', 'Category Code')}</label>
              <input id="decl-cat-code" type="text" value={declCategoryCode} onChange={(e) => setDeclCategoryCode(e.target.value)} required />
            </div>
            <div>
              <label htmlFor="decl-cat-type">{t('tds.declarations.categoryType', 'Type')}</label>
              <select id="decl-cat-type" value={declCategoryType} onChange={(e) => setDeclCategoryType(e.target.value as TaxDeclarationCategoryType)}>
                <option value="DEDUCTION">DEDUCTION</option>
                <option value="EXEMPTION">EXEMPTION</option>
                <option value="PREVIOUS_EMPLOYER">PREVIOUS_EMPLOYER</option>
                <option value="OTHER_INCOME">OTHER_INCOME</option>
              </select>
            </div>
            <div>
              <label htmlFor="decl-amt">{t('tds.declarations.declaredAmount', 'Declared Amount')}</label>
              <input id="decl-amt" type="number" min="0" step="0.01" value={declAmount} onChange={(e) => setDeclAmount(e.target.value)} required />
            </div>
            {declCategoryType === 'PREVIOUS_EMPLOYER' && (
              <div>
                <label htmlFor="decl-prev-tds">{t('tds.declarations.prevTds', 'Prev. Employer TDS')}</label>
                <input id="decl-prev-tds" type="number" min="0" step="0.01" value={declPrevTds} onChange={(e) => setDeclPrevTds(e.target.value)} />
              </div>
            )}
            <div>
              <label htmlFor="decl-desc">{t('tds.declarations.description', 'Description')}</label>
              <input id="decl-desc" type="text" value={declDesc} onChange={(e) => setDeclDesc(e.target.value)} />
            </div>
            <div>
              <button type="submit" className="btn-primary" disabled={saving}>
                {t('tds.declarations.add', 'Add Declaration')}
              </button>
            </div>
          </form>

          {declarations.length > 0 && (
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('tds.declarations.categoryCode', 'Category')}</th>
                  <th>{t('tds.declarations.categoryType', 'Type')}</th>
                  <th>{t('tds.declarations.declaredAmount', 'Declared')}</th>
                  <th>{t('tds.declarations.approvedAmount', 'Approved')}</th>
                  <th>{t('status', 'Status')}</th>
                  <th>{t('actions', 'Actions')}</th>
                </tr>
              </thead>
              <tbody>
                {declarations.map((d) => (
                  <tr key={d.id}>
                    <td>{d.categoryCode}</td>
                    <td>{d.categoryType}</td>
                    <td>{formatInr(d.declaredAmount)}</td>
                    <td>{d.approvedAmount != null ? formatInr(d.approvedAmount) : '—'}</td>
                    <td>{d.status}</td>
                    <td>
                      <div style={{ display: 'flex', gap: '6px' }}>
                        {d.status === 'DRAFT' && (
                          <button type="button" className="btn-secondary btn-sm" disabled={saving} onClick={() => handleSubmitDecl(d.id)}>
                            {t('tds.declarations.submit', 'Submit')}
                          </button>
                        )}
                        {d.status === 'SUBMITTED' && (
                          <>
                            <button type="button" className="btn-primary btn-sm" disabled={saving} onClick={() => handleApproveDecl(d.id)}>
                              {t('tds.declarations.approve', 'Approve')}
                            </button>
                            <button type="button" className="btn-secondary btn-sm" disabled={saving} onClick={() => setRejectingDeclId(d.id)}>
                              {t('tds.declarations.reject', 'Reject')}
                            </button>
                          </>
                        )}
                        {d.rejectionReason && <span style={{ color: '#991b1b', fontSize: '0.82rem' }}>{d.rejectionReason}</span>}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}

          {rejectingDeclId && (
            <form onSubmit={handleRejectDecl} style={{ marginTop: '10px', padding: '10px', backgroundColor: '#fef2f2', borderRadius: '6px' }}>
              <label htmlFor="decl-reject-reason">{t('tds.declarations.rejectPrompt', 'Reason for rejecting declaration')}</label>
              <div style={{ display: 'flex', gap: '8px', marginTop: '6px' }}>
                <input id="decl-reject-reason" type="text" value={rejectDeclReason} onChange={(e) => setRejectDeclReason(e.target.value)} required style={{ flex: 1 }} />
                <button type="submit" className="btn-primary btn-sm" disabled={saving}>{t('tds.declarations.confirmReject', 'Confirm Reject')}</button>
                <button type="button" className="btn-secondary btn-sm" onClick={() => setRejectingDeclId(null)}>{t('cancel', 'Cancel')}</button>
              </div>
            </form>
          )}
        </div>
      )}

      {/* TDS Calculation & History */}
      {selectedEmployeeId && (
        <div className="content-card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '10px', marginBottom: '12px' }}>
            <h2 style={{ margin: 0 }}>{t('tds.calc.title', 'Section 192 TDS Estimate & History')}</h2>
            <div style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
              <label htmlFor="rem-periods">{t('tds.calc.remainingPeriods', 'Remaining Periods')}</label>
              <input id="rem-periods" type="number" min="1" max="12" value={remainingPeriods} onChange={(e) => setRemainingPeriods(e.target.value)} style={{ width: '70px' }} />
              <button type="button" className="btn-primary" disabled={saving} onClick={handleEstimateTds}>
                {t('tds.calc.calculate', 'Calculate TDS Estimate')}
              </button>
            </div>
          </div>

          {latestCalc && (
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))', gap: '10px', marginBottom: '14px' }}>
              <div style={{ padding: '10px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
                <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('tds.calc.projectedGross', 'Projected Annual Gross')}</div>
                <div style={{ fontWeight: 700 }}>{formatInr(latestCalc.projectedAnnualGross)}</div>
              </div>
              <div style={{ padding: '10px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
                <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('tds.calc.taxableIncome', 'Taxable Income')}</div>
                <div style={{ fontWeight: 700 }}>{formatInr(latestCalc.taxableIncome)}</div>
              </div>
              <div style={{ padding: '10px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
                <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('tds.calc.annualTax', 'Annual Estimated Tax')}</div>
                <div style={{ fontWeight: 700 }}>{formatInr(latestCalc.annualEstimatedTax)}</div>
              </div>
              <div style={{ padding: '10px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
                <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{t('tds.calc.alreadyDeducted', 'TDS Already Deducted')}</div>
                <div style={{ fontWeight: 700 }}>{formatInr(latestCalc.tdsAlreadyDeducted)}</div>
              </div>
              <div style={{ padding: '10px', backgroundColor: '#fff7ed', borderRadius: '6px' }}>
                <div style={{ fontSize: '0.8rem', color: '#9a3412' }}>{t('tds.calc.suggestedMonthly', 'Suggested Monthly TDS')}</div>
                <div style={{ fontWeight: 700, color: '#9a3412' }}>{formatInr(latestCalc.suggestedMonthlyTds)}</div>
              </div>
            </div>
          )}

          {calculations.length > 0 && (
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('tds.fields.regime', 'Regime')}</th>
                  <th>{t('tds.config.version', 'Config')}</th>
                  <th>{t('tds.calc.taxableIncome', 'Taxable Income')}</th>
                  <th>{t('tds.calc.annualTax', 'Annual Tax')}</th>
                  <th>{t('tds.calc.suggestedMonthly', 'Monthly TDS')}</th>
                </tr>
              </thead>
              <tbody>
                {calculations.map((c) => (
                  <tr key={c.id}>
                    <td>{c.regime}</td>
                    <td>v{c.configVersion}</td>
                    <td>{formatInr(c.taxableIncome)}</td>
                    <td>{formatInr(c.annualEstimatedTax)}</td>
                    <td><strong>{formatInr(c.suggestedMonthlyTds)}</strong></td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}
    </div>
  );
};

export default TaxTdsView;
