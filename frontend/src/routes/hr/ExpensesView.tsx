import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useHrApi } from '../../hooks/useHrApi';
import {
  CoaAccountOption,
  EmployeeResponse,
  ExpenseCategoryResponse,
  ExpenseClaimLineRequest,
  ExpenseClaimResponse,
  ExpenseClaimStatus,
} from '../../types/hr';

interface ExpensesViewProps {
  employees: EmployeeResponse[];
  onError: (msg: string | null) => void;
  onSuccess: (msg: string | null) => void;
}

const formatInr = (value?: number | null): string => {
  const num = Number(value ?? 0);
  return `₹${num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
};

export const ExpensesView: React.FC<ExpensesViewProps> = ({ employees, onError, onSuccess }) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const hrApi = useHrApi();

  const [saving, setSaving] = useState(false);
  const [categories, setCategories] = useState<ExpenseCategoryResponse[]>([]);
  const [coaAccounts, setCoaAccounts] = useState<CoaAccountOption[]>([]);
  const [claims, setClaims] = useState<ExpenseClaimResponse[]>([]);
  const [selectedClaim, setSelectedClaim] = useState<ExpenseClaimResponse | null>(null);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);

  // Filters
  const [filterEmpId, setFilterEmpId] = useState('');
  const [filterStatus, setFilterStatus] = useState<'' | ExpenseClaimStatus>('');
  const [filterFrom, setFilterFrom] = useState('');
  const [filterTo, setFilterTo] = useState('');

  // Category Form
  const [editingCatId, setEditingCatId] = useState<string | null>(null);
  const [catCode, setCatCode] = useState('');
  const [catName, setCatName] = useState('');
  const [catGlId, setCatGlId] = useState('');
  const [catPerClaimLimit, setCatPerClaimLimit] = useState('');
  const [catMonthlyLimit, setCatMonthlyLimit] = useState('');

  // Admin Draft Claim Form
  const [claimEmpId, setClaimEmpId] = useState('');
  const [claimDate, setClaimDate] = useState(new Date().toISOString().slice(0, 10));
  const [claimDesc, setClaimDesc] = useState('');
  const [lines, setLines] = useState<ExpenseClaimLineRequest[]>([
    { expenseCategoryId: '', expenseDate: new Date().toISOString().slice(0, 10), merchantName: '', description: '', amount: 0 },
  ]);

  const loadCategoriesAndAccounts = useCallback(async () => {
    if (!activeOrgId) return;
    try {
      const [cats, accts] = await Promise.all([
        hrApi.listExpenseCategories(activeOrgId),
        hrApi.listCoaAccounts(activeOrgId),
      ]);
      setCategories(cats);
      setCoaAccounts(accts.filter((a) => a.accountType === 'EXPENSE' && a.active !== false && a.isActive !== false));
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('expenses.errors.loadFailed', 'Failed to load expense categories'));
    }
  }, [activeOrgId, hrApi, onError, t]);

  const loadClaims = useCallback(async () => {
    if (!activeOrgId) return;
    try {
      const res = await hrApi.searchExpenseClaims(activeOrgId, {
        employeeId: filterEmpId || undefined,
        status: filterStatus || undefined,
        fromDate: filterFrom || undefined,
        toDate: filterTo || undefined,
        page,
        size: 20,
      });
      setClaims(res.content || []);
      setTotalPages(res.totalPages || 0);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('expenses.errors.loadClaimsFailed', 'Failed to load expense claims'));
    }
  }, [activeOrgId, filterEmpId, filterFrom, filterStatus, filterTo, hrApi, onError, page, t]);

  useEffect(() => {
    loadCategoriesAndAccounts();
  }, [loadCategoriesAndAccounts]);

  useEffect(() => {
    loadClaims();
  }, [loadClaims]);

  const handleSaveCategory = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      const payload = {
        code: catCode,
        name: catName,
        glAccountId: catGlId,
        perClaimLimit: catPerClaimLimit ? Number(catPerClaimLimit) : null,
        monthlyLimit: catMonthlyLimit ? Number(catMonthlyLimit) : null,
        active: true,
      };
      if (editingCatId) {
        await hrApi.updateExpenseCategory(activeOrgId, editingCatId, payload);
        onSuccess(t('expenses.messages.categoryUpdated', 'Expense category updated.'));
      } else {
        await hrApi.createExpenseCategory(activeOrgId, payload);
        onSuccess(t('expenses.messages.categoryCreated', 'Expense category created.'));
      }
      setEditingCatId(null);
      setCatCode('');
      setCatName('');
      setCatPerClaimLimit('');
      setCatMonthlyLimit('');
      await loadCategoriesAndAccounts();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('expenses.errors.categorySaveFailed', 'Failed to save category'));
    } finally {
      setSaving(false);
    }
  };

  const handleToggleCategory = async (c: ExpenseCategoryResponse) => {
    if (!activeOrgId) return;
    setSaving(true);
    onError(null);
    try {
      await hrApi.setExpenseCategoryActive(activeOrgId, c.id, !c.active);
      await loadCategoriesAndAccounts();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('expenses.errors.categorySaveFailed', 'Failed to update category'));
    } finally {
      setSaving(false);
    }
  };

  const handleCreateClaim = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !claimEmpId) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.createExpenseClaim(activeOrgId, {
        employeeId: claimEmpId,
        claimDate,
        description: claimDesc.trim() || undefined,
        lines,
      });
      setClaimDesc('');
      setLines([{ expenseCategoryId: '', expenseDate: claimDate, merchantName: '', description: '', amount: 0 }]);
      onSuccess(t('expenses.messages.claimCreated', 'Draft expense claim created.'));
      await loadClaims();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('expenses.errors.claimCreateFailed', 'Failed to create expense claim'));
    } finally {
      setSaving(false);
    }
  };

  const handleSubmitClaim = async (claimId: string) => {
    if (!activeOrgId) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.submitExpenseClaim(activeOrgId, claimId);
      onSuccess(t('expenses.messages.claimSubmitted', 'Expense claim submitted.'));
      await loadClaims();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('expenses.errors.claimSubmitFailed', 'Failed to submit expense claim'));
    } finally {
      setSaving(false);
    }
  };

  const draftTotal = lines.reduce((sum, l) => sum + Number(l.amount || 0), 0);

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
      {/* Categories Management */}
      <div className="content-card">
        <h2 style={{ marginTop: 0 }}>{t('expenses.categories.title', 'Expense Categories')}</h2>
        <form onSubmit={handleSaveCategory} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))', gap: '10px', marginBottom: '14px', alignItems: 'end' }}>
          <div>
            <label htmlFor="exp-cat-code">{t('expenses.categories.code', 'Category Code')}</label>
            <input id="exp-cat-code" type="text" value={catCode} onChange={(e) => setCatCode(e.target.value)} required />
          </div>
          <div>
            <label htmlFor="exp-cat-name">{t('expenses.categories.name', 'Category Name')}</label>
            <input id="exp-cat-name" type="text" value={catName} onChange={(e) => setCatName(e.target.value)} required />
          </div>
          <div>
            <label htmlFor="exp-cat-gl">{t('expenses.categories.glAccount', 'Expense GL Account')}</label>
            <select id="exp-cat-gl" value={catGlId} onChange={(e) => setCatGlId(e.target.value)} required>
              <option value="">{t('select', 'Select...')}</option>
              {coaAccounts.map((a) => (
                <option key={a.id} value={a.id}>{a.accountCode} - {a.accountName}</option>
              ))}
            </select>
          </div>
          <div>
            <label htmlFor="exp-cat-claim-limit">{t('expenses.categories.perClaimLimit', 'Per-Claim Limit')}</label>
            <input id="exp-cat-claim-limit" type="number" min="0" step="0.01" value={catPerClaimLimit} onChange={(e) => setCatPerClaimLimit(e.target.value)} />
          </div>
          <div>
            <label htmlFor="exp-cat-month-limit">{t('expenses.categories.monthlyLimit', 'Monthly Limit')}</label>
            <input id="exp-cat-month-limit" type="number" min="0" step="0.01" value={catMonthlyLimit} onChange={(e) => setCatMonthlyLimit(e.target.value)} />
          </div>
          <div style={{ display: 'flex', gap: '6px' }}>
            <button type="submit" className="btn-primary" disabled={saving}>
              {editingCatId ? t('save', 'Update Category') : t('expenses.categories.create', 'Create Category')}
            </button>
            {editingCatId && (
              <button type="button" className="btn-secondary" onClick={() => { setEditingCatId(null); setCatCode(''); setCatName(''); }}>
                {t('cancel', 'Cancel')}
              </button>
            )}
          </div>
        </form>

        {categories.length > 0 && (
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('expenses.categories.code', 'Code')}</th>
                <th>{t('expenses.categories.name', 'Name')}</th>
                <th>{t('expenses.categories.glAccount', 'GL Account')}</th>
                <th>{t('expenses.categories.perClaimLimit', 'Claim Limit')}</th>
                <th>{t('expenses.categories.monthlyLimit', 'Monthly Limit')}</th>
                <th>{t('status', 'Status')}</th>
                <th>{t('actions', 'Actions')}</th>
              </tr>
            </thead>
            <tbody>
              {categories.map((c) => (
                <tr key={c.id}>
                  <td>{c.code}</td>
                  <td>{c.name}</td>
                  <td>{c.glAccountCode} · {c.glAccountName}</td>
                  <td>{c.perClaimLimit != null ? formatInr(c.perClaimLimit) : '—'}</td>
                  <td>{c.monthlyLimit != null ? formatInr(c.monthlyLimit) : '—'}</td>
                  <td>{c.active ? 'ACTIVE' : 'INACTIVE'}</td>
                  <td>
                    <button type="button" className="btn-secondary btn-sm" onClick={() => handleToggleCategory(c)}>
                      {c.active ? t('deactivate', 'Deactivate') : t('activate', 'Activate')}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      {/* Admin Create Claim */}
      <div className="content-card">
        <h2 style={{ marginTop: 0 }}>{t('expenses.claims.createTitle', 'New Expense Claim (Draft)')}</h2>
        <form onSubmit={handleCreateClaim} style={{ display: 'flex', flexDirection: 'column', gap: '10px' }}>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '10px' }}>
            <div>
              <label htmlFor="admin-claim-emp">{t('tds.fields.employee', 'Employee')}</label>
              <select id="admin-claim-emp" value={claimEmpId} onChange={(e) => setClaimEmpId(e.target.value)} required>
                <option value="">{t('tds.selectEmployee', 'Select Employee...')}</option>
                {employees.map((e) => (
                  <option key={e.id} value={e.id}>{e.employeeCode} - {e.fullName}</option>
                ))}
              </select>
            </div>
            <div>
              <label htmlFor="admin-claim-date">{t('expenses.claims.claimDate', 'Claim Date')}</label>
              <input id="admin-claim-date" type="date" value={claimDate} onChange={(e) => setClaimDate(e.target.value)} required />
            </div>
            <div>
              <label htmlFor="admin-claim-desc">{t('expenses.claims.description', 'Description')}</label>
              <input id="admin-claim-desc" type="text" value={claimDesc} onChange={(e) => setClaimDesc(e.target.value)} />
            </div>
          </div>

          {lines.map((line, idx) => (
            <div key={idx} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(130px, 1fr))', gap: '8px', alignItems: 'end', padding: '8px', backgroundColor: '#f8fafc', borderRadius: '6px' }}>
              <div>
                <label>{t('expenses.lines.category', 'Category')}</label>
                <select
                  aria-label={`Line ${idx + 1} Category`}
                  value={line.expenseCategoryId}
                  onChange={(e) => {
                    const next = [...lines];
                    next[idx] = { ...next[idx], expenseCategoryId: e.target.value };
                    setLines(next);
                  }}
                  required
                >
                  <option value="">{t('select', 'Select...')}</option>
                  {categories.filter((c) => c.active).map((c) => (
                    <option key={c.id} value={c.id}>{c.code} - {c.name}</option>
                  ))}
                </select>
              </div>
              <div>
                <label>{t('expenses.lines.date', 'Expense Date')}</label>
                <input
                  type="date"
                  value={line.expenseDate}
                  onChange={(e) => {
                    const next = [...lines];
                    next[idx] = { ...next[idx], expenseDate: e.target.value };
                    setLines(next);
                  }}
                  required
                />
              </div>
              <div>
                <label>{t('expenses.lines.merchant', 'Merchant')}</label>
                <input
                  type="text"
                  value={line.merchantName || ''}
                  onChange={(e) => {
                    const next = [...lines];
                    next[idx] = { ...next[idx], merchantName: e.target.value };
                    setLines(next);
                  }}
                />
              </div>
              <div>
                <label>{t('expenses.lines.amount', 'Amount')}</label>
                <input
                  aria-label={`Line ${idx + 1} Amount`}
                  type="number"
                  min="0.01"
                  step="0.01"
                  value={line.amount || ''}
                  onChange={(e) => {
                    const next = [...lines];
                    next[idx] = { ...next[idx], amount: Number(e.target.value) };
                    setLines(next);
                  }}
                  required
                />
              </div>
              {lines.length > 1 && (
                <button type="button" className="btn-secondary btn-sm" onClick={() => setLines(lines.filter((_, i) => i !== idx))}>
                  {t('remove', 'Remove')}
                </button>
              )}
            </div>
          ))}

          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '8px' }}>
            <button
              type="button"
              className="btn-secondary btn-sm"
              onClick={() => setLines([...lines, { expenseCategoryId: '', expenseDate: claimDate, merchantName: '', description: '', amount: 0 }])}
            >
              {t('expenses.lines.add', '+ Add Line')}
            </button>
            <div>
              <strong>{t('expenses.claims.estimatedTotal', 'Total')}: {formatInr(draftTotal)}</strong>{' '}
              <button type="submit" className="btn-primary" disabled={saving}>
                {t('expenses.claims.saveDraft', 'Save Draft Claim')}
              </button>
            </div>
          </div>
        </form>
      </div>

      {/* Expense Claims Register */}
      <div className="content-card">
        <h2 style={{ marginTop: 0 }}>{t('expenses.claims.registerTitle', 'Organization Expense Claims')}</h2>
        <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', marginBottom: '12px' }}>
          <select aria-label="Filter Employee" value={filterEmpId} onChange={(e) => { setFilterEmpId(e.target.value); setPage(0); }}>
            <option value="">{t('allEmployees', 'All Employees')}</option>
            {employees.map((e) => (
              <option key={e.id} value={e.id}>{e.employeeCode} - {e.fullName}</option>
            ))}
          </select>
          <select aria-label="Filter Status" value={filterStatus} onChange={(e) => { setFilterStatus(e.target.value as '' | ExpenseClaimStatus); setPage(0); }}>
            <option value="">{t('allStatuses', 'All Statuses')}</option>
            <option value="DRAFT">DRAFT</option>
            <option value="SUBMITTED">SUBMITTED</option>
          </select>
          <input type="date" aria-label="From Date" value={filterFrom} onChange={(e) => setFilterFrom(e.target.value)} />
          <input type="date" aria-label="To Date" value={filterTo} onChange={(e) => setFilterTo(e.target.value)} />
        </div>

        {claims.length === 0 ? (
          <p style={{ color: '#64748b' }}>{t('expenses.claims.empty', 'No expense claims found.')}</p>
        ) : (
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('expenses.claims.claimNumber', 'Claim #')}</th>
                <th>{t('tds.fields.employee', 'Employee')}</th>
                <th>{t('expenses.claims.claimDate', 'Date')}</th>
                <th>{t('expenses.claims.total', 'Total')}</th>
                <th>{t('status', 'Status')}</th>
                <th>{t('actions', 'Actions')}</th>
              </tr>
            </thead>
            <tbody>
              {claims.map((c) => (
                <tr key={c.id}>
                  <td>{c.claimNumber}</td>
                  <td>{c.employeeCode} · {c.employeeName}</td>
                  <td>{c.claimDate}</td>
                  <td><strong>{formatInr(c.totalAmount)}</strong></td>
                  <td>{c.status}</td>
                  <td>
                    <div style={{ display: 'flex', gap: '6px' }}>
                      <button type="button" className="btn-secondary btn-sm" onClick={() => setSelectedClaim(c)}>
                        {t('details', 'Details')}
                      </button>
                      {c.status === 'DRAFT' && (
                        <button type="button" className="btn-primary btn-sm" disabled={saving} onClick={() => handleSubmitClaim(c.id)}>
                          {t('submit', 'Submit')}
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}

        {totalPages > 1 && (
          <div style={{ display: 'flex', gap: '8px', marginTop: '10px', alignItems: 'center' }}>
            <button type="button" className="btn-secondary btn-sm" disabled={page === 0} onClick={() => setPage(page - 1)}>Prev</button>
            <span>Page {page + 1} / {totalPages}</span>
            <button type="button" className="btn-secondary btn-sm" disabled={page + 1 >= totalPages} onClick={() => setPage(page + 1)}>Next</button>
          </div>
        )}

        {selectedClaim && (
          <div style={{ marginTop: '12px', padding: '12px', backgroundColor: '#fff7ed', border: '1px solid #FF6600', borderRadius: '6px' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <h4 style={{ margin: 0 }}>{selectedClaim.claimNumber} — {selectedClaim.employeeName}</h4>
              <button type="button" className="btn-secondary btn-sm" onClick={() => setSelectedClaim(null)}>{t('close', 'Close')}</button>
            </div>
            <table className="data-table" style={{ marginTop: '8px' }}>
              <thead><tr><th>Date</th><th>Category</th><th>Merchant</th><th>Amount</th></tr></thead>
              <tbody>
                {selectedClaim.lines.map((l) => (
                  <tr key={l.id}>
                    <td>{l.expenseDate}</td>
                    <td>{l.categoryCode} · {l.categoryName}</td>
                    <td>{l.merchantName || '—'}</td>
                    <td>{formatInr(l.amount)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
};

export default ExpensesView;
