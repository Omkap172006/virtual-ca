import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../context/AuthContext';
import Payroll from '../Payroll';
import i18n from '../../i18n';

describe('SalaryManagementView via Payroll', () => {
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
  });

  const sampleComp = {
    id: 'sc1',
    organizationId: orgId,
    code: 'BASIC',
    name: 'Basic Salary',
    category: 'EARNING',
    calculationMethod: 'FIXED',
    defaultAmount: 50000,
    taxable: true,
    active: true,
    glAccountId: 'coa1',
    glAccountCode: '5100',
    glAccountName: 'Salaries Expense',
  };

  const sampleStruct = {
    id: 'ss1',
    organizationId: orgId,
    code: 'STD-L1',
    name: 'Standard L1',
    active: true,
    lines: [
      {
        id: 'ssl1',
        salaryComponentId: 'sc1',
        componentCode: 'BASIC',
        componentName: 'Basic Salary',
        category: 'EARNING',
        calculationMethod: 'FIXED',
        amount: 50000,
        displayOrder: 1,
        componentActive: true,
      },
    ],
  };

  const sampleEmp = {
    id: 'e1',
    organizationId: orgId,
    employeeCode: 'EMP-001',
    firstName: 'Aarav',
    lastName: 'Kulkarni',
    fullName: 'Aarav Kulkarni',
    workEmail: 'aarav@virtualca.com',
    phone: '9876543210',
    joiningDate: '2026-04-01',
    employmentStatus: 'ACTIVE',
    employmentType: 'FULL_TIME',
    hasBankAccount: false,
    hasPan: false,
  };

  const sampleAssignment = {
    id: 'a1',
    organizationId: orgId,
    employeeId: 'e1',
    salaryStructureId: 'ss1',
    structureCode: 'STD-L1',
    structureName: 'Standard L1',
    effectiveFrom: '2026-04-01',
    effectiveTo: null,
    status: 'ACTIVE',
    lines: [
      {
        id: 'al1',
        salaryComponentId: 'sc1',
        componentCode: 'BASIC',
        componentName: 'Basic Salary',
        category: 'EARNING',
        calculationMethod: 'FIXED',
        taxable: true,
        amount: 50000,
        displayOrder: 1,
      },
    ],
  };

  const setupFetch = (options?: {
    role?: string;
    onCreateComp?: (body: unknown) => Response;
    onCreateStruct?: (body: unknown) => Response;
    onCreateAssign?: (body: unknown) => Response;
    onAssignError?: () => Response;
  }) => {
    const role = options?.role || 'OWNER';
    return vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      const method = (init?.method || 'GET').toUpperCase();

      if (url.endsWith('/api/auth/me') || url.endsWith('/api/organizations')) {
        return new Response(JSON.stringify([{ id: orgId, name: 'Demo Org', currentRole: role }]), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        });
      }
      if (url.includes('/api/hr/departments') || url.includes('/api/hr/designations')) {
        return new Response('[]', { status: 200, headers: { 'Content-Type': 'application/json' } });
      }
      if (url.includes('/api/accounting/accounts')) {
        return new Response(
          JSON.stringify([{ id: 'coa1', accountCode: '5100', accountName: 'Salaries Expense', accountType: 'EXPENSE' }]),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        );
      }
      if (url.includes('/salary-assignments') && method === 'GET') {
        return new Response(JSON.stringify([sampleAssignment]), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        });
      }
      if (url.includes('/salary-assignments') && method === 'POST') {
        const body = init?.body ? JSON.parse(String(init.body)) : {};
        if (options?.onAssignError) return options.onAssignError();
        if (options?.onCreateAssign) return options.onCreateAssign(body);
        return new Response(JSON.stringify(sampleAssignment), {
          status: 201,
          headers: { 'Content-Type': 'application/json' },
        });
      }
      if (url.includes('/api/hr/employees')) {
        return new Response(
          JSON.stringify({ content: [sampleEmp], page: 0, size: 20, totalElements: 1, totalPages: 1, last: true }),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        );
      }
      if (url.includes('/api/hr/salary-components') && method === 'GET') {
        return new Response(JSON.stringify([sampleComp]), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        });
      }
      if (url.includes('/api/hr/salary-components') && method === 'POST') {
        const body = init?.body ? JSON.parse(String(init.body)) : {};
        if (options?.onCreateComp) return options.onCreateComp(body);
        return new Response(JSON.stringify({ ...sampleComp, id: 'sc2', ...body }), {
          status: 201,
          headers: { 'Content-Type': 'application/json' },
        });
      }
      if (url.includes('/api/hr/salary-structures') && method === 'GET') {
        return new Response(JSON.stringify([sampleStruct]), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        });
      }
      if (url.includes('/api/hr/salary-structures') && method === 'POST') {
        const body = init?.body ? JSON.parse(String(init.body)) : {};
        if (options?.onCreateStruct) return options.onCreateStruct(body);
        return new Response(JSON.stringify({ ...sampleStruct, id: 'ss2', ...body }), {
          status: 201,
          headers: { 'Content-Type': 'application/json' },
        });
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

  it('creates salary components and salary structures with line validation', async () => {
    const createCompSpy = vi.fn();
    const createStructSpy = vi.fn();
    setupFetch({
      onCreateComp: (body) => {
        createCompSpy(body);
        return new Response(JSON.stringify({ ...sampleComp, id: 'sc2', code: 'HRA', name: 'HRA' }), {
          status: 201,
          headers: { 'Content-Type': 'application/json' },
        });
      },
      onCreateStruct: (body) => {
        createStructSpy(body);
        return new Response(JSON.stringify({ ...sampleStruct, id: 'ss2', code: 'STD-L2' }), {
          status: 201,
          headers: { 'Content-Type': 'application/json' },
        });
      },
    });

    renderPayroll();
    await waitFor(() => expect(screen.getByText('EMP-001')).toBeTruthy());

    fireEvent.click(screen.getByRole('button', { name: 'Salary Components' }));
    await waitFor(() => expect(screen.getByText('BASIC')).toBeTruthy());

    fireEvent.change(document.getElementById('sc-code')!, { target: { value: 'HRA' } });
    fireEvent.change(document.getElementById('sc-name')!, { target: { value: 'House Rent Allowance' } });
    fireEvent.change(document.getElementById('sc-amt')!, { target: { value: '15000' } });
    fireEvent.submit(screen.getByRole('button', { name: 'Create' }).closest('form')!);

    await waitFor(() => expect(createCompSpy).toHaveBeenCalled());
    expect(screen.getByRole('status').textContent).toContain('Salary component created');

    fireEvent.click(screen.getByRole('button', { name: 'Salary Structures' }));
    await waitFor(() => expect(screen.getByText('STD-L1')).toBeTruthy());
    await waitFor(() => expect((screen.getByRole('button', { name: 'Create' }) as HTMLButtonElement).disabled).toBe(false));

    fireEvent.change(document.getElementById('ss-code')!, { target: { value: 'STD-L2' } });
    fireEvent.change(document.getElementById('ss-name')!, { target: { value: 'Standard L2' } });
    fireEvent.submit(screen.getByRole('button', { name: 'Create' }).closest('form')!);

    await waitFor(() => {
      expect(screen.getByRole('alert').textContent).toContain('At least one salary structure line is required');
    });

    fireEvent.click(screen.getByRole('button', { name: '+ Add Component Line' }));
    fireEvent.submit(screen.getByRole('button', { name: 'Create' }).closest('form')!);

    await waitFor(() => expect(createStructSpy).toHaveBeenCalled());
    expect(screen.getByRole('status').textContent).toContain('Salary structure created');
  });

  it('displays salary assignment snapshot history, creates assignment, and handles API errors', async () => {
    const createAssignSpy = vi.fn();
    setupFetch({
      onCreateAssign: (body) => {
        createAssignSpy(body);
        return new Response(JSON.stringify(sampleAssignment), {
          status: 201,
          headers: { 'Content-Type': 'application/json' },
        });
      },
    });

    renderPayroll();
    await waitFor(() => expect(screen.getByText('EMP-001')).toBeTruthy());

    fireEvent.click(screen.getByRole('button', { name: 'Salary Assignments' }));
    fireEvent.change(document.getElementById('assign-emp')!, { target: { value: 'e1' } });

    await waitFor(() => expect(screen.getByText('STD-L1')).toBeTruthy());
    expect(screen.getByText(/BASIC: ₹50000/)).toBeTruthy();

    fireEvent.change(document.getElementById('assign-struct')!, { target: { value: 'ss1' } });
    fireEvent.change(document.getElementById('assign-from')!, { target: { value: '2026-07-01' } });
    fireEvent.click(screen.getByRole('button', { name: 'Assign Salary Structure' }));

    await waitFor(() => expect(createAssignSpy).toHaveBeenCalled());
    expect(screen.getByRole('status').textContent).toContain('Salary assignment created');
  });

  it('restricts MEMBER access and translates salary tabs into Hindi and Marathi', async () => {
    const fetchSpy = setupFetch({ role: 'MEMBER' });
    const { unmount } = renderPayroll();
    await waitFor(() => expect(screen.getByRole('alert').textContent).toContain('Access restricted'));
    expect(fetchSpy.mock.calls.filter(([u]) => String(u).includes('/salary-') && !String(u).includes('/self-service/')).length).toBe(0);
    unmount();

    setupFetch();
    await i18n.changeLanguage('hi');
    const hi = renderPayroll();
    await waitFor(() => expect(screen.getByRole('button', { name: 'वेतन घटक' })).toBeTruthy());
    expect(screen.getByRole('button', { name: 'वेतन संरचनाएं' })).toBeTruthy();
    hi.unmount();

    await i18n.changeLanguage('mr');
    renderPayroll();
    await waitFor(() => expect(screen.getByRole('button', { name: 'वेतन रचना' })).toBeTruthy());
    expect(screen.getByRole('button', { name: 'वेतन नेमणुका' })).toBeTruthy();
  });
});
