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

  const mockFetch = (role = 'OWNER', options?: { failDashboardOnce?: boolean }) => {
    let dashboardFailures = options?.failDashboardOnce ? 1 : 0;
    globalThis.fetch = vi.fn().mockImplementation((input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      const method = init?.method || 'GET';

      if (url.includes('/api/auth/me')) {
        return Promise.resolve(new Response(JSON.stringify({ id: 'u1', fullName: 'Owner', email: 'owner@test.com' }), { status: 200 }));
      }
      if (url.includes('/api/organizations')) {
        return Promise.resolve(new Response(JSON.stringify([{ id: 'org-1', businessName: 'Acme Corp', currentRole: role, isActive: true }]), { status: 200 }));
      }
      if (url.includes('/api/inventory/reports/dashboard')) {
        if (dashboardFailures > 0) {
          dashboardFailures -= 1;
          return Promise.resolve(new Response(JSON.stringify({ message: 'Dashboard unavailable' }), { status: 500 }));
        }
        const whFiltered = url.includes('warehouseId=wh-1');
        return Promise.resolve(
          new Response(
            JSON.stringify({
              totalStockQuantity: whFiltered ? 40 : 120,
              totalInventoryValuation: whFiltered ? 4000 : 12000,
              activeStockItemCount: 3,
              lowStockCount: 1,
              outOfStockCount: 0,
              negativeStockCount: 0,
              costingMethod: 'WEIGHTED_AVERAGE',
              warehouseSummaries: [
                {
                  warehouseId: 'wh-1',
                  warehouseCode: 'MAIN',
                  warehouseName: 'Main Warehouse',
                  itemCount: 3,
                  totalQuantity: whFiltered ? 40 : 120,
                  totalValuation: whFiltered ? 4000 : 12000,
                },
              ],
              recentMovements: [
                {
                  id: 'mov-1',
                  organizationId: 'org-1',
                  movementNumber: 'SM-0001',
                  movementType: 'RECEIPT',
                  sourceType: 'MANUAL',
                  movementDate: '2026-04-01',
                  status: 'POSTED',
                  version: 1,
                  lines: [
                    {
                      id: 'line-1',
                      lineNumber: 1,
                      itemId: 'item-1',
                      warehouseId: 'wh-1',
                      warehouseCode: 'MAIN',
                      warehouseName: 'Main Warehouse',
                      direction: 'IN',
                      quantity: 10,
                      unitCost: 100,
                      totalValue: 1000,
                    },
                  ],
                },
              ],
              alerts: {
                warehouseScoped: whFiltered,
                lowStockAlerts: [
                  {
                    alertType: 'LOW_STOCK',
                    itemId: 'item-1',
                    itemSku: 'SKU-1',
                    itemName: 'Steel Bolt',
                    warehouseId: 'wh-1',
                    warehouseCode: 'MAIN',
                    warehouseName: 'Main Warehouse',
                    quantityOnHand: 2,
                    reorderLevel: 5,
                    message: 'Below reorder level',
                  },
                ],
                outOfStockAlerts: [],
                negativeStockAlerts: [],
                configurationWarnings: [],
              },
              glReconciliation: {
                subledgerValuation: whFiltered ? 4000 : 12000,
                glInventoryAssetBalance: 12000,
                variance: whFiltered ? -8000 : 0,
                status: whFiltered ? 'DISCREPANCY' : 'MATCHED',
                accountBreakdowns: [],
              },
            }),
            { status: 200 }
          )
        );
      }
      if (url.includes('/api/inventory/reports/stock-summary')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              content: [],
              page: 0,
              size: 20,
              totalElements: 0,
              totalPages: 0,
              last: true,
            }),
            { status: 200 }
          )
        );
      }
      if (url.includes('/api/inventory/reports/alerts')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              warehouseScoped: false,
              lowStockAlerts: [],
              outOfStockAlerts: [],
              negativeStockAlerts: [],
              configurationWarnings: [],
            }),
            { status: 200 }
          )
        );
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

  it('renders live inventory dashboard metrics and navigates tabs in en/hi/mr', async () => {
    mockFetch('OWNER');
    renderInventory();

    expect((await screen.findAllByText('120')).length).toBeGreaterThan(0);
    expect(screen.getAllByText('₹12,000.00').length).toBeGreaterThan(0);
    expect(screen.getByText('WEIGHTED_AVERAGE')).toBeInTheDocument();
    expect(screen.getByText('MATCHED')).toBeInTheDocument();
    expect(screen.getByText('SM-0001')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('tab', { name: 'Items' }));
    expect(await screen.findByText('Steel Bolt')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('tab', { name: 'Settings' }));
    expect(await screen.findByLabelText('Costing Method')).toHaveValue('WEIGHTED_AVERAGE');

    await i18n.changeLanguage('hi');
    expect(await screen.findByRole('heading', { level: 3, name: /इन्वेंटरी सेटिंग्स/ })).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: 'रिपोर्ट्स' })).toBeInTheDocument();

    await i18n.changeLanguage('mr');
    expect(await screen.findByRole('heading', { level: 3, name: /इन्व्हेंटरी सेटिंग्ज/ })).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: 'अहवाल' })).toBeInTheDocument();
  });

  it('supports dashboard error retry, warehouse filter, and navigating to reports', async () => {
    mockFetch('OWNER', { failDashboardOnce: true });
    renderInventory();

    expect(await screen.findByRole('alert')).toHaveTextContent(/Dashboard unavailable/i);
    fireEvent.click(screen.getByRole('button', { name: 'Retry' }));

    expect((await screen.findAllByText('120')).length).toBeGreaterThan(0);

    fireEvent.change(screen.getByLabelText('Warehouse Filter'), { target: { value: 'wh-1' } });
    expect((await screen.findAllByText('40')).length).toBeGreaterThan(0);
    expect(screen.getByText('DISCREPANCY')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Open Reports' }));
    expect(await screen.findByRole('heading', { level: 3, name: /Inventory Reports & Alerts/i })).toBeInTheDocument();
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
