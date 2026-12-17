import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useHrApi } from '../../hooks/useHrApi';
import {
  CoaAccountOption,
  EmployeeResponse,
  EmployeeSalaryAssignmentResponse,
  SalaryCalculationMethod,
  SalaryComponentCategory,
  SalaryComponentResponse,
  SalaryStructureLineRequest,
  SalaryStructureResponse,
} from '../../types/hr';

interface SalaryManagementViewProps {
  mode: 'components' | 'structures' | 'assignments';
  employees: EmployeeResponse[];
  onError: (msg: string | null) => void;
  onSuccess: (msg: string | null) => void;
}

const CATEGORIES: SalaryComponentCategory[] = ['EARNING', 'DEDUCTION', 'EMPLOYER_CONTRIBUTION'];
const METHODS: SalaryCalculationMethod[] = ['FIXED', 'PERCENT_OF_BASIC'];

export const SalaryManagementView: React.FC<SalaryManagementViewProps> = ({
  mode,
  employees,
  onError,
  onSuccess,
}) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const hrApi = useHrApi();

  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);

  const [components, setComponents] = useState<SalaryComponentResponse[]>([]);
  const [structures, setStructures] = useState<SalaryStructureResponse[]>([]);
  const [coaAccounts, setCoaAccounts] = useState<CoaAccountOption[]>([]);

  // Component form
  const [editingCompId, setEditingCompId] = useState<string | null>(null);
  const [compCode, setCompCode] = useState('');
  const [compName, setCompName] = useState('');
  const [compDesc, setCompDesc] = useState('');
  const [compCat, setCompCat] = useState<SalaryComponentCategory>('EARNING');
  const [compMethod, setCompMethod] = useState<SalaryCalculationMethod>('FIXED');
  const [compDefaultAmt, setCompDefaultAmt] = useState('');
  const [compDefaultPct, setCompDefaultPct] = useState('');
  const [compTaxable, setCompTaxable] = useState(true);
  const [compActive, setCompActive] = useState(true);
  const [compGlId, setCompGlId] = useState('');

  // Structure form
  const [editingStructId, setEditingStructId] = useState<string | null>(null);
  const [structCode, setStructCode] = useState('');
  const [structName, setStructName] = useState('');
  const [structDesc, setStructDesc] = useState('');
  const [structActive, setStructActive] = useState(true);
  const [structLines, setStructLines] = useState<SalaryStructureLineRequest[]>([]);

  // Assignments
  const [selectedEmpId, setSelectedEmpId] = useState('');
  const [assignments, setAssignments] = useState<EmployeeSalaryAssignmentResponse[]>([]);
  const [assignStructId, setAssignStructId] = useState('');
  const [effectiveFrom, setEffectiveFrom] = useState('');
  const [effectiveTo, setEffectiveTo] = useState('');
  const [assignNotes, setAssignNotes] = useState('');
  const [endingAssignId, setEndingAssignId] = useState<string | null>(null);
  const [endDateInput, setEndDateInput] = useState('');

  const loadSalaryMaster = useCallback(async () => {
    if (!activeOrgId) return;
    setLoading(true);
    try {
      const [comps, structs, accounts] = await Promise.all([
        hrApi.listSalaryComponents(activeOrgId),
        hrApi.listSalaryStructures(activeOrgId),
        hrApi.listCoaAccounts(activeOrgId).catch(() => []),
      ]);
      setComponents(comps);
      setStructures(structs);
      setCoaAccounts(accounts);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('salary.errors.loadFailed', 'Failed to load salary configuration'));
    } finally {
      setLoading(false);
    }
  }, [activeOrgId, hrApi, onError, t]);

  useEffect(() => {
    loadSalaryMaster();
  }, [loadSalaryMaster]);

  const loadAssignments = useCallback(
    async (empId: string) => {
      if (!activeOrgId || !empId) {
        setAssignments([]);
        return;
      }
      setLoading(true);
      try {
        const list = await hrApi.listEmployeeSalaryAssignments(activeOrgId, empId);
        setAssignments(list);
      } catch (err: unknown) {
        onError(
          err instanceof Error ? err.message : t('salary.errors.loadAssignmentsFailed', 'Failed to load salary assignments')
        );
      } finally {
        setLoading(false);
      }
    },
    [activeOrgId, hrApi, onError, t]
  );

  useEffect(() => {
    if (mode === 'assignments' && selectedEmpId) {
      loadAssignments(selectedEmpId);
    }
  }, [loadAssignments, mode, selectedEmpId]);

  const resetCompForm = () => {
    setEditingCompId(null);
    setCompCode('');
    setCompName('');
    setCompDesc('');
    setCompCat('EARNING');
    setCompMethod('FIXED');
    setCompDefaultAmt('');
    setCompDefaultPct('');
    setCompTaxable(true);
    setCompActive(true);
    setCompGlId('');
  };

  const handleSaveComponent = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || saving) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      const payload = {
        code: compCode.trim().toUpperCase(),
        name: compName.trim(),
        description: compDesc.trim() || undefined,
        category: compCat,
        calculationMethod: compMethod,
        defaultAmount: compMethod === 'FIXED' && compDefaultAmt !== '' ? Number(compDefaultAmt) : undefined,
        defaultPercentage:
          compMethod === 'PERCENT_OF_BASIC' && compDefaultPct !== '' ? Number(compDefaultPct) : undefined,
        taxable: compTaxable,
        active: compActive,
        glAccountId: compGlId || undefined,
      };
      if (editingCompId) {
        await hrApi.updateSalaryComponent(activeOrgId, editingCompId, payload);
        onSuccess(t('salary.messages.componentUpdated', 'Salary component updated'));
      } else {
        await hrApi.createSalaryComponent(activeOrgId, payload);
        onSuccess(t('salary.messages.componentCreated', 'Salary component created'));
      }
      resetCompForm();
      await loadSalaryMaster();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('salary.errors.saveComponentFailed', 'Failed to save salary component'));
    } finally {
      setSaving(false);
    }
  };

  const handleToggleCompActive = async (c: SalaryComponentResponse) => {
    if (!activeOrgId) return;
    onError(null);
    onSuccess(null);
    try {
      await hrApi.setSalaryComponentActive(activeOrgId, c.id, !c.active);
      onSuccess(t('salary.messages.componentUpdated', 'Salary component updated'));
      await loadSalaryMaster();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('salary.errors.saveComponentFailed', 'Failed to save salary component'));
    }
  };

  const addStructLine = () => {
    const firstActive = components.find((c) => c.active);
    if (!firstActive) {
      onError(t('salary.errors.noActiveComponents', 'Create an active salary component first'));
      return;
    }
    setStructLines((prev) => [
      ...prev,
      {
        salaryComponentId: firstActive.id,
        calculationMethod: firstActive.calculationMethod,
        amount: firstActive.calculationMethod === 'FIXED' ? (firstActive.defaultAmount ?? 0) : undefined,
        percentage:
          firstActive.calculationMethod === 'PERCENT_OF_BASIC' ? (firstActive.defaultPercentage ?? 0) : undefined,
        displayOrder: prev.length + 1,
      },
    ]);
  };

  const updateStructLineComponent = (idx: number, compId: string) => {
    const comp = components.find((c) => c.id === compId);
    setStructLines((prev) =>
      prev.map((l, i) =>
        i !== idx
          ? l
          : {
              ...l,
              salaryComponentId: compId,
              calculationMethod: comp ? comp.calculationMethod : l.calculationMethod,
              amount: comp?.calculationMethod === 'FIXED' ? (comp.defaultAmount ?? 0) : undefined,
              percentage:
                comp?.calculationMethod === 'PERCENT_OF_BASIC' ? (comp.defaultPercentage ?? 0) : undefined,
            }
      )
    );
  };

  const handleSaveStructure = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || saving) return;
    if (structLines.length === 0) {
      onError(t('salary.errors.linesRequired', 'At least one salary structure line is required'));
      return;
    }
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      const payload = {
        code: structCode.trim().toUpperCase(),
        name: structName.trim(),
        description: structDesc.trim() || undefined,
        active: structActive,
        lines: structLines,
      };
      if (editingStructId) {
        await hrApi.updateSalaryStructure(activeOrgId, editingStructId, payload);
        onSuccess(t('salary.messages.structureUpdated', 'Salary structure updated'));
      } else {
        await hrApi.createSalaryStructure(activeOrgId, payload);
        onSuccess(t('salary.messages.structureCreated', 'Salary structure created'));
      }
      setEditingStructId(null);
      setStructCode('');
      setStructName('');
      setStructDesc('');
      setStructActive(true);
      setStructLines([]);
      await loadSalaryMaster();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('salary.errors.saveStructureFailed', 'Failed to save salary structure'));
    } finally {
      setSaving(false);
    }
  };

  const handleCreateAssignment = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !selectedEmpId || saving) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.createEmployeeSalaryAssignment(activeOrgId, selectedEmpId, {
        salaryStructureId: assignStructId,
        effectiveFrom,
        effectiveTo: effectiveTo || undefined,
        notes: assignNotes.trim() || undefined,
      });
      onSuccess(t('salary.messages.assignmentCreated', 'Salary assignment created'));
      setEffectiveFrom('');
      setEffectiveTo('');
      setAssignNotes('');
      await loadAssignments(selectedEmpId);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('salary.errors.saveAssignmentFailed', 'Failed to save salary assignment'));
    } finally {
      setSaving(false);
    }
  };

  const handleEndAssignment = async (assignmentId: string) => {
    if (!activeOrgId || !selectedEmpId || !endDateInput) return;
    onError(null);
    onSuccess(null);
    try {
      await hrApi.endEmployeeSalaryAssignment(activeOrgId, selectedEmpId, assignmentId, {
        effectiveTo: endDateInput,
      });
      onSuccess(t('salary.messages.assignmentEnded', 'Salary assignment ended'));
      setEndingAssignId(null);
      setEndDateInput('');
      await loadAssignments(selectedEmpId);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('salary.errors.endAssignmentFailed', 'Failed to end salary assignment'));
    }
  };

  if (mode === 'components') {
    return (
      <div className="content-card">
        <h2 style={{ marginTop: 0 }}>{t('salary.components.title', 'Salary Components')}</h2>
        <form onSubmit={handleSaveComponent} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(190px, 1fr))', gap: '10px', alignItems: 'end', marginBottom: '16px' }}>
          <div>
            <label htmlFor="sc-code">{t('hr.fields.code', 'Code')}</label>
            <input id="sc-code" type="text" value={compCode} onChange={(e) => setCompCode(e.target.value)} required />
          </div>
          <div>
            <label htmlFor="sc-name">{t('hr.fields.name', 'Name')}</label>
            <input id="sc-name" type="text" value={compName} onChange={(e) => setCompName(e.target.value)} required />
          </div>
          <div>
            <label htmlFor="sc-cat">{t('salary.fields.category', 'Category')}</label>
            <select id="sc-cat" value={compCat} onChange={(e) => setCompCat(e.target.value as SalaryComponentCategory)}>
              {CATEGORIES.map((cat) => (
                <option key={cat} value={cat}>{t(`salary.category.${cat}`, cat)}</option>
              ))}
            </select>
          </div>
          <div>
            <label htmlFor="sc-method">{t('salary.fields.method', 'Calculation Method')}</label>
            <select id="sc-method" value={compMethod} onChange={(e) => setCompMethod(e.target.value as SalaryCalculationMethod)}>
              {METHODS.map((m) => (
                <option key={m} value={m}>{t(`salary.method.${m}`, m)}</option>
              ))}
            </select>
          </div>
          {compMethod === 'FIXED' ? (
            <div>
              <label htmlFor="sc-amt">{t('salary.fields.defaultAmount', 'Default Amount (INR)')}</label>
              <input id="sc-amt" type="number" step="0.01" min="0" value={compDefaultAmt} onChange={(e) => setCompDefaultAmt(e.target.value)} />
            </div>
          ) : (
            <div>
              <label htmlFor="sc-pct">{t('salary.fields.defaultPercentage', 'Default % of Basic')}</label>
              <input id="sc-pct" type="number" step="0.01" min="0" max="100" value={compDefaultPct} onChange={(e) => setCompDefaultPct(e.target.value)} />
            </div>
          )}
          <div>
            <label htmlFor="sc-gl">{t('salary.fields.glAccount', 'GL Account (Optional)')}</label>
            <select id="sc-gl" value={compGlId} onChange={(e) => setCompGlId(e.target.value)}>
              <option value="">{t('hr.fields.none', '— None —')}</option>
              {coaAccounts.map((a) => (
                <option key={a.id} value={a.id}>
                  {a.accountCode} - {a.accountName} ({a.accountType})
                </option>
              ))}
            </select>
          </div>
          <label style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
            <input type="checkbox" checked={compTaxable} onChange={(e) => setCompTaxable(e.target.checked)} />
            {t('salary.fields.taxable', 'Taxable')}
          </label>
          <label style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
            <input type="checkbox" checked={compActive} onChange={(e) => setCompActive(e.target.checked)} />
            {t('inventory.active', 'Active')}
          </label>
          <div style={{ display: 'flex', gap: '6px' }}>
            <button type="submit" className="btn-primary" disabled={saving}>
              {editingCompId ? t('hr.actions.update', 'Update') : t('hr.actions.create', 'Create')}
            </button>
            {editingCompId && (
              <button type="button" className="btn-secondary" onClick={resetCompForm}>
                {t('cancel', 'Cancel')}
              </button>
            )}
          </div>
        </form>

        {loading ? (
          <p>{t('loading', 'Loading...')}</p>
        ) : components.length === 0 ? (
          <p style={{ color: '#64748b' }}>{t('salary.components.empty', 'No salary components configured yet.')}</p>
        ) : (
          <div className="table-responsive">
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('hr.fields.code', 'Code')}</th>
                  <th>{t('hr.fields.name', 'Name')}</th>
                  <th>{t('salary.fields.category', 'Category')}</th>
                  <th>{t('salary.fields.method', 'Calculation Method')}</th>
                  <th>{t('salary.fields.defaultValue', 'Default Value')}</th>
                  <th>{t('salary.fields.glAccount', 'GL Account')}</th>
                  <th>{t('hr.fields.status', 'Status')}</th>
                  <th>{t('einvoice.table.actions', 'Actions')}</th>
                </tr>
              </thead>
              <tbody>
                {components.map((c) => (
                  <tr key={c.id}>
                    <td><strong>{c.code}</strong></td>
                    <td>{c.name}</td>
                    <td>{t(`salary.category.${c.category}`, c.category)}</td>
                    <td>{t(`salary.method.${c.calculationMethod}`, c.calculationMethod)}</td>
                    <td>
                      {c.calculationMethod === 'FIXED'
                        ? (c.defaultAmount != null ? `₹${c.defaultAmount}` : '—')
                        : (c.defaultPercentage != null ? `${c.defaultPercentage}%` : '—')}
                    </td>
                    <td>{c.glAccountCode ? `${c.glAccountCode} - ${c.glAccountName}` : '—'}</td>
                    <td>{c.active ? t('inventory.active', 'Active') : t('inventory.inactive', 'Inactive')}</td>
                    <td>
                      <div style={{ display: 'flex', gap: '6px' }}>
                        <button
                          type="button"
                          className="btn-secondary btn-sm"
                          onClick={() => {
                            setEditingCompId(c.id);
                            setCompCode(c.code);
                            setCompName(c.name);
                            setCompDesc(c.description || '');
                            setCompCat(c.category);
                            setCompMethod(c.calculationMethod);
                            setCompDefaultAmt(c.defaultAmount != null ? String(c.defaultAmount) : '');
                            setCompDefaultPct(c.defaultPercentage != null ? String(c.defaultPercentage) : '');
                            setCompTaxable(c.taxable);
                            setCompActive(c.active);
                            setCompGlId(c.glAccountId || '');
                          }}
                        >
                          {t('gst.common.edit', 'Edit')}
                        </button>
                        <button type="button" className="btn-secondary btn-sm" onClick={() => handleToggleCompActive(c)}>
                          {c.active ? t('salary.actions.deactivate', 'Deactivate') : t('salary.actions.activate', 'Activate')}
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    );
  }

  if (mode === 'structures') {
    return (
      <div className="content-card">
        <h2 style={{ marginTop: 0 }}>{t('salary.structures.title', 'Salary Structures')}</h2>
        <form onSubmit={handleSaveStructure} style={{ marginBottom: '18px' }}>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: '10px', alignItems: 'end', marginBottom: '12px' }}>
            <div>
              <label htmlFor="ss-code">{t('hr.fields.code', 'Code')}</label>
              <input id="ss-code" type="text" value={structCode} onChange={(e) => setStructCode(e.target.value)} required />
            </div>
            <div>
              <label htmlFor="ss-name">{t('hr.fields.name', 'Name')}</label>
              <input id="ss-name" type="text" value={structName} onChange={(e) => setStructName(e.target.value)} required />
            </div>
            <div>
              <label htmlFor="ss-desc">{t('hr.fields.description', 'Description')}</label>
              <input id="ss-desc" type="text" value={structDesc} onChange={(e) => setStructDesc(e.target.value)} />
            </div>
            <label style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
              <input type="checkbox" checked={structActive} onChange={(e) => setStructActive(e.target.checked)} />
              {t('inventory.active', 'Active')}
            </label>
          </div>

          <div style={{ marginBottom: '10px', display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <strong>{t('salary.structures.lines', 'Structure Component Lines')}</strong>
            <button type="button" className="btn-secondary btn-sm" onClick={addStructLine}>
              {t('salary.actions.addLine', '+ Add Component Line')}
            </button>
          </div>

          {structLines.map((line, idx) => (
            <div key={idx} style={{ display: 'grid', gridTemplateColumns: '2fr 1fr 1fr auto', gap: '8px', marginBottom: '8px', alignItems: 'center' }}>
              <select
                value={line.salaryComponentId}
                onChange={(e) => updateStructLineComponent(idx, e.target.value)}
                aria-label={t('salary.fields.component', 'Component')}
              >
                {components.map((c) => (
                  <option key={c.id} value={c.id} disabled={!c.active && c.id !== line.salaryComponentId}>
                    {c.code} - {c.name} ({c.calculationMethod})
                  </option>
                ))}
              </select>
              <span>{t(`salary.method.${line.calculationMethod}`, line.calculationMethod)}</span>
              {line.calculationMethod === 'FIXED' ? (
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  value={line.amount ?? ''}
                  onChange={(e) =>
                    setStructLines((prev) =>
                      prev.map((l, i) => (i === idx ? { ...l, amount: Number(e.target.value) } : l))
                    )
                  }
                  placeholder={t('salary.fields.amount', 'Amount')}
                  required
                />
              ) : (
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  max="100"
                  value={line.percentage ?? ''}
                  onChange={(e) =>
                    setStructLines((prev) =>
                      prev.map((l, i) => (i === idx ? { ...l, percentage: Number(e.target.value) } : l))
                    )
                  }
                  placeholder="%"
                  required
                />
              )}
              <button
                type="button"
                className="btn-secondary btn-sm"
                onClick={() => setStructLines((prev) => prev.filter((_, i) => i !== idx))}
              >
                {t('hr.actions.delete', 'Delete')}
              </button>
            </div>
          ))}

          <div style={{ display: 'flex', gap: '8px', marginTop: '10px' }}>
            <button type="submit" className="btn-primary" disabled={saving}>
              {editingStructId ? t('hr.actions.update', 'Update') : t('hr.actions.create', 'Create')}
            </button>
            {editingStructId && (
              <button
                type="button"
                className="btn-secondary"
                onClick={() => {
                  setEditingStructId(null);
                  setStructCode('');
                  setStructName('');
                  setStructDesc('');
                  setStructActive(true);
                  setStructLines([]);
                }}
              >
                {t('cancel', 'Cancel')}
              </button>
            )}
          </div>
        </form>

        {structures.length === 0 ? (
          <p style={{ color: '#64748b' }}>{t('salary.structures.empty', 'No salary structures configured yet.')}</p>
        ) : (
          <div className="table-responsive">
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('hr.fields.code', 'Code')}</th>
                  <th>{t('hr.fields.name', 'Name')}</th>
                  <th>{t('salary.structures.lines', 'Structure Component Lines')}</th>
                  <th>{t('hr.fields.status', 'Status')}</th>
                  <th>{t('einvoice.table.actions', 'Actions')}</th>
                </tr>
              </thead>
              <tbody>
                {structures.map((s) => (
                  <tr key={s.id}>
                    <td><strong>{s.code}</strong></td>
                    <td>{s.name}</td>
                    <td>
                      {s.lines.map((l) => `${l.componentCode}: ${l.calculationMethod === 'FIXED' ? `₹${l.amount}` : `${l.percentage}%`}`).join(', ')}
                    </td>
                    <td>{s.active ? t('inventory.active', 'Active') : t('inventory.inactive', 'Inactive')}</td>
                    <td>
                      <button
                        type="button"
                        className="btn-secondary btn-sm"
                        onClick={() => {
                          setEditingStructId(s.id);
                          setStructCode(s.code);
                          setStructName(s.name);
                          setStructDesc(s.description || '');
                          setStructActive(s.active);
                          setStructLines(
                            s.lines.map((l) => ({
                              salaryComponentId: l.salaryComponentId,
                              calculationMethod: l.calculationMethod,
                              amount: l.amount ?? undefined,
                              percentage: l.percentage ?? undefined,
                              displayOrder: l.displayOrder,
                            }))
                          );
                        }}
                      >
                        {t('gst.common.edit', 'Edit')}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    );
  }

  return (
    <div className="content-card">
      <h2 style={{ marginTop: 0 }}>{t('salary.assignments.title', 'Employee Salary Assignments')}</h2>
      <div style={{ marginBottom: '14px' }}>
        <label htmlFor="assign-emp">{t('salary.fields.selectEmployee', 'Select Employee')}</label>
        <select
          id="assign-emp"
          value={selectedEmpId}
          onChange={(e) => setSelectedEmpId(e.target.value)}
          style={{ maxWidth: '380px', display: 'block', marginTop: '4px' }}
        >
          <option value="">{t('salary.fields.chooseEmployee', '— Choose Employee —')}</option>
          {employees.map((emp) => (
            <option key={emp.id} value={emp.id}>
              {emp.employeeCode} — {emp.fullName}
            </option>
          ))}
        </select>
      </div>

      {selectedEmpId && (
        <>
          <form onSubmit={handleCreateAssignment} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(190px, 1fr))', gap: '10px', alignItems: 'end', marginBottom: '16px', padding: '12px', background: '#fffaf5', borderRadius: '8px', border: '1px solid #fed7aa' }}>
            <div>
              <label htmlFor="assign-struct">{t('salary.fields.structure', 'Salary Structure')}</label>
              <select id="assign-struct" value={assignStructId} onChange={(e) => setAssignStructId(e.target.value)} required>
                <option value="">{t('salary.fields.chooseStructure', '— Choose Structure —')}</option>
                {structures.filter((s) => s.active).map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.code} — {s.name}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label htmlFor="assign-from">{t('salary.fields.effectiveFrom', 'Effective From')}</label>
              <input id="assign-from" type="date" value={effectiveFrom} onChange={(e) => setEffectiveFrom(e.target.value)} required />
            </div>
            <div>
              <label htmlFor="assign-to">{t('salary.fields.effectiveTo', 'Effective To (Optional)')}</label>
              <input id="assign-to" type="date" value={effectiveTo} onChange={(e) => setEffectiveTo(e.target.value)} />
            </div>
            <div>
              <label htmlFor="assign-notes">{t('salary.fields.notes', 'Notes')}</label>
              <input id="assign-notes" type="text" value={assignNotes} onChange={(e) => setAssignNotes(e.target.value)} />
            </div>
            <button type="submit" className="btn-primary" disabled={saving}>
              {t('salary.actions.assign', 'Assign Salary Structure')}
            </button>
          </form>

          {loading ? (
            <p>{t('loading', 'Loading...')}</p>
          ) : assignments.length === 0 ? (
            <p style={{ color: '#64748b' }}>{t('salary.assignments.empty', 'No salary assignments recorded for this employee.')}</p>
          ) : (
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>{t('salary.fields.structure', 'Salary Structure')}</th>
                    <th>{t('salary.fields.effectiveFrom', 'Effective From')}</th>
                    <th>{t('salary.fields.effectiveTo', 'Effective To')}</th>
                    <th>{t('hr.fields.status', 'Status')}</th>
                    <th>{t('salary.assignments.snapshot', 'Snapshot Terms')}</th>
                    <th>{t('einvoice.table.actions', 'Actions')}</th>
                  </tr>
                </thead>
                <tbody>
                  {assignments.map((a) => (
                    <tr key={a.id}>
                      <td><strong>{a.structureCode}</strong> — {a.structureName}</td>
                      <td>{a.effectiveFrom}</td>
                      <td>{a.effectiveTo || '—'}</td>
                      <td>{a.status}</td>
                      <td>
                        {a.lines.map((l) => `${l.componentCode}: ${l.calculationMethod === 'FIXED' ? `₹${l.amount}` : `${l.percentage}%`}`).join(', ')}
                      </td>
                      <td>
                        {a.status === 'ACTIVE' && (
                          endingAssignId === a.id ? (
                            <div style={{ display: 'flex', gap: '6px', alignItems: 'center' }}>
                              <input type="date" value={endDateInput} onChange={(e) => setEndDateInput(e.target.value)} />
                              <button type="button" className="btn-primary btn-sm" onClick={() => handleEndAssignment(a.id)}>
                                {t('salary.actions.confirmEnd', 'End')}
                              </button>
                              <button type="button" className="btn-secondary btn-sm" onClick={() => setEndingAssignId(null)}>
                                {t('cancel', 'Cancel')}
                              </button>
                            </div>
                          ) : (
                            <button
                              type="button"
                              className="btn-secondary btn-sm"
                              onClick={() => {
                                setEndingAssignId(a.id);
                                setEndDateInput(a.effectiveTo || a.effectiveFrom);
                              }}
                            >
                              {t('salary.actions.endAssignment', 'End Assignment')}
                            </button>
                          )
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </>
      )}
    </div>
  );
};

export default SalaryManagementView;
