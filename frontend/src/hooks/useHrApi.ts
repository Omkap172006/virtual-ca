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
  EmployeeStatusRequest,
  EmployeeTaxDeclarationRequest,
  EmployeeTaxDeclarationResponse,
  EmployeeTaxRegimeSelectionRequest,
  EmployeeTaxRegimeSelectionResponse,
  EmploymentStatus,
  PaginatedEmployees,
  PayrollAccountingRecordResponse,
  PayrollAccrualPostRequest,
  PayrollDisbursementRequest,
  PayrollEmployeePayableResponse,
  PayrollPaymentAllocationResponse,
  PayrollPeriodRequest,
  PayrollPeriodResponse,
  PayrollReasonRequest,
  PayrollReconciliationResponse,
  PayrollRunCreateRequest,
  PayrollRunItemResponse,
  PayrollRunResponse,
  PayrollTaxConfigRequest,
  PayrollTaxConfigResponse,
  PayrollTdsCalculationResponse,
  PayrollTdsEstimateRequest,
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
    ]
  );
};
