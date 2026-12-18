import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import PayrollAttendancePanel from './PayrollAttendancePanel';

const mockApi = {
  getPayrollAttendancePolicy: vi.fn().mockResolvedValue({
    enabled: false,
    deductUnpaidLeave: true,
    deductAbsent: true,
    halfDayLopFactor: 0.5,
    missingAttendanceTreatment: 'IGNORE',
  }),
  savePayrollAttendancePolicy: vi.fn().mockResolvedValue({ enabled: true }),
  listPayrollAttendanceSnapshots: vi.fn().mockResolvedValue([
    {
      id: 'snap-1',
      employeeCode: 'F001',
      employeeName: 'Neha Verma',
      presentDays: 20,
      absentDays: 1,
      paidLeaveDays: 0,
      unpaidLeaveDays: 0,
      halfDays: 0,
      holidayDays: 1,
      weeklyOffDays: 4,
      lopDays: 1,
      grossBeforeLop: '30000.00',
      lopAmount: '1000.00',
      grossAfterLop: '29000.00',
      locked: true,
    },
  ]),
  refreshPayrollAttendanceSnapshots: vi.fn().mockResolvedValue([]),
};

vi.mock('../../context/AuthContext', () => ({
  useAuth: () => ({ activeOrgId: 'org-1' }),
}));

vi.mock('../../hooks/useHrApi', () => ({
  useHrApi: () => mockApi,
}));

vi.mock('react-i18next', () => ({
  useTranslation: () => ({ t: (_k: string, d?: string) => d || _k }),
}));

describe('PayrollAttendancePanel', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('loads and saves policy and renders locked snapshot row', async () => {
    const onSuccess = vi.fn();
    render(<PayrollAttendancePanel onError={vi.fn()} onSuccess={onSuccess} />);

    await waitFor(() => {
      expect(mockApi.getPayrollAttendancePolicy).toHaveBeenCalledWith('org-1');
    });

    fireEvent.click(screen.getByRole('button', { name: 'Save Policy' }));
    await waitFor(() => {
      expect(mockApi.savePayrollAttendancePolicy).toHaveBeenCalled();
      expect(onSuccess).toHaveBeenCalled();
    });

    fireEvent.change(screen.getByPlaceholderText('Payroll Run ID (UUID)'), { target: { value: 'run-1' } });
    fireEvent.click(screen.getByRole('button', { name: 'Load Snapshots' }));

    await waitFor(() => {
      expect(screen.getByText(/F001 · Neha Verma/)).toBeInTheDocument();
      expect(screen.getByText('LOCKED')).toBeInTheDocument();
    });
  });
});
