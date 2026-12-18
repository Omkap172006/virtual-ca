import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../context/AuthContext';
import Payroll from './Payroll';
import i18n from '../i18n';

describe('Payroll & Employee Management UI', () => {
  const orgId = '11111111-1111-1111-1111-111111111111';

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    localStorage.setItem('orgId', orgId);
    sessionStorage.setItem('authToken', 'mock-jwt-token');
    sessionStorage.setItem(
      'authUser',
      JSON.stringify({ id: 'u1', fullName: 'Owner', email: 'owner@virtualca.com' })
    );
    i18n.changeLanguage('en');
    vi.restoreAllMocks();
    vi.spyOn(window, 'confirm').mockReturnValue(true);
  });

  const sampleDept = { id: 'd1', organizationId: orgId, code: 'ENG', name: 'Engineering', active: true };
  const sampleDesig = { id: 'g1', organizationId: orgId, code: 'SWE', name: 'Software Engineer', active: true };
  const sampleEmp = {
    id: 'e1',
    organizationId: orgId,
    employeeCode: 'EMP-001',
    firstName: 'Aarav',
    lastName: 'Kulkarni',
    fullName: 'Aarav Kulkarni',
    workEmail: 'aarav@virtualca.com',
    phone: '9876543210',
    departmentId: 'd1',
    departmentName: 'Engineering',
    designationId: 'g1',
    designationName: 'Software Engineer',
    joiningDate: '2026-04-01',
    employmentStatus: 'ACTIVE',
    employmentType: 'FULL_TIME',
    hasBankAccount: true,
    bankAccountMasked: 'XXXXXXXX9012',
    bankIfsc: 'HDFC0001234',
    hasPan: true,
    panMasked: 'XXXXXX234F',
  };

  const setupFetch = (options?: {
    role?: string;
    employees?: unknown[];
    onCreateEmployee?: (body: unknown) => Response;
    onCreateDept?: (body: unknown) => Response;
    onError?: () => Response;
  }) => {
    const role = options?.role || 'OWNER';
    const employees = options?.employees ?? [sampleEmp];

    return vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      const method = (init?.method || 'GET').toUpperCase();

      if (url.endsWith('/api/auth/me') || url.endsWith('/api/organizations')) {
        return new Response(
          JSON.stringify([{ id: orgId, name: 'Demo Org', currentRole: role }]),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        );
      }

      if (url.includes('/api/hr/departments') && method === 'GET') {
        if (options?.onError) return options.onError();
        return new Response(JSON.stringify([sampleDept]), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        });
      }

      if (url.includes('/api/hr/departments') && method === 'POST') {
        const body = init?.body ? JSON.parse(String(init.body)) : {};
        if (options?.onCreateDept) return options.onCreateDept(body);
        return new Response(JSON.stringify({ id: 'd2', organizationId: orgId, ...body, active: true }), {
          status: 201,
          headers: { 'Content-Type': 'application/json' },
        });
      }

      if (url.includes('/api/hr/designations') && method === 'GET') {
        return new Response(JSON.stringify([sampleDesig]), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        });
      }

      if (url.includes('/sensitive-details') && method === 'GET') {
        return new Response(
          JSON.stringify({
            employeeId: 'e1',
            employeeCode: 'EMP-001',
            pan: 'ABCDE1234F',
            bankAccountNumber: '123456789012',
            bankIfsc: 'HDFC0001234',
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        );
      }

      if (url.includes('/api/hr/employees') && method === 'GET') {
        return new Response(
          JSON.stringify({
            content: employees,
            page: 0,
            size: 20,
            totalElements: employees.length,
            totalPages: 1,
            last: true,
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        );
      }

      if (url.includes('/api/hr/employees') && method === 'POST') {
        const body = init?.body ? JSON.parse(String(init.body)) : {};
        if (options?.onCreateEmployee) return options.onCreateEmployee(body);
        return new Response(
          JSON.stringify({ ...sampleEmp, id: 'e2', employeeCode: body.employeeCode, fullName: `${body.firstName} ${body.lastName}` }),
          { status: 201, headers: { 'Content-Type': 'application/json' } }
        );
      }

      return new Response('{}', { status: 200, headers: { 'Content-Type': 'application/json' } });
    });
  };

  const renderPayroll = () =>
    render(
      <MemoryRouter>
        <AuthProvider>
          <Payroll />
        </AuthProvider>
      </MemoryRouter>
    );

  it('renders employee directory with masked PAN/bank and reveals sensitive details on explicit click', async () => {
    setupFetch();
    renderPayroll();

    await waitFor(() => {
      expect(screen.getByText('EMP-001')).toBeTruthy();
    });

    expect(screen.getByText('Aarav Kulkarni')).toBeTruthy();
    expect(screen.getByText('XXXXXX234F')).toBeTruthy();
    expect(screen.getByText('XXXXXXXX9012')).toBeTruthy();
    expect(screen.queryByText('ABCDE1234F')).toBeNull();

    fireEvent.click(screen.getByRole('button', { name: 'Profile' }));
    await waitFor(() => {
      expect(screen.getByRole('button', { name: 'Reveal Sensitive Details' })).toBeTruthy();
    });

    fireEvent.click(screen.getByRole('button', { name: 'Reveal Sensitive Details' }));
    await waitFor(() => {
      expect(screen.getByText('ABCDE1234F')).toBeTruthy();
      expect(screen.getByText('123456789012')).toBeTruthy();
    });
  });

  it('creates an employee and manages departments', async () => {
    const createEmpSpy = vi.fn();
    const createDeptSpy = vi.fn();
    setupFetch({
      onCreateEmployee: (body) => {
        createEmpSpy(body);
        const b = body as { employeeCode: string; firstName: string; lastName: string };
        return new Response(
          JSON.stringify({ ...sampleEmp, id: 'e2', employeeCode: b.employeeCode, fullName: `${b.firstName} ${b.lastName}` }),
          { status: 201, headers: { 'Content-Type': 'application/json' } }
        );
      },
      onCreateDept: (body) => {
        createDeptSpy(body);
        const b = body as { code: string; name: string };
        return new Response(
          JSON.stringify({ id: 'd2', organizationId: orgId, code: b.code, name: b.name, active: true }),
          { status: 201, headers: { 'Content-Type': 'application/json' } }
        );
      },
    });

    renderPayroll();

    await waitFor(() => {
      expect(screen.getByText('EMP-001')).toBeTruthy();
    });

    fireEvent.click(screen.getByRole('button', { name: 'Add Employee' }));
    fireEvent.change(document.getElementById('emp-code')!, { target: { value: 'EMP-002' } });
    fireEvent.change(document.getElementById('emp-first')!, { target: { value: 'Meera' } });
    fireEvent.change(document.getElementById('emp-last')!, { target: { value: 'Patel' } });
    fireEvent.change(document.getElementById('emp-work-email')!, { target: { value: 'meera@virtualca.com' } });
    fireEvent.change(document.getElementById('emp-phone')!, { target: { value: '9876500000' } });
    fireEvent.change(document.getElementById('emp-joining')!, { target: { value: '2026-05-01' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save Employee' }));

    await waitFor(() => {
      expect(createEmpSpy).toHaveBeenCalled();
    });
    expect(screen.getByRole('status').textContent).toContain('Employee EMP-002 created');

    fireEvent.click(screen.getByRole('button', { name: 'Departments' }));
    fireEvent.change(document.getElementById('dept-code')!, { target: { value: 'FIN' } });
    fireEvent.change(document.getElementById('dept-name')!, { target: { value: 'Finance' } });
    fireEvent.click(screen.getByRole('button', { name: 'Create' }));

    await waitFor(() => {
      expect(createDeptSpy).toHaveBeenCalledWith({
        code: 'FIN',
        name: 'Finance',
        description: undefined,
        active: true,
      });
    });
  });

  it('blocks MEMBER role from HR directory and makes zero /api/hr calls', async () => {
    const fetchSpy = setupFetch({ role: 'MEMBER' });
    renderPayroll();

    await waitFor(() => {
      expect(screen.getByRole('alert').textContent).toContain('Access restricted');
    });

    const hrCalls = fetchSpy.mock.calls.filter(([input]) => {
      const u = String(input);
      return u.includes('/api/hr/') && !u.includes('/api/hr/self-service/');
    });
    expect(hrCalls.length).toBe(0);
  });

  it('handles API errors and renders Hindi/Marathi translations', async () => {
    setupFetch({
      onError: () =>
        new Response(JSON.stringify({ message: 'HR load failed' }), {
          status: 500,
          headers: { 'Content-Type': 'application/json' },
        }),
    });
    const { unmount } = renderPayroll();
    await waitFor(() => {
      expect(screen.getByRole('alert').textContent).toContain('HR load failed');
    });
    unmount();

    setupFetch();
    await i18n.changeLanguage('hi');
    const hiRender = renderPayroll();
    await waitFor(() => {
      expect(screen.getByText('पेरोल और कर्मचारी प्रबंधन')).toBeTruthy();
    });
    hiRender.unmount();

    await i18n.changeLanguage('mr');
    renderPayroll();
    await waitFor(() => {
      expect(screen.getByText('पेरोल आणि कर्मचारी व्यवस्थापन')).toBeTruthy();
    });
  });
});
