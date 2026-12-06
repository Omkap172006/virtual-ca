import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../context/AuthContext';
import TaxCompliance from '../TaxCompliance';
import i18n from '../../i18n';

describe('TaxCompliance GSTR-1, GSTR-3B & Reconciliation UI', () => {
  const orgId = '11111111-1111-1111-1111-111111111111';
  const period1 = '22222222-2222-2222-2222-222222222221';
  const period2 = '22222222-2222-2222-2222-222222222222';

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
    state?: { gstr1Status?: string; gstr3bStatus?: string }
  ) => {
    let gstr1Status = state?.gstr1Status || 'DRAFT';
    const gstr3bStatus = state?.gstr3bStatus || 'DRAFT';

    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = typeof input === 'string' ? input : input.toString();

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
      if (
        url.includes('/api/gst/settings') ||
        url.includes('/api/accounting/accounts') ||
        url.includes('/api/gst/tax-rates') ||
        url.includes('/api/gst/hsn-sac')
      ) {
        return new Response(
          JSON.stringify(url.includes('/settings') ? { id: 's1', filingFrequency: 'MONTHLY' } : []),
          { status: 200 }
        );
      }
      if (url.includes('/api/accounting/financial-years')) {
        return new Response(
          JSON.stringify([
            { id: 'fy-2026', yearName: 'FY 2026-27', startDate: '2026-04-01', endDate: '2027-03-31', isClosed: false },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/returns/periods/generate')) {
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
          ]),
          { status: 201 }
        );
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
      if (url.includes('/api/gst/returns/gstr1/generate')) {
        gstr1Status = 'DRAFT';
        return new Response(
          JSON.stringify({
            id: 'sub-g1-2',
            organizationId: orgId,
            returnPeriodId: period1,
            returnType: 'GSTR1',
            revisionNumber: 2,
            status: 'DRAFT',
          }),
          { status: 201 }
        );
      }
      if (url.includes('/api/gst/returns/gstr1/recalculate')) {
        return new Response(
          JSON.stringify({
            id: 'sub-g1-2',
            organizationId: orgId,
            returnPeriodId: period1,
            returnType: 'GSTR1',
            revisionNumber: 2,
            status: 'DRAFT',
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/returns/gstr1/finalize')) {
        gstr1Status = 'FINALIZED';
        return new Response(
          JSON.stringify({
            id: 'sub-g1-2',
            organizationId: orgId,
            returnPeriodId: period1,
            returnType: 'GSTR1',
            revisionNumber: 2,
            status: 'FINALIZED',
            filingReference: 'ARN-999',
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/returns/gstr1')) {
        return new Response(
          JSON.stringify({
            returnPeriodId: period1,
            periodCode: '2026-04',
            startDate: '2026-04-01',
            endDate: '2026-04-30',
            b2bSupplies: [
              {
                documentId: 'd1',
                documentNumber: 'INV-2026-0001',
                documentDate: '2026-04-10',
                receiverGstin: '27AAACP1234A1Z5',
                receiverName: 'Acme Corp',
                placeOfSupplyStateCode: '27',
                supplyType: 'INTRA_STATE',
                reverseCharge: false,
                taxableValue: 1000,
                cgst: 90,
                sgst: 90,
                igst: 0,
                cess: 0,
                invoiceValue: 1180,
              },
            ],
            b2cLargeSupplies: [],
            b2cSmallSupplies: [],
            creditDebitNotes: [],
            hsnSummary: [
              {
                hsnSacCode: '998314',
                taxRatePercent: 18,
                totalQuantity: 1,
                taxableValue: 1000,
                cgst: 90,
                sgst: 90,
                igst: 0,
                cess: 0,
              },
            ],
            documentSummary: [
              {
                documentType: 'SALES_INVOICE',
                totalIssuedCount: 1,
                postedCount: 1,
                cancelledCount: 0,
                reversedCount: 0,
                minDocumentNumber: 'INV-2026-0001',
                maxDocumentNumber: 'INV-2026-0001',
              },
            ],
            unsupportedOrIncompleteSupplies: [
              {
                documentId: 'd-exp',
                documentNumber: 'INV-EXP-1',
                documentType: 'SALES_INVOICE',
                status: 'POSTED',
                supplyCategory: 'ZERO_RATED_EXPORT',
                reason: 'Non-taxable supply category (ZERO_RATED_EXPORT) requires dedicated export/exempt GSTR-1 section',
              },
            ],
            totalTaxableValue: 1000,
            totalCgst: 90,
            totalSgst: 90,
            totalIgst: 0,
            totalCess: 0,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/returns/gstr3b')) {
        return new Response(
          JSON.stringify({
            returnPeriodId: period1,
            periodCode: '2026-04',
            startDate: '2026-04-01',
            endDate: '2026-04-30',
            table31: {
              outwardTaxableSupplies: { taxableValue: 1000, igst: 0, cgst: 90, sgst: 90, cess: 0 },
              outwardZeroRatedSupplies: { taxableValue: 0, igst: 0, cgst: 0, sgst: 0, cess: 0 },
              outwardNilExemptNonGstSupplies: { taxableValue: 0, igst: 0, cgst: 0, sgst: 0, cess: 0 },
              inwardReverseChargeSupplies: { taxableValue: 0, igst: 0, cgst: 0, sgst: 0, cess: 0 },
            },
            table32: { unregisteredInterStateTaxableValue: 0, unregisteredInterStateIgst: 0 },
            table4: {
              rcmEligibleItcCgst: 0,
              rcmEligibleItcSgst: 0,
              rcmEligibleItcIgst: 0,
              rcmEligibleItcCess: 0,
              otherEligibleItcCgst: 50,
              otherEligibleItcSgst: 50,
              otherEligibleItcIgst: 0,
              otherEligibleItcCess: 0,
              reversedItcCgst: 0,
              reversedItcSgst: 0,
              reversedItcIgst: 0,
              reversedItcCess: 0,
              netClaimableItcCgst: 50,
              netClaimableItcSgst: 50,
              netClaimableItcIgst: 0,
              netClaimableItcCess: 0,
              pendingReviewItcCgst: 20,
              pendingReviewItcSgst: 20,
              pendingReviewItcIgst: 0,
              pendingReviewItcCess: 0,
              ineligibleItcCgst: 0,
              ineligibleItcSgst: 0,
              ineligibleItcIgst: 0,
              ineligibleItcCess: 0,
            },
            table5: { inwardExemptSupplies: 0, inwardNilRatedSupplies: 0, inwardNonGstSupplies: 0 },
            table61Utilization: {
              igstPaidByIgstItc: 0,
              cgstPaidByIgstItc: 0,
              sgstPaidByIgstItc: 0,
              cgstPaidByCgstItc: 50,
              igstPaidByCgstItc: 0,
              sgstPaidBySgstItc: 50,
              igstPaidBySgstItc: 0,
              cessPaidByCessItc: 0,
              totalItcUtilized: 100,
              cashPayableOutputCgst: 40,
              cashPayableOutputSgst: 40,
              cashPayableOutputIgst: 0,
              cashPayableOutputCess: 0,
              cashPayableRcmCgst: 0,
              cashPayableRcmSgst: 0,
              cashPayableRcmIgst: 0,
              cashPayableRcmCess: 0,
              totalCashPayable: 80,
              remainingItcCgst: 0,
              remainingItcSgst: 0,
              remainingItcIgst: 0,
              remainingItcCess: 0,
            },
            statutoryReviewComplete: false,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/returns/reconciliation')) {
        return new Response(
          JSON.stringify({
            returnPeriodId: period1,
            periodCode: '2026-04',
            allMatched: false,
            lines: [
              {
                taxHead: 'Output CGST (incl. RCM)',
                glAccountId: 'a1',
                accountingLedgerBalance: 90,
                statutoryReturnAmount: 90,
                difference: 0,
                status: 'MATCHED',
                sourceDocumentIds: ['d1'],
              },
              {
                taxHead: 'Input CGST (Eligible ITC)',
                glAccountId: 'a2',
                accountingLedgerBalance: 70,
                statutoryReturnAmount: 50,
                difference: 20,
                status: 'MISMATCH',
                sourceDocumentIds: ['p1'],
              },
              {
                taxHead: 'Output Cess (incl. RCM)',
                glAccountId: null,
                accountingLedgerBalance: 0,
                statutoryReturnAmount: 0,
                difference: 0,
                status: 'UNMAPPED',
                sourceDocumentIds: [],
              },
            ],
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/returns/history')) {
        return new Response(
          JSON.stringify([
            {
              id: 'sub-g1-2',
              organizationId: orgId,
              returnPeriodId: period1,
              returnType: 'GSTR1',
              revisionNumber: 2,
              status: gstr1Status,
              payloadJson: '{"periodCode":"2026-04","totalTaxableValue":1000}',
              filingReference: gstr1Status === 'FINALIZED' ? 'ARN-999' : null,
              generatedAt: '2026-04-30T10:00:00Z',
            },
            {
              id: 'sub-g1-1',
              organizationId: orgId,
              returnPeriodId: period1,
              returnType: 'GSTR1',
              revisionNumber: 1,
              status: 'SUPERSEDED',
              payloadJson: '{"periodCode":"2026-04"}',
              generatedAt: '2026-04-29T10:00:00Z',
            },
            {
              id: 'sub-g3b-1',
              organizationId: orgId,
              returnPeriodId: period1,
              returnType: 'GSTR3B',
              revisionNumber: 1,
              status: gstr3bStatus,
              payloadJson: '{"periodCode":"2026-04"}',
              generatedAt: '2026-04-30T11:00:00Z',
            },
          ]),
          { status: 200 }
        );
      }

      void init;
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

  it('renders GSTR-1 sections, unsupported warnings, and supports recalculate and finalize with independent status', async () => {
    setupFetchMock('OWNER', { gstr1Status: 'DRAFT', gstr3bStatus: 'DRAFT' });
    renderPage();

    fireEvent.click(await screen.findByRole('tab', { name: /GSTR-1 Preparation/i }));

    expect(await screen.findByText('INV-2026-0001')).toBeInTheDocument();
    expect(screen.getByText('Acme Corp')).toBeInTheDocument();
    expect(screen.getByText('998314')).toBeInTheDocument();
    expect(screen.getByText('INV-EXP-1')).toBeInTheDocument();

    // Recalculate draft
    fireEvent.click(screen.getByRole('button', { name: /Recalculate Draft/i }));
    expect(await screen.findByText(/GSTR-1 rev 2 DRAFT/i)).toBeInTheDocument();

    // Finalize GSTR-1 -> buttons become disabled
    fireEvent.change(screen.getByPlaceholderText(/Optional reference \/ ARN/i), {
      target: { value: 'ARN-999' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Finalize Internal Return/i }));
    expect(await screen.findByText(/GSTR-1 rev 2 FINALIZED/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Finalize Internal Return/i })).toBeDisabled();

    // Switch to GSTR-3B -> GSTR-3B is still DRAFT (independent lifecycle!)
    fireEvent.click(screen.getByRole('tab', { name: /GSTR-3B Preparation/i }));
    expect(await screen.findByText(/Table 3.1/i)).toBeInTheDocument();
    expect(screen.getByText(/Statutory ITC review is incomplete/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Finalize Internal Return/i })).not.toBeDisabled();
  });

  it('renders GL reconciliation MATCHED/MISMATCH/UNMAPPED, revision history, snapshot viewer, and hides mutations for MEMBER', async () => {
    setupFetchMock('MEMBER');
    renderPage();

    // Check MEMBER cannot see GSTR-1 mutations
    fireEvent.click(await screen.findByRole('tab', { name: /GSTR-1 Preparation/i }));
    expect(await screen.findByText('INV-2026-0001')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Finalize Internal Return/i })).not.toBeInTheDocument();

    // Check Reconciliation & History tab
    fireEvent.click(screen.getByRole('tab', { name: /Reconciliation & History/i }));
    expect(await screen.findByText('Output CGST (incl. RCM)')).toBeInTheDocument();
    expect(screen.getByText('Input CGST (Eligible ITC)')).toBeInTheDocument();
    expect(screen.getByText('Output Cess (incl. RCM)')).toBeInTheDocument();

    // Filter reconciliation to MISMATCH
    fireEvent.change(screen.getByLabelText(/Status/i, { selector: '#recon-status-filter' }), {
      target: { value: 'MISMATCH' },
    });
    expect(screen.queryByText('Output CGST (incl. RCM)')).not.toBeInTheDocument();
    expect(screen.getByText('Input CGST (Eligible ITC)')).toBeInTheDocument();

    // Inspect stored snapshot
    const inspectBtns = screen.getAllByRole('button', { name: /Inspect Snapshot/i });
    fireEvent.click(inspectBtns[0]);
    expect(await screen.findByText(/"totalTaxableValue":1000/)).toBeInTheDocument();

    // Verify Hindi & Marathi translations
    await i18n.changeLanguage('hi');
    expect(await screen.findByText('जनरल लेजर बनाम वैधानिक रिटर्न मिलान')).toBeInTheDocument();
    await i18n.changeLanguage('mr');
    expect(await screen.findByText('जनरल लेजर विरुद्ध वैधानिक रिटर्न जुळवणी')).toBeInTheDocument();
  });

  it('allows OWNER to generate GST return periods and hides generator from MEMBER', async () => {
    const fetchMock = setupFetchMock('OWNER');
    renderPage();

    fireEvent.click(await screen.findByRole('tab', { name: /GSTR-1 Preparation/i }));
    fireEvent.click(await screen.findByRole('button', { name: /\+ Generate Return Periods/i }));

    expect(await screen.findByText(/FY 2026-27/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /^Generate Periods$/i }));

    expect(await screen.findByText(/GST return periods refreshed successfully/i)).toBeInTheDocument();
    expect(
      fetchMock.mock.calls.some(
        ([u, init]) =>
          typeof u === 'string' &&
          u.includes('/api/gst/returns/periods/generate') &&
          u.includes('financialYearId=fy-2026') &&
          init?.method === 'POST'
      )
    ).toBe(true);
  });

  it('hides return period generator from MEMBER role', async () => {
    setupFetchMock('MEMBER');
    renderPage();

    fireEvent.click(await screen.findByRole('tab', { name: /GSTR-1 Preparation/i }));
    expect(await screen.findByText('INV-2026-0001')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /\+ Generate Return Periods/i })).not.toBeInTheDocument();
  });
});
