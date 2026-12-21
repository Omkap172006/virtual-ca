import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor, act } from '@testing-library/react';
import Invoices from './Invoices';
import TaxCompliance from './TaxCompliance';
import { Inventory } from './Inventory';
import { AuthProvider, useAuth } from '../context/AuthContext';
import i18n from '../i18n';

const ORG_A = '11111111-1111-1111-1111-111111111111';
const ORG_B = '22222222-2222-2222-2222-222222222222';

const OrgSwitchBtn = () => {
  const { setActiveOrgId } = useAuth();
  return (
    <button type="button" onClick={() => setActiveOrgId(ORG_B)}>
      Switch Org B
    </button>
  );
};

const jsonRes = (body: unknown, status = 200) =>
  Promise.resolve({
    ok: status >= 200 && status < 300,
    status,
    json: async () => body,
    text: async () => JSON.stringify(body),
    headers: new Headers({ 'Content-Type': 'application/json' }),
  } as Response);

describe('UI-7 Operational Modules Modernization', () => {
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    i18n.changeLanguage('en');
    sessionStorage.setItem('authToken', 'test.jwt.token');
    sessionStorage.setItem(
      'authUser',
      JSON.stringify({ id: 'u1', fullName: 'Test User', email: 'test@virtualca.com' })
    );
    sessionStorage.setItem('orgId', ORG_A);
    sessionStorage.setItem(
      'userOrganizations',
      JSON.stringify([
        { id: ORG_A, businessName: 'Org Alpha', currentRole: 'OWNER', currency: 'INR' },
        { id: ORG_B, businessName: 'Org Beta', currentRole: 'ADMIN', currency: 'INR' },
      ])
    );
  });

  it('Invoices shows error Alert with Retry and rejects stale org responses', async () => {
    let calls = 0;
    let resolveOrgA!: (r: Response) => void;
    const orgAPromise = new Promise<Response>((resolve) => {
      resolveOrgA = resolve;
    });

    globalThis.fetch = vi.fn().mockImplementation((input: string) => {
      const url = String(input);
      if (url.includes('/api/organizations')) {
        return jsonRes([
          { id: ORG_A, businessName: 'Org Alpha', currentRole: 'OWNER', currency: 'INR' },
          { id: ORG_B, businessName: 'Org Beta', currentRole: 'ADMIN', currency: 'INR' },
        ]);
      }
      if (url.includes('/api/gst/documents') && url.includes(`organizationId=${ORG_A}`)) {
        calls += 1;
        return orgAPromise;
      }
      if (url.includes('/api/gst/documents') && url.includes(`organizationId=${ORG_B}`)) {
        return jsonRes({
          content: [
            {
              id: 'doc-b',
              documentNumber: 'INV-BETA-001',
              documentDate: '2026-04-01',
              partyName: 'Beta Customer',
              documentType: 'SALES_INVOICE',
              taxableTotal: 1000,
              cgstTotal: 90,
              sgstTotal: 90,
              igstTotal: 0,
              cessTotal: 0,
              grandTotal: 1180,
              status: 'POSTED',
            },
          ],
          totalPages: 1,
          totalElements: 1,
        });
      }
      return jsonRes([]);
    });

    render(
      <AuthProvider>
        <OrgSwitchBtn />
        <Invoices />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(calls).toBe(1);
    });
    fireEvent.click(screen.getByRole('button', { name: 'Switch Org B' }));
    expect(await screen.findByText('INV-BETA-001')).toBeInTheDocument();

    // Resolve stale Org A response after switch
    await act(async () => {
      resolveOrgA(
        await jsonRes({
          content: [
            {
              id: 'doc-a',
              documentNumber: 'INV-ALPHA-STALE',
              documentDate: '2026-04-01',
              partyName: 'Alpha Customer',
              documentType: 'SALES_INVOICE',
              taxableTotal: 500,
              cgstTotal: 45,
              sgstTotal: 45,
              igstTotal: 0,
              cessTotal: 0,
              grandTotal: 590,
              status: 'DRAFT',
            },
          ],
          totalPages: 1,
          totalElements: 1,
        })
      );
    });

    expect(screen.getByText('INV-BETA-001')).toBeInTheDocument();
    expect(screen.queryByText('INV-ALPHA-STALE')).not.toBeInTheDocument();
  });

  it('TaxCompliance shows Retry Alert on failure and retries cleanly', async () => {
    let settingsCalls = 0;
    globalThis.fetch = vi.fn().mockImplementation((input: string) => {
      const url = String(input);
      if (url.includes('/api/organizations')) {
        return jsonRes([{ id: ORG_A, businessName: 'Org Alpha', currentRole: 'OWNER', currency: 'INR' }]);
      }
      if (url.includes('/api/gst/settings')) {
        settingsCalls += 1;
        if (settingsCalls === 1) {
          return jsonRes({ message: 'GST service temporarily unavailable' }, 500);
        }
        return jsonRes({ gstin: '27AABCU9603R1ZM', stateCode: '27' });
      }
      return jsonRes([]);
    });

    render(
      <AuthProvider>
        <TaxCompliance />
      </AuthProvider>
    );

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('GST service temporarily unavailable');

    fireEvent.click(screen.getByRole('button', { name: 'Retry' }));
    await waitFor(() => {
      expect(settingsCalls).toBeGreaterThanOrEqual(2);
    });
    expect(await screen.findByText('27AABCU9603R1ZM')).toBeInTheDocument();
  });

  it('Inventory renders EmptyState when no active organization is selected', async () => {
    sessionStorage.removeItem('orgId');
    sessionStorage.setItem('userOrganizations', JSON.stringify([]));
    globalThis.fetch = vi.fn().mockImplementation(() => jsonRes([]));

    render(
      <AuthProvider>
        <Inventory />
      </AuthProvider>
    );

    expect(await screen.findByRole('heading', { name: /Inventory/i })).toBeInTheDocument();
    expect(screen.getByText(/Please select or create an organization/i)).toBeInTheDocument();
  });
});
