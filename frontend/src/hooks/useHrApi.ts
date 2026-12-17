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
  EmploymentStatus,
  PaginatedEmployees,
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
    ]
  );
};
