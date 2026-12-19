import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import PeriodCloseChecklistPanel from './PeriodCloseChecklistPanel';

const mockRequest = vi.fn();

vi.mock('../../context/AuthContext', () => ({
  useAuth: () => ({ activeOrgId: 'org-1' }),
}));

vi.mock('../../hooks/useApi', () => ({
  useApi: () => ({ request: mockRequest }),
}));

vi.mock('react-i18next', () => ({
  useTranslation: () => ({ t: (_k: string, d?: string) => d || _k }),
}));

describe('PeriodCloseChecklistPanel', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('evaluates readiness and acknowledges a warning item', async () => {
    mockRequest
      .mockRejectedValueOnce(new Error('Not found')) // initial GET
      .mockResolvedValueOnce({
        id: 'chk-1',
        accountingPeriodId: 'p-1',
        periodName: 'April 2026',
        status: 'IN_PROGRESS',
        blockerFailCount: 0,
        unacknowledgedWarningCount: 1,
        acknowledgedWarningCount: 0,
        passCount: 7,
        infoCount: 1,
        lastEvaluatedAt: '2026-12-19T12:00:00Z',
        items: [
          {
            id: 'item-1',
            checkCode: 'GST_DRAFT_DOCUMENTS',
            title: 'Draft GST Documents',
            description: 'Review draft GST documents.',
            category: 'GST',
            severity: 'WARNING',
            status: 'WARNING',
            affectedRecordCount: 2,
            evaluationDetails: '2 draft GST document(s) remain unposted.',
            evaluatedAt: '2026-12-19T12:00:00Z',
          },
        ],
      })
      .mockResolvedValueOnce({
        id: 'chk-1',
        accountingPeriodId: 'p-1',
        periodName: 'April 2026',
        status: 'READY',
        blockerFailCount: 0,
        unacknowledgedWarningCount: 0,
        acknowledgedWarningCount: 1,
        passCount: 7,
        infoCount: 1,
        lastEvaluatedAt: '2026-12-19T12:01:00Z',
        items: [
          {
            id: 'item-1',
            checkCode: 'GST_DRAFT_DOCUMENTS',
            title: 'Draft GST Documents',
            description: 'Review draft GST documents.',
            category: 'GST',
            severity: 'WARNING',
            status: 'ACKNOWLEDGED',
            affectedRecordCount: 2,
            evaluationDetails: '2 draft GST document(s) remain unposted.',
            evaluatedAt: '2026-12-19T12:00:00Z',
            acknowledgementReason: 'Deferred to May period',
          },
        ],
      });

    render(
      <PeriodCloseChecklistPanel
        financialYears={[
          {
            id: 'fy-1',
            organizationId: 'org-1',
            yearName: 'FY 2026-27',
            startDate: '2026-04-01',
            endDate: '2027-03-31',
            isClosed: false,
            periods: [
              { id: 'p-1', financialYearId: 'fy-1', periodNumber: 1, periodName: 'April 2026', startDate: '2026-04-01', endDate: '2026-04-30', isClosed: false },
            ],
          },
        ]}
      />
    );

    fireEvent.change(screen.getByLabelText('Select Accounting Period'), { target: { value: 'p-1' } });
    fireEvent.click(screen.getByRole('button', { name: 'Evaluate Readiness' }));

    await waitFor(() => {
      expect(screen.getByText('Draft GST Documents')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: 'Acknowledge' }));
    fireEvent.change(screen.getByPlaceholderText(/Mandatory reason/), { target: { value: 'Deferred to May period' } });
    fireEvent.click(screen.getByRole('button', { name: 'Confirm' }));

    await waitFor(() => {
      expect(screen.getByText(/Deferred to May period/)).toBeInTheDocument();
      expect(screen.getByText('ACKNOWLEDGED')).toBeInTheDocument();
    });
  });
});
