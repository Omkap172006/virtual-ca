import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../context/AuthContext';
import TaxCompliance from '../TaxCompliance';
import i18n from '../../i18n';

describe('TaxCompliance GST Foundation UI', () => {
  const orgId = '11111111-1111-1111-1111-111111111111';

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    localStorage.setItem('orgId', orgId);
    sessionStorage.setItem('authToken', 'mock-jwt-token');
    sessionStorage.setItem('authUser', JSON.stringify({ id: 'u1', fullName: 'Owner', email: 'owner@virtualca.com' }));
    i18n.changeLanguage('en');
    vi.restoreAllMocks();
  });

  const setupFetchMock = (overrides?: (url: string, init?: RequestInit) => Response | Promise<Response> | null) => {
    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = typeof input === 'string' ? input : input.toString();

      if (overrides) {
        const custom = await overrides(url, init);
        if (custom) return custom;
      }

      if (url.includes('/api/auth/me')) {
        return new Response(JSON.stringify({ id: 'u1', fullName: 'Owner', email: 'owner@virtualca.com' }), { status: 200 });
      }
      if (url.includes('/api/organizations')) {
        return new Response(JSON.stringify([{ id: orgId, businessName: 'Sahyadri Retail', currentRole: 'OWNER' }]), { status: 200 });
      }
      if (url.includes('/api/gst/settings')) {
        if (init?.method === 'PUT') {
          const body = JSON.parse(String(init.body || '{}'));
          return new Response(JSON.stringify({ id: 's1', organizationId: orgId, active: true, ...body }), { status: 200 });
        }
        return new Response(JSON.stringify(null), { status: 200 });
      }
      if (url.includes('/api/accounting/accounts')) {
        return new Response(
          JSON.stringify([
            { id: 'acc-out-cgst', accountCode: '2031', accountName: 'Output CGST', accountType: 'LIABILITY' },
            { id: 'acc-in-cgst', accountCode: '1081', accountName: 'Input CGST', accountType: 'ASSET' },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/tax-rates')) {
        if (init?.method === 'POST') {
          const body = JSON.parse(String(init.body || '{}'));
          return new Response(JSON.stringify({ id: 'rate-2', organizationId: orgId, active: true, ...body }), { status: 201 });
        }
        if (init?.method === 'PATCH') {
          return new Response(JSON.stringify({ id: 'rate-1', active: false }), { status: 200 });
        }
        return new Response(
          JSON.stringify([
            {
              id: 'rate-1',
              organizationId: orgId,
              name: 'GST 18%',
              description: 'Standard slab',
              ratePercent: 18,
              cessPercent: 0,
              effectiveFrom: '2025-04-01',
              effectiveTo: null,
              active: true,
            },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/hsn-sac')) {
        if (init?.method === 'POST') {
          const body = JSON.parse(String(init.body || '{}'));
          return new Response(JSON.stringify({ id: 'hsn-2', organizationId: orgId, active: true, ...body }), { status: 201 });
        }
        if (init?.method === 'PATCH') {
          return new Response(JSON.stringify({ id: 'hsn-1', active: false }), { status: 200 });
        }
        return new Response(
          JSON.stringify([
            {
              id: 'hsn-1',
              organizationId: orgId,
              code: '998314',
              codeType: 'SAC',
              description: 'IT development services',
              defaultTaxRateId: 'rate-1',
              defaultTaxRateName: 'GST 18%',
              active: true,
            },
            {
              id: 'hsn-3',
              organizationId: orgId,
              code: '8471',
              codeType: 'HSN',
              description: 'Computers and peripherals',
              defaultTaxRateId: 'rate-1',
              defaultTaxRateName: 'GST 18%',
              active: true,
            },
          ]),
          { status: 200 }
        );
      }
      if (url.includes('/api/gst/validate-gstin')) {
        return new Response(
          JSON.stringify({
            valid: true,
            normalizedGstin: '27AAACP1234A1Z5',
            stateCode: '27',
            pan: 'AAACP1234A',
            message: 'Valid Indian GSTIN',
          }),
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

  it('validates GSTIN and saves GST settings with X-Org-Id header', async () => {
    const fetchMock = setupFetchMock();
    renderPage();

    expect(await screen.findByText('Organization GST Registration')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/GSTIN/i), { target: { value: '27aaacp1234a1z5' } });
    fireEvent.click(screen.getByRole('button', { name: /Validate GSTIN/i }));

    expect(await screen.findByText(/Valid Indian GSTIN/i)).toBeInTheDocument();
    expect(screen.getByLabelText(/State Code/i)).toHaveValue('27');

    fireEvent.change(screen.getByLabelText(/Legal Name/i), { target: { value: 'Sahyadri Retail Pvt Ltd' } });
    fireEvent.change(screen.getByLabelText(/Registration Effective Date/i), { target: { value: '2026-04-01' } });
    fireEvent.change(screen.getByLabelText(/Output CGST Account/i), { target: { value: 'acc-out-cgst' } });

    fireEvent.click(screen.getByRole('button', { name: /Save GST Settings/i }));

    expect(await screen.findByText(/GST settings saved successfully/i)).toBeInTheDocument();

    const putCall = fetchMock.mock.calls.find(
      ([url, init]) => String(url).includes('/api/gst/settings') && init?.method === 'PUT'
    );
    expect(putCall).toBeDefined();
    expect((putCall?.[1]?.headers as Record<string, string>)['X-Org-Id']).toBe(orgId);
  });

  it('creates tax rate and displays overlapping date validation errors', async () => {
    let failOverlap = false;
    setupFetchMock((url, init) => {
      if (url.includes('/api/gst/tax-rates') && init?.method === 'POST' && failOverlap) {
        return new Response(
          JSON.stringify({ message: "Overlapping effective date range for active GST rate 'GST 18%'." }),
          { status: 400 }
        );
      }
      return null;
    });

    renderPage();

    fireEvent.click(await screen.findByRole('tab', { name: /Tax Rates/i }));
    expect(await screen.findByText('GST 18%')).toBeInTheDocument();

    // Create valid rate
    fireEvent.click(screen.getByRole('button', { name: /\+ Add Tax Rate/i }));
    fireEvent.change(screen.getByLabelText(/Rate Name/i), { target: { value: 'GST 12%' } });
    fireEvent.change(screen.getByLabelText(/GST Rate \(%\)/i), { target: { value: '12' } });
    fireEvent.change(screen.getByLabelText(/Effective From/i), { target: { value: '2026-04-01' } });
    fireEvent.click(screen.getByRole('button', { name: /^Save$/i }));

    expect(await screen.findByText(/Tax rate saved successfully/i)).toBeInTheDocument();

    // Trigger overlap error
    failOverlap = true;
    fireEvent.click(screen.getByRole('button', { name: /\+ Add Tax Rate/i }));
    fireEvent.change(screen.getByLabelText(/Rate Name/i), { target: { value: 'GST 18%' } });
    fireEvent.change(screen.getByLabelText(/Effective From/i), { target: { value: '2025-06-01' } });
    fireEvent.click(screen.getByRole('button', { name: /^Save$/i }));

    expect(await screen.findByText(/Overlapping effective date range/i)).toBeInTheDocument();
  });

  it('filters, creates, and toggles HSN/SAC codes', async () => {
    const fetchMock = setupFetchMock();
    renderPage();

    fireEvent.click(await screen.findByRole('tab', { name: /HSN \/ SAC Master/i }));
    expect(await screen.findByText('998314')).toBeInTheDocument();
    expect(screen.getByText('8471')).toBeInTheDocument();

    // Filter by HSN
    fireEvent.change(screen.getByLabelText('Type'), { target: { value: 'HSN' } });
    expect(screen.queryByText('998314')).not.toBeInTheDocument();
    expect(screen.getByText('8471')).toBeInTheDocument();

    // Reset filter and create new HSN
    fireEvent.change(screen.getByLabelText('Type'), { target: { value: 'ALL' } });
    fireEvent.click(screen.getByRole('button', { name: /\+ Add HSN \/ SAC/i }));
    fireEvent.change(screen.getByLabelText(/^Code/i), { target: { value: '6203' } });
    fireEvent.change(screen.getByLabelText(/^Description/i), { target: { value: 'Men apparel' } });
    fireEvent.click(screen.getByRole('button', { name: /^Save$/i }));

    expect(await screen.findByText(/HSN\/SAC code saved successfully/i)).toBeInTheDocument();

    // Toggle status
    const deactivateButtons = screen.getAllByRole('button', { name: /Deactivate/i });
    fireEvent.click(deactivateButtons[0]);
    await waitFor(() => {
      expect(
        fetchMock.mock.calls.some(([url, init]) => String(url).includes('/api/gst/hsn-sac/') && init?.method === 'PATCH')
      ).toBe(true);
    });
  });

  it('renders localized GST labels in English, Hindi, and Marathi', async () => {
    setupFetchMock();
    i18n.changeLanguage('hi');
    const { rerender } = renderPage();
    expect(await screen.findByText('जीएसटी और कर अनुपालन')).toBeInTheDocument();

    i18n.changeLanguage('mr');
    rerender(
      <MemoryRouter>
        <AuthProvider>
          <TaxCompliance />
        </AuthProvider>
      </MemoryRouter>
    );
    expect(await screen.findByText('जीएसटी आणि कर अनुपालन')).toBeInTheDocument();

    i18n.changeLanguage('en');
    rerender(
      <MemoryRouter>
        <AuthProvider>
          <TaxCompliance />
        </AuthProvider>
      </MemoryRouter>
    );
    expect(await screen.findByText('GST & Tax Compliance')).toBeInTheDocument();
  });
});
