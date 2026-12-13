import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../context/AuthContext';
import GstEwayBillView from './GstEwayBillView';
import i18n from '../../i18n';

describe('GstEwayBillView', () => {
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

  const makeDoc = (id: string, num: string, party = 'Acme Buyer') => ({
    id,
    organizationId: orgId,
    documentType: 'SALES_INVOICE',
    documentNumber: num,
    documentDate: '2026-04-10',
    partyType: 'CUSTOMER',
    partyId: 'c1',
    partyName: party,
    partyGstin: '29AABCU9603R1ZI',
    supplierStateCode: '27',
    placeOfSupplyStateCode: '29',
    supplyType: 'INTER_STATE',
    reverseCharge: false,
    status: 'POSTED',
    grandTotal: 1180,
    lines: [],
  });

  const setupFetch = (options?: { role?: string; docs?: unknown[]; totalPages?: number; onDocsError?: () => Response }) => {
    const role = options?.role || 'OWNER';
    const docs = options?.docs ?? [
      makeDoc('d1', 'INV-W1', 'Alpha Goods'),
      makeDoc('d2', 'INV-W2', 'Beta Goods'),
      makeDoc('d3', 'INV-W3', 'Gamma Goods'),
    ];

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
          JSON.stringify({ content: docs, page: 0, size: 20, totalElements: docs.length, totalPages: options?.totalPages ?? 1 }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/e-invoice/d2') && !url.includes('/history')) {
        return new Response(
          JSON.stringify({ id: 'e2', documentId: 'd2', status: 'GENERATED', irn: 'MOCK-IRN-2', simulated: true }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/e-invoice/')) {
        return new Response(JSON.stringify({ message: 'Not found' }), { status: 404 });
      }
      if (url.includes('/api/gst/e-way-bill/d1/generate')) {
        return new Response(
          JSON.stringify({
            id: 'w1',
            organizationId: orgId,
            complianceConfigId: 'cfg-1',
            documentId: 'd1',
            documentNumber: 'INV-W1',
            fromPincode: '400051',
            toPincode: '560038',
            distanceKm: 100,
            transMode: 'ROAD',
            vehicleNo: 'MH12AB1234',
            ewbNo: 'MOCK-EWB-111',
            status: 'ACTIVE',
            attemptCount: 1,
            extensionCount: 0,
            simulated: true,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/e-way-bill/d2/generate-by-irn')) {
        return new Response(
          JSON.stringify({
            id: 'w2',
            organizationId: orgId,
            complianceConfigId: 'cfg-1',
            documentId: 'd2',
            einvoiceId: 'e2',
            documentNumber: 'INV-W2',
            fromPincode: '400051',
            toPincode: '560038',
            distanceKm: 100,
            ewbNo: 'MOCK-EWB-IRN-222',
            status: 'ACTIVE',
            attemptCount: 1,
            extensionCount: 0,
            simulated: true,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/e-way-bill/d1/vehicle')) {
        return new Response(
          JSON.stringify({
            id: 'w1',
            documentId: 'd1',
            documentNumber: 'INV-W1',
            fromPincode: '400051',
            toPincode: '560038',
            distanceKm: 100,
            ewbNo: 'MOCK-EWB-111',
            vehicleNo: 'KA01CD5678',
            status: 'ACTIVE',
            attemptCount: 2,
            extensionCount: 0,
            simulated: true,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/e-way-bill/d1/transporter')) {
        return new Response(
          JSON.stringify({
            id: 'w1',
            documentId: 'd1',
            documentNumber: 'INV-W1',
            fromPincode: '400051',
            toPincode: '560038',
            distanceKm: 100,
            ewbNo: 'MOCK-EWB-111',
            transporterId: '27AAACT2727Q1Z1',
            status: 'ACTIVE',
            attemptCount: 3,
            extensionCount: 0,
            simulated: true,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/e-way-bill/d1/extend')) {
        return new Response(
          JSON.stringify({
            id: 'w1',
            documentId: 'd1',
            documentNumber: 'INV-W1',
            fromPincode: '400051',
            toPincode: '560038',
            distanceKm: 100,
            ewbNo: 'MOCK-EWB-111',
            status: 'ACTIVE',
            extensionCount: 1,
            attemptCount: 4,
            simulated: true,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/e-way-bill/d1/cancel')) {
        return new Response(
          JSON.stringify({
            id: 'w1',
            documentId: 'd1',
            documentNumber: 'INV-W1',
            fromPincode: '400051',
            toPincode: '560038',
            distanceKm: 100,
            ewbNo: 'MOCK-EWB-111',
            status: 'CANCELLED',
            extensionCount: 1,
            attemptCount: 5,
            simulated: true,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/e-way-bill/d3/status-check')) {
        return new Response(
          JSON.stringify({
            id: 'w3',
            documentId: 'd3',
            documentNumber: 'INV-W3',
            fromPincode: '400051',
            toPincode: '560038',
            distanceKm: 100,
            ewbNo: 'MOCK-EWB-RECON-333',
            status: 'ACTIVE',
            attemptCount: 2,
            extensionCount: 0,
            simulated: true,
          }),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/e-way-bill/d3') && !url.includes('/history')) {
        return new Response(
          JSON.stringify({
            id: 'w3',
            documentId: 'd3',
            documentNumber: 'INV-W3',
            fromPincode: '400051',
            toPincode: '560038',
            distanceKm: 100,
            status: 'UNKNOWN',
            attemptCount: 1,
            extensionCount: 0,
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
              operationType: 'GENERATE_EWB',
              outcome: 'SUCCESS',
              simulated: true,
              ewbNo: 'MOCK-EWB-111',
              newVehicleNo: 'MH12AB1234',
              actorEmail: 'owner@virtualca.com',
              createdAt: '2026-04-10T10:00:00Z',
            },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/e-way-bill/') && init?.method !== 'POST') {
        return new Response(JSON.stringify({ message: 'E-Way Bill not found for document' }), { status: 404 });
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
          <GstEwayBillView />
        </AuthProvider>
      </MemoryRouter>
    );

  it('validates Part A/B, generates standalone & by-IRN, updates vehicle/transporter, extends, cancels, and reconciles UNKNOWN', async () => {
    setupFetch();
    renderView();

    await waitFor(() => {
      expect(screen.getByText('INV-W1')).toBeInTheDocument();
      expect(screen.getByText('INV-W2')).toBeInTheDocument();
      expect(screen.getByText('INV-W3')).toBeInTheDocument();
    });

    // d3 is UNKNOWN -> shows Reconcile Status and only 2 Generate EWB buttons (d1, d2)
    expect(screen.getByRole('button', { name: 'Reconcile Status' })).toBeInTheDocument();
    const genButtons = screen.getAllByRole('button', { name: 'Generate EWB' });
    expect(genButtons).toHaveLength(2);

    // Open standalone generation for d1 -> test conditional validation (invalid vehicle number)
    fireEvent.click(genButtons[0]);
    fireEvent.change(screen.getByLabelText('Vehicle Number'), { target: { value: 'BAD' } });
    fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
    expect(screen.getByRole('alert')).toHaveTextContent(/valid Indian vehicle registration number/i);

    // Fix vehicle number and submit
    fireEvent.change(screen.getByLabelText('Vehicle Number'), { target: { value: 'MH12AB1234' } });
    fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
    await waitFor(() => {
      expect(screen.getAllByText(/MOCK-EWB-111/).length).toBeGreaterThan(0);
    });

    // Generate by IRN on d2
    fireEvent.click(screen.getByRole('button', { name: 'Generate by IRN' }));
    fireEvent.change(screen.getByLabelText('Vehicle Number'), { target: { value: 'MH12AB1234' } });
    fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
    await waitFor(() => {
      expect(screen.getAllByText(/MOCK-EWB-IRN-222/).length).toBeGreaterThan(0);
    });

    // Update vehicle on d1
    const updateVehButtons = screen.getAllByRole('button', { name: 'Update Vehicle' });
    fireEvent.click(updateVehButtons[0]);
    fireEvent.change(screen.getByLabelText('Vehicle Number'), { target: { value: 'KA01CD5678' } });
    fireEvent.change(screen.getByLabelText('Reason Remark'), { target: { value: 'Transshipment' } });
    fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
    await waitFor(() => {
      expect(screen.getByText(/Vehicle updated for INV-W1/)).toBeInTheDocument();
    });

    // Update transporter on d1
    const updateTransButtons = screen.getAllByRole('button', { name: 'Update Transporter' });
    fireEvent.click(updateTransButtons[0]);
    fireEvent.change(screen.getByLabelText('Transporter ID / GSTIN'), { target: { value: '27AAACT2727Q1Z1' } });
    fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
    await waitFor(() => {
      expect(screen.getByText(/Transporter updated for INV-W1/)).toBeInTheDocument();
    });

    // Extend validity on d1
    const extendButtons = screen.getAllByRole('button', { name: 'Extend' });
    fireEvent.click(extendButtons[0]);
    fireEvent.change(screen.getByLabelText('Reason Remark'), { target: { value: 'Weather delay' } });
    fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
    await waitFor(() => {
      expect(screen.getByText(/E-Way Bill validity extended for INV-W1/)).toBeInTheDocument();
    });

    // View details & history on d1
    fireEvent.click(screen.getAllByRole('button', { name: 'Details' })[0]);
    await waitFor(() => {
      expect(screen.getByText('GENERATE_EWB')).toBeInTheDocument();
    });

    // Cancel EWB on d1
    fireEvent.click(screen.getAllByRole('button', { name: 'Cancel EWB' })[0]);
    fireEvent.change(screen.getByLabelText('Reason Remark'), { target: { value: 'Order cancelled' } });
    fireEvent.click(screen.getByRole('button', { name: 'Submit' }));
    await waitFor(() => {
      expect(screen.getByText(/E-Way Bill cancelled for INV-W1/)).toBeInTheDocument();
    });

    // Reconcile UNKNOWN on d3
    fireEvent.click(screen.getByRole('button', { name: 'Reconcile Status' }));
    await waitFor(() => {
      expect(screen.getAllByText(/MOCK-EWB-RECON-333/).length).toBeGreaterThan(0);
    });
  });

  it('hides mutation actions for MEMBER, handles empty/error states, and translates to hi/mr', async () => {
    setupFetch({ role: 'MEMBER' });
    renderView();

    await waitFor(() => {
      expect(screen.getByText('INV-W1')).toBeInTheDocument();
    });
    expect(screen.queryByRole('button', { name: 'Generate EWB' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Reconcile Status' })).not.toBeInTheDocument();
    expect(screen.getAllByRole('button', { name: 'Details' })).toHaveLength(3);

    await i18n.changeLanguage('hi');
    await waitFor(() => {
      expect(screen.getByText('GST ई-वे बिल प्रबंधन')).toBeInTheDocument();
    });

    await i18n.changeLanguage('mr');
    await waitFor(() => {
      expect(screen.getByText('GST ई-वे बिल व्यवस्थापन')).toBeInTheDocument();
    });

    setupFetch({
      docs: [],
      totalPages: 2,
      onDocsError: () => new Response(JSON.stringify({ message: 'Unauthorized org' }), { status: 403 }),
    });
    fireEvent.click(screen.getByRole('button', { name: /रीफ्रेश करा/i }));
    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('Unauthorized org');
    });
  });
});
