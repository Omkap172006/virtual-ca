import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../../context/AuthContext';
import GstComplianceSettingsView from './GstComplianceSettingsView';
import i18n from '../../i18n';
import type { GstSettings } from '../../types/gst';

describe('GstComplianceSettingsView', () => {
  const orgId = '11111111-1111-1111-1111-111111111111';
  const defaultGstin = '27AABCU9603R1ZM';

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
  });

  const makeConfig = (overrides?: Record<string, unknown>) => ({
    id: 'cfg-1',
    organizationId: orgId,
    gstin: defaultGstin,
    environment: 'MOCK',
    providerCode: 'MOCK',
    einvoiceEnabled: true,
    ewayBillEnabled: true,
    active: true,
    hasCredentials: false,
    maskedApiUsername: null,
    updatedAt: '2026-04-12T10:30:00Z',
    ...overrides,
  });

  const setupFetch = (options?: {
    role?: string;
    configs?: unknown[];
    onListError?: () => Response;
    onUpsert?: (body: unknown) => Response;
    onTestAuth?: (body: unknown) => Response;
  }) => {
    const role = options?.role || 'OWNER';
    const configs = options?.configs ?? [makeConfig()];

    return vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      const method = (init?.method || 'GET').toUpperCase();

      if (url.endsWith('/api/auth/me') || url.endsWith('/api/organizations')) {
        return new Response(
          JSON.stringify([
            {
              id: orgId,
              name: 'Virtual CA Demo',
              gstin: defaultGstin,
              currentRole: role,
            },
          ]),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        );
      }

      if (url.includes('/api/gst/compliance/config/test-auth') && method === 'POST') {
        const body = init?.body ? JSON.parse(String(init.body)) : {};
        if (options?.onTestAuth) return options.onTestAuth(body);
        return new Response(
          JSON.stringify({
            gstin: body.gstin || defaultGstin,
            environment: 'MOCK',
            providerCode: 'MOCK',
            outcome: 'SUCCESS',
            simulated: true,
            referenceId: 'MOCK-AUTH-9988',
            message: 'Mock GSP authentication succeeded',
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        );
      }

      if (url.includes('/api/gst/compliance/config') && method === 'GET') {
        if (options?.onListError) return options.onListError();
        return new Response(JSON.stringify(configs), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        });
      }

      if (url.includes('/api/gst/compliance/config') && method === 'PUT') {
        const body = init?.body ? JSON.parse(String(init.body)) : {};
        if (options?.onUpsert) return options.onUpsert(body);
        return new Response(
          JSON.stringify(
            makeConfig({
              gstin: body.gstin,
              einvoiceEnabled: body.einvoiceEnabled,
              ewayBillEnabled: body.ewayBillEnabled,
              active: body.isActive,
            })
          ),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        );
      }

      return new Response('{}', { status: 200, headers: { 'Content-Type': 'application/json' } });
    });
  };

  const renderView = (props?: {
    onNavigateTab?: (tab: 'eInvoice' | 'eWayBill') => void;
    gstSettings?: GstSettings | null;
  }) =>
    render(
      <MemoryRouter>
        <AuthProvider>
          <GstComplianceSettingsView
            gstSettings={props?.gstSettings}
            onNavigateTab={props?.onNavigateTab}
          />
        </AuthProvider>
      </MemoryRouter>
    );

  it('loads compliance configurations and marks MOCK active and SANDBOX/PRODUCTION unavailable', async () => {
    setupFetch({
      configs: [
        makeConfig(),
        makeConfig({
          id: 'cfg-2',
          gstin: '29AABCU9603R1ZI',
          environment: 'SANDBOX',
          providerCode: 'NONE',
          active: false,
          einvoiceEnabled: false,
          ewayBillEnabled: false,
          hasCredentials: true,
          maskedApiUsername: 'gsp***r1',
        }),
      ],
    });

    renderView();

    await waitFor(() => {
      expect(screen.getByText(defaultGstin)).toBeTruthy();
    });

    expect(screen.getByText('GST Compliance Integration Settings')).toBeTruthy();
    expect(screen.getAllByText('MOCK — Simulated Integration').length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText(/SANDBOX: Unavailable in this phase/i)).toBeTruthy();
    expect(screen.getByText(/PRODUCTION: Unavailable in this phase/i)).toBeTruthy();
    expect(screen.getByText('Not required (MOCK)')).toBeTruthy();
    expect(screen.getByText('Configured (Masked) (gsp***r1)')).toBeTruthy();
    expect(document.querySelectorAll('input[type="password"]').length).toBe(0);

    const envSelect = document.getElementById('comp-env') as HTMLSelectElement;
    expect(envSelect.value).toBe('MOCK');
    const sandboxOpt = Array.from(envSelect.options).find((o) => o.value === 'SANDBOX');
    const prodOpt = Array.from(envSelect.options).find((o) => o.value === 'PRODUCTION');
    expect(sandboxOpt?.disabled).toBe(true);
    expect(prodOpt?.disabled).toBe(true);
  });

  it('allows OWNER to create or update MOCK configuration and validates GSTIN length', async () => {
    const upsertSpy = vi.fn();
    setupFetch({
      configs: [makeConfig({ einvoiceEnabled: true, ewayBillEnabled: false })],
      onUpsert: (body) => {
        upsertSpy(body);
        const b = body as {
          gstin: string;
          einvoiceEnabled: boolean;
          ewayBillEnabled: boolean;
          isActive: boolean;
        };
        return new Response(
          JSON.stringify(
            makeConfig({
              gstin: b.gstin,
              einvoiceEnabled: b.einvoiceEnabled,
              ewayBillEnabled: b.ewayBillEnabled,
              active: b.isActive,
            })
          ),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        );
      },
    });

    renderView();

    await waitFor(() => {
      expect(screen.getByText(defaultGstin)).toBeTruthy();
    });

    const gstinInput = document.getElementById('comp-gstin') as HTMLInputElement;
    fireEvent.change(gstinInput, { target: { value: 'SHORT' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save MOCK Configuration' }));

    await waitFor(() => {
      expect(screen.getByRole('alert').textContent).toContain('GSTIN must be exactly 15 characters');
    });
    expect(upsertSpy).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('button', { name: 'Edit' }));
    fireEvent.change(gstinInput, { target: { value: '27aabcu9603r1zm' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save MOCK Configuration' }));

    await waitFor(() => {
      expect(upsertSpy).toHaveBeenCalledWith({
        gstin: '27AABCU9603R1ZM',
        environment: 'MOCK',
        providerCode: 'MOCK',
        einvoiceEnabled: true,
        ewayBillEnabled: false,
        isActive: true,
      });
    });

    expect(screen.getByRole('status').textContent).toContain(
      'Saved MOCK compliance configuration for 27AABCU9603R1ZM'
    );
  });

  it('tests MOCK authentication and renders the test result card', async () => {
    const authSpy = vi.fn();
    setupFetch({
      configs: [makeConfig()],
      onTestAuth: (body) => {
        authSpy(body);
        return new Response(
          JSON.stringify({
            gstin: defaultGstin,
            environment: 'MOCK',
            providerCode: 'MOCK',
            outcome: 'SUCCESS',
            simulated: true,
            referenceId: 'MOCK-AUTH-42',
            message: 'Simulated auth OK',
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } }
        );
      },
    });

    renderView();

    await waitFor(() => {
      expect(screen.getByRole('button', { name: 'Test MOCK Auth' })).toBeTruthy();
    });

    fireEvent.click(screen.getByRole('button', { name: 'Test MOCK Auth' }));

    await waitFor(() => {
      expect(screen.getByText('Authentication Test Result')).toBeTruthy();
    });

    expect(authSpy).toHaveBeenCalledWith({ gstin: defaultGstin, environment: 'MOCK' });
    expect(screen.getByText('MOCK-AUTH-42')).toBeTruthy();
    expect(screen.getByText('Simulated auth OK')).toBeTruthy();
    expect(screen.getByText('MOCK (Simulated)')).toBeTruthy();
  });

  it('allows ADMIN to manage and restricts MEMBER to read-only view', async () => {
    setupFetch({ role: 'ADMIN', configs: [makeConfig()] });
    const { unmount } = renderView();

    await waitFor(() => {
      expect(screen.getByText(defaultGstin)).toBeTruthy();
    });
    expect(screen.getByRole('button', { name: 'Save MOCK Configuration' })).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Test MOCK Auth' })).toBeTruthy();
    unmount();

    setupFetch({ role: 'MEMBER', configs: [makeConfig()] });
    renderView();

    await waitFor(() => {
      expect(screen.getByText(defaultGstin)).toBeTruthy();
    });
    expect(screen.queryByRole('button', { name: 'Save MOCK Configuration' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Edit' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Test MOCK Auth' })).toBeNull();
  });

  it('shows empty state, API error, and navigates to E-Invoice / E-Way Bill tabs', async () => {
    const onNavigateTab = vi.fn();
    setupFetch({ configs: [] });
    const { unmount } = renderView({ onNavigateTab });

    await waitFor(() => {
      expect(screen.getByText(/No GST compliance configuration found yet/i)).toBeTruthy();
    });

    fireEvent.click(screen.getByRole('button', { name: 'E-Invoice' }));
    fireEvent.click(screen.getByRole('button', { name: 'E-Way Bill' }));
    expect(onNavigateTab).toHaveBeenCalledWith('eInvoice');
    expect(onNavigateTab).toHaveBeenCalledWith('eWayBill');
    unmount();

    setupFetch({
      onListError: () =>
        new Response(JSON.stringify({ message: 'Backend compliance error' }), {
          status: 500,
          headers: { 'Content-Type': 'application/json' },
        }),
    });
    renderView();

    await waitFor(() => {
      expect(screen.getByRole('alert').textContent).toContain('Backend compliance error');
    });
  });

  it('renders Hindi and Marathi translations', async () => {
    setupFetch({ configs: [makeConfig()] });
    await i18n.changeLanguage('hi');
    const { unmount } = renderView();

    await waitFor(() => {
      expect(screen.getByText('GST अनुपालन एकीकरण सेटिंग्स')).toBeTruthy();
    });
    unmount();

    await i18n.changeLanguage('mr');
    renderView();
    await waitFor(() => {
      expect(screen.getByText('GST अनुपालन एकत्रीकरण सेटिंग्ज')).toBeTruthy();
    });
  });
});
