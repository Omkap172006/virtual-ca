import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor, act } from '@testing-library/react';
import Payroll from '../Payroll';
import Expenses from '../Expenses';
import { AuthProvider, useAuth } from '../../context/AuthContext';
import i18n from '../../i18n';

const ORG_A = '11111111-1111-1111-1111-111111111111';
const ORG_B = '22222222-2222-2222-2222-222222222222';

const OrgSwitchBtn = () => {
  const { setActiveOrgId } = useAuth();
  return (
    <button type="button" onClick={() => setActiveOrgId(ORG_B)}>
      Switch Org B
    </button>
  );
};

const jsonRes = (body: unknown, status = 200) =>
  Promise.resolve({
    ok: status >= 200 && status < 300,
    status,
    json: async () => body,
    text: async () => JSON.stringify(body),
    headers: new Headers({ 'Content-Type': 'application/json' }),
  } as Response);

describe('UI-8 HR, Payroll & Expenses Workspace', () => {
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    i18n.changeLanguage('en');
    sessionStorage.setItem('authToken', 'test.jwt.token');
    sessionStorage.setItem(
      'authUser',
      JSON.stringify({ id: 'u1', fullName: 'Test User', email: 'test@virtualca.com' })
    );
    sessionStorage.setItem('orgId', ORG_A);
    sessionStorage.setItem(
      'userOrganizations',
      JSON.stringify([
        { id: ORG_A, businessName: 'Org Alpha', currentRole: 'OWNER', currency: 'INR' },
        { id: ORG_B, businessName: 'Org Beta', currentRole: 'ADMIN', currency: 'INR' },
      ])
    );
  });

  it('renders all 12 HR/Payroll tabs with aria-pressed active indicator', async () => {
    globalThis.fetch = vi.fn().mockImplementation((input: string) => {
      const url = String(input);
      if (url.includes('/api/organizations')) {
        return jsonRes([{ id: ORG_A, businessName: 'Org Alpha', currentRole: 'OWNER', currency: 'INR' }]);
      }
      if (url.includes('/employees')) return jsonRes({ content: [], totalPages: 0, totalElements: 0 });
      return jsonRes([]);
    });

    render(
      <AuthProvider>
        <Payroll />
      </AuthProvider>
    );

    const empBtn = await screen.findByRole('button', { name: 'Employees' });
    expect(empBtn).toHaveAttribute('aria-pressed', 'true');

    const tabs = [
      'Departments',
      'Designations',
      'Salary Components',
      'Salary Structures',
      'Salary Assignments',
      'Payroll Runs',
      'Tax & TDS',
      'Reports & Exports',
      'Expenses',
      'Leave',
      'Shifts & Attendance',
    ];
    for (const tab of tabs) {
      expect(screen.getByRole('button', { name: tab })).toBeInTheDocument();
    }

    const leaveBtn = screen.getByRole('button', { name: 'Leave' });
    fireEvent.click(leaveBtn);
    await waitFor(() => {
      expect(leaveBtn).toHaveAttribute('aria-pressed', 'true');
    });
    expect(empBtn).toHaveAttribute('aria-pressed', 'false');
  });

  it('shows Retry Alert on HR load failure and retries cleanly', async () => {
    let deptCalls = 0;
    globalThis.fetch = vi.fn().mockImplementation((input: string) => {
      const url = String(input);
      if (url.includes('/api/organizations')) {
        return jsonRes([{ id: ORG_A, businessName: 'Org Alpha', currentRole: 'OWNER', currency: 'INR' }]);
      }
      if (url.includes('/departments')) {
        deptCalls += 1;
        if (deptCalls === 1) {
          return jsonRes({ message: 'HR service unavailable' }, 500);
        }
        return jsonRes([{ id: 'd1', code: 'ENG', name: 'Engineering', active: true }]);
      }
      if (url.includes('/employees')) return jsonRes({ content: [], totalPages: 0, totalElements: 0 });
      return jsonRes([]);
    });

    render(
      <AuthProvider>
        <Payroll />
      </AuthProvider>
    );

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('HR service unavailable');
    fireEvent.click(screen.getByRole('button', { name: 'Retry' }));
    await waitFor(() => {
      expect(deptCalls).toBeGreaterThanOrEqual(2);
    });
  });

  it('discards stale employee responses from previous organization on switch', async () => {
    let resolveOrgA!: (r: Response) => void;
    const orgAPromise = new Promise<Response>((resolve) => {
      resolveOrgA = resolve;
    });

    globalThis.fetch = vi.fn().mockImplementation((input: string) => {
      const url = String(input);
      if (url.includes('/api/organizations')) {
        return jsonRes([
          { id: ORG_A, businessName: 'Org Alpha', currentRole: 'OWNER', currency: 'INR' },
          { id: ORG_B, businessName: 'Org Beta', currentRole: 'ADMIN', currency: 'INR' },
        ]);
      }
      if (url.includes('/employees') && url.includes(`organizationId=${ORG_A}`)) {
        return orgAPromise;
      }
      if (url.includes('/employees') && url.includes(`organizationId=${ORG_B}`)) {
        return jsonRes({
          content: [
            {
              id: 'emp-b',
              employeeCode: 'BETA-001',
              firstName: 'Beta',
              lastName: 'Worker',
              status: 'ACTIVE',
              employmentType: 'FULL_TIME',
            },
          ],
          totalPages: 1,
          totalElements: 1,
        });
      }
      return jsonRes([]);
    });

    render(
      <AuthProvider>
        <OrgSwitchBtn />
        <Payroll />
      </AuthProvider>
    );

    fireEvent.click(screen.getByRole('button', { name: 'Switch Org B' }));
    expect(await screen.findByText(/BETA-001/)).toBeInTheDocument();

    await act(async () => {
      resolveOrgA(
        await jsonRes({
          content: [
            {
              id: 'emp-a',
              employeeCode: 'ALPHA-STALE',
              firstName: 'Alpha',
              lastName: 'Stale',
              status: 'ACTIVE',
              employmentType: 'FULL_TIME',
            },
          ],
          totalPages: 1,
          totalElements: 1,
        })
      );
    });

    expect(screen.getByText(/BETA-001/)).toBeInTheDocument();
    expect(screen.queryByText(/ALPHA-STALE/)).not.toBeInTheDocument();
  });

  it('restricts MEMBER role to self-service view with Alert notice', async () => {
    sessionStorage.setItem(
      'userOrganizations',
      JSON.stringify([{ id: ORG_A, businessName: 'Org Alpha', currentRole: 'MEMBER', currency: 'INR' }])
    );
    globalThis.fetch = vi.fn().mockImplementation((input: string) => {
      const url = String(input);
      if (url.includes('/api/organizations')) {
        return jsonRes([{ id: ORG_A, businessName: 'Org Alpha', currentRole: 'MEMBER', currency: 'INR' }]);
      }
      return jsonRes([]);
    });

    render(
      <AuthProvider>
        <Payroll />
      </AuthProvider>
    );

    expect(await screen.findByRole('alert')).toHaveTextContent(/Access restricted/i);
  });

  it('Expenses renders EmptyState when no active organization is selected', async () => {
    sessionStorage.removeItem('orgId');
    sessionStorage.setItem('userOrganizations', JSON.stringify([]));
    globalThis.fetch = vi.fn().mockImplementation(() => jsonRes([]));

    render(
      <AuthProvider>
        <Expenses />
      </AuthProvider>
    );

    expect(await screen.findByText(/Please select or create an organization/i)).toBeInTheDocument();
  });
});
