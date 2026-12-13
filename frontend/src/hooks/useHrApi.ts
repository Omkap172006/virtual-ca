import { useCallback } from 'react';
import { useApi } from './useApi';
import {
  DepartmentRequest,
  DepartmentResponse,
  DesignationRequest,
  DesignationResponse,
  EmployeeRequest,
  EmployeeResponse,
  EmployeeSensitiveDetailsResponse,
  EmployeeStatusRequest,
  EmploymentStatus,
  PaginatedEmployees,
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

  return {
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
  };
};
