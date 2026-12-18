import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../context/AuthContext';
import LeaveManagementView from './LeaveManagementView';
import MyLeaveSection from './MyLeaveSection';
import i18n from '../../i18n';

describe('LeaveManagementView & MyLeaveSection', () => {
  const orgId = '11111111-1111-1111-1111-111111111111';

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    localStorage.setItem('orgId', orgId);
    sessionStorage.setItem('authToken', 'mock-jwt-token');
    sessionStorage.setItem('authUser', JSON.stringify({ id: 'u1', fullName: 'Owner', email: 'owner@virtualca.com' }));
    i18n.changeLanguage('en');
    vi.restoreAllMocks();
  });

  it('allows OWNER to manage leave types, view balances, and switch languages', async () => {
    let types = [{ id: 'lt1', organizationId: orgId, code: 'CL', name: 'Casual Leave', paid: true, allowHalfDay: true, requiresApproval: true, carryForwardAllowed: false, encashable: false, allowNegativeBalance: false, active: true, version: 0 }];
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      const method = (init?.method || 'GET').toUpperCase();
      if (url.endsWith('/api/auth/me') || url.endsWith('/api/organizations')) {
        return new Response(JSON.stringify([{ id: orgId, name: 'Test Org', currentRole: 'OWNER' }]), { status: 200 });
      }
      if (url.includes('/api/hr/leave/types') && method === 'GET') {
        return new Response(JSON.stringify(types), { status: 200 });
      }
      if (url.includes('/api/hr/leave/types') && method === 'POST') {
        const body = JSON.parse(String(init?.body || '{}'));
        const created = { id: 'lt2', organizationId: orgId, ...body, version: 0 };
        types = [...types, created];
        return new Response(JSON.stringify(created), { status: 201 });
      }
      if (url.includes('/api/hr/leave/balances')) {
        return new Response(JSON.stringify([{ id: 'b1', employeeCode: 'EMP-1', employeeName: 'Aarav', leaveTypeCode: 'CL', openingBalance: 10, accruedDays: 2, usedDays: 1, pendingDays: 1, availableDays: 10 }]), { status: 200 });
      }
      if (url.includes('/api/hr/leave/applications')) {
        return new Response(JSON.stringify({ content: [], page: 0, size: 50, totalElements: 0, totalPages: 0, last: true }), { status: 200 });
      }
      return new Response(JSON.stringify([]), { status: 200 });
    });

    const onSuccess = vi.fn();
    render(
      <MemoryRouter>
        <AuthProvider>
          <LeaveManagementView
            employees={[{ id: 'e1', employeeCode: 'EMP-1', fullName: 'Aarav', organizationId: orgId, firstName: 'Aarav', lastName: 'Patel', workEmail: 'a@test.in', phone: '999', joiningDate: '2026-01-01', employmentStatus: 'ACTIVE', employmentType: 'FULL_TIME', hasBankAccount: false, hasPan: false }]}
            onError={vi.fn()}
            onSuccess={onSuccess}
          />
        </AuthProvider>
      </MemoryRouter>
    );

    await screen.findByText('Leave Type Configuration');
    fireEvent.change(screen.getByLabelText('Code'), { target: { value: 'SL' } });
    fireEvent.change(screen.getByLabelText('Name'), { target: { value: 'Sick Leave' } });
    fireEvent.click(screen.getByRole('button', { name: 'Create Leave Type' }));
    await waitFor(() => expect(onSuccess).toHaveBeenCalledWith('Leave type created.'));

    fireEvent.click(screen.getByText('Leave Balances'));
    await screen.findByText('EMP-1 · Aarav');

    await i18n.changeLanguage('hi');
    await waitFor(() => expect(screen.getByText('अवकाश प्रकार')).toBeInTheDocument());
    await i18n.changeLanguage('mr');
    await waitFor(() => expect(screen.getByText('रजेचे प्रकार')).toBeInTheDocument());
  });

  it('renders employee self-service MyLeaveSection and submits draft', async () => {
    let apps: unknown[] = [];
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      const method = (init?.method || 'GET').toUpperCase();
      if (url.endsWith('/api/auth/me') || url.endsWith('/api/organizations')) {
        return new Response(JSON.stringify([{ id: orgId, name: 'Test Org', currentRole: 'MEMBER' }]), { status: 200 });
      }
      if (url.includes('/api/hr/self-service/leave/types')) {
        return new Response(JSON.stringify([{ id: 'lt1', code: 'CL', name: 'Casual Leave' }]), { status: 200 });
      }
      if (url.includes('/api/hr/self-service/leave/balances')) {
        return new Response(JSON.stringify([{ id: 'b1', leaveTypeCode: 'CL', leaveTypeName: 'Casual Leave', openingBalance: 8, accruedDays: 0, usedDays: 0, pendingDays: 0, availableDays: 8 }]), { status: 200 });
      }
      if (url.includes('/api/hr/self-service/leave/applications') && method === 'GET') {
        return new Response(JSON.stringify(apps), { status: 200 });
      }
      if (url.includes('/api/hr/self-service/leave/applications') && method === 'POST' && !url.includes('/submit')) {
        const created = { id: 'a1', applicationNumber: 'LV-2026-0001', leaveTypeCode: 'CL', startDate: '2026-06-01', endDate: '2026-06-01', totalDays: 1, status: 'DRAFT' };
        apps = [created];
        return new Response(JSON.stringify(created), { status: 201 });
      }
      if (url.includes('/submit') && method === 'POST') {
        const sub = { ...(apps[0] as Record<string, unknown>), status: 'SUBMITTED' };
        apps = [sub];
        return new Response(JSON.stringify(sub), { status: 200 });
      }
      return new Response(JSON.stringify([]), { status: 200 });
    });

    const onSuccess = vi.fn();
    render(
      <MemoryRouter>
        <AuthProvider>
          <MyLeaveSection onError={vi.fn()} onSuccess={onSuccess} />
        </AuthProvider>
      </MemoryRouter>
    );

    await screen.findByText('My Leave');
    fireEvent.change(screen.getByLabelText('My Leave Type'), { target: { value: 'lt1' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save Draft' }));
    await waitFor(() => expect(onSuccess).toHaveBeenCalledWith('Draft leave application created.'));

    fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
    await waitFor(() => expect(onSuccess).toHaveBeenCalledWith('Leave application submitted.'));
  });
});
