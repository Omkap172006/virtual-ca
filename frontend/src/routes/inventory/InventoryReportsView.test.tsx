import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { BrowserRouter } from 'react-router-dom';
import { AuthProvider } from '../../context/AuthContext';
import i18n from '../../i18n';
import { InventoryReportsView } from './InventoryReportsView';
import { InventoryCategory, InventoryItem, InventoryWarehouse } from '../../types/inventory';

const sampleItems: InventoryItem[] = [
  {
    id: 'item-1',
    organizationId: 'org-1',
    sku: 'SKU-1',
    name: 'Steel Bolt',
    itemType: 'STOCK',
    categoryId: 'cat-1',
    categoryName: 'Hardware',
    baseUnitId: 'u-pcs',
    baseUnitCode: 'PCS',
    purchasePrice: 10,
    sellingPrice: 20,
    reorderLevel: 5,
    active: true,
    version: 0,
  },
];

const sampleWarehouses: InventoryWarehouse[] = [
  {
    id: 'wh-1',
    organizationId: 'org-1',
    code: 'MAIN',
    name: 'Main Warehouse',
    default: true,
    active: true,
    version: 0,
  },
];

const sampleCategories: InventoryCategory[] = [
  {
    id: 'cat-1',
    organizationId: 'org-1',
    name: 'Hardware',
    active: true,
    version: 0,
  },
];

