import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import AttendanceManagementView from './AttendanceManagementView';

const mockApi = {
  listWorkShifts: vi.fn().mockResolvedValue([
    {
      id: 'shift-1',
      code: 'GEN',
      name: 'General Shift',
      startTime: '09:30:00',
      endTime: '18:30:00',
      overnight: false,
      timezone: 'Asia/Kolkata',
      fullDayMinMinutes: 480,
      halfDayMinMinutes: 240,
      weeklyOffDays: ['SUNDAY'],
      active: true,
    },
  ]),
  listShiftAssignments: vi.fn().mockResolvedValue([]),
  getDailyAttendance: vi.fn().mockResolvedValue([
    {
      id: 'att-1',
      employeeCode: 'E001',
      employeeName: 'Riya Patel',
      shiftCode: 'GEN',
      status: 'PRESENT',
      workedMinutes: 540,
      lateMinutes: 0,
      earlyDepartureMinutes: 0,
      source: 'MANUAL',
      remarks: 'On time',
    },
  ]),
  getMonthlyAttendanceSummary: vi.fn().mockResolvedValue([]),
  createWorkShift: vi.fn().mockResolvedValue({}),
  setWorkShiftActive: vi.fn().mockResolvedValue({}),
  assignWorkShift: vi.fn().mockResolvedValue({}),
  createAttendanceRecord: vi.fn().mockResolvedValue({}),
  syncAttendanceLeaveHolidays: vi.fn().mockResolvedValue({
    createdCount: 2,
    updatedCount: 0,
    removedStaleCount: 0,
    skippedManualConflictCount: 1,
    skippedPartialLeaveCount: 0,
  }),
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

describe('AttendanceManagementView', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders daily attendance grid and switches to work shifts tab', async () => {
    render(
      <AttendanceManagementView
        employees={[]}
        departments={[]}
        onError={vi.fn()}
        onSuccess={vi.fn()}
      />
    );

    await waitFor(() => {
      expect(screen.getByText(/E001 · Riya Patel/)).toBeInTheDocument();
      expect(screen.getAllByText('PRESENT').length).toBeGreaterThanOrEqual(2);
    });

    fireEvent.click(screen.getByRole('button', { name: 'Work Shifts' }));
    await waitFor(() => {
      expect(screen.getByText('General Shift')).toBeInTheDocument();
      expect(screen.getByText(/Asia\/Kolkata/)).toBeInTheDocument();
    });
  });

  it('runs leave and holiday sync and renders summary', async () => {
    const onSuccess = vi.fn();
    render(
      <AttendanceManagementView
        employees={[]}
        departments={[]}
        onError={vi.fn()}
        onSuccess={onSuccess}
      />
    );

    fireEvent.click(screen.getByRole('button', { name: 'Leave & Holiday Sync' }));
    fireEvent.click(screen.getByRole('button', { name: 'Run Sync' }));

    await waitFor(() => {
      expect(mockApi.syncAttendanceLeaveHolidays).toHaveBeenCalled();
      expect(screen.getByText(/Created: 2/)).toBeInTheDocument();
      expect(onSuccess).toHaveBeenCalled();
    });
  });
});
