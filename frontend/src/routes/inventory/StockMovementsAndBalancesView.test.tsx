import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { BrowserRouter } from 'react-router-dom';
import { Inventory } from '../Inventory';
import { AuthProvider } from '../../context/AuthContext';
import i18n from '../../i18n';

describe('Stock Balances & Stock Movements UI', () => {
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    i18n.changeLanguage('en');
    vi.restoreAllMocks();
    sessionStorage.setItem('authToken', 'test-token');
    sessionStorage.setItem('authUser', JSON.stringify({ id: 'u1', fullName: 'Owner', email: 'owner@test.com' }));
    localStorage.setItem('orgId', 'org-1');
    vi.spyOn(window, 'confirm').mockReturnValue(true);
  });

  const mockFetch = (role = 'OWNER') => {
    globalThis.fetch = vi.fn().mockImplementation((input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      const method = init?.method || 'GET';

      if (url.includes('/api/auth/me')) {
        return Promise.resolve(new Response(JSON.stringify({ id: 'u1', fullName: 'Owner', email: 'owner@test.com' }), { status: 200 }));
      }
      if (url.includes('/api/organizations')) {
        return Promise.resolve(new Response(JSON.stringify([{ id: 'org-1', businessName: 'Acme Corp', currentRole: role, isActive: true }]), { status: 200 }));
      }
      if (url.includes('/api/inventory/balances')) {
        return Promise.resolve(new Response(JSON.stringify({
          content: [{ id: 'b-1', itemId: 'item-1', itemSku: 'SKU-1', itemName: 'Steel Bolt', baseUnitCode: 'PCS', warehouseId: 'wh-1', warehouseCode: 'WH-MAIN', warehouseName: 'Main', quantityOnHand: 25, averageUnitCost: 12, totalValue: 300 }],
          page: 0, size: 20, totalElements: 1, totalPages: 1, last: true,
        }), { status: 200 }));
      }
      if (url.includes('/api/inventory/movements/mov-1/post') && method === 'POST') {
        return Promise.resolve(new Response(JSON.stringify({ id: 'mov-1', movementNumber: 'MOV-2026-00001', movementType: 'PURCHASE_RECEIPT', movementDate: '2026-04-10', status: 'POSTED', lines: [] }), { status: 200 }));
      }
      if (url.includes('/api/inventory/movements/mov-1') && method === 'GET') {
        return Promise.resolve(new Response(JSON.stringify({
          id: 'mov-1', movementNumber: 'MOV-2026-00001', movementType: 'PURCHASE_RECEIPT', movementDate: '2026-04-10', status: 'DRAFT',
          lines: [{ id: 'l-1', lineNumber: 1, itemId: 'item-1', itemName: 'Steel Bolt', baseUnitCode: 'PCS', warehouseId: 'wh-1', warehouseCode: 'WH-MAIN', warehouseName: 'Main', direction: 'IN', quantity: 10, unitCost: 12, totalValue: 120 }],
        }), { status: 200 }));
      }
      if (url.includes('/api/inventory/movements/receipt') && method === 'POST') {
        return Promise.resolve(new Response(JSON.stringify({ id: 'mov-2', movementNumber: 'MOV-2026-00002', movementType: 'PURCHASE_RECEIPT', movementDate: '2026-04-10', status: 'DRAFT' }), { status: 201 }));
      }
      if (url.includes('/api/inventory/movements')) {
        return Promise.resolve(new Response(JSON.stringify({
          content: [{ id: 'mov-1', movementNumber: 'MOV-2026-00001', movementType: 'PURCHASE_RECEIPT', movementDate: '2026-04-10', status: 'DRAFT', notes: 'Initial batch' }],
          page: 0, size: 20, totalElements: 1, totalPages: 1, last: true,
        }), { status: 200 }));
      }
      if (url.includes('/api/inventory/items')) {
        return Promise.resolve(new Response(JSON.stringify({
          content: [{ id: 'item-1', sku: 'SKU-1', name: 'Steel Bolt', itemType: 'STOCK', baseUnitId: 'u-pcs', baseUnitCode: 'PCS', active: true }],
          page: 0, size: 20, totalElements: 1, totalPages: 1, last: true,
        }), { status: 200 }));
      }
      if (url.includes('/api/inventory/warehouses')) {
        return Promise.resolve(new Response(JSON.stringify([
          { id: 'wh-1', code: 'WH-MAIN', name: 'Main', default: true, active: true },
          { id: 'wh-2', code: 'WH-BR', name: 'Branch', default: false, active: true },
        ]), { status: 200 }));
      }
      if (url.includes('/api/inventory/units')) {
        return Promise.resolve(new Response(JSON.stringify([{ id: 'u-pcs', code: 'PCS', name: 'Pieces', active: true }]), { status: 200 }));
      }
      if (url.includes('/api/inventory/settings')) {
        return Promise.resolve(new Response(JSON.stringify({ organizationId: 'org-1', costingMethod: 'WEIGHTED_AVERAGE', allowNegativeStock: false }), { status: 200 }));
      }
      return Promise.resolve(new Response(JSON.stringify([]), { status: 200 }));
    });
  };

  it('loads stock balances, movements, details, receipt creation, and enforces MEMBER read-only', async () => {
    mockFetch('OWNER');
    const { unmount } = render(
      <BrowserRouter>
        <AuthProvider>
          <Inventory />
        </AuthProvider>
      </BrowserRouter>
    );

    fireEvent.click(await screen.findByRole('tab', { name: 'Stock Balances' }));
    expect(await screen.findByText('Steel Bolt')).toBeInTheDocument();
    expect(screen.getByText('300.00')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('tab', { name: 'Stock Movements' }));
    expect(await screen.findByText('MOV-2026-00001')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Details' }));
    expect(await screen.findByText(/Movement Details: MOV-2026-00001/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: '+ Stock Receipt' }));
    fireEvent.change(document.getElementById('mov-item')!, { target: { value: 'item-1' } });
    fireEvent.change(document.getElementById('mov-wh')!, { target: { value: 'wh-1' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));
    await waitFor(() => {
      expect(screen.getByText('Stock movement saved.')).toBeInTheDocument();
    });

    await i18n.changeLanguage('hi');
    expect(await screen.findByText(/स्टॉक मूवमेंट और लेजर/)).toBeInTheDocument();
    await i18n.changeLanguage('mr');
    expect(await screen.findByText(/स्टॉक हालचाल आणि लेजर/)).toBeInTheDocument();
    unmount();

    i18n.changeLanguage('en');
    mockFetch('MEMBER');
    render(
      <BrowserRouter>
        <AuthProvider>
          <Inventory />
        </AuthProvider>
      </BrowserRouter>
    );
    fireEvent.click(await screen.findByRole('tab', { name: 'Stock Movements' }));
    await screen.findByText('MOV-2026-00001');
    expect(screen.queryByRole('button', { name: '+ Stock Receipt' })).not.toBeInTheDocument();
  });
});
