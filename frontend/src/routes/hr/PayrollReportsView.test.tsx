import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../context/AuthContext';
import Payroll from '../Payroll';
import i18n from '../../i18n';

describe('PayrollReportsView & EmployeeSelfServiceView via Payroll', () => {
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

  const setupFetch = (options?: { role?: string; linkedEmployee?: boolean }) => {
    const role = options?.role || 'OWNER';
    const linked = options?.linkedEmployee ?? true;
    return vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      const method = (init?.method || 'GET').toUpperCase();

      if (url.endsWith('/api/auth/me') || url.endsWith('/api/organizations')) {
        return new Response(JSON.stringify([{ id: orgId, name: 'Test Org', currentRole: role }]), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        });
      }
      if (url.includes('/api/hr/departments') || url.includes('/api/hr/designations')) {
        return new Response(JSON.stringify([]), { status: 200 });
      }
      if (url.includes('/api/hr/employees')) {
        return new Response(JSON.stringify({ content: [], totalPages: 0 }), { status: 200 });
      }

      if (url.includes('/api/hr/payroll/reports/summary')) {
        return new Response(JSON.stringify({
          financialYear: '2026-27',
          totalRuns: 1,
          finalizedRuns: 1,
          totalGrossEarnings: 120000,
          totalNetPayable: 110250,
          totalPostedPayments: 50000,
          outstandingSalaryPayable: 60250,
          totalActualTdsDeducted: 9750,
          totalEstimatedAnnualTds: 117000,
        }), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/runs')) {
        return new Response(JSON.stringify([{ id: 'r1', periodName: 'April 2026', runNumber: 1, status: 'FINALIZED' }]), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/reports/register')) {
        return new Response(JSON.stringify({
          content: [{
            payrollRunItemId: 'i1',
            payrollRunId: 'r1',
            employeeId: 'e1',
            employeeCode: 'EMP-001',
            employeeName: 'Aarav Kulkarni',
            departmentName: 'Engineering',
            totalEarnings: 120000,
            totalDeductions: 9750,
            actualTdsDeducted: 9750,
            netPayable: 110250,
            calculationStatus: 'CALCULATED',
            runStatus: 'FINALIZED',
          }],
          page: 0,
          size: 20,
          totalElements: 1,
          totalPages: 1,
          first: true,
          last: true,
        }), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/reports/statement')) {
        return new Response(JSON.stringify({
          organizationName: 'Test Org',
          employeeCode: 'EMP-001',
          employeeName: 'Aarav Kulkarni',
          departmentName: 'Engineering',
          periodName: 'April 2026',
          eligibleDays: 30,
          totalPeriodDays: 30,
          runStatus: 'FINALIZED',
          grossEarnings: 120000,
          totalDeductions: 9750,
          tdsDeducted: 9750,
          netSalary: 110250,
        }), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/reports/export/')) {
        return new Response('Code,Employee\nEMP-001,Aarav', { status: 200 });
      }

      // Self-service
      if (url.includes('/api/hr/self-service/profile')) {
        if (!linked) return new Response(JSON.stringify({ message: 'Not found' }), { status: 404 });
        return new Response(JSON.stringify({
          id: 'e1',
          employeeCode: 'EMP-001',
          fullName: 'Aarav Kulkarni',
          departmentName: 'Engineering',
          designationName: 'Engineer',
        }), { status: 200 });
      }
      if (url.includes('/api/hr/self-service/payslips') && !url.includes('/statement')) {
        return new Response(JSON.stringify([
          { id: 'r1', periodName: 'April 2026', totalEarnings: 120000, totalDeductions: 9750, totalNetPayable: 110250 },
        ]), { status: 200 });
      }
      if (url.includes('/api/hr/self-service/tax-declarations') && method === 'POST') {
        return new Response(JSON.stringify({ id: 'd1', categoryCode: '80C', declaredAmount: 100000, status: 'DRAFT' }), { status: 201 });
      }

      return new Response(JSON.stringify([]), { status: 200 });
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

  it('renders payroll reports dashboard, salary statement, and export controls for OWNER', async () => {
    setupFetch({ role: 'OWNER' });
    const createObjectURL = vi.fn(() => 'blob:mock');
    const revokeObjectURL = vi.fn();
    globalThis.URL.createObjectURL = createObjectURL;
    globalThis.URL.revokeObjectURL = revokeObjectURL;

    renderPayroll();

    await screen.findByText('Reports & Exports');
    fireEvent.click(screen.getByText('Reports & Exports'));

    await screen.findByText(/Financial Year Payroll Summary/i);
    await screen.findByText('Aarav Kulkarni');

    fireEvent.click(screen.getByRole('button', { name: 'Salary Statement' }));
    await screen.findByText(/Official Salary Statement/i);

    fireEvent.click(screen.getByRole('button', { name: 'Register CSV' }));
    await screen.findByText('Export downloaded.');
  });

  it('renders employee self-service for linked MEMBER without calling admin /api/hr/payroll/reports', async () => {
    const fetchSpy = setupFetch({ role: 'MEMBER', linkedEmployee: true });
    renderPayroll();

    await screen.findByText('Employee Self-Service');
    await screen.findByText(/EMP-001 · Aarav Kulkarni/i);
    await screen.findByText('My Finalized Salary Statements');

    const adminReportCalls = fetchSpy.mock.calls.filter(([u]) => String(u).includes('/api/hr/payroll/reports'));
    expect(adminReportCalls).toHaveLength(0);
  });

  it('shows restricted unlinked message for unlinked MEMBER and translates Reports tab in hi/mr', async () => {
    setupFetch({ role: 'MEMBER', linkedEmployee: false });
    renderPayroll();
    await screen.findByText(/No linked employee profile was found/i);

    vi.restoreAllMocks();
    setupFetch({ role: 'OWNER' });
    renderPayroll();
    await screen.findByText('Reports & Exports');
    await i18n.changeLanguage('hi');
    await waitFor(() => {
      expect(screen.getByText('रिपोर्ट और निर्यात')).toBeInTheDocument();
    });
    await i18n.changeLanguage('mr');
    await waitFor(() => {
      expect(screen.getByText('अहवाल आणि निर्यात')).toBeInTheDocument();
    });
  });
});
