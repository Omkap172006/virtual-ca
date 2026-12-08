import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { ExportButtons, ExportFormat } from '../../components/ExportButtons';
import { useApi } from '../../hooks/useApi';
import {
  InventoryAlertItem,
  InventoryCategory,
  InventoryDashboardResponse,
  InventoryItem,
  InventoryWarehouse,
  PaginatedInventoryItems,
  PaginatedPurchaseSalesSummary,
  PaginatedStockSummary,
  StockLedgerResponse,
  StockValuationResponse,
} from '../../types/inventory';

export type InventoryReportSubTab =
  | 'stockSummary'
  | 'stockLedger'
  | 'valuation'
  | 'purchaseSalesSummary'
  | 'alerts';

export type StockStatusFilter = 'ALL' | 'LOW' | 'OUT' | 'NEGATIVE';

interface InventoryReportsViewProps {
  activeOrgId: string;
  items: InventoryItem[];
  warehouses: InventoryWarehouse[];
  categories: InventoryCategory[];
  initialSubTab?: InventoryReportSubTab;
  initialStatusFilter?: StockStatusFilter;
  initialWarehouseId?: string;
}

const fmtInr = (val?: number | null): string =>
  `₹${Number(val ?? 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;

const fmtQty = (val?: number | null): string => Number(val ?? 0).toFixed(4).replace(/\.?0+$/, '') || '0';

export const InventoryReportsView: React.FC<InventoryReportsViewProps> = ({
  activeOrgId,
  items,
  warehouses,
  categories,
  initialSubTab = 'stockSummary',
  initialStatusFilter = 'ALL',
  initialWarehouseId = '',
}) => {
  const { t } = useTranslation();
  const { request, downloadFile } = useApi();

  const [subTab, setSubTab] = useState<InventoryReportSubTab>(initialSubTab);
  const [warehouseId, setWarehouseId] = useState(initialWarehouseId);
  const [categoryId, setCategoryId] = useState('');
  const [itemId, setItemId] = useState('');
  const [searchInput, setSearchInput] = useState('');
  const [debouncedSearch, setDebouncedSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<StockStatusFilter>(initialStatusFilter);
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [page, setPage] = useState(0);

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [exportError, setExportError] = useState<string | null>(null);

  const [stockSummary, setStockSummary] = useState<PaginatedStockSummary | null>(null);
  const [stockLedger, setStockLedger] = useState<StockLedgerResponse | null>(null);
  const [valuation, setValuation] = useState<StockValuationResponse | null>(null);
  const [purchaseSales, setPurchaseSales] = useState<PaginatedPurchaseSalesSummary | null>(null);
  const [alertsData, setAlertsData] = useState<InventoryDashboardResponse | null>(null);

  // Paginated & searchable item selector state (supports >20 items without unbounded load)
  const [itemSelectorSearch, setItemSelectorSearch] = useState('');
  const [debouncedItemSelectorSearch, setDebouncedItemSelectorSearch] = useState('');
  const [itemSelectorPage, setItemSelectorPage] = useState(0);
  const [itemSelectorData, setItemSelectorData] = useState<PaginatedInventoryItems | null>(null);
  const [itemSelectorLoading, setItemSelectorLoading] = useState(false);
  const [itemSelectorError, setItemSelectorError] = useState<string | null>(null);
  const [selectedItemCache, setSelectedItemCache] = useState<InventoryItem | null>(null);

  useEffect(() => {
    setSubTab(initialSubTab);
  }, [initialSubTab]);

  useEffect(() => {
    setStatusFilter(initialStatusFilter);
    setPage(0);
  }, [initialStatusFilter]);

  useEffect(() => {
    setWarehouseId(initialWarehouseId);
    setPage(0);
  }, [initialWarehouseId]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedSearch(searchInput.trim());
      setPage(0);
    }, 250);
    return () => window.clearTimeout(timer);
  }, [searchInput]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedItemSelectorSearch(itemSelectorSearch.trim());
      setItemSelectorPage(0);
    }, 250);
    return () => window.clearTimeout(timer);
  }, [itemSelectorSearch]);

  const needsItemSelector =
    subTab === 'stockLedger' || subTab === 'valuation' || subTab === 'purchaseSalesSummary';

  useEffect(() => {
    if (!activeOrgId || !needsItemSelector) return;
    let cancelled = false;
    const loadSelectorItems = async () => {
      setItemSelectorLoading(true);
      setItemSelectorError(null);
      try {
        const params = new URLSearchParams({
          organizationId: activeOrgId,
          page: String(itemSelectorPage),
          size: '50',
        });
        if (debouncedItemSelectorSearch) {
          params.set('search', debouncedItemSelectorSearch);
        }
        const res = await request('GET', `/api/inventory/items?${params.toString()}`);
        if (!cancelled && res && Array.isArray(res.content)) {
          setItemSelectorData(res as PaginatedInventoryItems);
        }
      } catch (err: unknown) {
        if (!cancelled) {
          setItemSelectorError(
            err instanceof Error
              ? err.message
              : t('inventory.reports.itemSelectorLoadFailed', 'Failed to load items.')
          );
        }
      } finally {
        if (!cancelled) setItemSelectorLoading(false);
      }
    };
    loadSelectorItems();
    return () => {
      cancelled = true;
    };
  }, [activeOrgId, needsItemSelector, itemSelectorPage, debouncedItemSelectorSearch, request, t]);

  const loadReport = useCallback(async () => {
    if (!activeOrgId) return;
    if (subTab === 'stockLedger' && !itemId) {
      setStockLedger(null);
      setError(null);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const base = new URLSearchParams({ organizationId: activeOrgId });
      if (subTab === 'stockSummary') {
        if (warehouseId) base.set('warehouseId', warehouseId);
        if (categoryId) base.set('categoryId', categoryId);
        if (debouncedSearch) base.set('search', debouncedSearch);
        if (statusFilter === 'LOW') base.set('lowStockOnly', 'true');
        if (statusFilter === 'OUT') base.set('outOfStockOnly', 'true');
        if (statusFilter === 'NEGATIVE') base.set('negativeOnly', 'true');
        base.set('page', String(page));
        base.set('size', '20');
        const res: PaginatedStockSummary = await request('GET', `/api/inventory/reports/stock-summary?${base.toString()}`);
        setStockSummary(res);
      } else if (subTab === 'stockLedger') {
        base.set('itemId', itemId);
        if (warehouseId) base.set('warehouseId', warehouseId);
        if (fromDate) base.set('fromDate', fromDate);
        if (toDate) base.set('toDate', toDate);
        base.set('page', String(page));
        base.set('size', '20');
        const res: StockLedgerResponse = await request('GET', `/api/inventory/reports/stock-ledger?${base.toString()}`);
        setStockLedger(res);
      } else if (subTab === 'valuation') {
        if (warehouseId) base.set('warehouseId', warehouseId);
        if (itemId) base.set('itemId', itemId);
        base.set('page', String(page));
        base.set('size', '20');
        const res: StockValuationResponse = await request('GET', `/api/inventory/reports/valuation?${base.toString()}`);
        setValuation(res);
      } else if (subTab === 'purchaseSalesSummary') {
        if (fromDate) base.set('fromDate', fromDate);
        if (toDate) base.set('toDate', toDate);
        if (itemId) base.set('itemId', itemId);
        if (warehouseId) base.set('warehouseId', warehouseId);
        base.set('page', String(page));
        base.set('size', '20');
        const res: PaginatedPurchaseSalesSummary = await request('GET', `/api/inventory/reports/purchase-sales-summary?${base.toString()}`);
        setPurchaseSales(res);
      } else if (subTab === 'alerts') {
        if (warehouseId) base.set('warehouseId', warehouseId);
        const res: InventoryDashboardResponse = await request('GET', `/api/inventory/reports/dashboard?${base.toString()}`);
        setAlertsData(res);
      }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('inventory.reports.loadFailed', 'Failed to load inventory report.'));
    } finally {
      setLoading(false);
    }
  }, [activeOrgId, subTab, warehouseId, categoryId, itemId, debouncedSearch, statusFilter, fromDate, toDate, page, request, t]);

  useEffect(() => {
    let cancelled = false;
    const run = async () => {
      if (!cancelled) await loadReport();
    };
    run();
    return () => {
      cancelled = true;
    };
  }, [loadReport]);

  const handleExport = async (format: ExportFormat) => {
    setExportError(null);
    try {
      const reportTypeMap: Record<Exclude<InventoryReportSubTab, 'alerts'>, string> = {
        stockSummary: 'stock-summary',
        stockLedger: 'stock-ledger',
        valuation: 'valuation',
        purchaseSalesSummary: 'purchase-sales-summary',
      };
      if (subTab === 'alerts') return;
      const reportType = reportTypeMap[subTab];
      const params = new URLSearchParams({
        organizationId: activeOrgId,
        format,
      });
      if (warehouseId) params.set('warehouseId', warehouseId);
      if (categoryId && subTab === 'stockSummary') params.set('categoryId', categoryId);
      if (itemId && (subTab === 'stockLedger' || subTab === 'valuation' || subTab === 'purchaseSalesSummary')) {
        params.set('itemId', itemId);
      }
      if (debouncedSearch && subTab === 'stockSummary') params.set('search', debouncedSearch);
      if (fromDate && (subTab === 'stockLedger' || subTab === 'purchaseSalesSummary')) params.set('fromDate', fromDate);
      if (toDate && (subTab === 'stockLedger' || subTab === 'purchaseSalesSummary')) params.set('toDate', toDate);
      if (subTab === 'stockSummary') {
        if (statusFilter === 'LOW') params.set('lowStockOnly', 'true');
        if (statusFilter === 'OUT') params.set('outOfStockOnly', 'true');
        if (statusFilter === 'NEGATIVE') params.set('negativeOnly', 'true');
      }
      const ext = format === 'csv' ? 'csv' : format === 'xlsx' ? 'xlsx' : 'pdf';
      await downloadFile(
        `/api/inventory/reports/export/${reportType}?${params.toString()}`,
        `inventory_${reportType}.${ext}`
      );
    } catch (err: unknown) {
      setExportError(err instanceof Error ? err.message : t('inventory.reports.exportFailed', 'Failed to export report.'));
    }
  };

  const renderAlertList = (title: string, list: InventoryAlertItem[], badgeColor: string) => (
    <div style={{ marginBottom: '14px' }}>
      <h4 style={{ margin: '0 0 8px', color: badgeColor }}>
        {title} ({list.length})
      </h4>
      {list.length === 0 ? (
        <p style={{ color: '#666', margin: 0 }}>{t('inventory.reports.noAlertsInSection', 'None')}</p>
      ) : (
        <ul style={{ margin: 0, paddingLeft: '18px' }}>
          {list.map((a, idx) => (
            <li key={`${a.alertType}-${a.itemId || idx}-${a.warehouseId || 'org'}`} style={{ marginBottom: '4px' }}>
              <strong>{a.itemSku ? `${a.itemSku} - ${a.itemName || ''}` : a.alertType}</strong>
              {a.warehouseCode ? ` (${a.warehouseCode})` : ''}: {a.message}
              {a.quantityOnHand != null && a.orgWideQuantityOnHand != null && alertsData?.alerts.warehouseScoped && (
                <span style={{ color: '#64748b' }}>
                  {' '}[{t('inventory.reports.orgWideQty', 'Org-wide')}: {fmtQty(a.orgWideQuantityOnHand)}]
                </span>
              )}
            </li>
          ))}
        </ul>
      )}
    </div>
  );

  return (
    <div className="content-card">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px', marginBottom: '12px' }}>
        <h3 style={{ margin: 0 }}>{t('inventory.reports.heading', 'Inventory Reports & Alerts')}</h3>
        {subTab !== 'alerts' && (
          <ExportButtons
            onExport={handleExport}
            disabled={loading || (subTab === 'stockLedger' && !itemId)}
            compact
          />
        )}
      </div>

      <div className="accounting-tabs" role="tablist" style={{ marginBottom: '14px' }}>
        {(['stockSummary', 'stockLedger', 'valuation', 'purchaseSalesSummary', 'alerts'] as InventoryReportSubTab[]).map((tab) => (
          <button
            key={tab}
            type="button"
            role="tab"
            aria-selected={subTab === tab}
            className={`tab-btn ${subTab === tab ? 'active' : ''}`}
            onClick={() => {
              setSubTab(tab);
              setPage(0);
              setError(null);
              setExportError(null);
            }}
          >
            {t(`inventory.reports.tabs.${tab}`, tab)}
          </button>
        ))}
      </div>

      {/* Filters */}
      <div className="form-row" style={{ marginBottom: '14px' }}>
        <div className="form-group">
          <label htmlFor="rep-wh">{t('inventory.reports.warehouseFilter', 'Warehouse')}</label>
          <select
            id="rep-wh"
            value={warehouseId}
            onChange={(e) => {
              setWarehouseId(e.target.value);
              setPage(0);
            }}
          >
            <option value="">{t('inventory.reports.allWarehouses', 'All Warehouses')}</option>
            {warehouses.map((w) => (
              <option key={w.id} value={w.id}>
                {w.code} - {w.name}
              </option>
            ))}
          </select>
        </div>

        {(subTab === 'stockLedger' || subTab === 'valuation' || subTab === 'purchaseSalesSummary') && (() => {
          const baseItems = itemSelectorData ? itemSelectorData.content : items;
          const activeItems = baseItems.filter((it) => it.active !== false);
          const selectorOptions =
            selectedItemCache && itemId === selectedItemCache.id && !activeItems.some((it) => it.id === selectedItemCache.id)
              ? [selectedItemCache, ...activeItems]
              : activeItems;
          return (
            <div className="form-group">
              <label htmlFor="rep-item">
                {t('inventory.reports.itemFilter', 'Item')}{subTab === 'stockLedger' ? ' *' : ''}
              </label>
              <input
                type="search"
                aria-label={t('inventory.reports.itemSearchPlaceholder', 'Filter items by SKU or name...')}
                value={itemSelectorSearch}
                onChange={(e) => setItemSelectorSearch(e.target.value)}
                placeholder={t('inventory.reports.itemSearchPlaceholder', 'Filter items by SKU or name...')}
                style={{ marginBottom: '6px' }}
              />
              <select
                id="rep-item"
                value={itemId}
                onChange={(e) => {
                  const nextId = e.target.value;
                  setItemId(nextId);
                  setSelectedItemCache(selectorOptions.find((it) => it.id === nextId) || null);
                  setPage(0);
                }}
              >
                <option value="">
                  {subTab === 'stockLedger'
                    ? t('inventory.reports.selectItemPrompt', 'Select an item')
                    : t('inventory.reports.allItems', 'All Items')}
                </option>
                {selectorOptions.map((it) => (
                  <option key={it.id} value={it.id}>
                    {it.sku ? `${it.sku} - ` : ''}{it.name}
                  </option>
                ))}
              </select>
              {itemSelectorLoading && (
                <small style={{ color: '#666' }}>{t('inventory.reports.loading', 'Loading report...')}</small>
              )}
              {itemSelectorError && (
                <small style={{ color: '#b91c1c' }} role="alert">{itemSelectorError}</small>
              )}
              {!itemSelectorLoading && !itemSelectorError && itemSelectorData && activeItems.length === 0 && (
                <small style={{ color: '#666' }}>{t('inventory.reports.itemSelectorEmpty', 'No matching items found.')}</small>
              )}
              {itemSelectorData && itemSelectorData.totalPages > 1 && (
                <div style={{ display: 'flex', gap: '6px', alignItems: 'center', marginTop: '4px' }}>
                  <button
                    type="button"
                    className="btn-secondary btn-sm"
                    disabled={itemSelectorPage === 0 || itemSelectorLoading}
                    onClick={() => setItemSelectorPage((p) => Math.max(0, p - 1))}
                  >
                    {t('inventory.reports.prev', 'Previous')}
                  </button>
                  <small style={{ color: '#666' }}>
                    {itemSelectorPage + 1} / {itemSelectorData.totalPages}
                  </small>
                  <button
                    type="button"
                    className="btn-secondary btn-sm"
                    disabled={itemSelectorData.last || itemSelectorLoading}
                    onClick={() => setItemSelectorPage((p) => p + 1)}
                  >
                    {t('inventory.reports.next', 'Next')}
                  </button>
                </div>
              )}
            </div>
          );
        })()}

        {subTab === 'stockSummary' && (
          <>
            <div className="form-group">
              <label htmlFor="rep-cat">{t('inventory.reports.categoryFilter', 'Category')}</label>
              <select
                id="rep-cat"
                value={categoryId}
                onChange={(e) => {
                  setCategoryId(e.target.value);
                  setPage(0);
                }}
              >
                <option value="">{t('inventory.reports.allCategories', 'All Categories')}</option>
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>{c.name}</option>
                ))}
              </select>
            </div>
            <div className="form-group">
              <label htmlFor="rep-status">{t('inventory.reports.statusFilter', 'Stock Status')}</label>
              <select
                id="rep-status"
                value={statusFilter}
                onChange={(e) => {
                  setStatusFilter(e.target.value as StockStatusFilter);
                  setPage(0);
                }}
              >
                <option value="ALL">{t('inventory.reports.statusAll', 'All')}</option>
                <option value="LOW">{t('inventory.reports.statusLow', 'Low Stock Only')}</option>
                <option value="OUT">{t('inventory.reports.statusOut', 'Out of Stock Only')}</option>
                <option value="NEGATIVE">{t('inventory.reports.statusNegative', 'Negative Stock Only')}</option>
              </select>
            </div>
            <div className="form-group">
              <label htmlFor="rep-search">{t('inventory.reports.search', 'Search')}</label>
              <input
                id="rep-search"
                type="search"
                value={searchInput}
                onChange={(e) => setSearchInput(e.target.value)}
                placeholder={t('inventory.reports.searchPlaceholder', 'Search SKU or item name...')}
              />
            </div>
          </>
        )}

        {(subTab === 'stockLedger' || subTab === 'purchaseSalesSummary') && (
          <>
            <div className="form-group">
              <label htmlFor="rep-from">{t('inventory.reports.fromDate', 'From Date')}</label>
              <input
                id="rep-from"
                type="date"
                value={fromDate}
                onChange={(e) => {
                  setFromDate(e.target.value);
                  setPage(0);
                }}
              />
            </div>
            <div className="form-group">
              <label htmlFor="rep-to">{t('inventory.reports.toDate', 'To Date')}</label>
              <input
                id="rep-to"
                type="date"
                value={toDate}
                onChange={(e) => {
                  setToDate(e.target.value);
                  setPage(0);
                }}
              />
            </div>
          </>
        )}
      </div>

      {exportError && (
        <div className="message error" role="alert" style={{ marginBottom: '12px' }}>
          {exportError}
        </div>
      )}

      {error && (
        <div className="message error" role="alert" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px' }}>
          <span>{error}</span>
          <button type="button" className="btn-secondary btn-sm" onClick={loadReport}>
            {t('inventory.reports.retry', 'Retry')}
          </button>
        </div>
      )}

      {loading && <p className="loading-text">{t('inventory.reports.loading', 'Loading report...')}</p>}

      {/* Stock Summary */}
      {!loading && !error && subTab === 'stockSummary' && stockSummary && (
        <>
          {stockSummary.content.length === 0 ? (
            <p style={{ color: '#666' }}>{t('inventory.reports.empty', 'No matching inventory records found.')}</p>
          ) : (
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>{t('inventory.reports.cols.sku', 'SKU')}</th>
                    <th>{t('inventory.reports.cols.itemName', 'Item Name')}</th>
                    <th>{t('inventory.reports.cols.type', 'Type')}</th>
                    <th>{t('inventory.reports.cols.warehouse', 'Warehouse')}</th>
                    <th>{t('inventory.reports.cols.qtyOnHand', 'Qty On Hand')}</th>
                    <th>{t('inventory.reports.cols.avgCost', 'Avg Unit Cost')}</th>
                    <th>{t('inventory.reports.cols.valuation', 'Valuation')}</th>
                    <th>{t('inventory.reports.cols.reorderLevel', 'Reorder Level')}</th>
                    <th>{t('inventory.reports.cols.status', 'Status')}</th>
                  </tr>
                </thead>
                <tbody>
                  {stockSummary.content.map((r) => (
                    <tr key={`${r.itemId}-${r.warehouseId || 'all'}`}>
                      <td>{r.itemSku || '—'}</td>
                      <td>{r.itemName}</td>
                      <td>{r.itemType}</td>
                      <td>{r.warehouseCode || t('inventory.reports.allWarehouses', 'All Warehouses')}</td>
                      <td>{fmtQty(r.quantityOnHand)} {r.baseUnitCode || ''}</td>
                      <td>{fmtInr(r.averageUnitCost)}</td>
                      <td><strong>{fmtInr(r.stockValuation)}</strong></td>
                      <td>{fmtQty(r.reorderLevel)}</td>
                      <td>
                        <span className={`badge ${r.stockStatus === 'OK' ? 'badge-posted' : 'badge-reversed'}`}>
                          {r.stockStatus}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '12px' }}>
            <span style={{ color: '#666', fontSize: '0.9em' }}>
              {t('inventory.reports.totalRows', 'Total')}: {stockSummary.totalElements}
            </span>
            <div style={{ display: 'flex', gap: '8px' }}>
              <button type="button" className="btn-secondary btn-sm" disabled={stockSummary.page <= 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>
                {t('inventory.reports.prev', 'Previous')}
              </button>
              <button type="button" className="btn-secondary btn-sm" disabled={stockSummary.last} onClick={() => setPage((p) => p + 1)}>
                {t('inventory.reports.next', 'Next')}
              </button>
            </div>
          </div>
        </>
      )}

      {/* Stock Ledger */}
      {!loading && !error && subTab === 'stockLedger' && (
        !itemId ? (
          <p style={{ color: '#666' }}>{t('inventory.reports.selectItemForLedger', 'Select an inventory item above to view its stock ledger.')}</p>
        ) : stockLedger && (
          <>
            <div style={{ padding: '10px 12px', background: '#fffaf5', border: '1px solid #fed7aa', borderRadius: '6px', marginBottom: '12px', display: 'flex', gap: '20px', flexWrap: 'wrap' }}>
              <span><strong>{t('inventory.reports.openingQty', 'Opening Qty')}:</strong> {fmtQty(stockLedger.openingQuantity)} {stockLedger.baseUnitCode || ''}</span>
              <span><strong>{t('inventory.reports.openingVal', 'Opening Value')}:</strong> {fmtInr(stockLedger.openingValue)}</span>
            </div>
            {stockLedger.entries.content.length === 0 ? (
              <p style={{ color: '#666' }}>{t('inventory.reports.empty', 'No matching inventory records found.')}</p>
            ) : (
              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>{t('inventory.reports.cols.date', 'Date')}</th>
                      <th>{t('inventory.reports.cols.movementRef', 'Movement #')}</th>
                      <th>{t('inventory.reports.cols.movementType', 'Type')}</th>
                      <th>{t('inventory.reports.cols.warehouse', 'Warehouse')}</th>
                      <th>{t('inventory.reports.cols.inQty', 'Inward')}</th>
                      <th>{t('inventory.reports.cols.outQty', 'Outward')}</th>
                      <th>{t('inventory.reports.cols.unitCost', 'Unit Cost')}</th>
                      <th>{t('inventory.reports.cols.movValue', 'Value')}</th>
                      <th>{t('inventory.reports.cols.runningQty', 'Running Qty')}</th>
                      <th>{t('inventory.reports.cols.runningVal', 'Running Value')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {stockLedger.entries.content.map((e) => (
                      <tr key={e.movementLineId}>
                        <td>{e.movementDate}</td>
                        <td>{e.movementNumber}</td>
                        <td>{e.movementType}</td>
                        <td>{e.warehouseCode || '—'}</td>
                        <td>{fmtQty(e.inwardQuantity)}</td>
                        <td>{fmtQty(e.outwardQuantity)}</td>
                        <td>{fmtInr(e.unitCost)}</td>
                        <td>{fmtInr(e.movementValue)}</td>
                        <td><strong>{fmtQty(e.runningQuantity)}</strong></td>
                        <td><strong>{fmtInr(e.runningValue)}</strong></td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '8px', marginTop: '12px' }}>
              <button type="button" className="btn-secondary btn-sm" disabled={stockLedger.entries.page <= 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>
                {t('inventory.reports.prev', 'Previous')}
              </button>
              <button type="button" className="btn-secondary btn-sm" disabled={stockLedger.entries.last} onClick={() => setPage((p) => p + 1)}>
                {t('inventory.reports.next', 'Next')}
              </button>
            </div>
          </>
        )
      )}

      {/* Stock Valuation */}
      {!loading && !error && subTab === 'valuation' && valuation && (
        <>
          <div className="message" role="note" style={{ marginBottom: '12px' }}>
            {t('inventory.reports.currentValuationNotice', valuation.reportNotice)} — <strong>{valuation.costingMethod}</strong> | {t('inventory.reports.totalValuation', 'Total Valuation')}: <strong>{fmtInr(valuation.totalValuation)}</strong>
          </div>
          {valuation.items.content.length === 0 ? (
            <p style={{ color: '#666' }}>{t('inventory.reports.empty', 'No matching inventory records found.')}</p>
          ) : (
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>{t('inventory.reports.cols.sku', 'SKU')}</th>
                    <th>{t('inventory.reports.cols.itemName', 'Item Name')}</th>
                    <th>{t('inventory.reports.cols.warehouse', 'Warehouse')}</th>
                    <th>{t('inventory.reports.cols.qtyOnHand', 'Qty On Hand')}</th>
                    <th>{t('inventory.reports.cols.avgCost', 'Avg Unit Cost')}</th>
                    <th>{t('inventory.reports.cols.valuation', 'Balance Valuation')}</th>
                    {valuation.costingMethod === 'FIFO' && <th>{t('inventory.reports.cols.fifoLayers', 'FIFO Cost Layers')}</th>}
                  </tr>
                </thead>
                <tbody>
                  {valuation.items.content.map((r) => (
                    <tr key={`${r.itemId}-${r.warehouseId}`}>
                      <td>{r.itemSku || '—'}</td>
                      <td>{r.itemName}</td>
                      <td>{r.warehouseCode || r.warehouseName || '—'}</td>
                      <td>{fmtQty(r.quantityOnHand)} {r.baseUnitCode || ''}</td>
                      <td>{fmtInr(r.averageUnitCost)}</td>
                      <td>
                        <strong>{fmtInr(r.balanceTotalValue)}</strong>
                        {r.layerDiscrepancy != null && Math.abs(Number(r.layerDiscrepancy)) > 0.01 && (
                          <small style={{ display: 'block', color: '#b91c1c' }}>
                            {t('inventory.reports.layerMismatch', 'Layer variance')}: {fmtInr(r.layerDiscrepancy)}
                          </small>
                        )}
                      </td>
                      {valuation.costingMethod === 'FIFO' && (
                        <td>
                          {r.layers.length === 0 ? '—' : (
                            <ul style={{ margin: 0, paddingLeft: '16px', fontSize: '0.85em' }}>
                              {r.layers.map((l) => (
                                <li key={l.layerId}>
                                  {l.receivedDate}: {fmtQty(l.remainingQuantity)} @ {fmtInr(l.unitCost)} = {fmtInr(l.remainingValue)}
                                </li>
                              ))}
                            </ul>
                          )}
                        </td>
                      )}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '8px', marginTop: '12px' }}>
            <button type="button" className="btn-secondary btn-sm" disabled={valuation.items.page <= 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>
              {t('inventory.reports.prev', 'Previous')}
            </button>
            <button type="button" className="btn-secondary btn-sm" disabled={valuation.items.last} onClick={() => setPage((p) => p + 1)}>
              {t('inventory.reports.next', 'Next')}
            </button>
          </div>
        </>
      )}

      {/* Purchase & Sales Summary */}
      {!loading && !error && subTab === 'purchaseSalesSummary' && purchaseSales && (
        <>
          {purchaseSales.content.length === 0 ? (
            <p style={{ color: '#666' }}>{t('inventory.reports.empty', 'No matching inventory records found.')}</p>
          ) : (
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>{t('inventory.reports.cols.sku', 'SKU')}</th>
                    <th>{t('inventory.reports.cols.itemName', 'Item Name')}</th>
                    <th>{t('inventory.reports.cols.purchased', 'Purchased (Qty / Val)')}</th>
                    <th>{t('inventory.reports.cols.purchaseRet', 'Purchase Return')}</th>
                    <th>{t('inventory.reports.cols.sold', 'Sold (Qty / COGS)')}</th>
                    <th>{t('inventory.reports.cols.salesRet', 'Sales Return')}</th>
                    <th>{t('inventory.reports.cols.adjustments', 'Adjustments')}</th>
                    <th>{t('inventory.reports.cols.netMovement', 'Net Qty / Value')}</th>
                  </tr>
                </thead>
                <tbody>
                  {purchaseSales.content.map((r) => (
                    <tr key={r.itemId}>
                      <td>{r.itemSku || '—'}</td>
                      <td>{r.itemName}</td>
                      <td>{fmtQty(r.purchaseReceiptQty)} / {fmtInr(r.purchaseReceiptValue)}</td>
                      <td>{fmtQty(r.purchaseReturnQty)} / {fmtInr(r.purchaseReturnValue)}</td>
                      <td>{fmtQty(r.salesIssueQty)} / {fmtInr(r.salesIssueValue)}</td>
                      <td>{fmtQty(r.salesReturnQty)} / {fmtInr(r.salesReturnValue)}</td>
                      <td>{fmtQty(r.adjustmentNetQty)} / {fmtInr(r.adjustmentNetValue)}</td>
                      <td><strong>{fmtQty(r.netQuantityMovement)} / {fmtInr(r.netValueMovement)}</strong></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '8px', marginTop: '12px' }}>
            <button type="button" className="btn-secondary btn-sm" disabled={purchaseSales.page <= 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>
              {t('inventory.reports.prev', 'Previous')}
            </button>
            <button type="button" className="btn-secondary btn-sm" disabled={purchaseSales.last} onClick={() => setPage((p) => p + 1)}>
              {t('inventory.reports.next', 'Next')}
            </button>
          </div>
        </>
      )}

      {/* Alerts */}
      {!loading && !error && subTab === 'alerts' && alertsData && (
        <div>
          {renderAlertList(t('inventory.reports.alerts.lowStock', 'Low Stock Alerts'), alertsData.alerts.lowStockAlerts, '#c2410c')}
          {renderAlertList(t('inventory.reports.alerts.outOfStock', 'Out of Stock Alerts'), alertsData.alerts.outOfStockAlerts, '#b91c1c')}
          {renderAlertList(t('inventory.reports.alerts.negativeStock', 'Negative Stock Alerts'), alertsData.alerts.negativeStockAlerts, '#991b1b')}
          {renderAlertList(t('inventory.reports.alerts.configWarnings', 'Configuration & GL Warnings'), alertsData.alerts.configurationWarnings, '#9a3412')}
        </div>
      )}
    </div>
  );
};
