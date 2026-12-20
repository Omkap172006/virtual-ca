import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../context/AuthContext';
import GstEInvoiceView from './GstEInvoiceView';
import i18n from '../../i18n';

describe('GstEInvoiceView', () => {
  const orgId = '11111111-1111-1111-1111-111111111111';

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

  const makeDoc = (id: string, num: string, party = 'Acme Buyer', gstin = '29AABCU9603R1ZI') => ({
    id,
    organizationId: orgId,
    documentType: 'SALES_INVOICE',
    documentNumber: num,
    documentDate: '2026-04-10',
    partyType: 'CUSTOMER',
    partyId: 'c1',
    partyName: party,
    partyGstin: gstin,
    supplierStateCode: '27',
    placeOfSupplyStateCode: '29',
    supplyType: 'INTER_STATE',
    reverseCharge: false,
    status: 'POSTED',
    grandTotal: 1180,
    lines: [],
  });

  const setupFetch = (options?: {
    role?: string;
    docs?: unknown[];
    totalPages?: number;
    einvMap?: Record<string, unknown>;
    onGenerate?: () => Response;
    onStatusCheck?: () => Response;
    onCancel?: () => Response;
    onDocsError?: () => Response;
  }) => {
    const role = options?.role || 'OWNER';
    const docs = options?.docs ?? [
      makeDoc('d1', 'INV-001', 'Alpha Co'),
      makeDoc('d2', 'INV-002', 'Beta Co'),
    ];
    const einvMap = options?.einvMap ?? {
      d2: {
        id: 'e2',
        organizationId: orgId,
        complianceConfigId: 'cfg-1',
        documentId: 'd2',
        documentType: 'SALES_INVOICE',
        documentNumber: 'INV-002',
        documentDate: '2026-04-10',
        sellerGstin: '27AABCU9603R1ZM',
        buyerGstin: '29AABCU9603R1ZI',
        providerCode: 'MOCK',
        environment: 'MOCK',
        status: 'UNKNOWN',
        attemptCount: 1,
        simulated: true,
      },
    };

    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = typeof input === 'string' ? input : input.toString();

      if (url.includes('/api/auth/me')) {
        return new Response(JSON.stringify({ id: 'u1', fullName: 'User', email: 'u@test.in' }), { status: 200 });
      }
      if (url.includes('/api/organizations')) {
        return new Response(JSON.stringify([{ id: orgId, businessName: 'Test Org', currentRole: role }]), { status: 200 });
      }
      if (url.includes('/api/gst/compliance/config')) {
        return new Response(
          JSON.stringify([
            {
              id: 'cfg-1',
              organizationId: orgId,
              gstin: '27AABCU9603R1ZM',
              environment: 'MOCK',
              providerCode: 'MOCK',
              hasClientSecret: true,
              hasApiPassword: true,
              hasCredentials: true,
              einvoiceEnabled: true,
              ewayBillEnabled: true,
              active: true,
            },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/documents')) {
        if (options?.onDocsError) return options.onDocsError();
        return new Response(
          JSON.stringify({
            content: docs,
            page: 0,
            size: 20,
            totalElements: docs.length,
            totalPages: options?.totalPages ?? 1,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/e-invoice/d1/generate')) {
        if (options?.onGenerate) return options.onGenerate();
        return new Response(
          JSON.stringify({
            id: 'e1',
            organizationId: orgId,
            complianceConfigId: 'cfg-1',
            documentId: 'd1',
            documentType: 'SALES_INVOICE',
            documentNumber: 'INV-001',
            documentDate: '2026-04-10',
            sellerGstin: '27AABCU9603R1ZM',
            buyerGstin: '29AABCU9603R1ZI',
            providerCode: 'MOCK',
            environment: 'MOCK',
            status: 'GENERATED',
            irn: 'MOCK-IRN-12345',
            ackNo: 'MOCK-ACK-1',
            ackDate: '2026-04-10T10:00:00Z',
            signedQrCode: 'MOCK_QR|123',
            signedInvoice: '{"irn":"MOCK-IRN-12345"}',
            attemptCount: 1,
            simulated: true,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/e-invoice/d2/status-check')) {
        if (options?.onStatusCheck) return options.onStatusCheck();
        return new Response(
          JSON.stringify({
            id: 'e2',
            organizationId: orgId,
            complianceConfigId: 'cfg-1',
            documentId: 'd2',
            documentType: 'SALES_INVOICE',
            documentNumber: 'INV-002',
            documentDate: '2026-04-10',
            sellerGstin: '27AABCU9603R1ZM',
            buyerGstin: '29AABCU9603R1ZI',
            providerCode: 'MOCK',
            environment: 'MOCK',
            status: 'GENERATED',
            irn: 'MOCK-IRN-RECON-2',
            ackNo: 'MOCK-ACK-2',
            attemptCount: 2,
            simulated: true,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/e-invoice/d1/cancel')) {
        if (options?.onCancel) return options.onCancel();
        return new Response(
          JSON.stringify({
            id: 'e1',
            organizationId: orgId,
            complianceConfigId: 'cfg-1',
            documentId: 'd1',
            documentType: 'SALES_INVOICE',
            documentNumber: 'INV-001',
            documentDate: '2026-04-10',
            sellerGstin: '27AABCU9603R1ZM',
            providerCode: 'MOCK',
            environment: 'MOCK',
            status: 'CANCELLED',
            irn: 'MOCK-IRN-12345',
            cancelReasonCode: '1',
            cancelRemark: 'Duplicate',
            attemptCount: 2,
            simulated: true,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/history')) {
        return new Response(
          JSON.stringify([
            {
              id: 'att-1',
              operationType: 'GENERATE_IRN',
              providerCode: 'MOCK',
              environment: 'MOCK',
              outcome: 'SUCCESS',
              simulated: true,
              httpStatus: 200,
              irn: 'MOCK-IRN-12345',
              actorEmail: 'owner@virtualca.com',
              createdAt: '2026-04-10T10:00:00Z',
            },
          ]),
          { status: 200 }
        );
      }
      const match = url.match(/\/api\/gst\/e-invoice\/([^/?]+)/);
      if (match && init?.method !== 'POST') {
        const docId = match[1];
        if (einvMap[docId]) {
          return new Response(JSON.stringify(einvMap[docId]), { status: 200 });
        }
        return new Response(JSON.stringify({ message: 'E-Invoice not found for document' }), { status: 404 });
      }

      return new Response(JSON.stringify({}), { status: 200 });
    });

    vi.stubGlobal('fetch', fetchMock);
    return fetchMock;
  };

  const renderView = () =>
    render(
      <MemoryRouter>
        <AuthProvider>
          <GstEInvoiceView />
        </AuthProvider>
      </MemoryRouter>
    );

  it('renders dashboard, generates IRN, cancels IRN, and reconciles UNKNOWN status', async () => {
    setupFetch();
    renderView();

    await waitFor(() => {
      expect(screen.getByText('INV-001')).toBeInTheDocument();
      expect(screen.getByText('INV-002')).toBeInTheDocument();
    });

    // UNKNOWN doc d2 shows Reconcile Status and does NOT show Generate IRN
    expect(screen.getByRole('button', { name: 'Reconcile Status' })).toBeInTheDocument();
    const generateButtons = screen.getAllByRole('button', { name: 'Generate IRN' });
    expect(generateButtons).toHaveLength(1);

    // Generate IRN on d1 and wait for refreshed table row to settle before opening Details
    fireEvent.click(generateButtons[0]);
    await waitFor(() => {
      expect(screen.getAllByText(/MOCK-IRN-12345/).length).toBeGreaterThan(0);
      expect(screen.getByRole('button', { name: 'Cancel IRN' })).toBeInTheDocument();
    });

    // View details & history on d1
    const detailButtons = screen.getAllByRole('button', { name: 'Details' });
    fireEvent.click(detailButtons[0]);
    await waitFor(() => {
      expect(screen.getByText(/MOCK_QR\|123/)).toBeInTheDocument();
      expect(screen.getByText('GENERATE_IRN')).toBeInTheDocument();
    });

    // Cancel IRN on d1
    fireEvent.click(screen.getByRole('button', { name: 'Cancel IRN' }));
    fireEvent.change(screen.getByLabelText('Cancellation Remark'), { target: { value: 'Duplicate invoice' } });
    fireEvent.click(screen.getByRole('button', { name: 'Confirm Cancel IRN' }));

    await waitFor(() => {
      expect(screen.getByText(/E-Invoice IRN cancelled for INV-001/)).toBeInTheDocument();
    });

    // Reconcile UNKNOWN on d2
    fireEvent.click(screen.getByRole('button', { name: 'Reconcile Status' }));
    await waitFor(() => {
      expect(screen.getAllByText(/MOCK-IRN-RECON-2/).length).toBeGreaterThan(0);
    });
  });

  it('handles empty state, search filter, pagination, and API errors', async () => {
    setupFetch({ docs: [], totalPages: 2 });
    renderView();

    await waitFor(() => {
      expect(screen.getByText(/No posted GST sales documents match your filters/)).toBeInTheDocument();
    });
    expect(screen.getByRole('button', { name: 'Next' })).toBeInTheDocument();

    setupFetch({
      onDocsError: () => new Response(JSON.stringify({ message: 'Forbidden org' }), { status: 403 }),
    });
    fireEvent.click(screen.getByRole('button', { name: 'Refresh' }));
    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('Forbidden org');
    });
  });

  it('hides mutation controls for MEMBER role and supports hi/mr translations', async () => {
    setupFetch({ role: 'MEMBER' });
    renderView();

    await waitFor(() => {
      expect(screen.getByText('INV-001')).toBeInTheDocument();
    });
    expect(screen.queryByRole('button', { name: 'Generate IRN' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Reconcile Status' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Cancel IRN' })).not.toBeInTheDocument();
    expect(screen.getAllByRole('button', { name: 'Details' })).toHaveLength(2);

    await i18n.changeLanguage('hi');
    await waitFor(() => {
      expect(screen.getByText('GST ई-इनवॉइस प्रबंधन')).toBeInTheDocument();
    });

    await i18n.changeLanguage('mr');
    await waitFor(() => {
      expect(screen.getByText('GST ई-इनव्हॉइस व्यवस्थापन')).toBeInTheDocument();
    });
  });
});