describe('InventoryReportsView', () => {
  beforeEach(async () => {
    vi.restoreAllMocks();
    await i18n.changeLanguage('en');
    sessionStorage.setItem('authToken', 'tok-123');
    sessionStorage.setItem('authUser', JSON.stringify({ id: 'u1', fullName: 'Owner', email: 'owner@test.com' }));
    localStorage.setItem('orgId', 'org-1');
  });

  const mockFetch = (options?: { failExport?: boolean }) => {
    const fetchMock = vi.fn().mockImplementation((input: RequestInfo | URL) => {
      const url = String(input);

      if (url.includes('/api/auth/me')) {
        return Promise.resolve(new Response(JSON.stringify({ id: 'u1', fullName: 'Owner', email: 'owner@test.com' }), { status: 200 }));
      }
      if (url.includes('/api/organizations')) {
        return Promise.resolve(new Response(JSON.stringify([{ id: 'org-1', businessName: 'Acme Corp', currentRole: 'OWNER', isActive: true }]), { status: 200 }));
      }
      if (url.includes('/api/inventory/reports/stock-summary')) {
        const pageParam = url.includes('page=1') ? 1 : 0;
        const lowOnly = url.includes('lowStockOnly=true');
        return Promise.resolve(
          new Response(
            JSON.stringify({
              content: [
                {
                  itemId: 'item-1',
                  itemSku: 'SKU-1',
                  itemName: pageParam === 1 ? 'Copper Wire' : 'Steel Bolt',
                  itemType: 'STOCK',
                  categoryId: 'cat-1',
                  categoryName: 'Hardware',
                  baseUnitCode: 'PCS',
                  warehouseId: 'wh-1',
                  warehouseCode: 'MAIN',
                  warehouseName: 'Main Warehouse',
                  quantityOnHand: lowOnly ? 2 : 50,
                  averageUnitCost: 10,
                  stockValuation: lowOnly ? 20 : 500,
                  reorderLevel: 5,
                  stockStatus: lowOnly ? 'LOW' : 'OK',
                },
              ],
              page: pageParam,
              size: 20,
              totalElements: 25,
              totalPages: 2,
              last: pageParam === 1,
            }),
            { status: 200 }
          )
        );
      }
      if (url.includes('/api/inventory/reports/stock-ledger')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              itemId: 'item-1',
              itemSku: 'SKU-1',
              itemName: 'Steel Bolt',
              openingQuantity: 10,
              openingValuation: 100,
              entries: {
                content: [
                  {
                    movementId: 'mov-1',
                    movementLineId: 'line-1',
                    movementDate: '2026-04-02',
                    movementNumber: 'SM-0010',
                    movementType: 'RECEIPT',
                    status: 'POSTED',
                    warehouseId: 'wh-1',
                    warehouseCode: 'MAIN',
                    inwardQuantity: 5,
                    outwardQuantity: 0,
                    unitCost: 12,
                    movementValue: 60,
                    runningQuantity: 15,
                    runningValue: 160,
                    notes: 'Purchase receipt',
                  },
                ],
                page: 0,
                size: 20,
                totalElements: 1,
                totalPages: 1,
                last: true,
              },
            }),
            { status: 200 }
          )
        );
      }
      if (url.includes('/api/inventory/reports/valuation')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              reportNotice: 'Shows current on-hand stock valuation as of now.',
              costingMethod: 'FIFO',
              totalValuation: 500,
              glReconciliation: {
                subledgerValuation: 500,
                glInventoryAssetBalance: 500,
                variance: 0,
                status: 'MATCHED',
                accountBreakdowns: [],
              },
              items: {
                content: [
                  {
                    itemId: 'item-1',
                    itemSku: 'SKU-1',
                    itemName: 'Steel Bolt',
                    warehouseId: 'wh-1',
                    warehouseCode: 'MAIN',
                    warehouseName: 'Main Warehouse',
                    baseUnitCode: 'PCS',
                    quantityOnHand: 50,
                    averageUnitCost: 10,
                    balanceTotalValue: 500,
                    fifoLayerTotalValue: 450,
                    layerDiscrepancy: 50,
                    layers: [
                      {
                        layerId: 'layer-1',
                        receivedDate: '2026-04-01',
                        originalQuantity: 50,
                        remainingQuantity: 45,
                        unitCost: 10,
                        remainingValue: 450,
                      },
                    ],
                  },
                ],
                page: 0,
                size: 20,
                totalElements: 1,
                totalPages: 1,
                last: true,
              },
            }),
            { status: 200 }
          )
        );
      }
      if (url.includes('/api/inventory/reports/purchase-sales-summary')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              content: [
                {
                  itemId: 'item-1',
                  itemSku: 'SKU-1',
                  itemName: 'Steel Bolt',
                  baseUnitCode: 'PCS',
                  purchaseReceiptQty: 100,
                  purchaseReceiptValue: 1000,
                  purchaseReturnQty: 5,
                  purchaseReturnValue: 50,
                  salesIssueQty: 40,
                  salesIssueValue: 800,
                  salesReturnQty: 2,
                  salesReturnValue: 40,
                  adjustmentNetQty: -3,
                  adjustmentNetValue: -30,
                  transferInQty: 0,
                  transferOutQty: 0,
                  netQuantityMovement: 54,
                  netValueMovement: 160,
                  valuationBasisNote: 'Cost basis',
                },
              ],
              page: 0,
              size: 20,
              totalElements: 1,
              totalPages: 1,
              last: true,
            }),
            { status: 200 }
          )
        );
      }
      if (url.includes('/api/inventory/reports/dashboard') || url.includes('/api/inventory/reports/alerts')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              totalStockQuantity: 100,
              totalInventoryValuation: 1000,
              activeStockItemCount: 1,
              lowStockCount: 1,
              outOfStockCount: 0,
              negativeStockCount: 0,
              costingMethod: 'FIFO',
              warehouseSummaries: [],
              recentMovements: [],
              glReconciliation: {
                subledgerValuation: 1000,
                glInventoryAssetBalance: 1000,
                variance: 0,
                status: 'MATCHED',
                accountBreakdowns: [],
              },
              alerts: {
                warehouseScoped: false,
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
                configurationWarnings: [
                  {
                    alertType: 'CONFIG_WARNING',
                    message: 'Default adjustment account not set',
                  },
                ],
              },
            }),
            { status: 200 }
          )
        );
      }
      if (url.includes('/api/inventory/reports/export/')) {
        if (options?.failExport) {
          return Promise.resolve(new Response(JSON.stringify({ message: 'Export failed' }), { status: 500 }));
        }
        return Promise.resolve(new Response('col1,col2\n1,2\n', { status: 200 }));
      }
      return Promise.resolve(new Response(JSON.stringify([]), { status: 200 }));
    });
    globalThis.fetch = fetchMock;
    return fetchMock;
  };

  const renderReports = () =>
    render(
      <BrowserRouter>
        <AuthProvider>
          <InventoryReportsView
            activeOrgId="org-1"
            items={sampleItems}
            warehouses={sampleWarehouses}
            categories={sampleCategories}
          />
        </AuthProvider>
      </BrowserRouter>
    );

  it('loads stock summary with auth headers, supports filters and pagination', async () => {
    const fetchMock = mockFetch();
    renderReports();

    expect(await screen.findByText('Steel Bolt')).toBeInTheDocument();

    const summaryCall = fetchMock.mock.calls.find(([url]) => String(url).includes('/api/inventory/reports/stock-summary'));
    expect(summaryCall).toBeTruthy();
    const headers = (summaryCall?.[1]?.headers || {}) as Record<string, string>;
    expect(headers['Authorization']).toBe('Bearer tok-123');
    expect(headers['X-Org-Id']).toBe('org-1');

    fireEvent.change(screen.getByLabelText('Stock Status'), { target: { value: 'LOW' } });
    expect(await screen.findByText('LOW')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Next' }));
    expect(await screen.findByText('Copper Wire')).toBeInTheDocument();
  });

  it('renders stock ledger, valuation with FIFO discrepancy, purchase/sales summary, and alerts', async () => {
    mockFetch();
    renderReports();

    // Stock Ledger
    fireEvent.click(screen.getByRole('tab', { name: 'Stock Ledger' }));
    expect(await screen.findByText('Select an item to view its stock ledger.')).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText(/Item/i), { target: { value: 'item-1' } });
    expect(await screen.findByText('SM-0010')).toBeInTheDocument();
    expect(screen.getByText('₹160.00')).toBeInTheDocument();

    // Valuation
    fireEvent.click(screen.getByRole('tab', { name: 'Stock Valuation' }));
    expect(await screen.findByText(/Shows current on-hand stock valuation as of now/i)).toBeInTheDocument();
    expect(screen.getByText(/FIFO layer discrepancy detected/i)).toBeInTheDocument();

    // Purchase & Sales Summary
    fireEvent.click(screen.getByRole('tab', { name: 'Purchase & Sales Summary' }));
    expect(await screen.findByText(/100\s*\/\s*₹1,000\.00/)).toBeInTheDocument();
    expect(screen.getByText(/54\s*\/\s*₹160\.00/)).toBeInTheDocument();

    // Alerts
    fireEvent.click(screen.getByRole('tab', { name: 'Alerts' }));
    expect(await screen.findByText(/Below reorder level/i)).toBeInTheDocument();
    expect(screen.getByText(/Default adjustment account not set/i)).toBeInTheDocument();
  });

  it('exports CSV/XLSX/PDF and handles export failure', async () => {
    const createObjectURLMock = vi.fn(() => 'blob:mock-url');
    const revokeObjectURLMock = vi.fn();
    globalThis.URL.createObjectURL = createObjectURLMock;
    globalThis.URL.revokeObjectURL = revokeObjectURLMock;

    const fetchMock = mockFetch();
    renderReports();
    expect(await screen.findByText('Steel Bolt')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /CSV/i }));
    await waitFor(() => {
      expect(fetchMock.mock.calls.some(([url]) => String(url).includes('/api/inventory/reports/export/stock-summary') && String(url).includes('format=csv'))).toBe(true);
    });

    fireEvent.click(screen.getByRole('button', { name: /XLSX/i }));
    await waitFor(() => {
      expect(fetchMock.mock.calls.some(([url]) => String(url).includes('format=xlsx'))).toBe(true);
    });

    fireEvent.click(screen.getByRole('button', { name: /PDF/i }));
    await waitFor(() => {
      expect(fetchMock.mock.calls.some(([url]) => String(url).includes('format=pdf'))).toBe(true);
    });

    // Failure case
    mockFetch({ failExport: true });
    fireEvent.click(screen.getByRole('button', { name: /CSV/i }));
    expect(await screen.findByRole('alert')).toHaveTextContent(/Export failed/i);
  });

  it('supports Hindi and Marathi translations', async () => {
    mockFetch();
    renderReports();
    expect(await screen.findByText('Steel Bolt')).toBeInTheDocument();

    await i18n.changeLanguage('hi');
    expect(await screen.findByRole('heading', { level: 3, name: /इन्वेंटरी रिपोर्ट्स और अलर्ट/ })).toBeInTheDocument();

    await i18n.changeLanguage('mr');
    expect(await screen.findByRole('heading', { level: 3, name: /इन्व्हेंटरी अहवाल आणि सूचना/ })).toBeInTheDocument();
  });
});
