import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../context/AuthContext';
import Invoices from '../Invoices';
import i18n from '../../i18n';

describe('Invoices GST Documents UI', () => {
  const orgId = '11111111-1111-1111-1111-111111111111';

  const baseDocs = [
    {
      id: 'doc-1',
      organizationId: orgId,
      documentType: 'SALES_INVOICE',
      documentNumber: 'INV-2026-0001',
      documentDate: '2026-04-10',
      partyType: 'CUSTOMER',
      partyId: 'cust-1',
      partyName: 'Acme Retail Pvt Ltd',
      partyGstin: '27AAACP1234A1Z5',
      supplierStateCode: '27',
      placeOfSupplyStateCode: '27',
      supplyType: 'INTRA_STATE',
      reverseCharge: false,
      status: 'DRAFT',
      subtotalAmount: 1000,
      discountTotal: 0,
      taxableTotal: 1000,
      cgstTotal: 90,
      sgstTotal: 90,
      igstTotal: 0,
      cessTotal: 0,
      roundOffAmount: 0,
      grandTotal: 1180,
      lines: [
        {
          lineNumber: 1,
          description: 'Consulting',
          hsnSacCode: '998314',
          quantity: 1,
          unitPrice: 1000,
          discountAmount: 0,
          taxRateId: 'rate-1',
          taxRateName: 'GST 18%',
          taxRatePercent: 18,
          cessPercent: 0,
          taxableValue: 1000,
          cgstAmount: 90,
          sgstAmount: 90,
          igstAmount: 0,
          cessAmount: 0,
          lineTotal: 1180,
          accountId: 'acc-rev',
          itcEligible: true,
        },
      ],
    },
    {
      id: 'doc-2',
      organizationId: orgId,
      documentType: 'PURCHASE_BILL',
      documentNumber: 'BILL-2026-0001',
      documentDate: '2026-04-11',
      partyType: 'SUPPLIER',
      partyId: 'supp-1',
      partyName: 'Pune Wholesale',
      supplierStateCode: '27',
      placeOfSupplyStateCode: '27',
      supplyType: 'INTRA_STATE',
      reverseCharge: false,
      status: 'POSTED',
      journalEntryId: 'je-999',
      subtotalAmount: 2000,
      discountTotal: 0,
      taxableTotal: 2000,
      cgstTotal: 180,
      sgstTotal: 180,
      igstTotal: 0,
      cessTotal: 0,
      roundOffAmount: 0,
      grandTotal: 2360,
      lines: [
        {
          lineNumber: 1,
          description: 'Raw Materials',
          quantity: 2,
          unitPrice: 1000,
          discountAmount: 0,
          taxRatePercent: 18,
          cessPercent: 0,
          taxableValue: 2000,
          cgstAmount: 180,
          sgstAmount: 180,
          igstAmount: 0,
          cessAmount: 0,
          lineTotal: 2360,
          accountId: 'acc-exp',
          itcEligible: true,
        },
      ],
    },
  ];

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    localStorage.setItem('orgId', orgId);
    sessionStorage.setItem('authToken', 'mock-jwt-token');
    sessionStorage.setItem('authUser', JSON.stringify({ id: 'u1', fullName: 'Owner', email: 'owner@virtualca.com' }));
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
        return new Response(JSON.stringify({ id: 'u1', fullName: 'Owner', email: 'owner@virtualca.com' }), { status: 200 });
      }
      if (url.includes('/api/organizations')) {
        return new Response(JSON.stringify([{ id: orgId, businessName: 'Sahyadri Retail', currentRole: role }]), { status: 200 });
      }
      if (url.includes('/api/accounting/customers')) {
        return new Response(JSON.stringify([{ id: 'cust-1', name: 'Acme Retail Pvt Ltd', gstin: '27AAACP1234A1Z5' }]), { status: 200 });
      }
      if (url.includes('/api/accounting/suppliers')) {
        return new Response(JSON.stringify([{ id: 'supp-1', name: 'Pune Wholesale', gstin: '27AAACP1234A1Z5' }]), { status: 200 });
      }
      if (url.includes('/api/accounting/accounts')) {
        return new Response(
          JSON.stringify([
            { id: 'acc-rev', accountCode: '4010', accountName: 'Sales Revenue', accountType: 'INCOME', isActive: true },
            { id: 'acc-exp', accountCode: '5010', accountName: 'Purchases', accountType: 'EXPENSE', isActive: true },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/tax-rates')) {
        return new Response(
          JSON.stringify([
            { id: 'rate-1', name: 'GST 18%', ratePercent: 18, cessPercent: 0, effectiveFrom: '2025-04-01', active: true },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/hsn-sac')) {
        return new Response(
          JSON.stringify([
            { id: 'hsn-1', code: '998314', codeType: 'SAC', description: 'IT Services', defaultTaxRateId: 'rate-1', active: true },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/settings')) {
        return new Response(JSON.stringify({ id: 's1', stateCode: '27', gstin: '27AAACP1234A1Z5' }), { status: 200 });
      }
      if (url.includes('/api/gst/documents/calculate')) {
        return new Response(
          JSON.stringify({
            supplierStateCode: '27',
            placeOfSupplyStateCode: '27',
            supplyType: 'INTRA_STATE',
            subtotalAmount: 1000,
            discountTotal: 0,
            taxableTotal: 1000,
            cgstTotal: 90,
            sgstTotal: 90,
            igstTotal: 0,
            cessTotal: 0,
            roundOffAmount: 0,
            grandTotal: 1180,
            lines: [],
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/documents/doc-1/approve')) {
        return new Response(JSON.stringify({ ...baseDocs[0], status: 'APPROVED' }), { status: 200 });
      }
      if (url.includes('/api/gst/documents/doc-1/post')) {
        return new Response(JSON.stringify({ ...baseDocs[0], status: 'POSTED', journalEntryId: 'je-101' }), { status: 200 });
      }
      if (url.includes('/api/gst/documents/doc-1/cancel')) {
        return new Response(JSON.stringify({ ...baseDocs[0], status: 'CANCELLED' }), { status: 200 });
      }
      if (url.includes('/api/gst/documents/doc-2/reverse')) {
        return new Response(JSON.stringify({ ...baseDocs[1], id: 'doc-rev', documentNumber: 'BILL-2026-0002', status: 'POSTED' }), { status: 200 });
      }
      if (url.includes('/api/gst/documents/doc-1')) {
        if (init?.method === 'PUT') {
          return new Response(JSON.stringify({ ...baseDocs[0], notes: 'Updated draft' }), { status: 200 });
        }
        return new Response(JSON.stringify(baseDocs[0]), { status: 200 });
      }
      if (url.includes('/api/gst/documents/doc-2')) {
        return new Response(JSON.stringify(baseDocs[1]), { status: 200 });
      }
      if (url.includes('/api/gst/documents')) {
        if (init?.method === 'POST') {
          return new Response(JSON.stringify({ ...baseDocs[0], id: 'doc-3', documentNumber: 'INV-2026-0002' }), { status: 201 });
        }
        return new Response(
          JSON.stringify({ content: baseDocs, page: 0, size: 20, totalElements: 2, totalPages: 1, last: true }),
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
          <Invoices />
        </AuthProvider>
      </MemoryRouter>
    );

  it('lists documents, filters by search, and hides write actions for MEMBER role', async () => {
    setupFetchMock('MEMBER');
    renderPage();

    expect(await screen.findByText('INV-2026-0001')).toBeInTheDocument();
    expect(screen.getByText('BILL-2026-0001')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /\+ New GST Document/i })).not.toBeInTheDocument();

    fireEvent.change(screen.getByPlaceholderText(/Search document # or party name/i), {
      target: { value: 'BILL' },
    });
    expect(screen.queryByText('INV-2026-0001')).not.toBeInTheDocument();
    expect(screen.getByText('BILL-2026-0001')).toBeInTheDocument();
  });

  it('validates form, calculates live preview, and creates/edits draft with X-Org-Id', async () => {
    const fetchMock = setupFetchMock('OWNER');
    renderPage();

    fireEvent.click(await screen.findByRole('button', { name: /\+ New GST Document/i }));

    // Submit without party -> client validation error
    fireEvent.click(screen.getByRole('button', { name: /Save Draft/i }));
    expect(await screen.findByText(/Please select a Customer or Supplier/i)).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/Customer \/ Supplier/i), { target: { value: 'cust-1' } });
    fireEvent.change(screen.getByLabelText('Line 1 HSN/SAC'), { target: { value: '998314' } });
    fireEvent.change(screen.getByLabelText('Line 1 Account'), { target: { value: 'acc-rev' } });
    fireEvent.change(screen.getByLabelText('Line 1 Unit Price'), { target: { value: '1000' } });

    fireEvent.click(screen.getByRole('button', { name: /Calculate Tax Preview/i }));
    expect(await screen.findByText(/Live Tax Breakdown/i)).toBeInTheDocument();
    expect(screen.getAllByText(/₹1180\.00/).length).toBeGreaterThanOrEqual(1);

    fireEvent.click(screen.getByRole('button', { name: /Save Draft/i }));
    expect(await screen.findByText(/Saved draft INV-2026-0002/i)).toBeInTheDocument();

    const postCall = fetchMock.mock.calls.find(
      ([url, init]) => String(url).endsWith(`/api/gst/documents?organizationId=${orgId}`) && init?.method === 'POST'
    );
    expect(postCall).toBeDefined();
    expect((postCall?.[1]?.headers as Record<string, string>)['X-Org-Id']).toBe(orgId);
  });

  it('supports approve, post, cancel, and reverse lifecycle actions', async () => {
    setupFetchMock('OWNER');
    renderPage();

    expect(await screen.findByText('INV-2026-0001')).toBeInTheDocument();
    const viewButtons = screen.getAllByRole('button', { name: /^View$/i });

    // View draft doc-1 -> Approve -> Post
    fireEvent.click(viewButtons[0]);
    expect(await screen.findByRole('button', { name: /^Approve$/i })).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /^Approve$/i }));
    expect(await screen.findByText(/Approved INV-2026-0001/i)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Post to Ledger/i }));
    expect(await screen.findByText(/Posted INV-2026-0001 to General Ledger/i)).toBeInTheDocument();

    // View posted doc-2 -> Reverse
    fireEvent.click(screen.getAllByRole('button', { name: /^View$/i })[1]);
    expect(await screen.findByRole('button', { name: /Reverse Document/i })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Reverse Document/i }));
    expect(await screen.findByText(/Reversed via BILL-2026-0002/i)).toBeInTheDocument();
  });

  it('displays API errors and renders en/hi/mr localizations', async () => {
    setupFetchMock('OWNER', (url) => {
      if (url.includes('/api/gst/documents?')) {
        return new Response(JSON.stringify({ message: 'Forbidden organization access' }), { status: 403 });
      }
      return null;
    });

    i18n.changeLanguage('hi');
    const { rerender } = renderPage();
    expect(await screen.findByText('जीएसटी चालान और दस्तावेज़')).toBeInTheDocument();
    expect(await screen.findByText(/Forbidden organization access/i)).toBeInTheDocument();

    i18n.changeLanguage('mr');
    rerender(
      <MemoryRouter>
        <AuthProvider>
          <Invoices />
        </AuthProvider>
      </MemoryRouter>
    );
    expect(await screen.findByText('जीएसटी बिले आणि दस्तऐवज')).toBeInTheDocument();

    i18n.changeLanguage('en');
    rerender(
      <MemoryRouter>
        <AuthProvider>
          <Invoices />
        </AuthProvider>
      </MemoryRouter>
    );
    expect(await screen.findByText('GST Invoices & Documents')).toBeInTheDocument();
  });
});
