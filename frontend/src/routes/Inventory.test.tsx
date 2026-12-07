import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { BrowserRouter } from 'react-router-dom';
import { Inventory } from './Inventory';
import { AuthProvider } from '../context/AuthContext';
import i18n from '../i18n';

describe('Inventory Foundation UI', () => {
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    i18n.changeLanguage('en');
    vi.restoreAllMocks();
    sessionStorage.setItem('authToken', 'test-token');
    sessionStorage.setItem('authUser', JSON.stringify({ id: 'u1', fullName: 'Owner', email: 'owner@test.com' }));
    localStorage.setItem('orgId', 'org-1');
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
      if (url.includes('/api/inventory/settings')) {
        if (method === 'PUT') {
          return Promise.resolve(new Response(JSON.stringify({ organizationId: 'org-1', costingMethod: 'FIFO', allowNegativeStock: false, costingMethodLocked: false, version: 1 }), { status: 200 }));
        }
        return Promise.resolve(new Response(JSON.stringify({ organizationId: 'org-1', costingMethod: 'WEIGHTED_AVERAGE', allowNegativeStock: false, costingMethodLocked: false, version: 0 }), { status: 200 }));
      }
      if (url.includes('/api/inventory/categories')) {
        if (method === 'POST') {
          return Promise.resolve(new Response(JSON.stringify({ id: 'cat-1', organizationId: 'org-1', name: 'Raw Materials', active: true, version: 0 }), { status: 201 }));
        }
        return Promise.resolve(new Response(JSON.stringify([{ id: 'cat-1', organizationId: 'org-1', name: 'Hardware', active: true, version: 0 }]), { status: 200 }));
      }
      if (url.includes('/api/inventory/units')) {
        if (method === 'POST') {
          return Promise.resolve(new Response(JSON.stringify({ id: 'u-box', organizationId: 'org-1', code: 'BOX', name: 'Box', active: true, version: 0 }), { status: 201 }));
        }
        return Promise.resolve(new Response(JSON.stringify([
          { id: 'u-pcs', organizationId: 'org-1', code: 'PCS', name: 'Pieces', active: true, version: 0 },
          { id: 'u-box', organizationId: 'org-1', code: 'BOX', name: 'Box', active: true, version: 0 },
        ]), { status: 200 }));
      }
      if (url.includes('/api/inventory/unit-conversions')) {
        if (method === 'POST') {
          return Promise.resolve(new Response(JSON.stringify({ id: 'conv-1', organizationId: 'org-1', fromUnitId: 'u-box', fromUnitCode: 'BOX', toUnitId: 'u-pcs', toUnitCode: 'PCS', conversionFactor: 12, version: 0 }), { status: 201 }));
        }
        return Promise.resolve(new Response(JSON.stringify([]), { status: 200 }));
      }
      if (url.includes('/api/accounting/accounts')) {
        return Promise.resolve(new Response(JSON.stringify([
          { id: 'acc-inv', accountCode: '1060', accountName: 'Inventory', accountType: 'ASSET', isActive: true },
          { id: 'acc-eq', accountCode: '3010', accountName: "Owner's Capital", accountType: 'EQUITY', isActive: true },
        ]), { status: 200 }));
      }
      if (url.includes('/api/inventory/warehouses')) {
        if (method === 'POST') {
          return Promise.resolve(new Response(JSON.stringify({ id: 'wh-1', organizationId: 'org-1', code: 'WH-MAIN', name: 'Main Warehouse', default: true, active: true, version: 0 }), { status: 201 }));
        }
        return Promise.resolve(new Response(JSON.stringify([
          { id: 'wh-1', organizationId: 'org-1', code: 'WH-MAIN', name: 'Main Warehouse', default: true, active: true, version: 0 },
        ]), { status: 200 }));
      }
      if (url.includes('/api/inventory/opening-stock')) {
        if (method === 'POST' && url.includes('/post')) {
          return Promise.resolve(new Response(JSON.stringify({ id: 'os-1', referenceNumber: 'OS-001', itemId: 'item-1', itemName: 'Steel Bolt', warehouseId: 'wh-1', warehouseName: 'Main Warehouse', unitId: 'u-pcs', baseUnitCode: 'PCS', enteredQuantity: 10, baseQuantity: 10, unitCost: 20, totalValue: 200, openingDate: '2026-04-01', equityAccountId: 'acc-eq', status: 'POSTED', version: 1 }), { status: 200 }));
        }
        if (method === 'POST') {
          return Promise.resolve(new Response(JSON.stringify({ id: 'os-1', referenceNumber: 'OS-001', itemId: 'item-1', itemName: 'Steel Bolt', warehouseId: 'wh-1', warehouseName: 'Main Warehouse', unitId: 'u-pcs', baseUnitCode: 'PCS', enteredQuantity: 10, baseQuantity: 10, unitCost: 20, totalValue: 200, openingDate: '2026-04-01', equityAccountId: 'acc-eq', status: 'DRAFT', version: 0 }), { status: 201 }));
        }
        return Promise.resolve(new Response(JSON.stringify({
          content: [{ id: 'os-1', referenceNumber: 'OS-001', itemId: 'item-1', itemName: 'Steel Bolt', warehouseId: 'wh-1', warehouseName: 'Main Warehouse', unitId: 'u-pcs', baseUnitCode: 'PCS', enteredQuantity: 10, baseQuantity: 10, unitCost: 20, totalValue: 200, openingDate: '2026-04-01', equityAccountId: 'acc-eq', status: 'DRAFT', version: 0 }],
          page: 0,
          size: 20,
          totalElements: 1,
          totalPages: 1,
          last: true,
        }), { status: 200 }));
      }
      if (url.includes('/api/inventory/items')) {
        if (method === 'POST') {
          return Promise.resolve(new Response(JSON.stringify({ id: 'item-2', organizationId: 'org-1', sku: 'SKU-2', name: 'Copper Wire', itemType: 'STOCK', baseUnitId: 'u-pcs', baseUnitCode: 'PCS', purchasePrice: 100, sellingPrice: 150, reorderLevel: 5, active: true, version: 0 }), { status: 201 }));
        }
        return Promise.resolve(new Response(JSON.stringify({
          content: [{ id: 'item-1', organizationId: 'org-1', sku: 'SKU-1', name: 'Steel Bolt', itemType: 'STOCK', categoryId: 'cat-1', categoryName: 'Hardware', baseUnitId: 'u-pcs', baseUnitCode: 'PCS', purchasePrice: 10, sellingPrice: 20, reorderLevel: 5, active: true, version: 0 }],
          page: 0,
          size: 20,
          totalElements: 1,
          totalPages: 1,
          last: true,
        }), { status: 200 }));
      }
      return Promise.resolve(new Response(JSON.stringify([]), { status: 200 }));
    });
  };

  const renderInventory = () =>
    render(
      <BrowserRouter>
        <AuthProvider>
          <Inventory />
        </AuthProvider>
      </BrowserRouter>
    );

  it('renders dashboard without fake stock metrics and navigates tabs in en/hi/mr', async () => {
    mockFetch('OWNER');
    renderInventory();

    expect(await screen.findByText(/Stock quantities, warehouse balances/i)).toBeInTheDocument();
    expect(screen.getByText('WEIGHTED_AVERAGE')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('tab', { name: 'Items' }));
    expect(await screen.findByText('Steel Bolt')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('tab', { name: 'Settings' }));
    expect(await screen.findByLabelText('Costing Method')).toHaveValue('WEIGHTED_AVERAGE');

    await i18n.changeLanguage('hi');
    expect(await screen.findByRole('heading', { level: 3, name: /इन्वेंटरी सेटिंग्स/ })).toBeInTheDocument();

    await i18n.changeLanguage('mr');
    expect(await screen.findByRole('heading', { level: 3, name: /इन्व्हेंटरी सेटिंग्ज/ })).toBeInTheDocument();
  });

  it('allows OWNER to create item and unit conversion, and hides write controls from MEMBER', async () => {
    mockFetch('OWNER');
    const { unmount } = renderInventory();

    fireEvent.click(await screen.findByRole('tab', { name: 'Items' }));
    expect(await screen.findByText('Steel Bolt')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: '+ New Item' }));
    fireEvent.change(screen.getByLabelText('Item Name'), { target: { value: 'Copper Wire' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));

    await waitFor(() => {
      expect(screen.getByText('Inventory item created.')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('tab', { name: 'Units' }));
    fireEvent.change(screen.getByLabelText('From Unit'), { target: { value: 'u-box' } });
    fireEvent.change(screen.getByLabelText('To Unit'), { target: { value: 'u-pcs' } });
    fireEvent.change(screen.getByLabelText('Conversion Factor'), { target: { value: '12' } });
    fireEvent.click(screen.getByRole('button', { name: 'Add Conversion' }));

    await waitFor(() => {
      expect(screen.getByText('Unit conversion created.')).toBeInTheDocument();
    });
    unmount();

    mockFetch('MEMBER');
    renderInventory();
    fireEvent.click(await screen.findByRole('tab', { name: 'Items' }));
    await screen.findByText('Steel Bolt');
    expect(screen.queryByRole('button', { name: '+ New Item' })).not.toBeInTheDocument();
  });

  it('supports Warehouse CRUD and Opening Stock draft creation and posting', async () => {
    mockFetch('OWNER');
    renderInventory();

    fireEvent.click(await screen.findByRole('tab', { name: 'Warehouses' }));
    expect(await screen.findByText('WH-MAIN')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Warehouse Code'), { target: { value: 'WH-2' } });
    fireEvent.change(screen.getByLabelText('Warehouse Name'), { target: { value: 'Branch' } });
    fireEvent.click(screen.getByRole('button', { name: 'Add Warehouse' }));
    await waitFor(() => {
      expect(screen.getByText('Warehouse created.')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('tab', { name: 'Opening Stock' }));
    expect(await screen.findByText('OS-001')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Stock Item'), { target: { value: 'item-1' } });
    fireEvent.change(screen.getAllByLabelText('Warehouse')[0], { target: { value: 'wh-1' } });
    fireEvent.change(screen.getByLabelText('Opening Equity Account'), { target: { value: 'acc-eq' } });
    fireEvent.change(screen.getByLabelText('Quantity'), { target: { value: '10' } });
    fireEvent.change(screen.getByLabelText('Unit Cost (Base Unit)'), { target: { value: '20' } });
    expect(screen.getByText(/Total Value: 200\.00/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Save Draft' }));
    await waitFor(() => {
      expect(screen.getByText('Opening stock draft created.')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: 'Post' }));
    await waitFor(() => {
      expect(screen.getByText('Opening stock posted to ledger and accounting.')).toBeInTheDocument();
    });
  });
});
