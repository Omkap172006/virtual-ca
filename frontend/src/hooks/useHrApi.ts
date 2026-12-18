import { useCallback, useMemo } from 'react';
import { useApi } from './useApi';
import {
  CoaAccountOption,
  DepartmentRequest,
  DepartmentResponse,
  DesignationRequest,
  DesignationResponse,
  EmployeeRequest,
  EmployeeResponse,
  EmployeeSalaryAssignmentEndRequest,
  EmployeeSalaryAssignmentRequest,
  EmployeeSalaryAssignmentResponse,
  EmployeeSensitiveDetailsResponse,
  EmployeeJoiningExitRow,
  EmployeeSalaryStatementResponse,
  EmployeeStatusRequest,
  EmployeeTaxDeclarationRequest,
  EmployeeTaxDeclarationResponse,
  EmployeeTaxRegimeSelectionRequest,
  EmployeeTaxRegimeSelectionResponse,
  EmploymentStatus,
  ExpenseAccountingRecordResponse,
  ExpenseAccountingReconciliationResponse,
  ExpenseAccrualRequest,
  ExpenseAgingReportResponse,
  ExpenseCategoryRequest,
  ExpenseCategoryResponse,
  ExpenseClaimRequest,
  ExpenseClaimResponse,
  ExpenseClaimStatus,
  ExpenseDecisionRequest,
  ExpenseGroupReportRow,
  ExpenseReconciliationSummaryResponse,
  ExpenseReimbursementAllocationResponse,
  ExpenseReimbursementRequest,
  ExpenseSummaryReportResponse,
  LeaveApplicationRequest,
  LeaveApplicationResponse,
  LeaveApplicationStatus,
  LeaveBalanceResponse,
  LeavePolicyRequest,
  LeavePolicyResponse,
  LeaveTypeRequest,
  LeaveTypeResponse,
  PaginatedEmployees,
  PaginatedExpenseClaimRegister,
  PaginatedLeaveApplications,
  PaginatedExpenseClaims,
  PaginatedPayrollRegister,
  PayrollAccountingRecordResponse,
  PayrollAccrualPostRequest,
  PayrollAuditActivityRow,
  PayrollComponentSummaryRow,
  PayrollDisbursementRequest,
  PayrollEmployeePayableResponse,
  PayrollGroupSummaryRow,
  PayrollPaymentAllocationResponse,
  PayrollPeriodRequest,
  PayrollPeriodResponse,
  PayrollReasonRequest,
  PayrollReconciliationResponse,
  PayrollReportSummaryResponse,
  PayrollRunCreateRequest,
  PayrollRunItemResponse,
  PayrollRunResponse,
  PayrollTaxConfigRequest,
  PayrollTaxConfigResponse,
  PayrollTdsCalculationResponse,
  PayrollTdsEstimateRequest,
  PayrollTdsReportRow,
  SalaryComponentRequest,
  SalaryComponentResponse,
  SalaryStructureRequest,
  SalaryStructureResponse,
} from '../types/hr';

