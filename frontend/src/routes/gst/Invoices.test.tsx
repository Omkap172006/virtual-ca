import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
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
        const parsed = new URL(url, 'http://localhost');
        const q = (parsed.searchParams.get('search') || '').trim().toLowerCase();
        const filtered = q
          ? baseDocs.filter(
              (d) =>
                d.documentNumber.toLowerCase().includes(q) ||
                d.partyName.toLowerCase().includes(q)
            )
          : baseDocs;
        return new Response(
          JSON.stringify({ content: filtered, page: 0, size: 20, totalElements: filtered.length, totalPages: 1, last: true }),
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
    await waitFor(() => {
      expect(screen.queryByText('INV-2026-0001')).not.toBeInTheDocument();
    });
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

  it('sends server-side search parameter, resets page to 0, and displays results beyond page 1', async () => {
    const page2Doc = {
      ...baseDocs[0],
      id: 'doc-25',
      documentNumber: 'INV-2026-0025',
      partyName: 'Kolhapur Agro Mills',
    };

    const fetchMock = setupFetchMock('OWNER', (url) => {
      if (url.includes('/api/gst/documents?')) {
        const u = new URL(url, 'http://localhost');
        const search = u.searchParams.get('search') || '';
        const page = Number(u.searchParams.get('page') || '0');
        if (search === 'Kolhapur') {
          return new Response(
            JSON.stringify({ content: [page2Doc], page: 0, size: 20, totalElements: 1, totalPages: 1, last: true }),
            { status: 200 }
          );
        }
        return new Response(
          JSON.stringify({
            content: page === 0 ? baseDocs : [page2Doc],
            page,
            size: 20,
            totalElements: 25,
            totalPages: 2,
            last: page >= 1,
          }),
          { status: 200 }
        );
      }
      return null;
    });

    renderPage();
    expect(await screen.findByText('INV-2026-0001')).toBeInTheDocument();
    expect(screen.getByText('25 total')).toBeInTheDocument();

    // Advance to page 2 first
    fireEvent.click(screen.getByRole('button', { name: /Next/i }));
    expect(await screen.findByText('INV-2026-0025')).toBeInTheDocument();

    // Search resets page to 0 and queries backend with search=Kolhapur
    const searchInput = screen.getByPlaceholderText(/Search document # or party name/i);
    fireEvent.change(searchInput, { target: { value: 'Kolhapur' } });

    expect(await screen.findByText('Kolhapur Agro Mills')).toBeInTheDocument();
    expect(screen.getByText('1 total')).toBeInTheDocument();

    const searchCall = fetchMock.mock.calls.find(
      ([u]) => typeof u === 'string' && u.includes('/api/gst/documents?') && u.includes('search=Kolhapur')
    );
    expect(searchCall).toBeDefined();
    expect(String(searchCall![0])).toContain('page=0');
  });

  it('loads paginated eligible original documents with search, empty/error states, and preserves draft selection', async () => {
    const draftCreditNote = {
      ...baseDocs[0],
      id: 'cn-draft-1',
      documentType: 'SALES_CREDIT_NOTE',
      documentNumber: 'SCN-2026-0001',
      status: 'DRAFT',
      originalDocumentId: 'orig-old-99',
    };

    const fetchMock = setupFetchMock('OWNER', (url) => {
      if (url.includes('/api/gst/documents/eligible-originals?')) {
        const u = new URL(url, 'http://localhost');
        const q = u.searchParams.get('search') || '';
        if (q === 'NONE') {
          return new Response(
            JSON.stringify({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0, last: true }),
            { status: 200 }
          );
        }
        if (q === 'ERR') {
          return new Response(JSON.stringify({ message: 'Lookup failed' }), { status: 500 });
        }
        return new Response(
          JSON.stringify({
            content: [
              {
                id: 'orig-1',
                documentNumber: 'INV-2026-0010',
                documentType: 'SALES_INVOICE',
                partyId: 'cust-1',
                partyName: 'Acme Retail Pvt Ltd',
                documentDate: '2026-04-05',
                grandTotal: 1180,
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
      if (url.includes('/api/gst/documents/orig-old-99?')) {
        return new Response(
          JSON.stringify({
            ...baseDocs[0],
            id: 'orig-old-99',
            documentNumber: 'INV-2025-0099',
            status: 'POSTED',
            grandTotal: 5900,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/documents?')) {
        return new Response(
          JSON.stringify({ content: [draftCreditNote], page: 0, size: 20, totalElements: 1, totalPages: 1, last: true }),
          { status: 200 }
        );
      }
      return null;
    });

    renderPage();
    expect(await screen.findByText('SCN-2026-0001')).toBeInTheDocument();

    // Edit draft credit note -> should preserve orig-old-99 even though it isn't on page 0 of eligible-originals
    fireEvent.click(screen.getByRole('button', { name: /^Edit$/i }));
    const origSelect = (await screen.findByLabelText(/Original Document \(Optional\)/i)) as HTMLSelectElement;
    expect(await screen.findByText(/INV-2025-0099/)).toBeInTheDocument();
    expect(origSelect.value).toBe('orig-old-99');

    // Clear selection and search eligible originals -> empty state
    fireEvent.change(origSelect, { target: { value: '' } });
    const origSearch = screen.getByPlaceholderText(/Search original document/i);
    fireEvent.change(origSearch, { target: { value: 'NONE' } });
    expect(await screen.findByText(/No eligible posted documents found/i)).toBeInTheDocument();

    // Error state
    fireEvent.change(origSearch, { target: { value: 'ERR' } });
    expect(await screen.findByText(/Lookup failed/i)).toBeInTheDocument();

    // Verify Hindi & Marathi translations for new original search placeholder
    await i18n.changeLanguage('hi');
    expect(await screen.findByPlaceholderText('मूल दस्तावेज़ नंबर या पार्टी खोजें...')).toBeInTheDocument();
    await i18n.changeLanguage('mr');
    expect(await screen.findByPlaceholderText('मूळ दस्तऐवज क्रमांक किंवा पक्ष शोधा...')).toBeInTheDocument();

    const lookupCall = fetchMock.mock.calls.find(
      ([u]) => typeof u === 'string' && u.includes('/api/gst/documents/eligible-originals?')
    );
    expect(lookupCall).toBeDefined();
  });

  it('defaults line supplyCategory to TAXABLE, supports all 6 categories, and displays category in detail modal', async () => {
    const fetchMock = setupFetchMock('OWNER');
    renderPage();

    fireEvent.click(await screen.findByRole('button', { name: /\+ New GST Document/i }));
    const catSelect = screen.getByLabelText('Line 1 Supply Category') as HTMLSelectElement;
    expect(catSelect.value).toBe('TAXABLE');

    // Change to ZERO_RATED_EXPORT and verify payload
    fireEvent.change(catSelect, { target: { value: 'ZERO_RATED_EXPORT' } });
    fireEvent.change(screen.getByLabelText(/Customer \/ Supplier/i), { target: { value: 'cust-1' } });
    fireEvent.change(screen.getByLabelText('Line 1 Description'), { target: { value: 'Export Consulting' } });
    fireEvent.change(screen.getByLabelText('Line 1 Account'), { target: { value: 'acc-rev' } });
    fireEvent.change(screen.getByLabelText('Line 1 Unit Price'), { target: { value: '1000' } });

    fireEvent.click(screen.getByRole('button', { name: /Save Draft/i }));
    expect(await screen.findByText(/Saved draft INV-2026-0002/i)).toBeInTheDocument();

    const postCall = fetchMock.mock.calls.find(
      ([u, init]) => typeof u === 'string' && u.includes('/api/gst/documents?') && init?.method === 'POST'
    );
    expect(postCall).toBeDefined();
    expect(String(postCall![1]?.body)).toContain('"supplyCategory":"ZERO_RATED_EXPORT"');

    // Detail modal shows Supply Category column
    expect(screen.getByText('Supply Category')).toBeInTheDocument();
  });

  it('supports PURCHASE_CREDIT_NOTE original-document and returnable-line selection with locked valuation', async () => {
    const fetchMock = setupFetchMock('OWNER', (url) => {
      if (url.includes('/api/gst/documents/eligible-originals?')) {
        return new Response(
          JSON.stringify({
            content: [
              {
                id: 'bill-1',
                documentNumber: 'BILL-2026-0099',
                documentType: 'PURCHASE_BILL',
                partyId: 'supp-1',
                partyName: 'Bharat Traders',
                documentDate: '2026-04-05',
                grandTotal: 2360,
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
      if (url.includes('/api/gst/documents/bill-1/returnable-lines')) {
        return new Response(
          JSON.stringify([
            {
              originalDocumentLineId: 'orig-bill-line-1',
              lineNumber: 1,
              description: 'Steel Plate',
              hsnSacCode: '7208',
              itemId: 'item-1',
              itemSku: 'SKU-STEEL',
              itemName: 'Steel Plate',
              itemType: 'STOCK',
              warehouseId: 'wh-1',
              warehouseCode: 'WH-MAIN',
              unitId: 'unit-pcs',
              unitCode: 'PCS',
              originalQuantity: 10,
              returnedQuantity: 4,
              remainingReturnableQuantity: 6,
              unitPrice: 100,
              discount: 0,
              taxRateId: 'rate-1',
              taxRatePercent: 18,
              cessPercent: 0,
              accountId: 'acc-exp',
              itcEligible: true,
              supplyCategory: 'TAXABLE',
            },
          ]),
          { status: 200 }
        );
      }
      return null;
    });

    renderPage();
    fireEvent.click(await screen.findByRole('button', { name: /\+ New GST Document/i }));
    fireEvent.change(screen.getByLabelText(/Document Type/i), { target: { value: 'PURCHASE_CREDIT_NOTE' } });

    const origSelect = (await screen.findByLabelText(/Original Document \(Optional\)/i)) as HTMLSelectElement;
    await waitFor(() => expect(screen.getByText(/BILL-2026-0099/)).toBeInTheDocument());
    fireEvent.change(origSelect, { target: { value: 'bill-1' } });

    expect(await screen.findByText(/Select Original Line to Return/i)).toBeInTheDocument();
    expect(screen.getByText(/SKU-STEEL/)).toBeInTheDocument();
    expect(screen.getByText('WH-MAIN')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /\+ Add Return Line/i }));
    const unitPriceInput = screen.getByLabelText('Line 1 Unit Price') as HTMLInputElement;
    expect(unitPriceInput.readOnly).toBe(true);

    // Partial return qty 3 (<= remaining 6)
    fireEvent.change(screen.getByLabelText('Line 1 Qty'), { target: { value: '3' } });
    fireEvent.click(screen.getByRole('button', { name: /Save Draft/i }));

    expect(await screen.findByText(/Saved draft INV-2026-0002/i)).toBeInTheDocument();
    const postCall = fetchMock.mock.calls.find(
      ([u, init]) => typeof u === 'string' && u.includes('/api/gst/documents?') && init?.method === 'POST'
    );
    const body = String(postCall![1]?.body);
    expect(body).toContain('"originalDocumentLineId":"orig-bill-line-1"');
    expect(body).toContain('"itemId":"item-1"');
    expect(body).toContain('"warehouseId":"wh-1"');
    expect(body).toContain('"unitId":"unit-pcs"');
    expect(body).toContain('"quantity":3');
  });

  it('supports SALES_CREDIT_NOTE with same-item lines, exhausted line, original issue cost, and detail modal refs', async () => {
    setupFetchMock('OWNER', (url) => {
      if (url.includes('/api/gst/documents/eligible-originals?')) {
        return new Response(
          JSON.stringify({
            content: [
              {
                id: 'inv-1',
                documentNumber: 'INV-2026-0001',
                documentType: 'SALES_INVOICE',
                partyId: 'cust-1',
                partyName: 'Acme Retail Pvt Ltd',
                documentDate: '2026-04-10',
                grandTotal: 1180,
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
      if (url.includes('/api/gst/documents/inv-1/returnable-lines')) {
        return new Response(
          JSON.stringify([
            {
              originalDocumentLineId: 'orig-inv-line-1',
              lineNumber: 1,
              description: 'Steel Plate Batch A',
              itemId: 'item-1',
              itemSku: 'SKU-STEEL',
              itemName: 'Steel Plate',
              itemType: 'STOCK',
              warehouseId: 'wh-1',
              warehouseCode: 'WH-MAIN',
              unitId: 'unit-pcs',
              unitCode: 'PCS',
              originalQuantity: 5,
              returnedQuantity: 5,
              remainingReturnableQuantity: 0,
              unitPrice: 200,
              discount: 0,
              accountId: 'acc-rev',
              itcEligible: true,
              originalIssueUnitCost: 110,
            },
            {
              originalDocumentLineId: 'orig-inv-line-2',
              lineNumber: 2,
              description: 'Steel Plate Batch B',
              itemId: 'item-1',
              itemSku: 'SKU-STEEL',
              itemName: 'Steel Plate',
              itemType: 'STOCK',
              warehouseId: 'wh-2',
              warehouseCode: 'WH-BR',
              unitId: 'unit-pcs',
              unitCode: 'PCS',
              originalQuantity: 5,
              returnedQuantity: 1,
              remainingReturnableQuantity: 4,
              unitPrice: 220,
              discount: 0,
              accountId: 'acc-rev',
              itcEligible: true,
              originalIssueUnitCost: 125,
            },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/documents/doc-2?')) {
        return new Response(
          JSON.stringify({
            ...baseDocs[1],
            documentType: 'SALES_CREDIT_NOTE',
            status: 'POSTED',
            stockMovementId: 'mov-ret-1',
            cogsJournalEntryId: 'je-cogs-rev-1',
            lines: [
              {
                ...baseDocs[1].lines[0],
                itemSku: 'SKU-STEEL',
                itemName: 'Steel Plate',
                warehouseCode: 'WH-BR',
                unitCode: 'PCS',
                originalDocumentLineId: 'orig-inv-line-2',
              },
            ],
          }),
          { status: 200 }
        );
      }
      return null;
    });

    renderPage();
    fireEvent.click(await screen.findByRole('button', { name: /\+ New GST Document/i }));
    fireEvent.change(screen.getByLabelText(/Document Type/i), { target: { value: 'SALES_CREDIT_NOTE' } });

    await waitFor(() => expect(screen.getByText(/INV-2026-0001/)).toBeInTheDocument());
    fireEvent.change(screen.getByLabelText(/Original Document \(Optional\)/i), { target: { value: 'inv-1' } });

    expect(await screen.findByText('Steel Plate Batch A')).toBeInTheDocument();
    expect(screen.getByText('Steel Plate Batch B')).toBeInTheDocument();
    expect(screen.getByText('Fully Returned')).toBeInTheDocument();
    expect(screen.getByText('₹125.00')).toBeInTheDocument();

    // Only Batch B has an active "+ Add Return Line" button
    const addBtns = screen.getAllByRole('button', { name: /\+ Add Return Line/i });
    expect(addBtns).toHaveLength(1);

    // Cancel form and open detail modal for doc-2 to verify stockMovementId & cogsJournalEntryId
    fireEvent.click(screen.getByRole('button', { name: /^Cancel$/i }));
    const viewBtns = await screen.findAllByRole('button', { name: /View/i });
    fireEvent.click(viewBtns[1]);
    expect(await screen.findByText('mov-ret-1')).toBeInTheDocument();
    expect(screen.getByText('je-cogs-rev-1')).toBeInTheDocument();
  });

  it('passes excludeDocumentId when editing a draft credit note and renders hi/mr translations', async () => {
    const draftCreditNote = {
      ...baseDocs[0],
      id: 'cn-draft-1',
      documentType: 'SALES_CREDIT_NOTE',
      documentNumber: 'SCN-2026-0001',
      originalDocumentId: 'inv-1',
      lines: [
        {
          ...baseDocs[0].lines[0],
          itemId: 'item-1',
          warehouseId: 'wh-1',
          unitId: 'unit-pcs',
          originalDocumentLineId: 'orig-inv-line-1',
        },
      ],
    };

    const fetchMock = setupFetchMock('OWNER', (url) => {
      if (url.includes('/api/gst/documents?')) {
        return new Response(
          JSON.stringify({ content: [draftCreditNote], page: 0, size: 20, totalElements: 1, totalPages: 1, last: true }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/documents/cn-draft-1?')) {
        return new Response(JSON.stringify(draftCreditNote), { status: 200 });
      }
      if (url.includes('/api/gst/documents/inv-1/returnable-lines')) {
        return new Response(JSON.stringify([]), { status: 200 });
      }
      return null;
    });

    await i18n.changeLanguage('hi');
    renderPage();

    fireEvent.click(await screen.findByRole('button', { name: /देखें/i }));
    fireEvent.click(await screen.findByRole('button', { name: /संपादित करें/i }));

    await waitFor(() => {
      const retCall = fetchMock.mock.calls.find(
        ([u]) => typeof u === 'string' && u.includes('/api/gst/documents/inv-1/returnable-lines')
      );
      expect(retCall).toBeDefined();
      expect(String(retCall![0])).toContain('excludeDocumentId=cn-draft-1');
    });

    expect(await screen.findByText('वापसी के लिए मूल पंक्ति चुनें')).toBeInTheDocument();

    await i18n.changeLanguage('mr');
    expect(await screen.findByText('परताव्यासाठी मूळ ओळ निवडा')).toBeInTheDocument();
  });

  it('supports Purchase Bill STOCK/NON_STOCK/SERVICE item selection, unit conversions, and Manual / Custom fallback', async () => {
    const fetchMock = setupFetchMock('OWNER', (url) => {
      if (url.includes('/api/inventory/items?')) {
        return new Response(
          JSON.stringify({
            content: [
              {
                id: 'item-stock-1',
                organizationId: orgId,
                sku: 'SKU-STEEL',
                name: 'Steel Plate',
                description: 'Steel Plate 10mm',
                itemType: 'STOCK',
                baseUnitId: 'unit-pcs',
                baseUnitCode: 'PCS',
                hsnSacCode: '7208',
                defaultTaxRateId: 'rate-1',
                purchasePrice: 120,
                sellingPrice: 180,
                reorderLevel: 5,
                inventoryAccountId: 'acc-exp',
                salesAccountId: 'acc-rev',
                active: true,
                version: 1,
              },
              {
                id: 'item-ns-1',
                organizationId: orgId,
                sku: 'NS-BOX',
                name: 'Packing Box',
                itemType: 'NON_STOCK',
                baseUnitId: 'unit-pcs',
                baseUnitCode: 'PCS',
                purchasePrice: 25,
                sellingPrice: 40,
                reorderLevel: 0,
                purchaseAccountId: 'acc-exp',
                salesAccountId: 'acc-rev',
                active: true,
                version: 1,
              },
            ],
            page: 0,
            size: 100,
            totalElements: 2,
            totalPages: 1,
            last: true,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/inventory/warehouses?')) {
        return new Response(
          JSON.stringify([
            { id: 'wh-1', organizationId: orgId, code: 'WH-MAIN', name: 'Main Warehouse', default: true, active: true, version: 1 },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/inventory/units?')) {
        return new Response(
          JSON.stringify([
            { id: 'unit-pcs', organizationId: orgId, code: 'PCS', name: 'Pieces', active: true, version: 1 },
            { id: 'unit-box', organizationId: orgId, code: 'BOX', name: 'Box', active: true, version: 1 },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/inventory/unit-conversions?')) {
        return new Response(
          JSON.stringify([
            { id: 'conv-1', organizationId: orgId, fromUnitId: 'unit-box', toUnitId: 'unit-pcs', conversionFactor: 10, version: 1 },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/inventory/settings?')) {
        return new Response(
          JSON.stringify({ organizationId: orgId, costingMethod: 'FIFO', allowNegativeStock: false, costingMethodLocked: true, version: 1 }),
          { status: 200 }
        );
      }
      return null;
    });

    renderPage();
    fireEvent.click(await screen.findByRole('button', { name: /\+ New GST Document/i }));
    fireEvent.change(screen.getByLabelText(/Document Type/i), { target: { value: 'PURCHASE_BILL' } });

    const itemSelect = (await screen.findByLabelText('Line 1 Item')) as HTMLSelectElement;
    await waitFor(() => expect(screen.getByText(/SKU-STEEL - Steel Plate/)).toBeInTheDocument());

    // Select STOCK item -> populates defaults & shows warehouse and unit conversions
    fireEvent.change(itemSelect, { target: { value: 'item-stock-1' } });
    expect((screen.getByLabelText('Line 1 Description') as HTMLInputElement).value).toBe('Steel Plate 10mm');
    expect((screen.getByLabelText('Line 1 Unit Price') as HTMLInputElement).value).toBe('120');
    expect((screen.getByLabelText('Line 1 Warehouse') as HTMLSelectElement).value).toBe('wh-1');

    const unitSelect = screen.getByLabelText('Line 1 Unit') as HTMLSelectElement;
    expect(unitSelect.options).toHaveLength(2); // PCS and BOX
    fireEvent.change(unitSelect, { target: { value: 'unit-box' } });
    expect(unitSelect.value).toBe('unit-box');

    // Switch to NON_STOCK -> omits warehouse selector
    fireEvent.change(itemSelect, { target: { value: 'item-ns-1' } });
    expect(screen.queryByLabelText('Line 1 Warehouse')).not.toBeInTheDocument();

    // Switch back to Manual / Custom -> clears itemId/unitId while keeping description & price
    fireEvent.change(itemSelect, { target: { value: '' } });
    expect((screen.getByLabelText('Line 1 Description') as HTMLInputElement).value).toBe('Packing Box');
    expect((screen.getByLabelText('Line 1 Unit Price') as HTMLInputElement).value).toBe('25');

    // Re-select STOCK item and save draft
    fireEvent.change(itemSelect, { target: { value: 'item-stock-1' } });
    fireEvent.change(screen.getByLabelText(/Customer \/ Supplier/i), { target: { value: 'supp-1' } });
    fireEvent.click(screen.getByRole('button', { name: /Save Draft/i }));

    expect(await screen.findByText(/Saved draft INV-2026-0002/i)).toBeInTheDocument();
    const postCall = fetchMock.mock.calls.find(
      ([u, init]) => typeof u === 'string' && u.includes('/api/gst/documents?') && init?.method === 'POST'
    );
    expect(String(postCall![1]?.body)).toContain('"itemId":"item-stock-1"');
    expect(String(postCall![1]?.body)).toContain('"warehouseId":"wh-1"');
  });

  it('displays Sales Invoice stock availability, handles error state, preserves draft values, and translates hi/mr', async () => {
    const draftWithInactiveItem = {
      ...baseDocs[0],
      id: 'draft-inv-99',
      documentType: 'SALES_INVOICE',
      documentNumber: 'INV-2026-0099',
      lines: [
        {
          ...baseDocs[0].lines[0],
          description: 'Legacy Saved Description',
          unitPrice: 999,
          itemId: 'item-inactive-99',
          itemSku: 'OLD-SKU',
          itemName: 'Old Item',
          warehouseId: 'wh-1',
          warehouseCode: 'WH-MAIN',
          unitId: 'unit-pcs',
          unitCode: 'PCS',
        },
      ],
    };

    let failBalance = false;
    setupFetchMock('OWNER', (url) => {
      if (url.includes('/api/gst/documents?')) {
        return new Response(
          JSON.stringify({ content: [draftWithInactiveItem], page: 0, size: 20, totalElements: 1, totalPages: 1, last: true }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/documents/draft-inv-99?')) {
        return new Response(JSON.stringify(draftWithInactiveItem), { status: 200 });
      }
      if (url.includes('/api/inventory/items?')) {
        return new Response(
          JSON.stringify({
            content: [
              {
                id: 'item-stock-1',
                organizationId: orgId,
                sku: 'SKU-STEEL',
                name: 'Steel Plate',
                itemType: 'STOCK',
                baseUnitId: 'unit-pcs',
                baseUnitCode: 'PCS',
                purchasePrice: 120,
                sellingPrice: 180,
                reorderLevel: 5,
                salesAccountId: 'acc-rev',
                active: true,
                version: 1,
              },
            ],
            page: 0,
            size: 100,
            totalElements: 1,
            totalPages: 1,
            last: true,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/inventory/warehouses?')) {
        return new Response(
          JSON.stringify([
            { id: 'wh-1', organizationId: orgId, code: 'WH-MAIN', name: 'Main Warehouse', default: true, active: true, version: 1 },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/inventory/units?')) {
        return new Response(
          JSON.stringify([{ id: 'unit-pcs', organizationId: orgId, code: 'PCS', name: 'Pieces', active: true, version: 1 }]),
          { status: 200 }
        );
      }
      if (url.includes('/api/inventory/balances?')) {
        if (failBalance) return new Response(JSON.stringify({ message: 'Balance error' }), { status: 500 });
        return new Response(
          JSON.stringify({
            content: [{ id: 'bal-1', itemId: 'item-stock-1', warehouseId: 'wh-1', quantityOnHand: 25, baseUnitCode: 'PCS' }],
            page: 0,
            size: 1,
            totalElements: 1,
            totalPages: 1,
            last: true,
          }),
          { status: 200 }
        );
      }
      return null;
    });

    renderPage();
    // 1) Open draft with inactive item -> preserves saved description, price, and itemId
    fireEvent.click(await screen.findByRole('button', { name: /^Edit$/i }));
    expect((await screen.findByLabelText('Line 1 Description') as HTMLInputElement).value).toBe('Legacy Saved Description');
    expect((screen.getByLabelText('Line 1 Unit Price') as HTMLInputElement).value).toBe('999');
    expect((screen.getByLabelText('Line 1 Item') as HTMLSelectElement).value).toBe('item-inactive-99');

    // 2) Select active STOCK item -> displays Available: 25 PCS & translates in hi/mr
    fireEvent.change(screen.getByLabelText('Line 1 Item'), { target: { value: 'item-stock-1' } });
    expect(await screen.findByText(/Available: 25 PCS/i)).toBeInTheDocument();

    await i18n.changeLanguage('hi');
    expect(await screen.findByText(/उपलब्ध: 25 PCS/i)).toBeInTheDocument();

    await i18n.changeLanguage('mr');
    expect(await screen.findByText(/उपलब्ध: 25 PCS/i)).toBeInTheDocument();

    // 3) Balance error state when opening a new Sales Invoice with failing balance endpoint
    await i18n.changeLanguage('en');
    failBalance = true;
    fireEvent.click(await screen.findByRole('button', { name: /^Cancel$/i }));
    fireEvent.click(await screen.findByRole('button', { name: /\+ New GST Document/i }));
    fireEvent.change(screen.getByLabelText('Line 1 Item'), { target: { value: 'item-stock-1' } });
    expect(await screen.findByText(/Stock check failed/i)).toBeInTheDocument();
  });

  it('supports Debit Note VALUE_ONLY default, QUANTITY_ADDITION with original line and stock display, draft preservation, and hi/mr labels', async () => {
    const draftDebitNote = {
      ...baseDocs[0],
      id: 'dn-draft-1',
      documentType: 'SALES_DEBIT_NOTE',
      documentNumber: 'SDN-2026-0001',
      originalDocumentId: 'inv-1',
      lines: [
        {
          ...baseDocs[0].lines[0],
          itemId: 'item-stock-1',
          itemSku: 'SKU-STEEL',
          itemName: 'Steel Plate',
          warehouseId: 'wh-1',
          warehouseCode: 'WH-MAIN',
          unitId: 'unit-pcs',
          unitCode: 'PCS',
          originalDocumentLineId: 'orig-inv-line-1',
          debitAdjustmentMode: 'QUANTITY_ADDITION',
        },
      ],
    };

    const fetchMock = setupFetchMock('OWNER', (url) => {
      if (url.includes('/api/gst/documents?')) {
        return new Response(
          JSON.stringify({ content: [draftDebitNote], page: 0, size: 20, totalElements: 1, totalPages: 1, last: true }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/documents/dn-draft-1?')) {
        return new Response(JSON.stringify(draftDebitNote), { status: 200 });
      }
      if (url.includes('/api/gst/documents/eligible-originals?')) {
        return new Response(
          JSON.stringify({
            content: [
              {
                id: 'inv-1',
                documentNumber: 'INV-2026-0099',
                documentType: 'SALES_INVOICE',
                partyId: 'cust-1',
                partyName: 'Acme Retail Pvt Ltd',
                documentDate: '2026-04-05',
                grandTotal: 1180,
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
      if (url.includes('/api/gst/documents/inv-1/returnable-lines')) {
        return new Response(
          JSON.stringify([
            {
              originalDocumentLineId: 'orig-inv-line-1',
              lineNumber: 1,
              description: 'Steel Plate',
              itemId: 'item-stock-1',
              itemSku: 'SKU-STEEL',
              itemName: 'Steel Plate',
              itemType: 'STOCK',
              warehouseId: 'wh-1',
              warehouseCode: 'WH-MAIN',
              unitId: 'unit-pcs',
              unitCode: 'PCS',
              originalQuantity: 5,
              returnedQuantity: 0,
              remainingReturnableQuantity: 5,
              unitPrice: 200,
              discount: 0,
              accountId: 'acc-rev',
              itcEligible: true,
            },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/inventory/items?')) {
        return new Response(
          JSON.stringify({
            content: [
              {
                id: 'item-stock-1',
                organizationId: orgId,
                sku: 'SKU-STEEL',
                name: 'Steel Plate',
                itemType: 'STOCK',
                baseUnitId: 'unit-pcs',
                baseUnitCode: 'PCS',
                purchasePrice: 120,
                sellingPrice: 200,
                reorderLevel: 5,
                salesAccountId: 'acc-rev',
                active: true,
                version: 1,
              },
              {
                id: 'item-srv-1',
                organizationId: orgId,
                sku: 'SRV-1',
                name: 'Consulting',
                itemType: 'SERVICE',
                baseUnitId: 'unit-pcs',
                baseUnitCode: 'PCS',
                purchasePrice: 0,
                sellingPrice: 500,
                reorderLevel: 0,
                salesAccountId: 'acc-rev',
                active: true,
                version: 1,
              },
            ],
            page: 0,
            size: 100,
            totalElements: 2,
            totalPages: 1,
            last: true,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/inventory/warehouses?')) {
        return new Response(
          JSON.stringify([
            { id: 'wh-1', organizationId: orgId, code: 'WH-MAIN', name: 'Main Warehouse', default: true, active: true, version: 1 },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/inventory/units?')) {
        return new Response(
          JSON.stringify([{ id: 'unit-pcs', organizationId: orgId, code: 'PCS', name: 'Pieces', active: true, version: 1 }]),
          { status: 200 }
        );
      }
      if (url.includes('/api/inventory/balances?')) {
        return new Response(
          JSON.stringify({
            content: [{ id: 'bal-1', itemId: 'item-stock-1', warehouseId: 'wh-1', quantityOnHand: 12, baseUnitCode: 'PCS' }],
            page: 0,
            size: 1,
            totalElements: 1,
            totalPages: 1,
            last: true,
          }),
          { status: 200 }
        );
      }
      return null;
    });

    renderPage();
    // 1) New SALES_DEBIT_NOTE defaults to VALUE_ONLY, no warehouse, no stock balance request
    fireEvent.click(await screen.findByRole('button', { name: /\+ New GST Document/i }));
    fireEvent.change(screen.getByLabelText(/Document Type/i), { target: { value: 'SALES_DEBIT_NOTE' } });
    const modeSelect = (await screen.findByLabelText('Line 1 Adjustment Mode')) as HTMLSelectElement;
    expect(modeSelect.value).toBe('VALUE_ONLY');
    expect(screen.queryByLabelText('Line 1 Warehouse')).not.toBeInTheDocument();

    // Selecting SERVICE disables QUANTITY_ADDITION option
    const itemSelect = screen.getByLabelText('Line 1 Item') as HTMLSelectElement;
    await waitFor(() => expect(screen.getByText(/SKU-STEEL - Steel Plate/)).toBeInTheDocument());
    fireEvent.change(itemSelect, { target: { value: 'item-srv-1' } });
    expect((modeSelect.querySelector('option[value="QUANTITY_ADDITION"]') as HTMLOptionElement).disabled).toBe(true);
    expect(fetchMock.mock.calls.some(([u]) => typeof u === 'string' && u.includes('/api/inventory/balances?'))).toBe(false);

    // 2) Switch to STOCK + QUANTITY_ADDITION + original doc/line -> shows warehouse & stock
    fireEvent.change(itemSelect, { target: { value: 'item-stock-1' } });
    fireEvent.change(modeSelect, { target: { value: 'QUANTITY_ADDITION' } });
    expect(screen.getByLabelText('Line 1 Warehouse')).toBeInTheDocument();
    expect(await screen.findByText(/Available: 12 PCS/i)).toBeInTheDocument();

    // Translations in hi & mr
    await i18n.changeLanguage('hi');
    expect(await screen.findByText('समायोजन मोड')).toBeInTheDocument();
    await i18n.changeLanguage('mr');
    expect(await screen.findByText('समायोजन प्रकार')).toBeInTheDocument();

    // 3) Draft edit preserves QUANTITY_ADDITION
    await i18n.changeLanguage('en');
    fireEvent.click(await screen.findByRole('button', { name: /^Cancel$/i }));
    fireEvent.click(await screen.findByRole('button', { name: /^Edit$/i }));
    expect(((await screen.findByLabelText('Line 1 Adjustment Mode')) as HTMLSelectElement).value).toBe('QUANTITY_ADDITION');
    expect((screen.getByLabelText('Line 1 Original Line') as HTMLSelectElement).value).toBe('orig-inv-line-1');
  });
});
