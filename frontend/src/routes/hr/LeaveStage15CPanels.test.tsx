import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../context/AuthContext';
import LeaveStage15CPanels from './LeaveStage15CPanels';

describe('LeaveStage15CPanels', () => {
  const orgId = '11111111-1111-1111-1111-111111111111';

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    localStorage.setItem('orgId', orgId);
    sessionStorage.setItem('authToken', 'mock-jwt-token');
    sessionStorage.setItem('authUser', JSON.stringify({ id: 'u1', fullName: 'Owner', email: 'owner@virtualca.com' }));
    vi.restoreAllMocks();
  });

  it('approves and enforces mandatory rejection reason in Approval Queue', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      const method = (init?.method || 'GET').toUpperCase();
      if (url.endsWith('/api/auth/me') || url.endsWith('/api/organizations')) {
        return new Response(JSON.stringify([{ id: orgId, name: 'Test Org', currentRole: 'OWNER' }]), { status: 200 });
      }
      if (url.includes('/api/hr/leave/applications') && method === 'GET') {
        return new Response(JSON.stringify({
          content: [{ id: 'a1', applicationNumber: 'LV-001', employeeCode: 'E1', employeeName: 'Aarav', leaveTypeCode: 'CL', startDate: '2026-06-01', endDate: '2026-06-02', totalDays: 2, status: 'SUBMITTED' }],
          page: 0, size: 100, totalElements: 1, totalPages: 1, last: true,
        }), { status: 200 });
      }
      if (url.includes('/approve') && method === 'POST') {
        return new Response(JSON.stringify({ id: 'a1', status: 'APPROVED' }), { status: 200 });
      }
      return new Response(JSON.stringify([]), { status: 200 });
    });

    const onError = vi.fn();
    const onSuccess = vi.fn();
    render(
      <MemoryRouter>
        <AuthProvider>
          <LeaveStage15CPanels mode="approvals" onError={onError} onSuccess={onSuccess} />
        </AuthProvider>
      </MemoryRouter>
    );

    await screen.findByText('LV-001');
    fireEvent.click(screen.getByRole('button', { name: 'Reject' }));
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Reject' }));
    expect(onError).toHaveBeenCalledWith('Rejection reason is required.');

    fireEvent.click(screen.getByRole('button', { name: 'Approve' }));
    await waitFor(() => expect(onSuccess).toHaveBeenCalledWith('Leave application approved.'));
  });

  it('renders Leave Reports and Holiday Calendars', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input.toString();
      if (url.endsWith('/api/auth/me') || url.endsWith('/api/organizations')) {
        return new Response(JSON.stringify([{ id: orgId, name: 'Test Org', currentRole: 'OWNER' }]), { status: 200 });
      }
      if (url.includes('/api/hr/leave/reports/balances')) {
        return new Response(JSON.stringify([{ leaveTypeCode: 'CL', leaveTypeName: 'Casual', employeeCount: 1, openingDays: 10, accruedDays: 0, usedDays: 2, pendingDays: 0, availableDays: 8 }]), { status: 200 });
      }
      return new Response(JSON.stringify([]), { status: 200 });
    });

    render(
      <MemoryRouter>
        <AuthProvider>
          <LeaveStage15CPanels mode="reports" onError={vi.fn()} onSuccess={vi.fn()} />
        </AuthProvider>
      </MemoryRouter>
    );

    await screen.findByText('Leave Balance Summary');
    await screen.findByText('Casual');
  });
});