export const useHrApi = () => {
  const { request } = useApi();

  const listDepartments = useCallback(
    async (orgId: string, activeOnly?: boolean): Promise<DepartmentResponse[]> => {
      const q = new URLSearchParams({ organizationId: orgId });
      if (activeOnly !== undefined) q.set('activeOnly', String(activeOnly));
      const res = await request('GET', `/api/hr/departments?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const createDepartment = useCallback(
    async (orgId: string, payload: DepartmentRequest): Promise<DepartmentResponse> =>
      request('POST', `/api/hr/departments?organizationId=${orgId}`, payload),
    [request]
  );

  const updateDepartment = useCallback(
    async (orgId: string, id: string, payload: DepartmentRequest): Promise<DepartmentResponse> =>
      request('PUT', `/api/hr/departments/${id}?organizationId=${orgId}`, payload),
    [request]
  );

  const deleteDepartment = useCallback(
    async (orgId: string, id: string): Promise<void> => {
      await request('DELETE', `/api/hr/departments/${id}?organizationId=${orgId}`);
    },
    [request]
  );

  const listDesignations = useCallback(
    async (orgId: string, activeOnly?: boolean): Promise<DesignationResponse[]> => {
      const q = new URLSearchParams({ organizationId: orgId });
      if (activeOnly !== undefined) q.set('activeOnly', String(activeOnly));
      const res = await request('GET', `/api/hr/designations?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const createDesignation = useCallback(
    async (orgId: string, payload: DesignationRequest): Promise<DesignationResponse> =>
      request('POST', `/api/hr/designations?organizationId=${orgId}`, payload),
    [request]
  );

  const updateDesignation = useCallback(
    async (orgId: string, id: string, payload: DesignationRequest): Promise<DesignationResponse> =>
      request('PUT', `/api/hr/designations/${id}?organizationId=${orgId}`, payload),
    [request]
  );

  const deleteDesignation = useCallback(
    async (orgId: string, id: string): Promise<void> => {
      await request('DELETE', `/api/hr/designations/${id}?organizationId=${orgId}`);
    },
    [request]
  );

  const searchEmployees = useCallback(
    async (
      orgId: string,
      params: {
        status?: '' | EmploymentStatus;
        departmentId?: string;
        designationId?: string;
        search?: string;
        page?: number;
        size?: number;
      }
    ): Promise<PaginatedEmployees> => {
      const q = new URLSearchParams({
        organizationId: orgId,
        page: String(params.page ?? 0),
        size: String(params.size ?? 20),
      });
      if (params.status) q.set('status', params.status);
      if (params.departmentId) q.set('departmentId', params.departmentId);
      if (params.designationId) q.set('designationId', params.designationId);
      if (params.search && params.search.trim()) q.set('search', params.search.trim());
      return request('GET', `/api/hr/employees?${q.toString()}`);
    },
    [request]
  );

  const getEmployee = useCallback(
    async (orgId: string, id: string): Promise<EmployeeResponse> =>
      request('GET', `/api/hr/employees/${id}?organizationId=${orgId}`),
    [request]
  );

  const createEmployee = useCallback(
    async (orgId: string, payload: EmployeeRequest): Promise<EmployeeResponse> =>
      request('POST', `/api/hr/employees?organizationId=${orgId}`, payload),
    [request]
  );

  const updateEmployee = useCallback(
    async (orgId: string, id: string, payload: EmployeeRequest): Promise<EmployeeResponse> =>
      request('PUT', `/api/hr/employees/${id}?organizationId=${orgId}`, payload),
    [request]
  );

  const updateEmployeeStatus = useCallback(
    async (orgId: string, id: string, payload: EmployeeStatusRequest): Promise<EmployeeResponse> =>
      request('PATCH', `/api/hr/employees/${id}/status?organizationId=${orgId}`, payload),
    [request]
  );

  const revealSensitiveDetails = useCallback(
    async (orgId: string, id: string): Promise<EmployeeSensitiveDetailsResponse> =>
      request('GET', `/api/hr/employees/${id}/sensitive-details?organizationId=${orgId}`),
    [request]
  );

  const listSalaryComponents = useCallback(
    async (orgId: string, activeOnly?: boolean): Promise<SalaryComponentResponse[]> => {
      const q = new URLSearchParams({ organizationId: orgId });
      if (activeOnly !== undefined) q.set('activeOnly', String(activeOnly));
      const res = await request('GET', `/api/hr/salary-components?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const createSalaryComponent = useCallback(
    async (orgId: string, payload: SalaryComponentRequest): Promise<SalaryComponentResponse> =>
      request('POST', `/api/hr/salary-components?organizationId=${orgId}`, payload),
    [request]
  );

  const updateSalaryComponent = useCallback(
    async (orgId: string, id: string, payload: SalaryComponentRequest): Promise<SalaryComponentResponse> =>
      request('PUT', `/api/hr/salary-components/${id}?organizationId=${orgId}`, payload),
    [request]
  );

  const setSalaryComponentActive = useCallback(
    async (orgId: string, id: string, active: boolean): Promise<SalaryComponentResponse> =>
      request('PATCH', `/api/hr/salary-components/${id}/active?organizationId=${orgId}&active=${active}`),
    [request]
  );

  const listSalaryStructures = useCallback(
    async (orgId: string, activeOnly?: boolean): Promise<SalaryStructureResponse[]> => {
      const q = new URLSearchParams({ organizationId: orgId });
      if (activeOnly !== undefined) q.set('activeOnly', String(activeOnly));
      const res = await request('GET', `/api/hr/salary-structures?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const createSalaryStructure = useCallback(
    async (orgId: string, payload: SalaryStructureRequest): Promise<SalaryStructureResponse> =>
      request('POST', `/api/hr/salary-structures?organizationId=${orgId}`, payload),
    [request]
  );

  const updateSalaryStructure = useCallback(
    async (orgId: string, id: string, payload: SalaryStructureRequest): Promise<SalaryStructureResponse> =>
      request('PUT', `/api/hr/salary-structures/${id}?organizationId=${orgId}`, payload),
    [request]
  );

  const setSalaryStructureActive = useCallback(
    async (orgId: string, id: string, active: boolean): Promise<SalaryStructureResponse> =>
      request('PATCH', `/api/hr/salary-structures/${id}/active?organizationId=${orgId}&active=${active}`),
    [request]
  );

  const listEmployeeSalaryAssignments = useCallback(
    async (orgId: string, employeeId: string): Promise<EmployeeSalaryAssignmentResponse[]> => {
      const res = await request(
        'GET',
        `/api/hr/employees/${employeeId}/salary-assignments?organizationId=${orgId}`
      );
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const createEmployeeSalaryAssignment = useCallback(
    async (
      orgId: string,
      employeeId: string,
      payload: EmployeeSalaryAssignmentRequest
    ): Promise<EmployeeSalaryAssignmentResponse> =>
      request('POST', `/api/hr/employees/${employeeId}/salary-assignments?organizationId=${orgId}`, payload),
    [request]
  );

  const endEmployeeSalaryAssignment = useCallback(
    async (
      orgId: string,
      employeeId: string,
      assignmentId: string,
      payload: EmployeeSalaryAssignmentEndRequest
    ): Promise<EmployeeSalaryAssignmentResponse> =>
      request(
        'POST',
        `/api/hr/employees/${employeeId}/salary-assignments/${assignmentId}/end?organizationId=${orgId}`,
        payload
      ),
    [request]
  );

  const cancelEmployeeSalaryAssignment = useCallback(
    async (orgId: string, employeeId: string, assignmentId: string): Promise<EmployeeSalaryAssignmentResponse> =>
      request(
        'POST',
        `/api/hr/employees/${employeeId}/salary-assignments/${assignmentId}/cancel?organizationId=${orgId}`
      ),
    [request]
  );

  const listCoaAccounts = useCallback(
    async (orgId: string): Promise<CoaAccountOption[]> => {
      const res = await request('GET', `/api/accounting/accounts?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const listPayrollPeriods = useCallback(
    async (orgId: string): Promise<PayrollPeriodResponse[]> => {
      const res = await request('GET', `/api/hr/payroll/periods?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const createPayrollPeriod = useCallback(
    async (orgId: string, payload: PayrollPeriodRequest): Promise<PayrollPeriodResponse> =>
      request('POST', `/api/hr/payroll/periods?organizationId=${orgId}`, payload),
    [request]
  );

  const closePayrollPeriod = useCallback(
    async (orgId: string, periodId: string): Promise<PayrollPeriodResponse> =>
      request('POST', `/api/hr/payroll/periods/${periodId}/close?organizationId=${orgId}`),
    [request]
  );

  const listPayrollRuns = useCallback(
    async (orgId: string): Promise<PayrollRunResponse[]> => {
      const res = await request('GET', `/api/hr/payroll/runs?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getPayrollRun = useCallback(
    async (orgId: string, runId: string): Promise<PayrollRunResponse> =>
      request('GET', `/api/hr/payroll/runs/${runId}?organizationId=${orgId}`),
    [request]
  );

  const createPayrollRun = useCallback(
    async (orgId: string, payload: PayrollRunCreateRequest): Promise<PayrollRunResponse> =>
      request('POST', `/api/hr/payroll/runs?organizationId=${orgId}`, payload),
    [request]
  );

  const calculatePayrollRun = useCallback(
    async (orgId: string, runId: string): Promise<PayrollRunResponse> =>
      request('POST', `/api/hr/payroll/runs/${runId}/calculate?organizationId=${orgId}`),
    [request]
  );

  const recalculatePayrollRun = useCallback(
    async (orgId: string, runId: string): Promise<PayrollRunResponse> =>
      request('POST', `/api/hr/payroll/runs/${runId}/recalculate?organizationId=${orgId}`),
    [request]
  );

  const listPayrollRunItems = useCallback(
    async (orgId: string, runId: string): Promise<PayrollRunItemResponse[]> => {
      const res = await request('GET', `/api/hr/payroll/runs/${runId}/items?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getPayrollRunItem = useCallback(
    async (orgId: string, runId: string, itemId: string): Promise<PayrollRunItemResponse> =>
      request('GET', `/api/hr/payroll/runs/${runId}/items/${itemId}?organizationId=${orgId}`),
    [request]
  );

  const submitPayrollRun = useCallback(
    async (orgId: string, runId: string): Promise<PayrollRunResponse> =>
      request('POST', `/api/hr/payroll/runs/${runId}/submit?organizationId=${orgId}`),
    [request]
  );

  const approvePayrollRun = useCallback(
    async (orgId: string, runId: string): Promise<PayrollRunResponse> =>
      request('POST', `/api/hr/payroll/runs/${runId}/approve?organizationId=${orgId}`),
    [request]
  );

  const rejectPayrollRun = useCallback(
    async (orgId: string, runId: string, payload: PayrollReasonRequest): Promise<PayrollRunResponse> =>
      request('POST', `/api/hr/payroll/runs/${runId}/reject?organizationId=${orgId}`, payload),
    [request]
  );

  const finalizePayrollRun = useCallback(
    async (orgId: string, runId: string): Promise<PayrollRunResponse> =>
      request('POST', `/api/hr/payroll/runs/${runId}/finalize?organizationId=${orgId}`),
    [request]
  );

  const cancelPayrollRun = useCallback(
    async (orgId: string, runId: string, payload: PayrollReasonRequest): Promise<PayrollRunResponse> =>
      request('POST', `/api/hr/payroll/runs/${runId}/cancel?organizationId=${orgId}`, payload),
    [request]
  );

  const postPayrollAccrual = useCallback(
    async (orgId: string, runId: string, payload: PayrollAccrualPostRequest): Promise<PayrollAccountingRecordResponse> =>
      request('POST', `/api/hr/payroll/accounting/runs/${runId}/accrual?organizationId=${orgId}`, payload),
    [request]
  );

  const getPayrollAccrualByRun = useCallback(
    async (orgId: string, runId: string): Promise<PayrollAccountingRecordResponse> =>
      request('GET', `/api/hr/payroll/accounting/runs/${runId}?organizationId=${orgId}`),
    [request]
  );

  const reversePayrollAccrual = useCallback(
    async (orgId: string, runId: string, payload: PayrollReasonRequest): Promise<PayrollAccountingRecordResponse> =>
      request('POST', `/api/hr/payroll/accounting/runs/${runId}/reverse?organizationId=${orgId}`, payload),
    [request]
  );

  const disbursePayrollSalary = useCallback(
    async (orgId: string, payload: PayrollDisbursementRequest): Promise<PayrollPaymentAllocationResponse> =>
      request('POST', `/api/hr/payroll/disbursements?organizationId=${orgId}`, payload),
    [request]
  );

  const reversePayrollDisbursement = useCallback(
    async (orgId: string, allocationId: string, payload: PayrollReasonRequest): Promise<PayrollPaymentAllocationResponse> =>
      request('POST', `/api/hr/payroll/disbursements/${allocationId}/reverse?organizationId=${orgId}`, payload),
    [request]
  );

  const getPayrollRunPayables = useCallback(
    async (orgId: string, runId: string): Promise<PayrollEmployeePayableResponse[]> => {
      const res = await request('GET', `/api/hr/payroll/disbursements/runs/${runId}/payables?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const listPayrollRunAllocations = useCallback(
    async (orgId: string, runId: string): Promise<PayrollPaymentAllocationResponse[]> => {
      const res = await request('GET', `/api/hr/payroll/disbursements/runs/${runId}?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getPayrollReconciliation = useCallback(
    async (orgId: string, runId: string): Promise<PayrollReconciliationResponse> =>
      request('GET', `/api/hr/payroll/reports/runs/${runId}/reconciliation?organizationId=${orgId}`),
    [request]
  );

  const listTaxConfigs = useCallback(
    async (orgId: string, financialYear?: string): Promise<PayrollTaxConfigResponse[]> => {
      const q = new URLSearchParams({ organizationId: orgId });
      if (financialYear) q.set('financialYear', financialYear);
      const res = await request('GET', `/api/hr/payroll/tax-configurations?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const createDraftTaxConfig = useCallback(
    async (orgId: string, payload: PayrollTaxConfigRequest): Promise<PayrollTaxConfigResponse> =>
      request('POST', `/api/hr/payroll/tax-configurations?organizationId=${orgId}`, payload),
    [request]
  );

  const publishTaxConfig = useCallback(
    async (orgId: string, configId: string): Promise<PayrollTaxConfigResponse> =>
      request('POST', `/api/hr/payroll/tax-configurations/${configId}/publish?organizationId=${orgId}`),
    [request]
  );

  const listRegimeSelections = useCallback(
    async (orgId: string, employeeId: string): Promise<EmployeeTaxRegimeSelectionResponse[]> => {
      const res = await request('GET', `/api/hr/payroll/tax-regime-selections/employees/${employeeId}?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const selectEmployeeRegime = useCallback(
    async (orgId: string, payload: EmployeeTaxRegimeSelectionRequest): Promise<EmployeeTaxRegimeSelectionResponse> =>
      request('POST', `/api/hr/payroll/tax-regime-selections?organizationId=${orgId}`, payload),
    [request]
  );

  const listTaxDeclarations = useCallback(
    async (orgId: string, financialYear: string, employeeId?: string): Promise<EmployeeTaxDeclarationResponse[]> => {
      const q = new URLSearchParams({ organizationId: orgId, financialYear });
      if (employeeId) q.set('employeeId', employeeId);
      const res = await request('GET', `/api/hr/payroll/tax-declarations?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const createTaxDeclaration = useCallback(
    async (orgId: string, payload: EmployeeTaxDeclarationRequest): Promise<EmployeeTaxDeclarationResponse> =>
      request('POST', `/api/hr/payroll/tax-declarations?organizationId=${orgId}`, payload),
    [request]
  );

  const submitTaxDeclaration = useCallback(
    async (orgId: string, declarationId: string): Promise<EmployeeTaxDeclarationResponse> =>
      request('POST', `/api/hr/payroll/tax-declarations/${declarationId}/submit?organizationId=${orgId}`),
    [request]
  );

  const approveTaxDeclaration = useCallback(
    async (orgId: string, declarationId: string, approvedAmount?: number): Promise<EmployeeTaxDeclarationResponse> =>
      request('POST', `/api/hr/payroll/tax-declarations/${declarationId}/approve?organizationId=${orgId}`,
        approvedAmount !== undefined ? { approvedAmount } : {}),
    [request]
  );

  const rejectTaxDeclaration = useCallback(
    async (orgId: string, declarationId: string, reason: string): Promise<EmployeeTaxDeclarationResponse> =>
      request('POST', `/api/hr/payroll/tax-declarations/${declarationId}/reject?organizationId=${orgId}`, { reason }),
    [request]
  );

  const estimateEmployeeTds = useCallback(
    async (orgId: string, payload: PayrollTdsEstimateRequest): Promise<PayrollTdsCalculationResponse> =>
      request('POST', `/api/hr/payroll/tax-calculations/estimate?organizationId=${orgId}`, payload),
    [request]
  );

  const listEmployeeTdsHistory = useCallback(
    async (orgId: string, employeeId: string, financialYear: string): Promise<PayrollTdsCalculationResponse[]> => {
      const q = new URLSearchParams({ organizationId: orgId, financialYear });
      const res = await request('GET', `/api/hr/payroll/tax-calculations/employees/${employeeId}?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  // Stage 13G Reports, Exports & Self-Service
  const getPayrollReportSummary = useCallback(
    async (orgId: string, financialYear?: string, fromDate?: string, toDate?: string): Promise<PayrollReportSummaryResponse> => {
      const q = new URLSearchParams({ organizationId: orgId });
      if (financialYear) q.set('financialYear', financialYear);
      if (fromDate) q.set('fromDate', fromDate);
      if (toDate) q.set('toDate', toDate);
      return request('GET', `/api/hr/payroll/reports/summary?${q.toString()}`);
    },
    [request]
  );

  const getPayrollRegister = useCallback(
    async (orgId: string, runId: string, page = 0, size = 20): Promise<PaginatedPayrollRegister> => {
      const q = new URLSearchParams({ organizationId: orgId, payrollRunId: runId, page: String(page), size: String(size) });
      return request('GET', `/api/hr/payroll/reports/register?${q.toString()}`);
    },
    [request]
  );

  const getPayrollDepartmentSummary = useCallback(
    async (orgId: string, runId: string): Promise<PayrollGroupSummaryRow[]> => {
      const res = await request('GET', `/api/hr/payroll/reports/departments?organizationId=${orgId}&payrollRunId=${runId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getPayrollComponentSummary = useCallback(
    async (orgId: string, runId: string): Promise<PayrollComponentSummaryRow[]> => {
      const res = await request('GET', `/api/hr/payroll/reports/components?organizationId=${orgId}&payrollRunId=${runId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getPayrollTdsReport = useCallback(
    async (orgId: string, financialYear: string, runId?: string): Promise<PayrollTdsReportRow[]> => {
      const q = new URLSearchParams({ organizationId: orgId, financialYear });
      if (runId) q.set('payrollRunId', runId);
      const res = await request('GET', `/api/hr/payroll/reports/tds?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getJoiningsExitsReport = useCallback(
    async (orgId: string, fromDate?: string, toDate?: string): Promise<EmployeeJoiningExitRow[]> => {
      const q = new URLSearchParams({ organizationId: orgId });
      if (fromDate) q.set('fromDate', fromDate);
      if (toDate) q.set('toDate', toDate);
      const res = await request('GET', `/api/hr/payroll/reports/joinings-exits?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getPayrollAuditActivity = useCallback(
    async (orgId: string): Promise<PayrollAuditActivityRow[]> => {
      const res = await request('GET', `/api/hr/payroll/reports/audit-activity?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getEmployeeSalaryStatement = useCallback(
    async (orgId: string, runId: string, employeeId: string): Promise<EmployeeSalaryStatementResponse> =>
      request('GET', `/api/hr/payroll/reports/statement?organizationId=${orgId}&payrollRunId=${runId}&employeeId=${employeeId}`),
    [request]
  );

  const downloadPayrollExport = useCallback(
    async (orgId: string, path: string): Promise<Blob> => {
      const token = sessionStorage.getItem('authToken') || localStorage.getItem('authToken') || '';
      const res = await fetch(path, {
        headers: {
          ...(token ? { Authorization: `Bearer ${token}` } : {}),
          'X-Org-Id': orgId,
        },
      });
      if (!res.ok) {
        throw new Error(`Export failed (${res.status})`);
      }
      return res.blob();
    },
    []
  );

  // Employee Self-Service
  const getMySelfServiceProfile = useCallback(
    async (orgId: string): Promise<EmployeeResponse> =>
      request('GET', `/api/hr/self-service/profile?organizationId=${orgId}`),
    [request]
  );

  const getMySelfServiceSalary = useCallback(
    async (orgId: string): Promise<EmployeeSalaryAssignmentResponse[]> => {
      const res = await request('GET', `/api/hr/self-service/salary-structure?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const listMySelfServicePayslips = useCallback(
    async (orgId: string): Promise<PayrollRunResponse[]> => {
      const res = await request('GET', `/api/hr/self-service/payslips?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getMySelfServiceStatement = useCallback(
    async (orgId: string, runId: string): Promise<EmployeeSalaryStatementResponse> =>
      request('GET', `/api/hr/self-service/payslips/${runId}/statement?organizationId=${orgId}`),
    [request]
  );

  const getMySelfServiceRegimes = useCallback(
    async (orgId: string): Promise<EmployeeTaxRegimeSelectionResponse[]> => {
      const res = await request('GET', `/api/hr/self-service/tax-regime?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const selectMySelfServiceRegime = useCallback(
    async (orgId: string, financialYear: string, regime: 'OLD_REGIME' | 'NEW_REGIME'): Promise<EmployeeTaxRegimeSelectionResponse> =>
      request('POST', `/api/hr/self-service/tax-regime?organizationId=${orgId}`, { financialYear, regime }),
    [request]
  );

  const listMySelfServiceDeclarations = useCallback(
    async (orgId: string, financialYear: string): Promise<EmployeeTaxDeclarationResponse[]> => {
      const res = await request('GET', `/api/hr/self-service/tax-declarations?organizationId=${orgId}&financialYear=${financialYear}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const createMySelfServiceDeclaration = useCallback(
    async (orgId: string, payload: Omit<EmployeeTaxDeclarationRequest, 'employeeId'>): Promise<EmployeeTaxDeclarationResponse> =>
      request('POST', `/api/hr/self-service/tax-declarations?organizationId=${orgId}`, payload),
    [request]
  );

  const submitMySelfServiceDeclaration = useCallback(
    async (orgId: string, declarationId: string): Promise<EmployeeTaxDeclarationResponse> =>
      request('POST', `/api/hr/self-service/tax-declarations/${declarationId}/submit?organizationId=${orgId}`),
    [request]
  );

  const listMySelfServiceTds = useCallback(
    async (orgId: string, financialYear: string): Promise<PayrollTdsCalculationResponse[]> => {
      const res = await request('GET', `/api/hr/self-service/tds-summary?organizationId=${orgId}&financialYear=${financialYear}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  // Stage 14B: Expense Categories, Claims & Self-Service
  const listExpenseCategories = useCallback(
    async (orgId: string, activeOnly?: boolean): Promise<ExpenseCategoryResponse[]> => {
      const q = new URLSearchParams({ organizationId: orgId });
      if (activeOnly !== undefined) q.set('activeOnly', String(activeOnly));
      const res = await request('GET', `/api/hr/expenses/categories?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const createExpenseCategory = useCallback(
    async (orgId: string, payload: ExpenseCategoryRequest): Promise<ExpenseCategoryResponse> =>
      request('POST', `/api/hr/expenses/categories?organizationId=${orgId}`, payload),
    [request]
  );

  const updateExpenseCategory = useCallback(
    async (orgId: string, categoryId: string, payload: ExpenseCategoryRequest): Promise<ExpenseCategoryResponse> =>
      request('PUT', `/api/hr/expenses/categories/${categoryId}?organizationId=${orgId}`, payload),
    [request]
  );

  const setExpenseCategoryActive = useCallback(
    async (orgId: string, categoryId: string, active: boolean): Promise<ExpenseCategoryResponse> =>
      request('POST', `/api/hr/expenses/categories/${categoryId}/${active ? 'activate' : 'deactivate'}?organizationId=${orgId}`),
    [request]
  );

  const deleteExpenseCategory = useCallback(
    async (orgId: string, categoryId: string): Promise<void> =>
      request('DELETE', `/api/hr/expenses/categories/${categoryId}?organizationId=${orgId}`),
    [request]
  );

  const searchExpenseClaims = useCallback(
    async (
      orgId: string,
      params?: { employeeId?: string; status?: ExpenseClaimStatus; fromDate?: string; toDate?: string; page?: number; size?: number }
    ): Promise<PaginatedExpenseClaims> => {
      const q = new URLSearchParams({ organizationId: orgId });
      if (params?.employeeId) q.set('employeeId', params.employeeId);
      if (params?.status) q.set('status', params.status);
      if (params?.fromDate) q.set('fromDate', params.fromDate);
      if (params?.toDate) q.set('toDate', params.toDate);
      if (params?.page !== undefined) q.set('page', String(params.page));
      if (params?.size !== undefined) q.set('size', String(params.size));
      return request('GET', `/api/hr/expenses/claims?${q.toString()}`);
    },
    [request]
  );

  const createExpenseClaim = useCallback(
    async (orgId: string, payload: ExpenseClaimRequest): Promise<ExpenseClaimResponse> =>
      request('POST', `/api/hr/expenses/claims?organizationId=${orgId}`, payload),
    [request]
  );

  const updateExpenseClaim = useCallback(
    async (orgId: string, claimId: string, payload: ExpenseClaimRequest): Promise<ExpenseClaimResponse> =>
      request('PUT', `/api/hr/expenses/claims/${claimId}?organizationId=${orgId}`, payload),
    [request]
  );

  const submitExpenseClaim = useCallback(
    async (orgId: string, claimId: string): Promise<ExpenseClaimResponse> =>
      request('POST', `/api/hr/expenses/claims/${claimId}/submit?organizationId=${orgId}`),
    [request]
  );

  const listMyActiveExpenseCategories = useCallback(
    async (orgId: string): Promise<ExpenseCategoryResponse[]> => {
      const res = await request('GET', `/api/hr/self-service/expenses/categories?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const listMyExpenseClaims = useCallback(
    async (orgId: string): Promise<ExpenseClaimResponse[]> => {
      const res = await request('GET', `/api/hr/self-service/expenses/claims?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const createMyExpenseClaim = useCallback(
    async (orgId: string, payload: Omit<ExpenseClaimRequest, 'employeeId'>): Promise<ExpenseClaimResponse> =>
      request('POST', `/api/hr/self-service/expenses/claims?organizationId=${orgId}`, payload),
    [request]
  );

  const updateMyExpenseClaim = useCallback(
    async (orgId: string, claimId: string, payload: Omit<ExpenseClaimRequest, 'employeeId'>): Promise<ExpenseClaimResponse> =>
      request('PUT', `/api/hr/self-service/expenses/claims/${claimId}?organizationId=${orgId}`, payload),
    [request]
  );

  const submitMyExpenseClaim = useCallback(
    async (orgId: string, claimId: string): Promise<ExpenseClaimResponse> =>
      request('POST', `/api/hr/self-service/expenses/claims/${claimId}/submit?organizationId=${orgId}`),
    [request]
  );

  const approveExpenseClaim = useCallback(
    async (orgId: string, claimId: string): Promise<ExpenseClaimResponse> =>
      request('POST', `/api/hr/expenses/claims/${claimId}/approve?organizationId=${orgId}`),
    [request]
  );

  const rejectExpenseClaim = useCallback(
    async (orgId: string, claimId: string, payload: ExpenseDecisionRequest): Promise<ExpenseClaimResponse> =>
      request('POST', `/api/hr/expenses/claims/${claimId}/reject?organizationId=${orgId}`, payload),
    [request]
  );

  const cancelExpenseClaim = useCallback(
    async (orgId: string, claimId: string, payload?: ExpenseDecisionRequest): Promise<ExpenseClaimResponse> =>
      request('POST', `/api/hr/expenses/claims/${claimId}/cancel?organizationId=${orgId}`, payload),
    [request]
  );

  const listExpenseAccruals = useCallback(
    async (orgId: string): Promise<ExpenseAccountingRecordResponse[]> => {
      const res = await request('GET', `/api/hr/expenses/accounting?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getExpenseAccrualByClaim = useCallback(
    async (orgId: string, claimId: string): Promise<ExpenseAccountingRecordResponse> =>
      request('GET', `/api/hr/expenses/accounting/claims/${claimId}?organizationId=${orgId}`),
    [request]
  );

  const accrueExpenseClaim = useCallback(
    async (orgId: string, claimId: string, payload: ExpenseAccrualRequest): Promise<ExpenseAccountingRecordResponse> =>
      request('POST', `/api/hr/expenses/accounting/claims/${claimId}/accrue?organizationId=${orgId}`, payload),
    [request]
  );

  const reverseExpenseAccrual = useCallback(
    async (orgId: string, claimId: string, payload: ExpenseDecisionRequest): Promise<ExpenseAccountingRecordResponse> =>
      request('POST', `/api/hr/expenses/accounting/claims/${claimId}/reverse?organizationId=${orgId}`, payload),
    [request]
  );

  const listExpenseReimbursements = useCallback(
    async (orgId: string): Promise<ExpenseReimbursementAllocationResponse[]> => {
      const res = await request('GET', `/api/hr/expenses/reimbursements?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const listExpenseReimbursementsForClaim = useCallback(
    async (orgId: string, claimId: string): Promise<ExpenseReimbursementAllocationResponse[]> => {
      const res = await request('GET', `/api/hr/expenses/reimbursements/claims/${claimId}?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getExpenseReconciliationSummary = useCallback(
    async (orgId: string, claimId: string): Promise<ExpenseReconciliationSummaryResponse> =>
      request('GET', `/api/hr/expenses/reimbursements/claims/${claimId}/summary?organizationId=${orgId}`),
    [request]
  );

  const createExpenseReimbursement = useCallback(
    async (orgId: string, payload: ExpenseReimbursementRequest): Promise<ExpenseReimbursementAllocationResponse> =>
      request('POST', `/api/hr/expenses/reimbursements?organizationId=${orgId}`, payload),
    [request]
  );

  const reverseExpensePaymentVoucher = useCallback(
    async (orgId: string, voucherId: string, reason: string): Promise<unknown> =>
      request('POST', `/api/accounting/vouchers/${voucherId}/reverse?organizationId=${orgId}`, { reason }),
    [request]
  );

  const getExpenseReportSummary = useCallback(
    async (orgId: string, params?: Record<string, string | undefined>): Promise<ExpenseSummaryReportResponse> => {
      const q = new URLSearchParams({ organizationId: orgId });
      Object.entries(params || {}).forEach(([k, v]) => { if (v) q.set(k, v); });
      return request('GET', `/api/hr/expenses/reports/summary?${q.toString()}`);
    },
    [request]
  );

  const getExpenseCategoryReport = useCallback(
    async (orgId: string, params?: Record<string, string | undefined>): Promise<ExpenseGroupReportRow[]> => {
      const q = new URLSearchParams({ organizationId: orgId });
      Object.entries(params || {}).forEach(([k, v]) => { if (v) q.set(k, v); });
      const res = await request('GET', `/api/hr/expenses/reports/categories?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getExpenseEmployeeReport = useCallback(
    async (orgId: string, params?: Record<string, string | undefined>): Promise<ExpenseGroupReportRow[]> => {
      const q = new URLSearchParams({ organizationId: orgId });
      Object.entries(params || {}).forEach(([k, v]) => { if (v) q.set(k, v); });
      const res = await request('GET', `/api/hr/expenses/reports/employees?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getExpenseDepartmentReport = useCallback(
    async (orgId: string, params?: Record<string, string | undefined>): Promise<ExpenseGroupReportRow[]> => {
      const q = new URLSearchParams({ organizationId: orgId });
      Object.entries(params || {}).forEach(([k, v]) => { if (v) q.set(k, v); });
      const res = await request('GET', `/api/hr/expenses/reports/departments?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getExpenseClaimRegister = useCallback(
    async (orgId: string, params?: Record<string, string | number | undefined>): Promise<PaginatedExpenseClaimRegister> => {
      const q = new URLSearchParams({ organizationId: orgId });
      Object.entries(params || {}).forEach(([k, v]) => { if (v !== undefined && v !== '') q.set(k, String(v)); });
      return request('GET', `/api/hr/expenses/reports/register?${q.toString()}`);
    },
    [request]
  );

  const getExpenseAgingReport = useCallback(
    async (orgId: string, params?: Record<string, string | undefined>): Promise<ExpenseAgingReportResponse> => {
      const q = new URLSearchParams({ organizationId: orgId });
      Object.entries(params || {}).forEach(([k, v]) => { if (v) q.set(k, v); });
      return request('GET', `/api/hr/expenses/reports/aging?${q.toString()}`);
    },
    [request]
  );

  const getExpenseAccountingReconciliation = useCallback(
    async (orgId: string, params?: Record<string, string | undefined>): Promise<ExpenseAccountingReconciliationResponse> => {
      const q = new URLSearchParams({ organizationId: orgId });
      Object.entries(params || {}).forEach(([k, v]) => { if (v) q.set(k, v); });
      return request('GET', `/api/hr/expenses/reports/reconciliation?${q.toString()}`);
    },
    [request]
  );

  // Stage 15B: Leave Management Foundation
  const listLeaveTypes = useCallback(
    async (orgId: string, activeOnly?: boolean): Promise<LeaveTypeResponse[]> => {
      const q = new URLSearchParams({ organizationId: orgId });
      if (activeOnly !== undefined) q.set('activeOnly', String(activeOnly));
      const res = await request('GET', `/api/hr/leave/types?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const createLeaveType = useCallback(
    async (orgId: string, payload: LeaveTypeRequest): Promise<LeaveTypeResponse> =>
      request('POST', `/api/hr/leave/types?organizationId=${orgId}`, payload),
    [request]
  );

  const setLeaveTypeActive = useCallback(
    async (orgId: string, id: string, active: boolean): Promise<LeaveTypeResponse> =>
      request('POST', `/api/hr/leave/types/${id}/${active ? 'activate' : 'deactivate'}?organizationId=${orgId}`),
    [request]
  );

  const listLeavePolicies = useCallback(
    async (orgId: string): Promise<LeavePolicyResponse[]> => {
      const res = await request('GET', `/api/hr/leave/policies?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const createLeavePolicy = useCallback(
    async (orgId: string, payload: LeavePolicyRequest): Promise<LeavePolicyResponse> =>
      request('POST', `/api/hr/leave/policies?organizationId=${orgId}`, payload),
    [request]
  );

  const listOrgLeaveBalances = useCallback(
    async (orgId: string, leaveYear: number): Promise<LeaveBalanceResponse[]> => {
      const res = await request('GET', `/api/hr/leave/balances?organizationId=${orgId}&leaveYear=${leaveYear}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const recordLeaveOpeningBalance = useCallback(
    async (orgId: string, payload: { employeeId: string; leaveTypeId: string; leaveYear: number; days: number; remarks?: string }): Promise<LeaveBalanceResponse> =>
      request('POST', `/api/hr/leave/balances/opening?organizationId=${orgId}`, payload),
    [request]
  );

  const adjustLeaveBalance = useCallback(
    async (orgId: string, payload: { employeeId: string; leaveTypeId: string; leaveYear: number; days: number; remarks: string }): Promise<LeaveBalanceResponse> =>
      request('POST', `/api/hr/leave/balances/adjust?organizationId=${orgId}`, payload),
    [request]
  );

  const searchLeaveApplications = useCallback(
    async (orgId: string, params?: { employeeId?: string; status?: LeaveApplicationStatus; page?: number; size?: number }): Promise<PaginatedLeaveApplications> => {
      const q = new URLSearchParams({ organizationId: orgId });
      if (params?.employeeId) q.set('employeeId', params.employeeId);
      if (params?.status) q.set('status', params.status);
      if (params?.page !== undefined) q.set('page', String(params.page));
      if (params?.size !== undefined) q.set('size', String(params.size));
      return request('GET', `/api/hr/leave/applications?${q.toString()}`);
    },
    [request]
  );

  const createLeaveApplication = useCallback(
    async (orgId: string, payload: LeaveApplicationRequest): Promise<LeaveApplicationResponse> =>
      request('POST', `/api/hr/leave/applications?organizationId=${orgId}`, payload),
    [request]
  );

  const submitLeaveApplication = useCallback(
    async (orgId: string, appId: string): Promise<LeaveApplicationResponse> =>
      request('POST', `/api/hr/leave/applications/${appId}/submit?organizationId=${orgId}`),
    [request]
  );

  const listMyLeaveTypes = useCallback(
    async (orgId: string): Promise<LeaveTypeResponse[]> => {
      const res = await request('GET', `/api/hr/self-service/leave/types?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const listMyLeaveBalances = useCallback(
    async (orgId: string, leaveYear: number): Promise<LeaveBalanceResponse[]> => {
      const res = await request('GET', `/api/hr/self-service/leave/balances?organizationId=${orgId}&leaveYear=${leaveYear}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const listMyLeaveApplications = useCallback(
    async (orgId: string): Promise<LeaveApplicationResponse[]> => {
      const res = await request('GET', `/api/hr/self-service/leave/applications?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const createMyLeaveApplication = useCallback(
    async (orgId: string, payload: Omit<LeaveApplicationRequest, 'employeeId'>): Promise<LeaveApplicationResponse> =>
      request('POST', `/api/hr/self-service/leave/applications?organizationId=${orgId}`, payload),
    [request]
  );

  const submitMyLeaveApplication = useCallback(
    async (orgId: string, appId: string): Promise<LeaveApplicationResponse> =>
      request('POST', `/api/hr/self-service/leave/applications/${appId}/submit?organizationId=${orgId}`),
    [request]
  );

  const approveLeaveApplication = useCallback(
    async (orgId: string, appId: string): Promise<LeaveApplicationResponse> =>
      request('POST', `/api/hr/leave/applications/${appId}/approve?organizationId=${orgId}`),
    [request]
  );

  const rejectLeaveApplication = useCallback(
    async (orgId: string, appId: string, reason: string): Promise<LeaveApplicationResponse> =>
      request('POST', `/api/hr/leave/applications/${appId}/reject?organizationId=${orgId}`, { reason }),
    [request]
  );

  const cancelLeaveApplication = useCallback(
    async (orgId: string, appId: string, reason?: string): Promise<LeaveApplicationResponse> =>
      request('POST', `/api/hr/leave/applications/${appId}/cancel?organizationId=${orgId}`, reason ? { reason } : undefined),
    [request]
  );

  const cancelMyLeaveApplication = useCallback(
    async (orgId: string, appId: string, reason?: string): Promise<LeaveApplicationResponse> =>
      request('POST', `/api/hr/self-service/leave/applications/${appId}/cancel?organizationId=${orgId}`, reason ? { reason } : undefined),
    [request]
  );

  const listHolidayCalendars = useCallback(
    async (orgId: string): Promise<Record<string, unknown>[]> => {
      const res = await request('GET', `/api/hr/leave/calendars?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const createHolidayCalendar = useCallback(
    async (orgId: string, payload: Record<string, unknown>): Promise<Record<string, unknown>> =>
      request('POST', `/api/hr/leave/calendars?organizationId=${orgId}`, payload),
    [request]
  );

  const addHolidayEntry = useCallback(
    async (orgId: string, calendarId: string, payload: Record<string, unknown>): Promise<Record<string, unknown>> =>
      request('POST', `/api/hr/leave/calendars/${calendarId}/entries?organizationId=${orgId}`, payload),
    [request]
  );

  const deleteHolidayEntry = useCallback(
    async (orgId: string, entryId: string): Promise<void> => {
      await request('DELETE', `/api/hr/leave/calendars/entries/${entryId}?organizationId=${orgId}`);
    },
    [request]
  );

  const getLeaveBalanceSummaryReport = useCallback(
    async (orgId: string, leaveYear: number): Promise<Record<string, unknown>[]> => {
      const res = await request('GET', `/api/hr/leave/reports/balances?organizationId=${orgId}&leaveYear=${leaveYear}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getLeaveDepartmentReport = useCallback(
    async (orgId: string): Promise<Record<string, unknown>[]> => {
      const res = await request('GET', `/api/hr/leave/reports/departments?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getLeaveEmployeeReport = useCallback(
    async (orgId: string): Promise<Record<string, unknown>[]> => {
      const res = await request('GET', `/api/hr/leave/reports/employees?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  // Stage 15D: Work Shifts & Attendance Foundation
  const listWorkShifts = useCallback(
    async (orgId: string, activeOnly?: boolean): Promise<Record<string, unknown>[]> => {
      const q = new URLSearchParams({ organizationId: orgId });
      if (activeOnly !== undefined) q.set('activeOnly', String(activeOnly));
      const res = await request('GET', `/api/hr/shifts?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const createWorkShift = useCallback(
    async (orgId: string, payload: Record<string, unknown>): Promise<Record<string, unknown>> =>
      request('POST', `/api/hr/shifts?organizationId=${orgId}`, payload),
    [request]
  );

  const updateWorkShift = useCallback(
    async (orgId: string, id: string, payload: Record<string, unknown>): Promise<Record<string, unknown>> =>
      request('PUT', `/api/hr/shifts/${id}?organizationId=${orgId}`, payload),
    [request]
  );

  const setWorkShiftActive = useCallback(
    async (orgId: string, id: string, active: boolean): Promise<Record<string, unknown>> =>
      request('POST', `/api/hr/shifts/${id}/${active ? 'activate' : 'deactivate'}?organizationId=${orgId}`),
    [request]
  );

  const listShiftAssignments = useCallback(
    async (orgId: string, employeeId?: string): Promise<Record<string, unknown>[]> => {
      const q = new URLSearchParams({ organizationId: orgId });
      if (employeeId) q.set('employeeId', employeeId);
      const res = await request('GET', `/api/hr/shifts/assignments?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const assignWorkShift = useCallback(
    async (orgId: string, payload: Record<string, unknown>): Promise<Record<string, unknown>> =>
      request('POST', `/api/hr/shifts/assignments?organizationId=${orgId}`, payload),
    [request]
  );

  const endShiftAssignment = useCallback(
    async (orgId: string, assignmentId: string, effectiveTo: string): Promise<Record<string, unknown>> =>
      request('POST', `/api/hr/shifts/assignments/${assignmentId}/end?organizationId=${orgId}&effectiveTo=${effectiveTo}`),
    [request]
  );

  const createAttendanceRecord = useCallback(
    async (orgId: string, payload: Record<string, unknown>): Promise<Record<string, unknown>> =>
      request('POST', `/api/hr/attendance?organizationId=${orgId}`, payload),
    [request]
  );

  const updateAttendanceRecord = useCallback(
    async (orgId: string, id: string, payload: Record<string, unknown>): Promise<Record<string, unknown>> =>
      request('PUT', `/api/hr/attendance/${id}?organizationId=${orgId}`, payload),
    [request]
  );

  const getDailyAttendance = useCallback(
    async (orgId: string, date: string, departmentId?: string): Promise<Record<string, unknown>[]> => {
      const q = new URLSearchParams({ organizationId: orgId, date });
      if (departmentId) q.set('departmentId', departmentId);
      const res = await request('GET', `/api/hr/attendance/daily?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getEmployeeAttendance = useCallback(
    async (orgId: string, employeeId: string, startDate: string, endDate: string): Promise<Record<string, unknown>[]> => {
      const q = new URLSearchParams({ organizationId: orgId, startDate, endDate });
      const res = await request('GET', `/api/hr/attendance/employee/${employeeId}?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getMonthlyAttendanceSummary = useCallback(
    async (orgId: string, year: number, month: number, employeeId?: string, departmentId?: string): Promise<Record<string, unknown>[]> => {
      const q = new URLSearchParams({ organizationId: orgId, year: String(year), month: String(month) });
      if (employeeId) q.set('employeeId', employeeId);
      if (departmentId) q.set('departmentId', departmentId);
      const res = await request('GET', `/api/hr/attendance/summary?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const syncAttendanceLeaveHolidays = useCallback(
    async (orgId: string, startDate: string, endDate: string, employeeId?: string): Promise<Record<string, unknown>> => {
      const q = new URLSearchParams({ organizationId: orgId, startDate, endDate });
      if (employeeId) q.set('employeeId', employeeId);
      return request('POST', `/api/hr/attendance/sync?${q.toString()}`);
    },
    [request]
  );

  const getMyAttendanceHistory = useCallback(
    async (orgId: string, startDate: string, endDate: string): Promise<Record<string, unknown>[]> => {
      const q = new URLSearchParams({ organizationId: orgId, startDate, endDate });
      const res = await request('GET', `/api/hr/self-service/attendance/history?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getMyAttendanceSummary = useCallback(
    async (orgId: string, year: number, month: number): Promise<Record<string, unknown>> =>
      request('GET', `/api/hr/self-service/attendance/summary?organizationId=${orgId}&year=${year}&month=${month}`),
    [request]
  );

  const getMyAssignedShift = useCallback(
    async (orgId: string, date?: string): Promise<Record<string, unknown> | null> => {
      const q = new URLSearchParams({ organizationId: orgId });
      if (date) q.set('date', date);
      try {
        return await request('GET', `/api/hr/self-service/attendance/shift?${q.toString()}`);
      } catch {
        return null;
      }
    },
    [request]
  );

  // Stage 15E: CSV Import, Corrections & Attendance Reports
  const previewAttendanceCsv = useCallback(
    async (orgId: string, fileName: string, csvContent: string): Promise<Record<string, unknown>> =>
      request('POST', `/api/hr/attendance/import/preview?organizationId=${orgId}`, { fileName, csvContent }),
    [request]
  );

  const commitAttendanceCsv = useCallback(
    async (orgId: string, fileName: string, csvContent: string): Promise<Record<string, unknown>> =>
      request('POST', `/api/hr/attendance/import/commit?organizationId=${orgId}`, { fileName, csvContent }),
    [request]
  );

  const listAttendanceImportBatches = useCallback(
    async (orgId: string): Promise<Record<string, unknown>[]> => {
      const res = await request('GET', `/api/hr/attendance/import/batches?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const listAttendanceImportBatchRows = useCallback(
    async (orgId: string, batchId: string, rowStatus?: string): Promise<Record<string, unknown>[]> => {
      const q = new URLSearchParams({ organizationId: orgId });
      if (rowStatus) q.set('rowStatus', rowStatus);
      const res = await request('GET', `/api/hr/attendance/import/batches/${batchId}/rows?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const correctAttendanceRecord = useCallback(
    async (orgId: string, recordId: string, payload: Record<string, unknown>): Promise<Record<string, unknown>> =>
      request('POST', `/api/hr/attendance/${recordId}/correct?organizationId=${orgId}`, payload),
    [request]
  );

  const listAttendanceCorrections = useCallback(
    async (orgId: string, startDate?: string, endDate?: string, employeeId?: string): Promise<Record<string, unknown>[]> => {
      const q = new URLSearchParams({ organizationId: orgId });
      if (startDate) q.set('startDate', startDate);
      if (endDate) q.set('endDate', endDate);
      if (employeeId) q.set('employeeId', employeeId);
      const res = await request('GET', `/api/hr/attendance/corrections?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const getAttendanceReport = useCallback(
    async (orgId: string, reportPath: 'departments' | 'absences' | 'late-early' | 'missing-punch', startDate: string, endDate: string, departmentId?: string): Promise<Record<string, unknown>[]> => {
      const q = new URLSearchParams({ organizationId: orgId, startDate, endDate });
      if (departmentId) q.set('departmentId', departmentId);
      const res = await request('GET', `/api/hr/attendance/reports/${reportPath}?${q.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  // Stage 15F: Payroll Attendance Policy & Snapshots
  const getPayrollAttendancePolicy = useCallback(
    async (orgId: string): Promise<Record<string, unknown>> =>
      request('GET', `/api/hr/payroll/attendance/policy?organizationId=${orgId}`),
    [request]
  );

  const savePayrollAttendancePolicy = useCallback(
    async (orgId: string, payload: Record<string, unknown>): Promise<Record<string, unknown>> =>
      request('PUT', `/api/hr/payroll/attendance/policy?organizationId=${orgId}`, payload),
    [request]
  );

  const listPayrollAttendanceSnapshots = useCallback(
    async (orgId: string, runId: string): Promise<Record<string, unknown>[]> => {
      const res = await request('GET', `/api/hr/payroll/attendance/runs/${runId}/snapshots?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const refreshPayrollAttendanceSnapshots = useCallback(
    async (orgId: string, runId: string): Promise<Record<string, unknown>[]> => {
      const res = await request('POST', `/api/hr/payroll/attendance/runs/${runId}/snapshots/refresh?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  return useMemo(
    () => ({
      listDepartments,
      createDepartment,
      updateDepartment,
      deleteDepartment,
      listDesignations,
      createDesignation,
      updateDesignation,
      deleteDesignation,
      searchEmployees,
      getEmployee,
      createEmployee,
      updateEmployee,
      updateEmployeeStatus,
      revealSensitiveDetails,
      listSalaryComponents,
      createSalaryComponent,
      updateSalaryComponent,
      setSalaryComponentActive,
      listSalaryStructures,
      createSalaryStructure,
      updateSalaryStructure,
      setSalaryStructureActive,
      listEmployeeSalaryAssignments,
      createEmployeeSalaryAssignment,
      endEmployeeSalaryAssignment,
      cancelEmployeeSalaryAssignment,
      listCoaAccounts,
      listPayrollPeriods,
      createPayrollPeriod,
      closePayrollPeriod,
      listPayrollRuns,
      getPayrollRun,
      createPayrollRun,
      calculatePayrollRun,
      recalculatePayrollRun,
      listPayrollRunItems,
      getPayrollRunItem,
      submitPayrollRun,
      approvePayrollRun,
      rejectPayrollRun,
      finalizePayrollRun,
      cancelPayrollRun,
      postPayrollAccrual,
      getPayrollAccrualByRun,
      reversePayrollAccrual,
      disbursePayrollSalary,
      reversePayrollDisbursement,
      getPayrollRunPayables,
      listPayrollRunAllocations,
      getPayrollReconciliation,
      listTaxConfigs,
      createDraftTaxConfig,
      publishTaxConfig,
      listRegimeSelections,
      selectEmployeeRegime,
      listTaxDeclarations,
      createTaxDeclaration,
      submitTaxDeclaration,
      approveTaxDeclaration,
      rejectTaxDeclaration,
      estimateEmployeeTds,
      listEmployeeTdsHistory,
      getPayrollReportSummary,
      getPayrollRegister,
      getPayrollDepartmentSummary,
      getPayrollComponentSummary,
      getPayrollTdsReport,
      getJoiningsExitsReport,
      getPayrollAuditActivity,
      getEmployeeSalaryStatement,
      downloadPayrollExport,
      getMySelfServiceProfile,
      getMySelfServiceSalary,
      listMySelfServicePayslips,
      getMySelfServiceStatement,
      getMySelfServiceRegimes,
      selectMySelfServiceRegime,
      listMySelfServiceDeclarations,
      createMySelfServiceDeclaration,
      submitMySelfServiceDeclaration,
      listMySelfServiceTds,
      listExpenseCategories,
      createExpenseCategory,
      updateExpenseCategory,
      setExpenseCategoryActive,
      deleteExpenseCategory,
      searchExpenseClaims,
      createExpenseClaim,
      updateExpenseClaim,
      submitExpenseClaim,
      listMyActiveExpenseCategories,
      listMyExpenseClaims,
      createMyExpenseClaim,
      updateMyExpenseClaim,
      submitMyExpenseClaim,
      approveExpenseClaim,
      rejectExpenseClaim,
      cancelExpenseClaim,
      listExpenseAccruals,
      getExpenseAccrualByClaim,
      accrueExpenseClaim,
      reverseExpenseAccrual,
      listExpenseReimbursements,
      listExpenseReimbursementsForClaim,
      getExpenseReconciliationSummary,
      createExpenseReimbursement,
      reverseExpensePaymentVoucher,
      getExpenseReportSummary,
      getExpenseCategoryReport,
      getExpenseEmployeeReport,
      getExpenseDepartmentReport,
      getExpenseClaimRegister,
      getExpenseAgingReport,
      getExpenseAccountingReconciliation,
      listLeaveTypes,
      createLeaveType,
      setLeaveTypeActive,
      listLeavePolicies,
      createLeavePolicy,
      listOrgLeaveBalances,
      recordLeaveOpeningBalance,
      adjustLeaveBalance,
      searchLeaveApplications,
      createLeaveApplication,
      submitLeaveApplication,
      listMyLeaveTypes,
      listMyLeaveBalances,
      listMyLeaveApplications,
      createMyLeaveApplication,
      submitMyLeaveApplication,
      approveLeaveApplication,
      rejectLeaveApplication,
      cancelLeaveApplication,
      cancelMyLeaveApplication,
      listHolidayCalendars,
      createHolidayCalendar,
      addHolidayEntry,
      deleteHolidayEntry,
      getLeaveBalanceSummaryReport,
      getLeaveDepartmentReport,
      getLeaveEmployeeReport,
      listWorkShifts,
      createWorkShift,
      updateWorkShift,
      setWorkShiftActive,
      listShiftAssignments,
      assignWorkShift,
      endShiftAssignment,
      createAttendanceRecord,
      updateAttendanceRecord,
      getDailyAttendance,
      getEmployeeAttendance,
      getMonthlyAttendanceSummary,
      syncAttendanceLeaveHolidays,
      getMyAttendanceHistory,
      getMyAttendanceSummary,
      getMyAssignedShift,
      previewAttendanceCsv,
      commitAttendanceCsv,
      listAttendanceImportBatches,
      listAttendanceImportBatchRows,
      correctAttendanceRecord,
      listAttendanceCorrections,
      getAttendanceReport,
      getPayrollAttendancePolicy,
      savePayrollAttendancePolicy,
      listPayrollAttendanceSnapshots,
      refreshPayrollAttendanceSnapshots,
    }),
    [
      listDepartments,
      createDepartment,
      updateDepartment,
      deleteDepartment,
      listDesignations,
      createDesignation,
      updateDesignation,
      deleteDesignation,
      searchEmployees,
      getEmployee,
      createEmployee,
      updateEmployee,
      updateEmployeeStatus,
      revealSensitiveDetails,
      listSalaryComponents,
      createSalaryComponent,
      updateSalaryComponent,
      setSalaryComponentActive,
      listSalaryStructures,
      createSalaryStructure,
      updateSalaryStructure,
      setSalaryStructureActive,
      listEmployeeSalaryAssignments,
      createEmployeeSalaryAssignment,
      endEmployeeSalaryAssignment,
      cancelEmployeeSalaryAssignment,
      listCoaAccounts,
      listPayrollPeriods,
      createPayrollPeriod,
      closePayrollPeriod,
      listPayrollRuns,
      getPayrollRun,
      createPayrollRun,
      calculatePayrollRun,
      recalculatePayrollRun,
      listPayrollRunItems,
      getPayrollRunItem,
      submitPayrollRun,
      approvePayrollRun,
      rejectPayrollRun,
      finalizePayrollRun,
      cancelPayrollRun,
      postPayrollAccrual,
      getPayrollAccrualByRun,
      reversePayrollAccrual,
      disbursePayrollSalary,
      reversePayrollDisbursement,
      getPayrollRunPayables,
      listPayrollRunAllocations,
      getPayrollReconciliation,
      listTaxConfigs,
      createDraftTaxConfig,
      publishTaxConfig,
      listRegimeSelections,
      selectEmployeeRegime,
      listTaxDeclarations,
      createTaxDeclaration,
      submitTaxDeclaration,
      approveTaxDeclaration,
      rejectTaxDeclaration,
      estimateEmployeeTds,
      listEmployeeTdsHistory,
      getPayrollReportSummary,
      getPayrollRegister,
      getPayrollDepartmentSummary,
      getPayrollComponentSummary,
      getPayrollTdsReport,
      getJoiningsExitsReport,
      getPayrollAuditActivity,
      getEmployeeSalaryStatement,
      downloadPayrollExport,
      getMySelfServiceProfile,
      getMySelfServiceSalary,
      listMySelfServicePayslips,
      getMySelfServiceStatement,
      getMySelfServiceRegimes,
      selectMySelfServiceRegime,
      listMySelfServiceDeclarations,
      createMySelfServiceDeclaration,
      submitMySelfServiceDeclaration,
      listMySelfServiceTds,
      listExpenseCategories,
      createExpenseCategory,
      updateExpenseCategory,
      setExpenseCategoryActive,
      deleteExpenseCategory,
      searchExpenseClaims,
      createExpenseClaim,
      updateExpenseClaim,
      submitExpenseClaim,
      listMyActiveExpenseCategories,
      listMyExpenseClaims,
      createMyExpenseClaim,
      updateMyExpenseClaim,
      submitMyExpenseClaim,
      approveExpenseClaim,
      rejectExpenseClaim,
      cancelExpenseClaim,
      listExpenseAccruals,
      getExpenseAccrualByClaim,
      accrueExpenseClaim,
      reverseExpenseAccrual,
      listExpenseReimbursements,
      listExpenseReimbursementsForClaim,
      getExpenseReconciliationSummary,
      createExpenseReimbursement,
      reverseExpensePaymentVoucher,
      getExpenseReportSummary,
      getExpenseCategoryReport,
      getExpenseEmployeeReport,
      getExpenseDepartmentReport,
      getExpenseClaimRegister,
      getExpenseAgingReport,
      getExpenseAccountingReconciliation,
      listLeaveTypes,
      createLeaveType,
      setLeaveTypeActive,
      listLeavePolicies,
      createLeavePolicy,
      listOrgLeaveBalances,
      recordLeaveOpeningBalance,
      adjustLeaveBalance,
      searchLeaveApplications,
      createLeaveApplication,
      submitLeaveApplication,
      listMyLeaveTypes,
      listMyLeaveBalances,
      listMyLeaveApplications,
      createMyLeaveApplication,
      submitMyLeaveApplication,
      approveLeaveApplication,
      rejectLeaveApplication,
      cancelLeaveApplication,
      cancelMyLeaveApplication,
      listHolidayCalendars,
      createHolidayCalendar,
      addHolidayEntry,
      deleteHolidayEntry,
      getLeaveBalanceSummaryReport,
      getLeaveDepartmentReport,
      getLeaveEmployeeReport,
      listWorkShifts,
      createWorkShift,
      updateWorkShift,
      setWorkShiftActive,
      listShiftAssignments,
      assignWorkShift,
      endShiftAssignment,
      createAttendanceRecord,
      updateAttendanceRecord,
      getDailyAttendance,
      getEmployeeAttendance,
      getMonthlyAttendanceSummary,
      syncAttendanceLeaveHolidays,
      getMyAttendanceHistory,
      getMyAttendanceSummary,
      getMyAssignedShift,
      previewAttendanceCsv,
      commitAttendanceCsv,
      listAttendanceImportBatches,
      listAttendanceImportBatchRows,
      correctAttendanceRecord,
      listAttendanceCorrections,
      getAttendanceReport,
      getPayrollAttendancePolicy,
      savePayrollAttendancePolicy,
      listPayrollAttendanceSnapshots,
      refreshPayrollAttendanceSnapshots,
    ]
  );
};
