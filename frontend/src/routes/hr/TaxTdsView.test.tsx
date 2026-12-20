import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../context/AuthContext';
import Payroll from '../Payroll';
import i18n from '../../i18n';

describe('TaxTdsView via Payroll', () => {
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

  const setupFetch = (options?: { role?: string; failEstimate?: boolean }) => {
    const role = options?.role || 'OWNER';
    let configs: unknown[] = [];
    let declarations: unknown[] = [];
    let regimes: unknown[] = [];
    let calcs: unknown[] = [];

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
        return new Response(JSON.stringify({ content: [sampleEmp], totalPages: 1 }), { status: 200 });
      }

      if (url.includes('/api/hr/payroll/tax-configurations') && method === 'GET') {
        return new Response(JSON.stringify(configs), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/tax-configurations') && method === 'POST' && !url.includes('/publish')) {
        const body = JSON.parse(String(init?.body || '{}'));
        const created = { ...body, id: 'cfg1', organizationId: orgId, configVersion: 1, status: 'DRAFT' };
        configs = [created];
        return new Response(JSON.stringify(created), { status: 201 });
      }
      if (url.includes('/api/hr/payroll/tax-configurations/cfg1/publish') && method === 'POST') {
        const pub = { ...(configs[0] as Record<string, unknown>), status: 'ACTIVE' };
        configs = [pub];
        return new Response(JSON.stringify(pub), { status: 200 });
      }

      if (url.includes('/api/hr/payroll/tax-regime-selections') && method === 'GET') {
        return new Response(JSON.stringify(regimes), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/tax-regime-selections') && method === 'POST') {
        const body = JSON.parse(String(init?.body || '{}'));
        const sel = { id: 'reg1', ...body, status: 'ACTIVE', selectedAt: '2026-04-01T10:00:00Z' };
        regimes = [sel];
        return new Response(JSON.stringify(sel), { status: 201 });
      }

      if (url.includes('/api/hr/payroll/tax-declarations') && method === 'GET') {
        return new Response(JSON.stringify(declarations), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/tax-declarations') && method === 'POST' && !url.includes('/submit') && !url.includes('/approve') && !url.includes('/reject')) {
        const body = JSON.parse(String(init?.body || '{}'));
        const d = { id: 'decl1', ...body, status: 'DRAFT' };
        declarations = [d];
        return new Response(JSON.stringify(d), { status: 201 });
      }
      if (url.includes('/api/hr/payroll/tax-declarations/decl1/submit') && method === 'POST') {
        const d = { ...(declarations[0] as Record<string, unknown>), status: 'SUBMITTED' };
        declarations = [d];
        return new Response(JSON.stringify(d), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/tax-declarations/decl1/approve') && method === 'POST') {
        const d = { ...(declarations[0] as Record<string, unknown>), status: 'APPROVED', approvedAmount: 150000 };
        declarations = [d];
        return new Response(JSON.stringify(d), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/tax-declarations/decl1/reject') && method === 'POST') {
        const body = JSON.parse(String(init?.body || '{}'));
        const d = { ...(declarations[0] as Record<string, unknown>), status: 'REJECTED', rejectionReason: body.reason };
        declarations = [d];
        return new Response(JSON.stringify(d), { status: 200 });
      }

      if (url.includes('/api/hr/payroll/tax-calculations/estimate') && method === 'POST') {
        if (options?.failEstimate) {
          return new Response(JSON.stringify({ message: 'No active tax configuration found' }), { status: 400 });
        }
        const calc = {
          id: 'calc1',
          employeeId: 'e1',
          financialYear: '2026-27',
          regime: 'OLD_REGIME',
          configVersion: 1,
          projectedAnnualGross: 1200000,
          projectedTaxableSalary: 1150000,
          eligibleDeductions: 150000,
          exemptions: 0,
          taxableIncome: 1000000,
          taxBeforeRebate: 112500,
          rebateAmount: 0,
          surchargeAmount: 0,
          marginalReliefAmount: 0,
          cessAmount: 4500,
          annualEstimatedTax: 117000,
          tdsAlreadyDeducted: 0,
          remainingEstimatedTax: 117000,
          remainingPeriods: 12,
          suggestedMonthlyTds: 9750,
          calculationStatus: 'CALCULATED',
          calculatedAt: '2026-04-01T10:00:00Z',
        };
        calcs = [calc];
        return new Response(JSON.stringify(calc), { status: 201 });
      }
      if (url.includes('/api/hr/payroll/tax-calculations/employees/e1') && method === 'GET') {
        return new Response(JSON.stringify(calcs), { status: 200 });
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

  it('creates and publishes tax config, submits/approves declaration, and computes TDS estimate', async () => {
    setupFetch();
    renderPayroll();

    await screen.findByText('Tax & TDS');
    fireEvent.click(screen.getByText('Tax & TDS'));

    // Missing config warning shown initially
    await screen.findByText(/No ACTIVE tax configuration found/i);

    fireEvent.click(screen.getByRole('button', { name: 'Create Draft Config' }));
    await screen.findByText('Draft tax configuration created.');

    fireEvent.click(screen.getByRole('button', { name: 'Publish' }));
    await screen.findByText('Tax configuration published as ACTIVE.');

    // Select employee -> select regime -> add, submit, approve declaration -> calculate TDS
    fireEvent.change(screen.getByLabelText('Employee'), { target: { value: 'e1' } });
    await screen.findByText('Employee Regime & Tax Declarations');

    fireEvent.click(screen.getByRole('button', { name: 'Save Regime Selection' }));
    await screen.findByText('Employee tax regime selection saved.');

    fireEvent.change(screen.getByLabelText('Declared Amount'), { target: { value: '150000' } });
    fireEvent.click(screen.getByRole('button', { name: 'Add Declaration' }));
    await screen.findByText('Tax declaration created as DRAFT.');

    fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
    await screen.findByText('Declaration submitted for review.');

    fireEvent.click(screen.getByRole('button', { name: 'Approve' }));
    await screen.findByText('Declaration approved.');

    fireEvent.click(screen.getByRole('button', { name: 'Calculate TDS Estimate' }));
    await screen.findByText('Section 192 TDS estimate calculated and saved.');
    expect(screen.getAllByText('₹9,750.00').length).toBeGreaterThan(0);
  });

  it('displays API error when TDS estimation fails', async () => {
    setupFetch({ failEstimate: true });
    renderPayroll();

    await screen.findByText('Tax & TDS');
    fireEvent.click(screen.getByText('Tax & TDS'));

    await screen.findByRole('option', { name: /EMP-001/ });
    fireEvent.change(screen.getByLabelText('Employee'), { target: { value: 'e1' } });
    await screen.findByRole('button', { name: 'Calculate TDS Estimate' });
    fireEvent.click(screen.getByRole('button', { name: 'Calculate TDS Estimate' }));
    await screen.findByText('No active tax configuration found');
  });

  it('blocks MEMBER users from Tax & TDS and translates UI in hi/mr', async () => {
    const fetchSpy = setupFetch({ role: 'MEMBER' });
    renderPayroll();
    await screen.findByText(/Only organization OWNER and ADMIN users can view or manage employee records/i);
    expect(fetchSpy.mock.calls.filter(([u]) => String(u).includes('/api/hr/') && !String(u).includes('/api/hr/self-service/'))).toHaveLength(0);

    vi.restoreAllMocks();
    setupFetch({ role: 'OWNER' });
    renderPayroll();
    await screen.findByText('Tax & TDS');
    await i18n.changeLanguage('hi');
    await waitFor(() => {
      expect(screen.getByText('कर और TDS')).toBeInTheDocument();
    });
    await i18n.changeLanguage('mr');
    await waitFor(() => {
      expect(screen.getByText('कर आणि TDS')).toBeInTheDocument();
    });
  });
});
