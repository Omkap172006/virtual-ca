import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import AttendanceStage15EPanels from './AttendanceStage15EPanels';

const mockApi = {
  listAttendanceImportBatches: vi.fn().mockResolvedValue([
    {
      id: 'b-1',
      fileName: 'sep.csv',
      totalRows: 10,
      acceptedRows: 8,
      rejectedRows: 1,
      skippedRows: 1,
      duplicateRows: 0,
    },
  ]),
  listAttendanceImportBatchRows: vi.fn().mockResolvedValue([]),
  previewAttendanceCsv: vi.fn().mockResolvedValue({
    totalRows: 2,
    acceptedRows: 1,
    rejectedRows: 1,
    skippedRows: 0,
    duplicateRows: 0,
    rows: [
      { rowNumber: 2, employeeCode: 'E001', attendanceDate: '2026-09-01', status: 'PRESENT', rowStatus: 'ACCEPTED', errorMessage: null },
      { rowNumber: 3, employeeCode: 'BAD', attendanceDate: '2026-09-01', status: 'PRESENT', rowStatus: 'REJECTED', errorMessage: 'Employee not found' },
    ],
  }),
  commitAttendanceCsv: vi.fn().mockResolvedValue({ totalRows: 1, acceptedRows: 1, rejectedRows: 0, skippedRows: 0, duplicateRows: 0, rows: [] }),
  listAttendanceCorrections: vi.fn().mockResolvedValue([
    {
      id: 'c-1',
      attendanceDate: '2026-09-01',
      employeeCode: 'E001',
      employeeName: 'Aarav Mehta',
      originalStatus: 'ABSENT',
      correctedStatus: 'PRESENT',
      originalWorkedMinutes: 0,
      correctedWorkedMinutes: 540,
      reason: 'Biometric sync delay',
      correctedByEmail: 'owner@test.com',
    },
  ]),
  correctAttendanceRecord: vi.fn().mockResolvedValue({}),
  getAttendanceReport: vi.fn().mockResolvedValue([
    { departmentName: 'Engineering', presentDays: 12, absentDays: 1, halfDays: 0, paidLeaveDays: 0, unpaidLeaveDays: 0, holidayDays: 1, weeklyOffDays: 4, totalWorkedMinutes: 6480 },
  ]),
  downloadPayrollExport: vi.fn().mockResolvedValue(new Blob(['ok'])),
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

describe('AttendanceStage15EPanels', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('previews CSV validation results and renders batch history', async () => {
    render(<AttendanceStage15EPanels mode="import" departments={[]} onError={vi.fn()} onSuccess={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByText('sep.csv')).toBeInTheDocument();
    });

    fireEvent.change(screen.getByPlaceholderText(/Paste CSV content/), {
      target: { value: 'employee_code,attendance_date,status\nE001,2026-09-01,PRESENT' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Preview & Validate' }));

    await waitFor(() => {
      expect(mockApi.previewAttendanceCsv).toHaveBeenCalled();
      expect(screen.getByText('Employee not found')).toBeInTheDocument();
    });
  });

  it('renders immutable correction history and department report', async () => {
    const { rerender } = render(
      <AttendanceStage15EPanels mode="corrections" departments={[]} onError={vi.fn()} onSuccess={vi.fn()} />
    );

    await waitFor(() => {
      expect(screen.getByText('Biometric sync delay')).toBeInTheDocument();
    });

    rerender(<AttendanceStage15EPanels mode="reports" departments={[]} onError={vi.fn()} onSuccess={vi.fn()} />);

    await waitFor(() => {
      expect(screen.getByText('Engineering')).toBeInTheDocument();
    });
  });
});
