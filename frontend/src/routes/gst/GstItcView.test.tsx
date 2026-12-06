import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../context/AuthContext';
import TaxCompliance from '../TaxCompliance';
import i18n from '../../i18n';

describe('TaxCompliance ITC Register & Reconciliation UI', () => {
  const orgId = '11111111-1111-1111-1111-111111111111';
  const period1 = '22222222-2222-2222-2222-222222222221';
  const period2 = '22222222-2222-2222-2222-222222222222';

  const baseEntry = {
    id: 'entry-1',
    returnPeriodId: period1,
    sourceDocumentId: 'doc-1',
    sourceDocumentLineId: 'line-1',
    sourceDocumentNumber: 'BILL-2026-0001',
    sourceDocumentDate: '2026-04-10',
    supplierName: 'Pune Wholesale',
    supplierGstin: '27AAACP1234A1Z5',
    taxableValue: 1000,
    entryType: 'ELIGIBLE_PURCHASE',
    accountingItcEligible: true,
    statutoryStatus: 'PENDING_REVIEW',
    gstr2bMatchStatus: 'UNMATCHED',
    reverseCharge: false,
    cgstAmount: 90,
    sgstAmount: 90,
    igstAmount: 0,
    cessAmount: 0,
    reversedCgstAmount: 0,
    reversedSgstAmount: 0,
    reversedIgstAmount: 0,
    reversedCessAmount: 0,
    reclaimedCgstAmount: 0,
    reclaimedSgstAmount: 0,
    reclaimedIgstAmount: 0,
    reclaimedCessAmount: 0,
    netCgstAmount: 90,
    netSgstAmount: 90,
    netIgstAmount: 0,
    netCessAmount: 0,
  };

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
    vi.spyOn(window, 'confirm').mockReturnValue(true);
  });

  const setupFetchMock = (
    role: 'OWNER' | 'MEMBER' = 'OWNER',
    customHandler?: (url: string, init?: RequestInit) => Response | Promise<Response> | null
  ) => {
    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = typeof input === 'string' ? input : input.toString();

      if (customHandler) {
        const res = await customHandler(url, init);
        if (res) return res;
      }

      if (url.includes('/api/auth/me')) {
        return new Response(
          JSON.stringify({ id: 'u1', fullName: 'Owner', email: 'owner@virtualca.com' }),
          { status: 200 }
        );
      }
      if (url.includes('/api/organizations')) {
        return new Response(
          JSON.stringify([{ id: orgId, businessName: 'Sahyadri Retail', currentRole: role }]),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/settings') || url.includes('/api/accounting/accounts') || url.includes('/api/gst/tax-rates') || url.includes('/api/gst/hsn-sac')) {
        return new Response(JSON.stringify(url.includes('/settings') ? null : []), { status: 200 });
      }
      if (url.includes('/api/gst/returns/periods')) {
        return new Response(
          JSON.stringify([
            {
              id: period1,
              organizationId: orgId,
              periodCode: '2026-04',
              filingFrequency: 'MONTHLY',
              startDate: '2026-04-01',
              endDate: '2026-04-30',
              status: 'OPEN',
            },
            {
              id: period2,
              organizationId: orgId,
              periodCode: '2026-05',
              filingFrequency: 'MONTHLY',
              startDate: '2026-05-01',
              endDate: '2026-05-31',
              status: 'OPEN',
            },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/itc/register')) {
        const u = new URL(url, 'http://localhost');
        const rp = u.searchParams.get('returnPeriodId');
        const pg = Number(u.searchParams.get('page') || '0');
        return new Response(
          JSON.stringify({
            returnPeriodId: rp,
            periodCode: rp === period2 ? '2026-05' : '2026-04',
            totalGrossCgst: 90,
            totalGrossSgst: 90,
            totalGrossIgst: 0,
            totalGrossCess: 0,
            totalReversedCgst: 0,
            totalReversedSgst: 0,
            totalReversedIgst: 0,
            totalReversedCess: 0,
            totalReclaimedCgst: 0,
            totalReclaimedSgst: 0,
            totalReclaimedIgst: 0,
            totalReclaimedCess: 0,
            totalNetCgst: 90,
            totalNetSgst: 90,
            totalNetIgst: 0,
            totalNetCess: 0,
            eligibleCgst: 45,
            eligibleSgst: 45,
            eligibleIgst: 0,
            eligibleCess: 0,
            pendingReviewCgst: 45,
            pendingReviewSgst: 45,
            pendingReviewIgst: 0,
            pendingReviewCess: 0,
            ineligibleCgst: 0,
            ineligibleSgst: 0,
            ineligibleIgst: 0,
            ineligibleCess: 0,
            entries: {
              content: rp === period2 ? [] : [baseEntry],
              page: pg,
              size: 20,
              totalElements: rp === period2 ? 0 : 25,
              totalPages: rp === period2 ? 0 : 2,
              last: pg >= 1,
            },
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/itc/adjustments')) {
        if (init?.method === 'POST') {
          const body = JSON.parse(String(init.body || '{}'));
          return new Response(
            JSON.stringify({
              id: 'adj-1',
              ...body,
              createdAt: '2026-04-15T10:00:00Z',
            }),
            { status: 201 }
          );
        }
        return new Response(
          JSON.stringify({
            content: [
              {
                id: 'adj-0',
                returnPeriodId: period1,
                entryType: 'REVERSAL_RULE_37',
                cgstAmount: 10,
                sgstAmount: 10,
                igstAmount: 0,
                cessAmount: 0,
                gstr2bMatchStatus: 'MISMATCH',
                reason: 'Initial rule 37 check',
                notes: 'Auto note',
                createdAt: '2026-04-12T10:00:00Z',
              },
            ],
            page: 0,
            size: 20,
            totalElements: 1,
            totalPages: 1,
            last: true,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/review')) {
        return new Response(
          JSON.stringify({ ...baseEntry, gstr2bMatchStatus: 'MATCHED', statutoryStatus: 'ELIGIBLE' }),
          { status: 200 }
        );
      }
      return new Response(JSON.stringify({}), { status: 200 });
    });

    vi.stubGlobal('fetch', fetchMock);
    return fetchMock;
  };

  const renderPage = () =>
    render(
      <MemoryRouter>
        <AuthProvider>
          <TaxCompliance />
        </AuthProvider>
      </MemoryRouter>
    );

  it('renders ITC dashboard, register, pagination, search/filters, and hides mutations for MEMBER', async () => {
    const fetchMock = setupFetchMock('MEMBER');
    renderPage();

    fireEvent.click(await screen.findByRole('tab', { name: /ITC Register & Reconciliation/i }));

    expect(await screen.findByText('BILL-2026-0001')).toBeInTheDocument();
    expect(screen.getByText('Pune Wholesale')).toBeInTheDocument();
    expect(screen.getByText('Initial rule 37 check')).toBeInTheDocument();

    // MEMBER cannot see Sync, Record ITC Adjustment, Review, or Adjust buttons
    expect(screen.queryByRole('button', { name: /Sync Posted Purchases/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /\+ Record ITC Adjustment/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /^Review$/i })).not.toBeInTheDocument();

    // Pagination Next calls page=1
    fireEvent.click(screen.getByRole('button', { name: /^Next$/i }));
    await waitFor(() => {
      expect(
        fetchMock.mock.calls.some(
          ([u]) => typeof u === 'string' && u.includes('/api/gst/itc/register') && u.includes('page=1')
        )
      ).toBe(true);
    });

    // Search filter
    fireEvent.change(screen.getByPlaceholderText(/Search document # or supplier/i), {
      target: { value: 'NonExistent' },
    });
    expect(await screen.findByText(/No ITC entries found for this period/i)).toBeInTheDocument();

    // Switch period -> empty period2
    fireEvent.change(screen.getByLabelText(/Return Period/i), { target: { value: period2 } });
    await waitFor(() => {
      expect(
        fetchMock.mock.calls.some(
          ([u]) => typeof u === 'string' && u.includes(`returnPeriodId=${period2}`)
        )
      ).toBe(true);
    });
  });

  it('allows OWNER to update GSTR-2B review and record immutable ITC adjustment with X-Org-Id', async () => {
    const fetchMock = setupFetchMock('OWNER');
    renderPage();

    fireEvent.click(await screen.findByRole('tab', { name: /ITC Register & Reconciliation/i }));
    expect(await screen.findByText('BILL-2026-0001')).toBeInTheDocument();

    // Review flow
    fireEvent.click(screen.getByRole('button', { name: /^Review$/i }));
    fireEvent.change(screen.getByLabelText(/GSTR-2B Match/i, { selector: '#review-match' }), {
      target: { value: 'MATCHED' },
    });
    fireEvent.change(screen.getByLabelText(/Statutory Status/i, { selector: '#review-stat' }), {
      target: { value: 'ELIGIBLE' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Save Review/i }));

    expect(await screen.findByText(/Updated ITC review & GSTR-2B match status/i)).toBeInTheDocument();

    // Adjustment flow
    fireEvent.click(screen.getByRole('button', { name: /^Adjust$/i }));
    fireEvent.change(screen.getByLabelText(/Reason/i, { selector: '#adj-reason' }), {
      target: { value: '180-day overdue reversal' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Confirm & Record Adjustment/i }));

    expect(await screen.findByText(/Recorded immutable ITC adjustment/i)).toBeInTheDocument();
    const adjPost = fetchMock.mock.calls.find(
      ([u, init]) =>
        typeof u === 'string' &&
        u.includes('/api/gst/itc/adjustments') &&
        init?.method === 'POST'
    );
    expect(adjPost).toBeDefined();
    const headers = adjPost![1]?.headers as Record<string, string>;
    expect(headers['X-Org-Id']).toBe(orgId);
  });

  it('displays API errors and renders Hindi and Marathi translations', async () => {
    setupFetchMock('OWNER', (url) => {
      if (url.includes('/api/gst/itc/register')) {
        return new Response(JSON.stringify({ message: 'Forbidden ITC access' }), { status: 403 });
      }
      return null;
    });

    renderPage();
    fireEvent.click(await screen.findByRole('tab', { name: /ITC Register & Reconciliation/i }));
    expect(await screen.findByText(/Forbidden ITC access/i)).toBeInTheDocument();

    await i18n.changeLanguage('hi');
    expect(
      await screen.findByText('इनपुट टैक्स क्रेडिट (ITC) रजिस्टर और मिलान')
    ).toBeInTheDocument();

    await i18n.changeLanguage('mr');
    expect(
      await screen.findByText('इनपुट टॅक्स क्रेडिट (ITC) नोंदवही आणि जुळवणी')
    ).toBeInTheDocument();
  });
});
