import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useHrApi } from '../../hooks/useHrApi';
import {
  EmployeeResponse,
  ExpenseAccountingReconciliationResponse,
  ExpenseAgingReportResponse,
  ExpenseCategoryResponse,
  ExpenseClaimRegisterRow,
  ExpenseClaimStatus,
  ExpenseGroupReportRow,
  ExpenseSummaryReportResponse,
} from '../../types/hr';

interface ExpenseReportsViewProps {
  employees: EmployeeResponse[];
  categories: ExpenseCategoryResponse[];
  onError: (msg: string | null) => void;
}

const formatInr = (value?: number | null): string => {
  const num = Number(value ?? 0);
  return `₹${num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
};

export const ExpenseReportsView: React.FC<ExpenseReportsViewProps> = ({ employees, categories, onError }) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const hrApi = useHrApi();

  const [loading, setLoading] = useState(false);
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [employeeId, setEmployeeId] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [status, setStatus] = useState<'' | ExpenseClaimStatus>('');
  const [search, setSearch] = useState('');
  const [sortBy, setSortBy] = useState('claimDate');
  const [sortDir, setSortDir] = useState<'ASC' | 'DESC'>('DESC');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);

  const [summary, setSummary] = useState<ExpenseSummaryReportResponse | null>(null);
  const [categoryRows, setCategoryRows] = useState<ExpenseGroupReportRow[]>([]);
  const [employeeRows, setEmployeeRows] = useState<ExpenseGroupReportRow[]>([]);
  const [departmentRows, setDepartmentRows] = useState<ExpenseGroupReportRow[]>([]);
  const [aging, setAging] = useState<ExpenseAgingReportResponse | null>(null);
  const [reconciliation, setReconciliation] = useState<ExpenseAccountingReconciliationResponse | null>(null);
  const [registerRows, setRegisterRows] = useState<ExpenseClaimRegisterRow[]>([]);

  const loadReports = useCallback(async () => {
    if (!activeOrgId) return;
    setLoading(true);
    onError(null);
    try {
      const common = {
        fromDate: fromDate || undefined,
        toDate: toDate || undefined,
        employeeId: employeeId || undefined,
        categoryId: categoryId || undefined,
        status: status || undefined,
      };
      const [sumRes, catRes, empRes, deptRes, agingRes, recRes, regRes] = await Promise.all([
        hrApi.getExpenseReportSummary(activeOrgId, common),
        hrApi.getExpenseCategoryReport(activeOrgId, common),
        hrApi.getExpenseEmployeeReport(activeOrgId, common),
        hrApi.getExpenseDepartmentReport(activeOrgId, {
          fromDate: fromDate || undefined,
          toDate: toDate || undefined,
          categoryId: categoryId || undefined,
          status: status || undefined,
        }),
        hrApi.getExpenseAgingReport(activeOrgId, {
          employeeId: employeeId || undefined,
          categoryId: categoryId || undefined,
        }),
        hrApi.getExpenseAccountingReconciliation(activeOrgId, {
          fromDate: fromDate || undefined,
          toDate: toDate || undefined,
        }),
        hrApi.getExpenseClaimRegister(activeOrgId, {
          ...common,
          search: search.trim() || undefined,
          sortBy,
          sortDir,
          page,
          size: 20,
        }),
      ]);
      setSummary(sumRes);
      setCategoryRows(catRes);
      setEmployeeRows(empRes);
      setDepartmentRows(deptRes);
      setAging(agingRes);
      setReconciliation(recRes);
      setRegisterRows(regRes.content || []);
      setTotalPages(regRes.totalPages || 0);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('expenses.reports.loadFailed', 'Failed to load expense reports'));
    } finally {
      setLoading(false);
    }
  }, [activeOrgId, categoryId, employeeId, fromDate, hrApi, onError, page, search, sortBy, sortDir, status, t, toDate]);

  useEffect(() => {
    loadReports();
  }, [loadReports]);

  const handleExport = async (reportType: string, format: 'CSV' | 'XLSX' | 'PDF') => {
    if (!activeOrgId) return;
    try {
      const q = new URLSearchParams({ organizationId: activeOrgId, format });
      if (fromDate) q.set('fromDate', fromDate);
      if (toDate) q.set('toDate', toDate);
      if (employeeId) q.set('employeeId', employeeId);
      if (categoryId) q.set('categoryId', categoryId);
      if (status) q.set('status', status);
      if (search.trim()) q.set('search', search.trim());

      const blob = await hrApi.downloadPayrollExport(
        activeOrgId,
        `/api/hr/expenses/reports/export/${reportType}?${q.toString()}`
      );
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `expense-${reportType.toLowerCase()}.${format.toLowerCase()}`;
      document.body.appendChild(a);
      a.click();
      document.body.removeChild(a);
      URL.revokeObjectURL(url);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('expenses.reports.exportFailed', 'Export failed'));
    }
  };

  const renderExportButtons = (reportType: string) => (
    <div style={{ display: 'flex', gap: '6px' }}>
      {(['CSV', 'XLSX', 'PDF'] as const).map((fmt) => (
        <button
          key={fmt}
          type="button"
          className="btn-secondary btn-sm"
          onClick={() => handleExport(reportType, fmt)}
        >
          {fmt}
        </button>
      ))}
    </div>
  );

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
      {/* Filters & Export Toolbar */}
      <div className="content-card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '10px', marginBottom: '12px' }}>
          <h2 style={{ margin: 0 }}>{t('expenses.reports.title', 'Expense Reports & Reconciliation')}</h2>
          {renderExportButtons('SUMMARY')}
        </div>
        <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap' }}>
          <input type="date" aria-label="Report From Date" value={fromDate} onChange={(e) => { setFromDate(e.target.value); setPage(0); }} />
          <input type="date" aria-label="Report To Date" value={toDate} onChange={(e) => { setToDate(e.target.value); setPage(0); }} />
          <select aria-label="Report Employee Filter" value={employeeId} onChange={(e) => { setEmployeeId(e.target.value); setPage(0); }}>
            <option value="">{t('allEmployees', 'All Employees')}</option>
            {employees.map((e) => (
              <option key={e.id} value={e.id}>{e.employeeCode} - {e.fullName}</option>
            ))}
          </select>
          <select aria-label="Report Category Filter" value={categoryId} onChange={(e) => { setCategoryId(e.target.value); setPage(0); }}>
            <option value="">{t('expenses.reports.allCategories', 'All Categories')}</option>
            {categories.map((c) => (
              <option key={c.id} value={c.id}>{c.code} - {c.name}</option>
            ))}
          </select>
          <select aria-label="Report Status Filter" value={status} onChange={(e) => { setStatus(e.target.value as '' | ExpenseClaimStatus); setPage(0); }}>
            <option value="">{t('allStatuses', 'All Statuses')}</option>
            {(['DRAFT', 'SUBMITTED', 'APPROVED', 'REJECTED', 'CANCELLED', 'ACCRUED', 'PARTIALLY_PAID', 'PAID'] as const).map((s) => (
              <option key={s} value={s}>{s}</option>
            ))}
          </select>
          <input
            type="text"
            aria-label="Report Search"
            placeholder={t('search', 'Search claim # or employee...')}
            value={search}
            onChange={(e) => { setSearch(e.target.value); setPage(0); }}
          />
        </div>
      </div>

      {loading && <p style={{ color: '#64748b' }}>{t('loading', 'Loading...')}</p>}

      {/* Summary Cards */}
      {summary && (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(170px, 1fr))', gap: '12px' }}>
          <div className="content-card">
            <div style={{ fontSize: '12px', color: '#64748b' }}>{t('expenses.reports.submitted', 'Submitted')}</div>
            <div style={{ fontSize: '20px', fontWeight: 700 }}>{formatInr(summary.totalSubmittedAmount)}</div>
            <div style={{ fontSize: '12px', color: '#475569' }}>{summary.totalClaimsSubmitted} claims</div>
          </div>
          <div className="content-card">
            <div style={{ fontSize: '12px', color: '#64748b' }}>{t('expenses.reports.approved', 'Approved')}</div>
            <div style={{ fontSize: '20px', fontWeight: 700 }}>{formatInr(summary.totalApprovedAmount)}</div>
            <div style={{ fontSize: '12px', color: '#475569' }}>{summary.totalClaimsApproved} claims · {summary.totalClaimsRejected} rejected</div>
          </div>
          <div className="content-card">
            <div style={{ fontSize: '12px', color: '#64748b' }}>{t('expenses.reports.accrued', 'Accrued')}</div>
            <div style={{ fontSize: '20px', fontWeight: 700 }}>{formatInr(summary.totalAccruedAmount)}</div>
            <div style={{ fontSize: '12px', color: '#475569' }}>{summary.totalClaimsAccrued} accrued</div>
          </div>
          <div className="content-card">
            <div style={{ fontSize: '12px', color: '#64748b' }}>{t('expenses.reports.reimbursed', 'Reimbursed')}</div>
            <div style={{ fontSize: '20px', fontWeight: 700 }}>{formatInr(summary.totalPaidAmount)}</div>
            <div style={{ fontSize: '12px', color: '#475569' }}>{summary.totalClaimsPaid} paid · {summary.totalClaimsPartiallyPaid} partial</div>
          </div>
          <div className="content-card" style={{ borderLeft: '4px solid #FF6600' }}>
            <div style={{ fontSize: '12px', color: '#64748b' }}>{t('expenses.reports.outstanding', 'Outstanding Payable')}</div>
            <div style={{ fontSize: '20px', fontWeight: 700, color: '#FF6600' }}>{formatInr(summary.totalOutstandingPayable)}</div>
            <div style={{ fontSize: '12px', color: '#475569' }}>
              {summary.totalReversedAccrualsCount} rev. accruals · {summary.totalReversedPaymentsCount} rev. payments
            </div>
          </div>
        </div>
      )}

      {/* Accounting Reconciliation */}
      {reconciliation && (
        <div className="content-card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '10px', flexWrap: 'wrap', gap: '8px' }}>
            <h3 style={{ margin: 0 }}>{t('expenses.reports.reconciliationTitle', 'Accounting Reconciliation')}</h3>
            {renderExportButtons('RECONCILIATION')}
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '10px', marginBottom: '12px' }}>
            <div><strong>Awaiting Accrual:</strong> {reconciliation.approvedAwaitingAccrualCount} ({formatInr(reconciliation.approvedAwaitingAccrualAmount)})</div>
            <div><strong>Posted Accruals:</strong> {reconciliation.postedAccrualsCount} ({formatInr(reconciliation.postedAccrualsAmount)})</div>
            <div><strong>Reversed Accruals:</strong> {reconciliation.reversedAccrualsCount} ({formatInr(reconciliation.reversedAccrualsAmount)})</div>
            <div><strong>Posted Payments:</strong> {reconciliation.postedAllocationsCount} ({formatInr(reconciliation.postedAllocationsAmount)})</div>
            <div><strong>Reversed Payments:</strong> {reconciliation.reversedAllocationsCount} ({formatInr(reconciliation.reversedAllocationsAmount)})</div>
            <div><strong>Net Outstanding:</strong> <span style={{ color: '#FF6600', fontWeight: 700 }}>{formatInr(reconciliation.outstandingPayable)}</span></div>
          </div>
          {reconciliation.mismatches.length === 0 ? (
            <p style={{ color: '#15803d', margin: 0 }}>{t('expenses.reports.noMismatches', 'No accounting or voucher mismatches detected.')}</p>
          ) : (
            <table className="data-table">
              <thead>
                <tr><th>Claim #</th><th>Issue Type</th><th>Claim Status</th><th>Accrual</th><th>Description</th></tr>
              </thead>
              <tbody>
                {reconciliation.mismatches.map((m, i) => (
                  <tr key={`${m.claimId}-${i}`}>
                    <td>{m.claimNumber}</td>
                    <td style={{ color: '#b91c1c', fontWeight: 600 }}>{m.issueType}</td>
                    <td>{m.claimStatus}</td>
                    <td>{m.accountingStatus || 'NONE'}</td>
                    <td>{m.issueDescription}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {/* Reimbursement Aging */}
      {aging && (
        <div className="content-card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '10px', flexWrap: 'wrap', gap: '8px' }}>
            <h3 style={{ margin: 0 }}>{t('expenses.reports.agingTitle', 'Reimbursement Aging')} ({aging.asOfDate})</h3>
            {renderExportButtons('AGING')}
          </div>
          <table className="data-table">
            <thead>
              <tr><th>Bucket</th><th>Claims</th><th>Outstanding Payable</th></tr>
            </thead>
            <tbody>
              {aging.buckets.map((b) => (
                <tr key={b.bucketLabel}>
                  <td>{b.bucketLabel}</td>
                  <td>{b.claimCount}</td>
                  <td><strong>{formatInr(b.outstandingAmount)}</strong></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {/* Category, Employee, Department Breakdowns */}
      <div className="content-card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '8px' }}>
          <h3 style={{ margin: 0 }}>{t('expenses.reports.categoryTitle', 'Category-Wise Breakdown')}</h3>
          {renderExportButtons('CATEGORY')}
        </div>
        {categoryRows.length === 0 ? (
          <p style={{ color: '#64748b' }}>{t('expenses.claims.empty', 'No expense claims found.')}</p>
        ) : (
          <table className="data-table">
            <thead>
              <tr><th>Category</th><th>Claims</th><th>Submitted</th><th>Approved</th><th>Accrued</th><th>Paid</th><th>Outstanding</th></tr>
            </thead>
            <tbody>
              {categoryRows.map((r) => (
                <tr key={r.groupCode}>
                  <td>{r.groupCode} · {r.groupName}</td>
                  <td>{r.claimCount}</td>
                  <td>{formatInr(r.submittedAmount)}</td>
                  <td>{formatInr(r.approvedAmount)}</td>
                  <td>{formatInr(r.accruedAmount)}</td>
                  <td>{formatInr(r.paidAmount)}</td>
                  <td><strong>{formatInr(r.outstandingAmount)}</strong></td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      <div className="content-card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '8px' }}>
          <h3 style={{ margin: 0 }}>{t('expenses.reports.employeeTitle', 'Employee-Wise Breakdown')}</h3>
          {renderExportButtons('EMPLOYEE')}
        </div>
        {employeeRows.length === 0 ? (
          <p style={{ color: '#64748b' }}>{t('expenses.claims.empty', 'No expense claims found.')}</p>
        ) : (
          <table className="data-table">
            <thead>
              <tr><th>Employee</th><th>Department</th><th>Claims</th><th>Approved</th><th>Accrued</th><th>Reimbursed</th><th>Outstanding</th></tr>
            </thead>
            <tbody>
              {employeeRows.map((r) => (
                <tr key={r.groupCode}>
                  <td>{r.groupCode} · {r.groupName}</td>
                  <td>{r.secondaryLabel}</td>
                  <td>{r.claimCount}</td>
                  <td>{formatInr(r.approvedAmount)}</td>
                  <td>{formatInr(r.accruedAmount)}</td>
                  <td>{formatInr(r.paidAmount)}</td>
                  <td><strong>{formatInr(r.outstandingAmount)}</strong></td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      <div className="content-card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '8px' }}>
          <h3 style={{ margin: 0 }}>{t('expenses.reports.departmentTitle', 'Department-Wise Breakdown')}</h3>
          {renderExportButtons('DEPARTMENT')}
        </div>
        {departmentRows.length === 0 ? (
          <p style={{ color: '#64748b' }}>{t('expenses.claims.empty', 'No expense claims found.')}</p>
        ) : (
          <table className="data-table">
            <thead>
              <tr><th>Department</th><th>Employees</th><th>Claims</th><th>Approved</th><th>Accrued</th><th>Reimbursed</th><th>Outstanding</th></tr>
            </thead>
            <tbody>
              {departmentRows.map((r) => (
                <tr key={r.groupCode}>
                  <td>{r.groupName}</td>
                  <td>{r.employeeCount}</td>
                  <td>{r.claimCount}</td>
                  <td>{formatInr(r.approvedAmount)}</td>
                  <td>{formatInr(r.accruedAmount)}</td>
                  <td>{formatInr(r.paidAmount)}</td>
                  <td><strong>{formatInr(r.outstandingAmount)}</strong></td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      {/* Paginated Claim Register */}
      <div className="content-card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '8px', flexWrap: 'wrap', gap: '8px' }}>
          <h3 style={{ margin: 0 }}>{t('expenses.reports.registerTitle', 'Expense Claim Register Report')}</h3>
          <div style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
            <select aria-label="Register Sort By" value={sortBy} onChange={(e) => setSortBy(e.target.value)}>
              <option value="claimDate">Sort: Date</option>
              <option value="totalAmount">Sort: Amount</option>
              <option value="claimNumber">Sort: Claim #</option>
              <option value="status">Sort: Status</option>
            </select>
            <select aria-label="Register Sort Dir" value={sortDir} onChange={(e) => setSortDir(e.target.value as 'ASC' | 'DESC')}>
              <option value="DESC">DESC</option>
              <option value="ASC">ASC</option>
            </select>
            {renderExportButtons('CLAIM_REGISTER')}
          </div>
        </div>
        {registerRows.length === 0 ? (
          <p style={{ color: '#64748b' }}>{t('expenses.claims.empty', 'No expense claims found.')}</p>
        ) : (
          <table className="data-table">
            <thead>
              <tr><th>Claim #</th><th>Employee</th><th>Dept</th><th>Date</th><th>Total</th><th>Status</th><th>Accrual</th><th>Paid</th><th>Outstanding</th></tr>
            </thead>
            <tbody>
              {registerRows.map((r) => (
                <tr key={r.claimId}>
                  <td>{r.claimNumber}</td>
                  <td>{r.employeeCode} · {r.employeeName}</td>
                  <td>{r.departmentName}</td>
                  <td>{r.claimDate}</td>
                  <td>{formatInr(r.totalAmount)}</td>
                  <td>{r.status}</td>
                  <td>{r.accountingStatus || 'NONE'}</td>
                  <td>{formatInr(r.paidAmount)}</td>
                  <td><strong>{formatInr(r.outstandingAmount)}</strong></td>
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
      </div>
    </div>
  );
};

export default ExpenseReportsView;
