import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useHrApi } from '../../hooks/useHrApi';
import {
  CoaAccountOption,
  EmployeeResponse,
  ExpenseAccountingRecordResponse,
  ExpenseCategoryResponse,
  ExpenseClaimLineRequest,
  ExpenseClaimResponse,
  ExpenseClaimStatus,
  ExpenseReimbursementAllocationResponse,
} from '../../types/hr';
import ExpenseReportsView from './ExpenseReportsView';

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

  const [activeSubTab, setActiveSubTab] = useState<'register' | 'approvals' | 'accounting' | 'reimbursements' | 'reports'>('register');
  const [saving, setSaving] = useState(false);
  const [loadingWorkbenches, setLoadingWorkbenches] = useState(false);
  const [categories, setCategories] = useState<ExpenseCategoryResponse[]>([]);
  const [coaAccounts, setCoaAccounts] = useState<CoaAccountOption[]>([]);
  const [liabilityAccounts, setLiabilityAccounts] = useState<CoaAccountOption[]>([]);
  const [assetAccounts, setAssetAccounts] = useState<CoaAccountOption[]>([]);
  const [claims, setClaims] = useState<ExpenseClaimResponse[]>([]);
  const [submittedClaims, setSubmittedClaims] = useState<ExpenseClaimResponse[]>([]);
  const [approvedClaims, setApprovedClaims] = useState<ExpenseClaimResponse[]>([]);
  const [reimbursableClaims, setReimbursableClaims] = useState<ExpenseClaimResponse[]>([]);
  const [accruals, setAccruals] = useState<ExpenseAccountingRecordResponse[]>([]);
  const [reimbursements, setReimbursements] = useState<ExpenseReimbursementAllocationResponse[]>([]);
  const [selectedClaim, setSelectedClaim] = useState<ExpenseClaimResponse | null>(null);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);

  // Stage 14C Workbench Inputs
  const [rejectingClaimId, setRejectingClaimId] = useState<string | null>(null);
  const [rejectionReason, setRejectionReason] = useState('');
  const [payableAccountId, setPayableAccountId] = useState('');
  const [accrualPostingDate, setAccrualPostingDate] = useState(new Date().toISOString().slice(0, 10));
  const [reversingAccrualClaimId, setReversingAccrualClaimId] = useState<string | null>(null);
  const [accrualReversalReason, setAccrualReversalReason] = useState('');

  const [payingClaimId, setPayingClaimId] = useState<string | null>(null);
  const [paymentAccountId, setPaymentAccountId] = useState('');
  const [paymentAmount, setPaymentAmount] = useState('');
  const [paymentDate, setPaymentDate] = useState(new Date().toISOString().slice(0, 10));
  const [paymentReference, setPaymentReference] = useState('');
  const [reversingVoucherId, setReversingVoucherId] = useState<string | null>(null);
  const [paymentReversalReason, setPaymentReversalReason] = useState('');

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
      setLiabilityAccounts(accts.filter((a) => a.accountType === 'LIABILITY' && a.active !== false && a.isActive !== false));
      setAssetAccounts(accts.filter((a) => a.accountType === 'ASSET' && a.active !== false && a.isActive !== false));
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

  const loadWorkbenches = useCallback(async () => {
    if (!activeOrgId) return;
    setLoadingWorkbenches(true);
    try {
      const [subRes, appRes, accRes, partRes, accrualsList, reimbList] = await Promise.all([
        hrApi.searchExpenseClaims(activeOrgId, { status: 'SUBMITTED', page: 0, size: 100 }),
        hrApi.searchExpenseClaims(activeOrgId, { status: 'APPROVED', page: 0, size: 100 }),
        hrApi.searchExpenseClaims(activeOrgId, { status: 'ACCRUED', page: 0, size: 100 }),
        hrApi.searchExpenseClaims(activeOrgId, { status: 'PARTIALLY_PAID', page: 0, size: 100 }),
        hrApi.listExpenseAccruals(activeOrgId),
        hrApi.listExpenseReimbursements(activeOrgId),
      ]);
      setSubmittedClaims(subRes.content || []);
      setApprovedClaims(appRes.content || []);
      setReimbursableClaims([...(accRes.content || []), ...(partRes.content || [])]);
      setAccruals(accrualsList);
      setReimbursements(reimbList);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('expenses.errors.loadClaimsFailed', 'Failed to load expense claims'));
    } finally {
      setLoadingWorkbenches(false);
    }
  }, [activeOrgId, hrApi, onError, t]);

  useEffect(() => {
    loadCategoriesAndAccounts();
  }, [loadCategoriesAndAccounts]);

  useEffect(() => {
    loadClaims();
  }, [loadClaims]);

  useEffect(() => {
    if (activeSubTab !== 'register') {
      loadWorkbenches();
    }
  }, [activeSubTab, loadWorkbenches]);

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

  const handleApproveClaim = async (claimId: string) => {
    if (!activeOrgId) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.approveExpenseClaim(activeOrgId, claimId);
      onSuccess(t('expenses.messages.claimApproved', 'Expense claim approved.'));
      await Promise.all([loadClaims(), loadWorkbenches()]);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('expenses.errors.approveFailed', 'Failed to approve expense claim'));
    } finally {
      setSaving(false);
    }
  };

  const handleRejectClaim = async (claimId: string) => {
    if (!activeOrgId) return;
    if (!rejectionReason.trim()) {
      onError(t('expenses.errors.rejectionReasonRequired', 'Rejection reason is required.'));
      return;
    }
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.rejectExpenseClaim(activeOrgId, claimId, { reason: rejectionReason.trim() });
      setRejectingClaimId(null);
      setRejectionReason('');
      onSuccess(t('expenses.messages.claimRejected', 'Expense claim rejected.'));
      await Promise.all([loadClaims(), loadWorkbenches()]);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('expenses.errors.rejectFailed', 'Failed to reject expense claim'));
    } finally {
      setSaving(false);
    }
  };

  const handleAccrueClaim = async (claimId: string) => {
    if (!activeOrgId) return;
    if (!payableAccountId) {
      onError(t('expenses.errors.payableAccountRequired', 'Please select an employee reimbursement payable account.'));
      return;
    }
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.accrueExpenseClaim(activeOrgId, claimId, {
        payableAccountId,
        postingDate: accrualPostingDate || undefined,
      });
      onSuccess(t('expenses.messages.claimAccrued', 'Expense claim accrued to General Ledger.'));
      await Promise.all([loadClaims(), loadWorkbenches()]);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('expenses.errors.accrueFailed', 'Failed to accrue expense claim'));
    } finally {
      setSaving(false);
    }
  };

  const handleReverseAccrual = async (claimId: string) => {
    if (!activeOrgId) return;
    if (!accrualReversalReason.trim()) {
      onError(t('expenses.errors.reversalReasonRequired', 'Reversal reason is required.'));
      return;
    }
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.reverseExpenseAccrual(activeOrgId, claimId, { reason: accrualReversalReason.trim() });
      setReversingAccrualClaimId(null);
      setAccrualReversalReason('');
      onSuccess(t('expenses.messages.accrualReversed', 'Expense accrual reversed.'));
      await Promise.all([loadClaims(), loadWorkbenches()]);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('expenses.errors.reverseAccrualFailed', 'Failed to reverse accrual'));
    } finally {
      setSaving(false);
    }
  };

  const handleCreateReimbursement = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !payingClaimId) return;
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.createExpenseReimbursement(activeOrgId, {
        expenseClaimId: payingClaimId,
        paymentAccountId,
        paymentAmount: Number(paymentAmount),
        paymentDate,
        paymentReference: paymentReference.trim() || undefined,
      });
      setPayingClaimId(null);
      setPaymentAmount('');
      setPaymentReference('');
      onSuccess(t('expenses.messages.reimbursementPosted', 'Reimbursement payment voucher posted.'));
      await Promise.all([loadClaims(), loadWorkbenches()]);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('expenses.errors.reimbursementFailed', 'Failed to post reimbursement payment'));
    } finally {
      setSaving(false);
    }
  };

  const handleReversePayment = async (voucherId: string) => {
    if (!activeOrgId) return;
    if (!paymentReversalReason.trim()) {
      onError(t('expenses.errors.reversalReasonRequired', 'Reversal reason is required.'));
      return;
    }
    setSaving(true);
    onError(null);
    onSuccess(null);
    try {
      await hrApi.reverseExpensePaymentVoucher(activeOrgId, voucherId, paymentReversalReason.trim());
      setReversingVoucherId(null);
      setPaymentReversalReason('');
      onSuccess(t('expenses.messages.paymentReversed', 'Reimbursement payment voucher reversed.'));
      await Promise.all([loadClaims(), loadWorkbenches()]);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('expenses.errors.reversePaymentFailed', 'Failed to reverse payment voucher'));
    } finally {
      setSaving(false);
    }
  };

  const empDeptMap = new Map(employees.map((e) => [e.id, e.departmentName || '—']));

  const draftTotal = lines.reduce((sum, l) => sum + Number(l.amount || 0), 0);

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
      {/* Stage 14C Sub-Navigation */}
      <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
        {(
          [
            { key: 'register', label: t('expenses.tabs.register', 'Categories & Register') },
            { key: 'approvals', label: t('expenses.tabs.approvals', 'Approval Queue') },
            { key: 'accounting', label: t('expenses.tabs.accounting', 'Accounting Workbench') },
            { key: 'reimbursements', label: t('expenses.tabs.reimbursements', 'Reimbursement Workbench') },
            { key: 'reports', label: t('expenses.tabs.reports', 'Reports & Reconciliation') },
          ] as const
        ).map((tab) => (
          <button
            key={tab.key}
            type="button"
            onClick={() => setActiveSubTab(tab.key)}
            style={{
              padding: '8px 14px',
              borderRadius: '6px',
              border: activeSubTab === tab.key ? '1px solid #FF6600' : '1px solid #cbd5e1',
              backgroundColor: activeSubTab === tab.key ? '#FF6600' : '#ffffff',
              color: activeSubTab === tab.key ? '#ffffff' : '#1e293b',
              fontWeight: 600,
              cursor: 'pointer',
            }}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {activeSubTab === 'register' && (
        <>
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
            <option value="APPROVED">APPROVED</option>
            <option value="REJECTED">REJECTED</option>
            <option value="CANCELLED">CANCELLED</option>
            <option value="ACCRUED">ACCRUED</option>
            <option value="PARTIALLY_PAID">PARTIALLY_PAID</option>
            <option value="PAID">PAID</option>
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
        </>
      )}

      {activeSubTab === 'approvals' && (
        <div className="content-card">
          <h2 style={{ marginTop: 0 }}>{t('expenses.approvals.title', 'Expense Approval Queue')}</h2>
          {loadingWorkbenches ? (
            <p style={{ color: '#64748b' }}>{t('loading', 'Loading...')}</p>
          ) : submittedClaims.length === 0 ? (
            <p style={{ color: '#64748b' }}>{t('expenses.approvals.empty', 'No submitted expense claims awaiting approval.')}</p>
          ) : (
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('expenses.claims.claimNumber', 'Claim #')}</th>
                  <th>{t('tds.fields.employee', 'Employee')}</th>
                  <th>{t('hr.department', 'Department')}</th>
                  <th>{t('expenses.claims.claimDate', 'Date')}</th>
                  <th>{t('expenses.claims.total', 'Total')}</th>
                  <th>{t('actions', 'Actions')}</th>
                </tr>
              </thead>
              <tbody>
                {submittedClaims.map((c) => (
                  <React.Fragment key={c.id}>
                    <tr>
                      <td>{c.claimNumber}</td>
                      <td>{c.employeeCode} · {c.employeeName}</td>
                      <td>{empDeptMap.get(c.employeeId) || '—'}</td>
                      <td>{c.claimDate}</td>
                      <td><strong>{formatInr(c.totalAmount)}</strong></td>
                      <td>
                        <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                          <button type="button" className="btn-secondary btn-sm" onClick={() => setSelectedClaim(c)}>
                            {t('details', 'Details')}
                          </button>
                          <button type="button" className="btn-primary btn-sm" disabled={saving} onClick={() => handleApproveClaim(c.id)}>
                            {t('expenses.approvals.approve', 'Approve')}
                          </button>
                          <button type="button" className="btn-secondary btn-sm" disabled={saving} onClick={() => { setRejectingClaimId(c.id); setRejectionReason(''); }}>
                            {t('expenses.approvals.reject', 'Reject')}
                          </button>
                        </div>
                      </td>
                    </tr>
                    {rejectingClaimId === c.id && (
                      <tr>
                        <td colSpan={6} style={{ backgroundColor: '#fff7ed' }}>
                          <div style={{ display: 'flex', gap: '8px', alignItems: 'center', flexWrap: 'wrap' }}>
                            <input
                              type="text"
                              aria-label="Rejection Reason"
                              placeholder={t('expenses.approvals.rejectionReasonPlaceholder', 'Enter mandatory rejection reason...')}
                              value={rejectionReason}
                              onChange={(e) => setRejectionReason(e.target.value)}
                              style={{ flex: 1, minWidth: '240px' }}
                            />
                            <button type="button" className="btn-primary btn-sm" disabled={saving} onClick={() => handleRejectClaim(c.id)}>
                              {t('expenses.approvals.confirmReject', 'Confirm Reject')}
                            </button>
                            <button type="button" className="btn-secondary btn-sm" onClick={() => setRejectingClaimId(null)}>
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
      )}

      {activeSubTab === 'accounting' && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
          <div className="content-card">
            <h2 style={{ marginTop: 0 }}>{t('expenses.accounting.awaitingTitle', 'Approved Claims Awaiting GL Accrual')}</h2>
            <div style={{ display: 'flex', gap: '12px', flexWrap: 'wrap', marginBottom: '12px', alignItems: 'end' }}>
              <div>
                <label htmlFor="exp-payable-acct">{t('expenses.accounting.payableAccount', 'Reimbursement Payable Account (Liability)')}</label>
                <select id="exp-payable-acct" value={payableAccountId} onChange={(e) => setPayableAccountId(e.target.value)}>
                  <option value="">{t('select', 'Select...')}</option>
                  {liabilityAccounts.map((a) => (
                    <option key={a.id} value={a.id}>{a.accountCode} - {a.accountName}</option>
                  ))}
                </select>
              </div>
              <div>
                <label htmlFor="exp-accrual-date">{t('expenses.accounting.postingDate', 'Accrual Posting Date')}</label>
                <input id="exp-accrual-date" type="date" value={accrualPostingDate} onChange={(e) => setAccrualPostingDate(e.target.value)} />
              </div>
            </div>
            {approvedClaims.length === 0 ? (
              <p style={{ color: '#64748b' }}>{t('expenses.accounting.emptyApproved', 'No approved claims awaiting accrual.')}</p>
            ) : (
              <table className="data-table">
                <thead>
                  <tr>
                    <th>{t('expenses.claims.claimNumber', 'Claim #')}</th>
                    <th>{t('tds.fields.employee', 'Employee')}</th>
                    <th>{t('expenses.claims.claimDate', 'Date')}</th>
                    <th>{t('expenses.claims.total', 'Total')}</th>
                    <th>{t('actions', 'Actions')}</th>
                  </tr>
                </thead>
                <tbody>
                  {approvedClaims.map((c) => (
                    <tr key={c.id}>
                      <td>{c.claimNumber}</td>
                      <td>{c.employeeCode} · {c.employeeName}</td>
                      <td>{c.claimDate}</td>
                      <td><strong>{formatInr(c.totalAmount)}</strong></td>
                      <td>
                        <button type="button" className="btn-primary btn-sm" disabled={saving} onClick={() => handleAccrueClaim(c.id)}>
                          {t('expenses.accounting.accrueBtn', 'Post GL Accrual')}
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>

          <div className="content-card">
            <h2 style={{ marginTop: 0 }}>{t('expenses.accounting.recordsTitle', 'Expense GL Accrual Records')}</h2>
            {accruals.length === 0 ? (
              <p style={{ color: '#64748b' }}>{t('expenses.accounting.emptyRecords', 'No expense accrual records found.')}</p>
            ) : (
              <table className="data-table">
                <thead>
                  <tr>
                    <th>{t('expenses.claims.claimNumber', 'Claim #')}</th>
                    <th>{t('tds.fields.employee', 'Employee')}</th>
                    <th>{t('expenses.accounting.journalEntry', 'Journal Entry')}</th>
                    <th>{t('expenses.accounting.accruedAmount', 'Accrued')}</th>
                    <th>{t('expenses.reimbursements.paid', 'Paid')}</th>
                    <th>{t('expenses.reimbursements.outstanding', 'Outstanding')}</th>
                    <th>{t('status', 'Status')}</th>
                    <th>{t('actions', 'Actions')}</th>
                  </tr>
                </thead>
                <tbody>
                  {accruals.map((rec) => (
                    <React.Fragment key={rec.id}>
                      <tr>
                        <td>{rec.claimNumber}</td>
                        <td>{rec.employeeCode} · {rec.employeeName}</td>
                        <td>{rec.journalEntryNumber || rec.journalEntryId}</td>
                        <td>{formatInr(rec.accruedAmount)}</td>
                        <td>{formatInr(rec.paidAmount)}</td>
                        <td><strong>{formatInr(rec.outstandingAmount)}</strong></td>
                        <td>{rec.accountingStatus}</td>
                        <td>
                          {rec.canReverse && (
                            <button
                              type="button"
                              className="btn-secondary btn-sm"
                              disabled={saving}
                              onClick={() => { setReversingAccrualClaimId(rec.expenseClaimId); setAccrualReversalReason(''); }}
                            >
                              {t('expenses.accounting.reverseAccrual', 'Reverse Accrual')}
                            </button>
                          )}
                        </td>
                      </tr>
                      {reversingAccrualClaimId === rec.expenseClaimId && (
                        <tr>
                          <td colSpan={8} style={{ backgroundColor: '#fff7ed' }}>
                            <div style={{ display: 'flex', gap: '8px', alignItems: 'center', flexWrap: 'wrap' }}>
                              <input
                                type="text"
                                aria-label="Accrual Reversal Reason"
                                placeholder={t('expenses.accounting.reversalReasonPlaceholder', 'Enter accrual reversal reason...')}
                                value={accrualReversalReason}
                                onChange={(e) => setAccrualReversalReason(e.target.value)}
                                style={{ flex: 1, minWidth: '240px' }}
                              />
                              <button type="button" className="btn-primary btn-sm" disabled={saving} onClick={() => handleReverseAccrual(rec.expenseClaimId)}>
                                {t('expenses.accounting.confirmReverse', 'Confirm Reverse')}
                              </button>
                              <button type="button" className="btn-secondary btn-sm" onClick={() => setReversingAccrualClaimId(null)}>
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
        </div>
      )}

      {activeSubTab === 'reimbursements' && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
          <div className="content-card">
            <h2 style={{ marginTop: 0 }}>{t('expenses.reimbursements.title', 'Accrued Claims Ready for Reimbursement')}</h2>
            {reimbursableClaims.length === 0 ? (
              <p style={{ color: '#64748b' }}>{t('expenses.reimbursements.emptyClaims', 'No accrued claims with outstanding payable.')}</p>
            ) : (
              <table className="data-table">
                <thead>
                  <tr>
                    <th>{t('expenses.claims.claimNumber', 'Claim #')}</th>
                    <th>{t('tds.fields.employee', 'Employee')}</th>
                    <th>{t('expenses.accounting.accruedAmount', 'Accrued')}</th>
                    <th>{t('expenses.reimbursements.paid', 'Total Paid')}</th>
                    <th>{t('expenses.reimbursements.outstanding', 'Outstanding Payable')}</th>
                    <th>{t('status', 'Status')}</th>
                    <th>{t('actions', 'Actions')}</th>
                  </tr>
                </thead>
                <tbody>
                  {reimbursableClaims.map((c) => (
                    <tr key={c.id}>
                      <td>{c.claimNumber}</td>
                      <td>{c.employeeCode} · {c.employeeName}</td>
                      <td>{formatInr(c.accruedAmount ?? c.totalAmount)}</td>
                      <td>{formatInr(c.paidAmount ?? 0)}</td>
                      <td><strong>{formatInr(c.outstandingAmount ?? c.totalAmount)}</strong></td>
                      <td>{c.status}</td>
                      <td>
                        <button
                          type="button"
                          className="btn-primary btn-sm"
                          disabled={saving}
                          onClick={() => {
                            setPayingClaimId(c.id);
                            setPaymentAmount(String(c.outstandingAmount ?? c.totalAmount));
                          }}
                        >
                          {t('expenses.reimbursements.payBtn', 'Record Payment')}
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}

            {payingClaimId && (
              <form onSubmit={handleCreateReimbursement} style={{ marginTop: '12px', padding: '12px', backgroundColor: '#fff7ed', border: '1px solid #FF6600', borderRadius: '6px', display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))', gap: '10px', alignItems: 'end' }}>
                <div>
                  <label htmlFor="exp-pay-acct">{t('expenses.reimbursements.paymentAccount', 'Bank / Cash Account')}</label>
                  <select id="exp-pay-acct" value={paymentAccountId} onChange={(e) => setPaymentAccountId(e.target.value)} required>
                    <option value="">{t('select', 'Select...')}</option>
                    {assetAccounts.map((a) => (
                      <option key={a.id} value={a.id}>{a.accountCode} - {a.accountName}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label htmlFor="exp-pay-amount">{t('expenses.reimbursements.amount', 'Payment Amount')}</label>
                  <input id="exp-pay-amount" type="number" min="0.01" step="0.01" value={paymentAmount} onChange={(e) => setPaymentAmount(e.target.value)} required />
                </div>
                <div>
                  <label htmlFor="exp-pay-date">{t('expenses.reimbursements.date', 'Payment Date')}</label>
                  <input id="exp-pay-date" type="date" value={paymentDate} onChange={(e) => setPaymentDate(e.target.value)} required />
                </div>
                <div>
                  <label htmlFor="exp-pay-ref">{t('expenses.reimbursements.reference', 'Reference')}</label>
                  <input id="exp-pay-ref" type="text" value={paymentReference} onChange={(e) => setPaymentReference(e.target.value)} placeholder="NEFT / UTR" />
                </div>
                <div style={{ display: 'flex', gap: '6px' }}>
                  <button type="submit" className="btn-primary btn-sm" disabled={saving}>
                    {t('expenses.reimbursements.confirmPay', 'Post Payment Voucher')}
                  </button>
                  <button type="button" className="btn-secondary btn-sm" onClick={() => setPayingClaimId(null)}>
                    {t('cancel', 'Cancel')}
                  </button>
                </div>
              </form>
            )}
          </div>

          <div className="content-card">
            <h2 style={{ marginTop: 0 }}>{t('expenses.reimbursements.historyTitle', 'Reimbursement Payment History')}</h2>
            {reimbursements.length === 0 ? (
              <p style={{ color: '#64748b' }}>{t('expenses.reimbursements.emptyHistory', 'No reimbursement payments recorded yet.')}</p>
            ) : (
              <table className="data-table">
                <thead>
                  <tr>
                    <th>{t('expenses.claims.claimNumber', 'Claim #')}</th>
                    <th>{t('expenses.reimbursements.voucher', 'Voucher #')}</th>
                    <th>{t('expenses.reimbursements.paymentAccount', 'Account')}</th>
                    <th>{t('expenses.reimbursements.date', 'Date')}</th>
                    <th>{t('expenses.reimbursements.amount', 'Amount')}</th>
                    <th>{t('status', 'Status')}</th>
                    <th>{t('actions', 'Actions')}</th>
                  </tr>
                </thead>
                <tbody>
                  {reimbursements.map((p) => (
                    <React.Fragment key={p.id}>
                      <tr>
                        <td>{p.claimNumber}</td>
                        <td>{p.paymentVoucherNumber || p.paymentVoucherId}</td>
                        <td>{p.paymentAccountCode} · {p.paymentAccountName}</td>
                        <td>{p.paymentDate}</td>
                        <td><strong>{formatInr(p.paymentAmount)}</strong></td>
                        <td>{p.status}</td>
                        <td>
                          {p.status === 'POSTED' && (
                            <button
                              type="button"
                              className="btn-secondary btn-sm"
                              disabled={saving}
                              onClick={() => { setReversingVoucherId(p.paymentVoucherId); setPaymentReversalReason(''); }}
                            >
                              {t('expenses.reimbursements.reversePayment', 'Reverse Payment')}
                            </button>
                          )}
                        </td>
                      </tr>
                      {reversingVoucherId === p.paymentVoucherId && (
                        <tr>
                          <td colSpan={7} style={{ backgroundColor: '#fff7ed' }}>
                            <div style={{ display: 'flex', gap: '8px', alignItems: 'center', flexWrap: 'wrap' }}>
                              <input
                                type="text"
                                aria-label="Payment Reversal Reason"
                                placeholder={t('expenses.reimbursements.reversalReasonPlaceholder', 'Enter payment reversal reason...')}
                                value={paymentReversalReason}
                                onChange={(e) => setPaymentReversalReason(e.target.value)}
                                style={{ flex: 1, minWidth: '240px' }}
                              />
                              <button type="button" className="btn-primary btn-sm" disabled={saving} onClick={() => handleReversePayment(p.paymentVoucherId)}>
                                {t('expenses.reimbursements.confirmReverse', 'Confirm Reverse')}
                              </button>
                              <button type="button" className="btn-secondary btn-sm" onClick={() => setReversingVoucherId(null)}>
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
        </div>
      )}
      {activeSubTab === 'reports' && (
        <ExpenseReportsView employees={employees} categories={categories} onError={onError} />
      )}
    </div>
  );
};

export default ExpensesView;
