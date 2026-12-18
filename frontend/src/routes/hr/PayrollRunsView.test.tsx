import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../context/AuthContext';
import Payroll from '../Payroll';
import i18n from '../../i18n';

describe('PayrollRunsView via Payroll', () => {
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

  const periodOpen = {
    id: 'pp1',
    organizationId: orgId,
    periodName: 'April 2026',
    payrollYear: 2026,
    payrollMonth: 4,
    periodStart: '2026-04-01',
    periodEnd: '2026-04-30',
    status: 'OPEN',
  };

  const makeRun = (overrides: Record<string, unknown> = {}) => ({
    id: 'pr1',
    organizationId: orgId,
    payrollPeriodId: 'pp1',
    periodName: 'April 2026',
    periodStart: '2026-04-01',
    periodEnd: '2026-04-30',
    runNumber: 1,
    status: 'DRAFT',
    employeeCount: 0,
    failedCount: 0,
    totalEarnings: 0,
    totalDeductions: 0,
    totalEmployerContributions: 0,
    totalNetPayable: 0,
    totalTaxableEarnings: 0,
    ...overrides,
  });

  const calculatedItems = [
    {
      id: 'pri1',
      payrollRunId: 'pr1',
      employeeId: 'e1',
      employeeCode: 'EMP-001',
      employeeName: 'Aarav Kulkarni',
      primaryAssignmentId: 'a1',
      salaryStructureId: 'ss1',
      structureCode: 'STD-L1',
      eligibleDays: 30,
      totalPeriodDays: 30,
      totalEarnings: 70000,
      totalDeductions: 200,
      totalEmployerContributions: 1800,
      netPayable: 69800,
      taxableEarnings: 70000,
      calculationStatus: 'CALCULATED',
      errorMessage: null,
      lines: [
        {
          id: 'l1',
          assignmentId: 'a1',
          segmentStart: '2026-04-01',
          segmentEnd: '2026-04-30',
          segmentDays: 30,
          salaryComponentId: 'sc1',
          componentCode: 'BASIC',
          componentName: 'Basic Salary',
          category: 'EARNING',
          calculationMethod: 'FIXED',
          taxable: true,
          configuredAmount: 50000,
          calculatedAmount: 50000,
          displayOrder: 1,
        },
      ],
    },
    {
      id: 'pri2',
      payrollRunId: 'pr1',
      employeeId: 'e2',
      employeeCode: 'EMP-002',
      employeeName: 'Neha Joshi',
      eligibleDays: 30,
      totalPeriodDays: 30,
      totalEarnings: 0,
      totalDeductions: 0,
      totalEmployerContributions: 0,
      netPayable: 0,
      taxableEarnings: 0,
      calculationStatus: 'FAILED',
      errorMessage: 'No active salary assignment covers the eligible period',
      lines: [],
    },
  ];

  const setupFetch = (options?: {
    role?: string;
    initialPeriods?: unknown[];
    initialRuns?: unknown[];
    initialItems?: unknown[];
    failCalculate?: boolean;
  }) => {
    const role = options?.role || 'OWNER';
    let periods = [...(options?.initialPeriods ?? [periodOpen])];
    let runs = [...(options?.initialRuns ?? [])];
    let items = [...(options?.initialItems ?? [])];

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

      if (url.includes('/api/hr/payroll/periods') && method === 'GET') {
        return new Response(JSON.stringify(periods), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/periods') && method === 'POST' && !url.includes('/close')) {
        const body = JSON.parse(String(init?.body || '{}'));
        const created = {
          id: 'pp-new',
          organizationId: orgId,
          periodName: body.periodName || `${body.payrollYear}-${body.payrollMonth}`,
          payrollYear: body.payrollYear,
          payrollMonth: body.payrollMonth,
          periodStart: '2026-05-01',
          periodEnd: '2026-05-31',
          status: 'OPEN',
        };
        periods = [created, ...periods];
        return new Response(JSON.stringify(created), { status: 201 });
      }

      if (url.endsWith(`/api/hr/payroll/runs?organizationId=${orgId}`) && method === 'GET') {
        return new Response(JSON.stringify(runs), { status: 200 });
      }
      if (url.endsWith(`/api/hr/payroll/runs?organizationId=${orgId}`) && method === 'POST') {
        const created = makeRun({ status: 'DRAFT' });
        runs = [created];
        return new Response(JSON.stringify(created), { status: 201 });
      }

      if (url.includes('/api/hr/payroll/runs/pr1/items') && method === 'GET') {
        return new Response(JSON.stringify(items), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/runs/pr1/calculate') && method === 'POST') {
        if (options?.failCalculate) {
          return new Response(JSON.stringify({ message: 'Calculation blocked: period is closed' }), { status: 400 });
        }
        const calc = makeRun({
          status: 'CALCULATED',
          employeeCount: 2,
          failedCount: 1,
          totalEarnings: 70000,
          totalDeductions: 200,
          totalEmployerContributions: 1800,
          totalNetPayable: 69800,
          totalTaxableEarnings: 70000,
        });
        runs = [calc];
        items = calculatedItems;
        return new Response(JSON.stringify(calc), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/runs/pr1/submit') && method === 'POST') {
        const sub = makeRun({ status: 'SUBMITTED', employeeCount: 1, failedCount: 0, totalEarnings: 70000, totalDeductions: 200, totalNetPayable: 69800 });
        runs = [sub];
        return new Response(JSON.stringify(sub), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/runs/pr1/reject') && method === 'POST') {
        const body = JSON.parse(String(init?.body || '{}'));
        const rej = makeRun({ status: 'CALCULATED', employeeCount: 1, failedCount: 0, rejectionReason: body.reason });
        runs = [rej];
        return new Response(JSON.stringify(rej), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/runs/pr1/approve') && method === 'POST') {
        const app = makeRun({ status: 'APPROVED', employeeCount: 1, failedCount: 0, totalEarnings: 70000, totalDeductions: 200, totalNetPayable: 69800 });
        runs = [app];
        return new Response(JSON.stringify(app), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/runs/pr1/finalize') && method === 'POST') {
        const fin = makeRun({ status: 'FINALIZED', employeeCount: 1, failedCount: 0, totalEarnings: 70000, totalDeductions: 200, totalNetPayable: 69800 });
        runs = [fin];
        return new Response(JSON.stringify(fin), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/runs/pr1/cancel') && method === 'POST') {
        const body = JSON.parse(String(init?.body || '{}'));
        const can = makeRun({ status: 'CANCELLED', cancellationReason: body.reason });
        runs = [can];
        return new Response(JSON.stringify(can), { status: 200 });
      }
      if (url.includes('/api/accounting/accounts') && method === 'GET') {
        return new Response(JSON.stringify([
          { id: 'coa-liab', accountCode: '2100', accountName: 'Salaries Payable', accountType: 'LIABILITY', active: true },
          { id: 'coa-bank', accountCode: '1010', accountName: 'HDFC Bank', accountType: 'ASSET', active: true },
        ]), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/accounting/runs/pr1/accrual') && method === 'POST') {
        if (options?.failCalculate) {
          return new Response(JSON.stringify({ message: 'Missing GL account mapping on salary component BASIC' }), { status: 400 });
        }
        return new Response(JSON.stringify({
          id: 'acc1',
          organizationId: orgId,
          payrollRunId: 'pr1',
          journalEntryId: 'je1',
          journalEntryNumber: 'JE-2026-0009',
          postingDate: '2026-04-30',
          postingStatus: 'POSTED',
          netSalaryPayableAccountId: 'coa-liab',
          totalSalaryExpense: 70000,
          totalEmployerContribExpense: 0,
          totalNetSalaryPayable: 69800,
          totalEmployeeDeductionLiability: 200,
          totalEmployerContribPayable: 0,
          totalDebit: 70000,
          totalCredit: 70000,
          postedAt: '2026-04-30T10:00:00Z',
        }), { status: 201 });
      }
      if (url.includes('/api/hr/payroll/accounting/runs/pr1') && method === 'GET') {
        return new Response(JSON.stringify({ message: 'Not found' }), { status: 404 });
      }
      if (url.includes('/api/hr/payroll/disbursements/runs/pr1/payables') && method === 'GET') {
        return new Response(JSON.stringify([
          {
            payrollRunId: 'pr1',
            payrollRunItemId: 'pri1',
            employeeId: 'e1',
            employeeCode: 'EMP-001',
            employeeName: 'Aarav Kulkarni',
            netPayable: 69800,
            paidAmount: 30000,
            reversedAmount: 0,
            outstandingPayable: 39800,
            fullyPaid: false,
          },
        ]), { status: 200 });
      }
      if (url.endsWith(`/api/hr/payroll/disbursements?organizationId=${orgId}`) && method === 'POST') {
        return new Response(JSON.stringify({
          id: 'alloc1',
          organizationId: orgId,
          payrollRunId: 'pr1',
          payrollRunItemId: 'pri1',
          employeeId: 'e1',
          employeeCode: 'EMP-001',
          employeeName: 'Aarav Kulkarni',
          payrollAccountingRecordId: 'acc1',
          paymentVoucherId: 'v1',
          paymentVoucherNumber: 'PAY-2026-0001',
          paymentAccountId: 'coa-bank',
          paymentAmount: 30000,
          paymentDate: '2026-05-01',
          status: 'POSTED',
        }), { status: 201 });
      }
      if (url.includes('/api/hr/payroll/disbursements/alloc1/reverse') && method === 'POST') {
        return new Response(JSON.stringify({
          id: 'alloc1',
          status: 'REVERSED',
          reversalReason: 'Cheque bounced',
        }), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/disbursements/runs/pr1') && method === 'GET') {
        return new Response(JSON.stringify([]), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/reports/runs/pr1/reconciliation') && method === 'GET') {
        return new Response(JSON.stringify({
          payrollRunId: 'pr1',
          periodName: 'April 2026',
          runNumber: 1,
          runStatus: 'FINALIZED',
          accrualStatus: 'POSTED',
          journalEntryNumber: 'JE-2026-0009',
          finalizedPayrollTotal: 69800,
          accruedSalaryExpense: 70000,
          accruedEmployerContribExpense: 0,
          accruedNetSalaryPayable: 69800,
          accruedEmployeeDeductionLiability: 200,
          accruedEmployerContribPayable: 0,
          totalPayments: 30000,
          reversedPayments: 0,
          outstandingSalaryPayable: 39800,
          reconciliationDifference: 0,
          employees: [],
        }), { status: 200 });
      }
      if (url.includes('/api/hr/payroll/runs/pr1') && method === 'GET') {
        return new Response(JSON.stringify(runs[0]), { status: 200 });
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

  it('creates a payroll period, creates and calculates a run, and displays failed employee error & component breakdown', async () => {
    setupFetch();
    renderPayroll();

    await screen.findByText('Payroll Runs');
    fireEvent.click(screen.getByText('Payroll Runs'));

    await screen.findByText('April 2026');

    // Create a new period
    fireEvent.change(screen.getByLabelText(/Period Name/i), { target: { value: 'May 2026' } });
    fireEvent.click(screen.getByRole('button', { name: 'Create Period' }));
    await screen.findByText('Payroll period created.');

    // Create run for April 2026
    const createRunButtons = screen.getAllByRole('button', { name: 'Create Run' });
    fireEvent.click(createRunButtons[createRunButtons.length - 1]);
    await screen.findByText('Payroll run created.');

    // Calculate
    await screen.findByRole('button', { name: 'Calculate' });
    fireEvent.click(screen.getByRole('button', { name: 'Calculate' }));
    await screen.findByText('Payroll run calculated.');

    // Failed item message is visible and submit button is disabled when failedCount > 0
    await screen.findByText('No active salary assignment covers the eligible period');
    expect(screen.getByRole('button', { name: 'Submit for Approval' })).toBeDisabled();

    // Open component breakdown
    fireEvent.click(screen.getByRole('button', { name: 'Breakdown' }));
    await screen.findByText(/Component Breakdown/i);
    expect(screen.getByText(/Basic Salary/)).toBeInTheDocument();
  });

  it('supports rejection reason, approval, and explicit finalization confirmation', async () => {
    const cleanItems = [calculatedItems[0]];
    setupFetch({
      initialRuns: [makeRun({ status: 'SUBMITTED', employeeCount: 1, failedCount: 0, totalEarnings: 70000, totalDeductions: 200, totalNetPayable: 69800 })],
      initialItems: cleanItems,
    });
    renderPayroll();

    await screen.findByText('Payroll Runs');
    fireEvent.click(screen.getByText('Payroll Runs'));
    await screen.findByRole('button', { name: 'Open' });
    fireEvent.click(screen.getByRole('button', { name: 'Open' }));

    // Reject with reason
    await screen.findByRole('button', { name: 'Reject' });
    fireEvent.click(screen.getByRole('button', { name: 'Reject' }));
    fireEvent.change(screen.getByLabelText(/Reason for rejection/i), { target: { value: 'Verify overtime' } });
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Reject' }));
    await screen.findByText('Payroll run rejected back to CALCULATED.');
    expect(screen.getByText('Verify overtime')).toBeInTheDocument();

    // Re-submit -> Approve -> Finalize with confirmation
    fireEvent.click(screen.getByRole('button', { name: 'Submit for Approval' }));
    await screen.findByRole('button', { name: 'Approve' });
    fireEvent.click(screen.getByRole('button', { name: 'Approve' }));
    await screen.findByRole('button', { name: 'Finalize' });

    fireEvent.click(screen.getByRole('button', { name: 'Finalize' }));
    await screen.findByText(/Finalizing locks this payroll run permanently/i);
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Finalize' }));
    await screen.findByText('Payroll run finalized and locked.');
  });

  it('supports run cancellation with reason and displays API calculation errors', async () => {
    setupFetch({
      initialRuns: [makeRun({ status: 'DRAFT' })],
      failCalculate: true,
    });
    renderPayroll();

    await screen.findByText('Payroll Runs');
    fireEvent.click(screen.getByText('Payroll Runs'));
    await screen.findByRole('button', { name: 'Open' });
    fireEvent.click(screen.getByRole('button', { name: 'Open' }));

    await screen.findByRole('button', { name: 'Calculate' });
    fireEvent.click(screen.getByRole('button', { name: 'Calculate' }));
    await screen.findByText('Calculation blocked: period is closed');

    fireEvent.click(screen.getByRole('button', { name: 'Cancel Run' }));
    fireEvent.change(screen.getByLabelText(/Reason for cancellation/i), { target: { value: 'Wrong period' } });
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Cancel' }));
    await screen.findByText('Payroll run cancelled.');
    expect(screen.getByText('Wrong period')).toBeInTheDocument();
  });

  it('blocks MEMBER users from payroll UI and makes zero /api/hr/ calls', async () => {
    const fetchSpy = setupFetch({ role: 'MEMBER' });
    renderPayroll();

    await screen.findByText(/Only organization OWNER and ADMIN users can view or manage employee records/i);
    const hrCalls = fetchSpy.mock.calls.filter(([u]) => {
      const s = String(u);
      return s.includes('/api/hr/') && !s.includes('/api/hr/self-service/');
    });
    expect(hrCalls).toHaveLength(0);
  });

  it('renders Hindi and Marathi translations for Payroll Runs', async () => {
    setupFetch();
    renderPayroll();

    await screen.findByText('Payroll Runs');
    await i18n.changeLanguage('hi');
    await waitFor(() => {
      expect(screen.getByText('पेरोल रन')).toBeInTheDocument();
    });

    await i18n.changeLanguage('mr');
    await waitFor(() => {
      expect(screen.getByText('पेरोल रन')).toBeInTheDocument();
    });
  });

  it('posts GL accrual with confirmation, displays reconciliation, and handles accrual API errors', async () => {
    setupFetch({
      initialRuns: [makeRun({ status: 'FINALIZED', employeeCount: 1, failedCount: 0, totalEarnings: 70000, totalDeductions: 200, totalNetPayable: 69800 })],
      initialItems: [calculatedItems[0]],
    });
    renderPayroll();

    await screen.findByText('Payroll Runs');
    fireEvent.click(screen.getByText('Payroll Runs'));
    await screen.findByRole('button', { name: 'Open' });
    fireEvent.click(screen.getByRole('button', { name: 'Open' }));

    await screen.findByText('Accounting Accrual');
    await screen.findByText('Payroll-to-GL Reconciliation');

    // Select Net Salary Payable Account and post with confirmation
    fireEvent.change(screen.getByLabelText(/Net Salary Payable Account/i), { target: { value: 'coa-liab' } });
    fireEvent.click(screen.getByRole('button', { name: 'Post Accrual to GL' }));
    await screen.findByText(/Post payroll accrual journal entry to General Ledger/i);
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Post Accrual' }));
    await screen.findByText('Payroll accrual posted to General Ledger.');
  });

  it('displays accrual validation error when backend rejects accrual posting', async () => {
    setupFetch({
      initialRuns: [makeRun({ status: 'FINALIZED', employeeCount: 1, failedCount: 0, totalEarnings: 70000, totalDeductions: 200, totalNetPayable: 69800 })],
      initialItems: [calculatedItems[0]],
      failCalculate: true,
    });
    renderPayroll();

    await screen.findByText('Payroll Runs');
    fireEvent.click(screen.getByText('Payroll Runs'));
    await screen.findByRole('button', { name: 'Open' });
    fireEvent.click(screen.getByRole('button', { name: 'Open' }));

    await screen.findByText('Accounting Accrual');
    fireEvent.change(screen.getByLabelText(/Net Salary Payable Account/i), { target: { value: 'coa-liab' } });
    fireEvent.click(screen.getByRole('button', { name: 'Post Accrual to GL' }));
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Post Accrual' }));
    await screen.findByText('Missing GL account mapping on salary component BASIC');
  });
});
