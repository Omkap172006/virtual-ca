import React, { useCallback, useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { useApi } from '../hooks/useApi';
import { Alert, Badge, Card, EmptyState, PageHeader } from '../components/ui';
import { ChartOfAccount } from '../types/accounting';
import { GstTaxRate } from '../types/gst';
import {
  InventoryCategory,
  InventoryCostingMethod,
  InventoryItem,
  InventoryItemType,
  InventorySettings,
  InventoryUnit,
  InventoryUnitConversion,
  InventoryWarehouse,
  InventoryOpeningStock,
  InventoryDashboardResponse,
  PaginatedInventoryItems,
  PaginatedInventoryOpeningStock,
} from '../types/inventory';
import { StockMovementsAndBalancesView } from './inventory/StockMovementsAndBalancesView';
import {
  InventoryReportsView,
  InventoryReportSubTab,
  StockStatusFilter,
} from './inventory/InventoryReportsView';

type InventoryTab =
  | 'dashboard'
  | 'items'
  | 'categories'
  | 'units'
  | 'warehouses'
  | 'openingStock'
  | 'stockBalances'
  | 'stockMovements'
  | 'reports'
  | 'settings';

export const Inventory: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId, userOrganizations } = useAuth();
  const { request } = useApi();

  const currentOrg = userOrganizations.find((o) => o.id === activeOrgId);
  const canManage = !currentOrg?.currentRole || ['OWNER', 'ADMIN'].includes(currentOrg.currentRole.toUpperCase());

  const [activeTab, setActiveTab] = useState<InventoryTab>('dashboard');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const orgSwitchRef = useRef<string | null>(activeOrgId);

  // Reset transient notifications and stale dashboard state on organization switch
  useEffect(() => {
    if (orgSwitchRef.current !== activeOrgId) {
      orgSwitchRef.current = activeOrgId;
      setDashboardData(null);
      setDashboardError(null);
      setDashboardWarehouseId('');
      setError(null);
      setMessage(null);
      setPage(0);
      setOsPage(0);
    }
  }, [activeOrgId]);

  // Dashboard & Reports State
  const [dashboardWarehouseId, setDashboardWarehouseId] = useState('');
  const [dashboardData, setDashboardData] = useState<InventoryDashboardResponse | null>(null);
  const [dashboardLoading, setDashboardLoading] = useState(false);
  const [dashboardError, setDashboardError] = useState<string | null>(null);
  const [reportInitialSubTab, setReportInitialSubTab] = useState<InventoryReportSubTab>('stockSummary');
  const [reportInitialStatusFilter, setReportInitialStatusFilter] = useState<StockStatusFilter>('ALL');

  // Foundation Data
  const [settings, setSettings] = useState<InventorySettings | null>(null);
  const [categories, setCategories] = useState<InventoryCategory[]>([]);
  const [units, setUnits] = useState<InventoryUnit[]>([]);
  const [conversions, setConversions] = useState<InventoryUnitConversion[]>([]);
  const [itemsPage, setItemsPage] = useState<PaginatedInventoryItems>({
    content: [],
    page: 0,
    size: 20,
    totalElements: 0,
    totalPages: 0,
    last: true,
  });
  const [accounts, setAccounts] = useState<ChartOfAccount[]>([]);
  const [taxRates, setTaxRates] = useState<GstTaxRate[]>([]);
  const [warehouses, setWarehouses] = useState<InventoryWarehouse[]>([]);
  const [openingStockPage, setOpeningStockPage] = useState<PaginatedInventoryOpeningStock>({
    content: [],
    page: 0,
    size: 20,
    totalElements: 0,
    totalPages: 0,
    last: true,
  });

  // Warehouse form
  const [editingWhId, setEditingWhId] = useState<string | null>(null);
  const [whCode, setWhCode] = useState('');
  const [whName, setWhName] = useState('');
  const [whAddress, setWhAddress] = useState('');
  const [whDesc, setWhDesc] = useState('');
  const [whIsDefault, setWhIsDefault] = useState(false);

  // Opening stock filters & form
  const [osFilterWhId, setOsFilterWhId] = useState('');
  const [osFilterStatus, setOsFilterStatus] = useState('');
  const [osPage, setOsPage] = useState(0);
  const [editingOsId, setEditingOsId] = useState<string | null>(null);
  const [osRef, setOsRef] = useState('');
  const [osItemId, setOsItemId] = useState('');
  const [osWhId, setOsWhId] = useState('');
  const [osUnitId, setOsUnitId] = useState('');
  const [osQty, setOsQty] = useState('1');
  const [osUnitCost, setOsUnitCost] = useState('0');
  const [osDate, setOsDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [osEquityAccId, setOsEquityAccId] = useState('');
  const [osNotes, setOsNotes] = useState('');

  // Item filters
  const [searchQuery, setSearchQuery] = useState('');
  const [filterItemType, setFilterItemType] = useState<string>('');
  const [filterCategoryId, setFilterCategoryId] = useState<string>('');
  const [page, setPage] = useState(0);

  // Item form
  const [showItemForm, setShowItemForm] = useState(false);
  const [editingItemId, setEditingItemId] = useState<string | null>(null);
  const [itemSku, setItemSku] = useState('');
  const [itemName, setItemName] = useState('');
  const [itemDesc, setItemDesc] = useState('');
  const [itemType, setItemType] = useState<InventoryItemType>('STOCK');
  const [itemCategoryId, setItemCategoryId] = useState('');
  const [itemBaseUnitId, setItemBaseUnitId] = useState('');
  const [itemHsnSac, setItemHsnSac] = useState('');
  const [itemTaxRateId, setItemTaxRateId] = useState('');
  const [itemPurchasePrice, setItemPurchasePrice] = useState('0');
  const [itemSellingPrice, setItemSellingPrice] = useState('0');
  const [itemReorderLevel, setItemReorderLevel] = useState('0');
  const [itemInventoryAccId, setItemInventoryAccId] = useState('');
  const [itemCogsAccId, setItemCogsAccId] = useState('');
  const [itemSalesAccId, setItemSalesAccId] = useState('');
  const [itemPurchaseAccId, setItemPurchaseAccId] = useState('');

  // Category form
  const [editingCategoryId, setEditingCategoryId] = useState<string | null>(null);
  const [catName, setCatName] = useState('');
  const [catDesc, setCatDesc] = useState('');
  const [catParentId, setCatParentId] = useState('');

  // Unit form
  const [editingUnitId, setEditingUnitId] = useState<string | null>(null);
  const [unitCode, setUnitCode] = useState('');
  const [unitName, setUnitName] = useState('');
  const [unitDesc, setUnitDesc] = useState('');

  // Conversion form
  const [editingConvId, setEditingConvId] = useState<string | null>(null);
  const [convFromUnitId, setConvFromUnitId] = useState('');
  const [convToUnitId, setConvToUnitId] = useState('');
  const [convFactor, setConvFactor] = useState('1');

  // Settings form
  const [costingMethod, setCostingMethod] = useState<InventoryCostingMethod>('WEIGHTED_AVERAGE');
  const [allowNegativeStock, setAllowNegativeStock] = useState(false);
  const [defaultInvAccId, setDefaultInvAccId] = useState('');
  const [defaultCogsAccId, setDefaultCogsAccId] = useState('');
  const [defaultAdjAccId, setDefaultAdjAccId] = useState('');

  const loadMasterData = useCallback(async () => {
    if (!activeOrgId) return;
    setLoading(true);
    setError(null);
    try {
      const [settingsRes, catRes, unitRes, convRes, accRes, taxRes, whRes] = await Promise.all([
        request('GET', `/api/inventory/settings?organizationId=${activeOrgId}`),
        request('GET', `/api/inventory/categories?organizationId=${activeOrgId}`),
        request('GET', `/api/inventory/units?organizationId=${activeOrgId}`),
        request('GET', `/api/inventory/unit-conversions?organizationId=${activeOrgId}`),
        request('GET', `/api/accounting/accounts?organizationId=${activeOrgId}`),
        request('GET', `/api/gst/tax-rates?organizationId=${activeOrgId}`),
        request('GET', `/api/inventory/warehouses?organizationId=${activeOrgId}`),
      ]);
      if (settingsRes) {
        setSettings(settingsRes);
        setCostingMethod(settingsRes.costingMethod || 'WEIGHTED_AVERAGE');
        setAllowNegativeStock(!!settingsRes.allowNegativeStock);
        setDefaultInvAccId(settingsRes.defaultInventoryAccountId || '');
        setDefaultCogsAccId(settingsRes.defaultCogsAccountId || '');
        setDefaultAdjAccId(settingsRes.defaultAdjustmentAccountId || '');
      }
      setCategories(Array.isArray(catRes) ? catRes : []);
      setUnits(Array.isArray(unitRes) ? unitRes : []);
      setConversions(Array.isArray(convRes) ? convRes : []);
      setAccounts(Array.isArray(accRes) ? accRes : []);
      setTaxRates(Array.isArray(taxRes) ? taxRes : []);
      setWarehouses(Array.isArray(whRes) ? whRes : []);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('inventory.errors.loadFailed', 'Failed to load inventory data'));
    } finally {
      setLoading(false);
    }
  }, [activeOrgId, request, t]);

  const loadItems = useCallback(async () => {
    if (!activeOrgId) return;
    try {
      const params = new URLSearchParams({
        organizationId: activeOrgId,
        page: String(page),
        size: '20',
      });
      if (searchQuery.trim()) params.set('search', searchQuery.trim());
      if (filterItemType) params.set('itemType', filterItemType);
      if (filterCategoryId) params.set('categoryId', filterCategoryId);
      const res = await request('GET', `/api/inventory/items?${params.toString()}`);
      if (res && Array.isArray(res.content)) {
        setItemsPage(res);
      }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('inventory.errors.loadItemsFailed', 'Failed to load items'));
    }
  }, [activeOrgId, page, searchQuery, filterItemType, filterCategoryId, request, t]);

  const loadOpeningStock = useCallback(async () => {
    if (!activeOrgId) return;
    try {
      const params = new URLSearchParams({
        organizationId: activeOrgId,
        page: String(osPage),
        size: '20',
      });
      if (osFilterWhId) params.set('warehouseId', osFilterWhId);
      if (osFilterStatus) params.set('status', osFilterStatus);
      const res = await request('GET', `/api/inventory/opening-stock?${params.toString()}`);
      if (res && Array.isArray(res.content)) {
        setOpeningStockPage(res);
      }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load opening stock');
    }
  }, [activeOrgId, osPage, osFilterWhId, osFilterStatus, request]);

  const loadDashboard = useCallback(async () => {
    if (!activeOrgId) return;
    setDashboardLoading(true);
    setDashboardError(null);
    try {
      const params = new URLSearchParams({ organizationId: activeOrgId });
      if (dashboardWarehouseId) params.set('warehouseId', dashboardWarehouseId);
      const res = await request('GET', `/api/inventory/reports/dashboard?${params.toString()}`);
      setDashboardData(res && typeof res === 'object' && !Array.isArray(res) && 'totalStockQuantity' in res ? res : null);
    } catch (err: unknown) {
      setDashboardError(
        err instanceof Error ? err.message : t('inventory.dashboard.loadFailed', 'Failed to load inventory dashboard')
      );
    } finally {
      setDashboardLoading(false);
    }
  }, [activeOrgId, dashboardWarehouseId, request, t]);

  useEffect(() => {
    loadMasterData();
  }, [loadMasterData]);

  useEffect(() => {
    loadItems();
  }, [loadItems]);

  useEffect(() => {
    loadOpeningStock();
  }, [loadOpeningStock]);

  useEffect(() => {
    if (activeTab === 'dashboard') {
      loadDashboard();
    }
  }, [activeTab, loadDashboard]);

  const openReportsTab = (
    subTab: InventoryReportSubTab = 'stockSummary',
    statusFilter: StockStatusFilter = 'ALL'
  ) => {
    setReportInitialSubTab(subTab);
    setReportInitialStatusFilter(statusFilter);
    setActiveTab('reports');
    setError(null);
    setMessage(null);
  };

  const resetItemForm = () => {
    setEditingItemId(null);
    setItemSku('');
    setItemName('');
    setItemDesc('');
    setItemType('STOCK');
    setItemCategoryId('');
    setItemBaseUnitId(units.find((u) => u.active)?.id || '');
    setItemHsnSac('');
    setItemTaxRateId('');
    setItemPurchasePrice('0');
    setItemSellingPrice('0');
    setItemReorderLevel('0');
    setItemInventoryAccId(settings?.defaultInventoryAccountId || '');
    setItemCogsAccId(settings?.defaultCogsAccountId || '');
    setItemSalesAccId('');
    setItemPurchaseAccId('');
    setShowItemForm(false);
  };

  const openEditItem = (item: InventoryItem) => {
    setEditingItemId(item.id);
    setItemSku(item.sku || '');
    setItemName(item.name);
    setItemDesc(item.description || '');
    setItemType(item.itemType);
    setItemCategoryId(item.categoryId || '');
    setItemBaseUnitId(item.baseUnitId);
    setItemHsnSac(item.hsnSacCode || '');
    setItemTaxRateId(item.defaultTaxRateId || '');
    setItemPurchasePrice(String(item.purchasePrice ?? 0));
    setItemSellingPrice(String(item.sellingPrice ?? 0));
    setItemReorderLevel(String(item.reorderLevel ?? 0));
    setItemInventoryAccId(item.inventoryAccountId || '');
    setItemCogsAccId(item.cogsAccountId || '');
    setItemSalesAccId(item.salesAccountId || '');
    setItemPurchaseAccId(item.purchaseAccountId || '');
    setShowItemForm(true);
  };

  const handleSaveItem = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setError(null);
    setMessage(null);
    try {
      const payload = {
        sku: itemSku.trim() || undefined,
        name: itemName.trim(),
        description: itemDesc.trim() || undefined,
        itemType,
        categoryId: itemCategoryId || null,
        baseUnitId: itemBaseUnitId,
        hsnSacCode: itemHsnSac.trim() || undefined,
        defaultTaxRateId: itemTaxRateId || null,
        purchasePrice: Number(itemPurchasePrice || 0),
        sellingPrice: Number(itemSellingPrice || 0),
        reorderLevel: Number(itemReorderLevel || 0),
        inventoryAccountId: itemType === 'SERVICE' ? null : itemInventoryAccId || null,
        cogsAccountId: itemCogsAccId || null,
        salesAccountId: itemSalesAccId || null,
        purchaseAccountId: itemPurchaseAccId || null,
      };
      if (editingItemId) {
        await request('PUT', `/api/inventory/items/${editingItemId}?organizationId=${activeOrgId}`, payload);
        setMessage(t('inventory.messages.itemUpdated', 'Inventory item updated.'));
      } else {
        await request('POST', `/api/inventory/items?organizationId=${activeOrgId}`, payload);
        setMessage(t('inventory.messages.itemCreated', 'Inventory item created.'));
      }
      resetItemForm();
      await loadItems();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('inventory.errors.saveItemFailed', 'Failed to save item'));
    }
  };

  const handleToggleItemStatus = async (item: InventoryItem) => {
    if (!activeOrgId) return;
    setError(null);
    try {
      await request(
        'PATCH',
        `/api/inventory/items/${item.id}/status?organizationId=${activeOrgId}&active=${!item.active}`
      );
      await loadItems();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to update item status');
    }
  };

  const handleSaveCategory = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setError(null);
    setMessage(null);
    try {
      const payload = {
        name: catName.trim(),
        description: catDesc.trim() || undefined,
        parentCategoryId: catParentId || null,
      };
      if (editingCategoryId) {
        await request('PUT', `/api/inventory/categories/${editingCategoryId}?organizationId=${activeOrgId}`, payload);
        setMessage(t('inventory.messages.categoryUpdated', 'Category updated.'));
      } else {
        await request('POST', `/api/inventory/categories?organizationId=${activeOrgId}`, payload);
        setMessage(t('inventory.messages.categoryCreated', 'Category created.'));
      }
      setEditingCategoryId(null);
      setCatName('');
      setCatDesc('');
      setCatParentId('');
      await loadMasterData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save category');
    }
  };

  const handleToggleCategoryStatus = async (cat: InventoryCategory) => {
    if (!activeOrgId) return;
    setError(null);
    try {
      await request(
        'PATCH',
        `/api/inventory/categories/${cat.id}/status?organizationId=${activeOrgId}&active=${!cat.active}`
      );
      await loadMasterData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to update category status');
    }
  };

  const handleSaveUnit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setError(null);
    setMessage(null);
    try {
      const payload = {
        code: unitCode.trim(),
        name: unitName.trim(),
        description: unitDesc.trim() || undefined,
      };
      if (editingUnitId) {
        await request('PUT', `/api/inventory/units/${editingUnitId}?organizationId=${activeOrgId}`, payload);
        setMessage(t('inventory.messages.unitUpdated', 'Unit updated.'));
      } else {
        await request('POST', `/api/inventory/units?organizationId=${activeOrgId}`, payload);
        setMessage(t('inventory.messages.unitCreated', 'Unit created.'));
      }
      setEditingUnitId(null);
      setUnitCode('');
      setUnitName('');
      setUnitDesc('');
      await loadMasterData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save unit');
    }
  };

  const handleToggleUnitStatus = async (unit: InventoryUnit) => {
    if (!activeOrgId) return;
    setError(null);
    try {
      await request(
        'PATCH',
        `/api/inventory/units/${unit.id}/status?organizationId=${activeOrgId}&active=${!unit.active}`
      );
      await loadMasterData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to update unit status');
    }
  };

  const handleSaveConversion = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setError(null);
    setMessage(null);
    const factorNum = Number(convFactor);
    if (!convFromUnitId || !convToUnitId || !(factorNum > 0)) {
      setError(t('inventory.errors.invalidConversion', 'Select valid units and enter a positive conversion factor.'));
      return;
    }
    try {
      const payload = {
        fromUnitId: convFromUnitId,
        toUnitId: convToUnitId,
        conversionFactor: factorNum,
      };
      if (editingConvId) {
        await request('PUT', `/api/inventory/unit-conversions/${editingConvId}?organizationId=${activeOrgId}`, payload);
        setMessage(t('inventory.messages.conversionUpdated', 'Unit conversion updated.'));
      } else {
        await request('POST', `/api/inventory/unit-conversions?organizationId=${activeOrgId}`, payload);
        setMessage(t('inventory.messages.conversionCreated', 'Unit conversion created.'));
      }
      setEditingConvId(null);
      setConvFromUnitId('');
      setConvToUnitId('');
      setConvFactor('1');
      await loadMasterData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save unit conversion');
    }
  };

  const handleSaveSettings = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setError(null);
    setMessage(null);
    try {
      const updated = await request('PUT', `/api/inventory/settings?organizationId=${activeOrgId}`, {
        costingMethod,
        allowNegativeStock,
        defaultInventoryAccountId: defaultInvAccId || null,
        defaultCogsAccountId: defaultCogsAccId || null,
        defaultAdjustmentAccountId: defaultAdjAccId || null,
      });
      setSettings(updated);
      setMessage(t('inventory.messages.settingsSaved', 'Inventory settings saved.'));
      await loadDashboard();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save inventory settings');
    }
  };

  const handleSaveWarehouse = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setError(null);
    setMessage(null);
    try {
      const payload = {
        code: whCode.trim(),
        name: whName.trim(),
        address: whAddress.trim() || undefined,
        description: whDesc.trim() || undefined,
        isDefault: whIsDefault,
      };
      if (editingWhId) {
        await request('PUT', `/api/inventory/warehouses/${editingWhId}?organizationId=${activeOrgId}`, payload);
        setMessage(t('inventory.messages.warehouseUpdated', 'Warehouse updated.'));
      } else {
        await request('POST', `/api/inventory/warehouses?organizationId=${activeOrgId}`, payload);
        setMessage(t('inventory.messages.warehouseCreated', 'Warehouse created.'));
      }
      setEditingWhId(null);
      setWhCode('');
      setWhName('');
      setWhAddress('');
      setWhDesc('');
      setWhIsDefault(false);
      await loadMasterData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save warehouse');
    }
  };

  const handleToggleWarehouseStatus = async (wh: InventoryWarehouse) => {
    if (!activeOrgId) return;
    setError(null);
    try {
      await request(
        'PATCH',
        `/api/inventory/warehouses/${wh.id}/status?organizationId=${activeOrgId}&active=${!wh.active}`
      );
      await loadMasterData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to update warehouse status');
    }
  };

  const handleSetDefaultWarehouse = async (wh: InventoryWarehouse) => {
    if (!activeOrgId) return;
    setError(null);
    try {
      await request('PATCH', `/api/inventory/warehouses/${wh.id}/default?organizationId=${activeOrgId}`);
      await loadMasterData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to set default warehouse');
    }
  };

  const resetOsForm = () => {
    setEditingOsId(null);
    setOsRef('');
    setOsItemId('');
    setOsWhId('');
    setOsUnitId('');
    setOsQty('1');
    setOsUnitCost('0');
    setOsDate(new Date().toISOString().slice(0, 10));
    setOsEquityAccId('');
    setOsNotes('');
  };

  const handleSaveOpeningStock = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setError(null);
    setMessage(null);
    try {
      const payload = {
        referenceNumber: osRef.trim() || undefined,
        itemId: osItemId,
        warehouseId: osWhId,
        unitId: osUnitId,
        quantity: Number(osQty),
        unitCost: Number(osUnitCost || 0),
        openingDate: osDate,
        equityAccountId: osEquityAccId,
        notes: osNotes.trim() || undefined,
      };
      if (editingOsId) {
        await request('PUT', `/api/inventory/opening-stock/${editingOsId}?organizationId=${activeOrgId}`, payload);
        setMessage(t('inventory.messages.openingStockUpdated', 'Opening stock draft updated.'));
      } else {
        await request('POST', `/api/inventory/opening-stock?organizationId=${activeOrgId}`, payload);
        setMessage(t('inventory.messages.openingStockCreated', 'Opening stock draft created.'));
      }
      resetOsForm();
      await loadOpeningStock();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save opening stock');
    }
  };

  const handlePostOpeningStock = async (id: string) => {
    if (!activeOrgId) return;
    setError(null);
    setMessage(null);
    try {
      await request('POST', `/api/inventory/opening-stock/${id}/post?organizationId=${activeOrgId}`);
      setMessage(t('inventory.messages.openingStockPosted', 'Opening stock posted to ledger and accounting.'));
      await Promise.all([loadOpeningStock(), loadMasterData(), loadDashboard()]);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to post opening stock');
    }
  };

  const handleReverseOpeningStock = async (id: string) => {
    if (!activeOrgId) return;
    setError(null);
    setMessage(null);
    try {
      await request('POST', `/api/inventory/opening-stock/${id}/reverse?organizationId=${activeOrgId}`, {
        reason: 'Controlled reversal from Inventory UI',
      });
      setMessage(t('inventory.messages.openingStockReversed', 'Opening stock reversed.'));
      await Promise.all([loadOpeningStock(), loadMasterData(), loadDashboard()]);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to reverse opening stock');
    }
  };

  if (!activeOrgId) {
    return (
      <div className="content-card">
        <h2>{t('inventory.title', 'Inventory Foundation')}</h2>
        <p className="content-subtitle">
          {t('inventory.selectOrgFirst', 'Please select or create an organization first to manage inventory.')}
        </p>
      </div>
    );
  }

  const assetAccounts = accounts.filter((a) => a.accountType === 'ASSET' && a.isActive);
  const expenseAccounts = accounts.filter((a) => a.accountType === 'EXPENSE' && a.isActive);
  const revenueAccounts = accounts.filter((a) => a.accountType === 'REVENUE' && a.isActive);
  const equityAccounts = accounts.filter((a) => a.accountType === 'EQUITY' && a.isActive);
  const stockItems = itemsPage.content.filter((i) => i.itemType === 'STOCK' && i.active);

  const computeOsPreviewBaseQty = (): number => {
    const qty = Number(osQty || 0);
    if (!osItemId || !osUnitId || !(qty > 0)) return 0;
    const item = itemsPage.content.find((i) => i.id === osItemId);
    if (!item) return qty;
    if (osUnitId === item.baseUnitId) return qty;
    const direct = conversions.find((c) => c.fromUnitId === osUnitId && c.toUnitId === item.baseUnitId);
    if (direct) return qty * direct.conversionFactor;
    const reverse = conversions.find((c) => c.fromUnitId === item.baseUnitId && c.toUnitId === osUnitId);
    if (reverse && reverse.conversionFactor > 0) return qty / reverse.conversionFactor;
    return qty;
  };
  const osPreviewBaseQty = computeOsPreviewBaseQty();
  const osPreviewTotal = osPreviewBaseQty * Number(osUnitCost || 0);

  if (!activeOrgId) {
    return (
      <Card>
        <EmptyState
          title={t('inventory.title', 'Inventory Foundation')}
          description={t('organization.noActive', 'Please select or create an organization to manage inventory.')}
        />
      </Card>
    );
  }

  return (
    <div className="accounting-container vca-op-module">
      <PageHeader
        title={t('inventory.title', 'Inventory Foundation')}
        description={t(
          'inventory.subtitle',
          'Manage items, categories, units of measurement, unit conversions, and costing settings.'
        )}
        actions={
          currentOrg?.currentRole ? <Badge variant="neutral">{currentOrg.currentRole}</Badge> : undefined
        }
      />

      <div className="vca-op-tabs-card">
        <div className="vca-op-tabs" role="tablist">
          {([
            'dashboard',
            'items',
            'categories',
            'units',
            'warehouses',
            'openingStock',
            'stockBalances',
            'stockMovements',
            'reports',
            'settings',
          ] as InventoryTab[]).map((tab) => (
            <button
              key={tab}
              type="button"
              role="tab"
              aria-selected={activeTab === tab}
              className={`vca-op-tab-btn ${activeTab === tab ? 'active' : ''}`}
              onClick={() => {
                setActiveTab(tab);
                setError(null);
                setMessage(null);
              }}
            >
              {t(`inventory.tabs.${tab}`, tab)}
            </button>
          ))}
        </div>
      </div>

      {error && (
        <Alert variant="error" onDismiss={() => setError(null)}>
          {error}
        </Alert>
      )}
      {message && (
        <Alert variant="success" onDismiss={() => setMessage(null)}>
          {message}
        </Alert>
      )}
      {loading && <p className="loading-text">{t('loading', 'Loading…')}</p>}

      {activeTab === 'dashboard' && (
        <div className="content-card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px', marginBottom: '16px' }}>
            <div>
              <h3 style={{ margin: 0 }}>{t('inventory.dashboard.heading', 'Inventory Overview')}</h3>
              <p className="content-subtitle" style={{ margin: '4px 0 0' }}>
                {t('inventory.dashboard.subtitle', 'Live stock quantities, valuation, warehouse breakdown, alerts, and GL reconciliation.')}
              </p>
            </div>
            <div style={{ display: 'flex', gap: '8px', alignItems: 'center', flexWrap: 'wrap' }}>
              <select
                aria-label={t('inventory.dashboard.warehouseFilter', 'Warehouse Filter')}
                value={dashboardWarehouseId}
                onChange={(e) => setDashboardWarehouseId(e.target.value)}
              >
                <option value="">{t('inventory.dashboard.allWarehouses', 'All Warehouses')}</option>
                {warehouses.map((w) => (
                  <option key={w.id} value={w.id}>
                    {w.code} — {w.name}
                  </option>
                ))}
              </select>
              <button type="button" className="btn-secondary" onClick={loadDashboard} disabled={dashboardLoading}>
                {dashboardLoading ? t('common.loading', 'Loading...') : t('common.refresh', 'Refresh')}
              </button>
              <button type="button" className="btn-primary" onClick={() => openReportsTab('stockSummary', 'ALL')}>
                {t('inventory.dashboard.openReports', 'Open Reports')}
              </button>
            </div>
          </div>

          {dashboardError && (
            <div className="message error" role="alert" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '12px', marginBottom: '16px' }}>
              <span>{dashboardError}</span>
              <button type="button" className="btn-secondary" onClick={loadDashboard}>
                {t('common.retry', 'Retry')}
              </button>
            </div>
          )}

          {dashboardLoading && !dashboardData ? (
            <div className="message" role="status">
              {t('inventory.dashboard.loading', 'Loading live inventory metrics...')}
            </div>
          ) : dashboardData ? (
            <>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(170px, 1fr))', gap: '12px', marginBottom: '20px' }}>
                <div className="content-card" style={{ margin: 0 }}>
                  <strong>{t('inventory.dashboard.totalStockQty', 'Total Stock Qty')}</strong>
                  <p style={{ fontSize: '22px', margin: '8px 0 0', color: '#FF6600', fontWeight: 700 }}>
                    {Number(dashboardData.totalStockQuantity || 0).toLocaleString('en-IN', { maximumFractionDigits: 3 })}
                  </p>
                </div>
                <div className="content-card" style={{ margin: 0 }}>
                  <strong>{t('inventory.dashboard.totalValuation', 'Total Valuation')}</strong>
                  <p style={{ fontSize: '22px', margin: '8px 0 0', color: '#FF6600', fontWeight: 700 }}>
                    ₹{Number(dashboardData.totalInventoryValuation || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                  </p>
                </div>
                <div className="content-card" style={{ margin: 0 }}>
                  <strong>{t('inventory.dashboard.activeStockItems', 'Active Stock Items')}</strong>
                  <p style={{ fontSize: '22px', margin: '8px 0 0', color: '#FF6600', fontWeight: 700 }}>
                    {dashboardData.activeStockItemCount}
                  </p>
                </div>
                <div
                  className="content-card"
                  style={{ margin: 0, cursor: 'pointer' }}
                  role="button"
                  tabIndex={0}
                  onClick={() => openReportsTab('stockSummary', 'LOW')}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' || e.key === ' ') openReportsTab('stockSummary', 'LOW');
                  }}
                >
                  <strong>{t('inventory.dashboard.lowStock', 'Low Stock')}</strong>
                  <p style={{ fontSize: '22px', margin: '8px 0 0', color: dashboardData.lowStockCount > 0 ? '#D97706' : '#16A34A', fontWeight: 700 }}>
                    {dashboardData.lowStockCount}
                  </p>
                </div>
                <div
                  className="content-card"
                  style={{ margin: 0, cursor: 'pointer' }}
                  role="button"
                  tabIndex={0}
                  onClick={() => openReportsTab('stockSummary', 'OUT')}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' || e.key === ' ') openReportsTab('stockSummary', 'OUT');
                  }}
                >
                  <strong>{t('inventory.dashboard.outOfStock', 'Out of Stock')}</strong>
                  <p style={{ fontSize: '22px', margin: '8px 0 0', color: dashboardData.outOfStockCount > 0 ? '#DC2626' : '#16A34A', fontWeight: 700 }}>
                    {dashboardData.outOfStockCount}
                  </p>
                </div>
                <div
                  className="content-card"
                  style={{ margin: 0, cursor: 'pointer' }}
                  role="button"
                  tabIndex={0}
                  onClick={() => openReportsTab('stockSummary', 'NEGATIVE')}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' || e.key === ' ') openReportsTab('stockSummary', 'NEGATIVE');
                  }}
                >
                  <strong>{t('inventory.dashboard.negativeStock', 'Negative Stock')}</strong>
                  <p style={{ fontSize: '22px', margin: '8px 0 0', color: dashboardData.negativeStockCount > 0 ? '#DC2626' : '#16A34A', fontWeight: 700 }}>
                    {dashboardData.negativeStockCount}
                  </p>
                </div>
                <div className="content-card" style={{ margin: 0 }}>
                  <strong>{t('inventory.dashboard.costingMethod', 'Costing Method')}</strong>
                  <p style={{ fontSize: '18px', margin: '8px 0 0', color: '#111827', fontWeight: 600 }}>
                    {dashboardData.costingMethod}
                  </p>
                </div>
              </div>

              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))', gap: '16px', marginBottom: '20px' }}>
                <div className="content-card" style={{ margin: 0 }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px' }}>
                    <h4 style={{ margin: 0 }}>{t('inventory.dashboard.glReconciliation', 'GL Reconciliation')}</h4>
                    <span
                      style={{
                        padding: '3px 10px',
                        borderRadius: '12px',
                        fontSize: '12px',
                        fontWeight: 700,
                        background: dashboardData.glReconciliation?.status === 'MATCHED' ? '#DCFCE7' : '#FEE2E2',
                        color: dashboardData.glReconciliation?.status === 'MATCHED' ? '#166534' : '#991B1B',
                      }}
                    >
                      {dashboardData.glReconciliation?.status || 'MATCHED'}
                    </span>
                  </div>
                  {dashboardData.glReconciliation?.status === 'DISCREPANCY' && (
                    <div className="message error" role="alert" style={{ marginBottom: '12px' }}>
                      {t('inventory.dashboard.glDiscrepancyWarning', 'Subledger valuation differs from GL Inventory Asset balance. Review reconciliation details in Reports.')}
                    </div>
                  )}
                  <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '8px', fontSize: '14px' }}>
                    <div>{t('inventory.dashboard.subledgerValuation', 'Subledger Valuation')}:</div>
                    <div style={{ textAlign: 'right', fontWeight: 600 }}>
                      ₹{Number(dashboardData.glReconciliation?.subledgerValuation || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                    </div>
                    <div>{t('inventory.dashboard.glInventoryBalance', 'GL Inventory Asset')}:</div>
                    <div style={{ textAlign: 'right', fontWeight: 600 }}>
                      ₹{Number(dashboardData.glReconciliation?.glInventoryAssetBalance || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                    </div>
                    <div>{t('inventory.dashboard.variance', 'Variance')}:</div>
                    <div style={{ textAlign: 'right', fontWeight: 700, color: Number(dashboardData.glReconciliation?.variance || 0) === 0 ? '#16A34A' : '#DC2626' }}>
                      ₹{Number(dashboardData.glReconciliation?.variance || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                    </div>
                  </div>
                </div>

                <div className="content-card" style={{ margin: 0 }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px' }}>
                    <h4 style={{ margin: 0 }}>{t('inventory.dashboard.alertsHeading', 'Active Alerts')}</h4>
                    <button type="button" className="btn-secondary" onClick={() => openReportsTab('alerts', 'ALL')}>
                      {t('inventory.dashboard.viewAllAlerts', 'View All Alerts')}
                    </button>
                  </div>
                  {(() => {
                    const previewAlerts = [
                      ...(dashboardData.alerts?.negativeStockAlerts || []),
                      ...(dashboardData.alerts?.outOfStockAlerts || []),
                      ...(dashboardData.alerts?.lowStockAlerts || []),
                      ...(dashboardData.alerts?.configurationWarnings || []),
                    ];
                    if (previewAlerts.length === 0) {
                      return (
                        <p className="content-subtitle" style={{ margin: 0 }}>
                          {t('inventory.dashboard.noAlerts', 'No active inventory alerts.')}
                        </p>
                      );
                    }
                    return (
                      <ul style={{ margin: 0, paddingLeft: '18px', display: 'flex', flexDirection: 'column', gap: '6px' }}>
                        {previewAlerts.slice(0, 5).map((alert, idx) => (
                          <li key={`${alert.alertType}-${alert.itemId || idx}`}>
                            <button
                              type="button"
                              onClick={() => openReportsTab('alerts', 'ALL')}
                              style={{
                                background: 'none',
                                border: 'none',
                                padding: 0,
                                textAlign: 'left',
                                color: '#111827',
                                cursor: 'pointer',
                                textDecoration: 'underline',
                              }}
                            >
                              <strong>[{alert.alertType}]</strong> {alert.itemName ? `${alert.itemName}: ` : ''}{alert.message}
                            </button>
                          </li>
                        ))}
                      </ul>
                    );
                  })()}
                </div>
              </div>

              <div className="content-card" style={{ margin: '0 0 20px' }}>
                <h4 style={{ marginTop: 0 }}>{t('inventory.dashboard.warehouseSummaries', 'Warehouse Summaries')}</h4>
                {(dashboardData.warehouseSummaries || []).length === 0 ? (
                  <p className="content-subtitle">{t('inventory.dashboard.noWarehouseSummaries', 'No warehouse stock summaries available.')}</p>
                ) : (
                  <div style={{ overflowX: 'auto' }}>
                    <table className="data-table">
                      <thead>
                        <tr>
                          <th>{t('inventory.fields.warehouse', 'Warehouse')}</th>
                          <th>{t('inventory.dashboard.itemCount', 'Items')}</th>
                          <th>{t('inventory.dashboard.totalQty', 'Quantity')}</th>
                          <th>{t('inventory.dashboard.valuation', 'Valuation (INR)')}</th>
                        </tr>
                      </thead>
                      <tbody>
                        {(dashboardData.warehouseSummaries || []).map((ws) => (
                          <tr key={ws.warehouseId}>
                            <td>{ws.warehouseCode ? `${ws.warehouseCode} — ` : ''}{ws.warehouseName || ws.warehouseId}</td>
                            <td>{ws.itemCount}</td>
                            <td>{Number(ws.totalQuantity || 0).toLocaleString('en-IN', { maximumFractionDigits: 3 })}</td>
                            <td>₹{Number(ws.totalValuation || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>

              <div className="content-card" style={{ margin: 0 }}>
                <h4 style={{ marginTop: 0 }}>{t('inventory.dashboard.recentMovements', 'Recent Posted Movements')}</h4>
                {(dashboardData.recentMovements || []).length === 0 ? (
                  <p className="content-subtitle">{t('inventory.dashboard.noRecentMovements', 'No recent posted stock movements.')}</p>
                ) : (
                  <div style={{ overflowX: 'auto' }}>
                    <table className="data-table">
                      <thead>
                        <tr>
                          <th>{t('inventory.movements.number', 'Movement #')}</th>
                          <th>{t('inventory.fields.date', 'Date')}</th>
                          <th>{t('inventory.fields.type', 'Type')}</th>
                          <th>{t('inventory.fields.warehouse', 'Warehouse')}</th>
                          <th>{t('inventory.fields.status', 'Status')}</th>
                        </tr>
                      </thead>
                      <tbody>
                        {(dashboardData.recentMovements || []).map((m) => (
                          <tr key={m.id}>
                            <td>{m.movementNumber}</td>
                            <td>{m.movementDate}</td>
                            <td>{m.movementType}</td>
                            <td>
                              {m.lines && m.lines.length > 0
                                ? `${m.lines[0].warehouseCode ? `${m.lines[0].warehouseCode} — ` : ''}${m.lines[0].warehouseName || m.lines[0].warehouseId}`
                                : '—'}
                            </td>
                            <td>{m.status}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            </>
          ) : (
            <div className="message" role="note">
              {t('inventory.dashboard.empty', 'No inventory dashboard data available yet.')}
            </div>
          )}
        </div>
      )}

      {activeTab === 'items' && (
        <div className="content-card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '16px' }}>
            <h3 style={{ margin: 0 }}>{t('inventory.items.heading', 'Item Master')}</h3>
            {canManage && (
              <button
                type="button"
                className="btn-primary"
                onClick={() => {
                  resetItemForm();
                  setShowItemForm(true);
                }}
              >
                {t('inventory.items.addBtn', '+ New Item')}
              </button>
            )}
          </div>

          <div className="form-row" style={{ marginBottom: '16px' }}>
            <div className="form-group" style={{ flex: 2 }}>
              <input
                type="search"
                value={searchQuery}
                onChange={(e) => {
                  setSearchQuery(e.target.value);
                  setPage(0);
                }}
                placeholder={t('inventory.items.searchPlaceholder', 'Search by SKU or item name...')}
                aria-label={t('inventory.items.searchPlaceholder', 'Search by SKU or item name...')}
              />
            </div>
            <div className="form-group" style={{ flex: 1 }}>
              <select
                value={filterItemType}
                onChange={(e) => {
                  setFilterItemType(e.target.value);
                  setPage(0);
                }}
                aria-label={t('inventory.items.itemType', 'Item Type')}
              >
                <option value="">{t('inventory.items.allTypes', 'All Types')}</option>
                <option value="STOCK">STOCK</option>
                <option value="NON_STOCK">NON_STOCK</option>
                <option value="SERVICE">SERVICE</option>
              </select>
            </div>
            <div className="form-group" style={{ flex: 1 }}>
              <select
                value={filterCategoryId}
                onChange={(e) => {
                  setFilterCategoryId(e.target.value);
                  setPage(0);
                }}
                aria-label={t('inventory.items.category', 'Category')}
              >
                <option value="">{t('inventory.items.allCategories', 'All Categories')}</option>
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>
          </div>

          {showItemForm && canManage && (
            <form onSubmit={handleSaveItem} className="org-form" style={{ marginBottom: '20px' }}>
              <h4>{editingItemId ? t('inventory.items.editTitle', 'Edit Item') : t('inventory.items.createTitle', 'Create Item')}</h4>
              <div className="form-row">
                <div className="form-group">
                  <label htmlFor="item-sku">{t('inventory.items.sku', 'SKU')}</label>
                  <input id="item-sku" value={itemSku} onChange={(e) => setItemSku(e.target.value)} placeholder="SKU-001" />
                </div>
                <div className="form-group">
                  <label htmlFor="item-name">{t('inventory.items.name', 'Item Name')}</label>
                  <input id="item-name" required value={itemName} onChange={(e) => setItemName(e.target.value)} />
                </div>
                <div className="form-group">
                  <label htmlFor="item-type">{t('inventory.items.itemType', 'Item Type')}</label>
                  <select
                    id="item-type"
                    value={itemType}
                    onChange={(e) => setItemType(e.target.value as InventoryItemType)}
                  >
                    <option value="STOCK">STOCK</option>
                    <option value="NON_STOCK">NON_STOCK</option>
                    <option value="SERVICE">SERVICE</option>
                  </select>
                </div>
              </div>
              <div className="form-row">
                <div className="form-group">
                  <label htmlFor="item-category">{t('inventory.items.category', 'Category')}</label>
                  <select id="item-category" value={itemCategoryId} onChange={(e) => setItemCategoryId(e.target.value)}>
                    <option value="">{t('inventory.none', 'None')}</option>
                    {categories
                      .filter((c) => c.active || c.id === itemCategoryId)
                      .map((c) => (
                        <option key={c.id} value={c.id}>
                          {c.name}
                        </option>
                      ))}
                  </select>
                </div>
                <div className="form-group">
                  <label htmlFor="item-unit">{t('inventory.items.baseUnit', 'Base Unit')}</label>
                  <select id="item-unit" required value={itemBaseUnitId} onChange={(e) => setItemBaseUnitId(e.target.value)}>
                    <option value="">{t('inventory.select', 'Select unit')}</option>
                    {units
                      .filter((u) => u.active || u.id === itemBaseUnitId)
                      .map((u) => (
                        <option key={u.id} value={u.id}>
                          {u.code} - {u.name}
                        </option>
                      ))}
                  </select>
                </div>
                <div className="form-group">
                  <label htmlFor="item-hsn">{t('inventory.items.hsnSac', 'HSN / SAC')}</label>
                  <input id="item-hsn" value={itemHsnSac} onChange={(e) => setItemHsnSac(e.target.value)} />
                </div>
                <div className="form-group">
                  <label htmlFor="item-tax">{t('inventory.items.defaultTaxRate', 'Default Tax Rate')}</label>
                  <select id="item-tax" value={itemTaxRateId} onChange={(e) => setItemTaxRateId(e.target.value)}>
                    <option value="">{t('inventory.none', 'None')}</option>
                    {taxRates.map((r) => (
                      <option key={r.id} value={r.id}>
                        {r.name} ({r.ratePercent}%)
                      </option>
                    ))}
                  </select>
                </div>
              </div>
              <div className="form-row">
                <div className="form-group">
                  <label htmlFor="item-purchase-price">{t('inventory.items.purchasePrice', 'Purchase Price')}</label>
                  <input
                    id="item-purchase-price"
                    type="number"
                    min="0"
                    step="0.01"
                    value={itemPurchasePrice}
                    onChange={(e) => setItemPurchasePrice(e.target.value)}
                  />
                </div>
                <div className="form-group">
                  <label htmlFor="item-selling-price">{t('inventory.items.sellingPrice', 'Selling Price')}</label>
                  <input
                    id="item-selling-price"
                    type="number"
                    min="0"
                    step="0.01"
                    value={itemSellingPrice}
                    onChange={(e) => setItemSellingPrice(e.target.value)}
                  />
                </div>
                <div className="form-group">
                  <label htmlFor="item-reorder">{t('inventory.items.reorderLevel', 'Reorder Level')}</label>
                  <input
                    id="item-reorder"
                    type="number"
                    min="0"
                    step="0.01"
                    value={itemReorderLevel}
                    onChange={(e) => setItemReorderLevel(e.target.value)}
                  />
                </div>
              </div>
              <div className="form-row">
                {itemType !== 'SERVICE' && (
                  <div className="form-group">
                    <label htmlFor="item-inv-acc">{t('inventory.items.inventoryAccount', 'Inventory Account')}</label>
                    <select id="item-inv-acc" value={itemInventoryAccId} onChange={(e) => setItemInventoryAccId(e.target.value)}>
                      <option value="">{t('inventory.none', 'None')}</option>
                      {assetAccounts.map((a) => (
                        <option key={a.id} value={a.id}>
                          {a.accountCode} - {a.accountName}
                        </option>
                      ))}
                    </select>
                  </div>
                )}
                <div className="form-group">
                  <label htmlFor="item-cogs-acc">{t('inventory.items.cogsAccount', 'COGS Account')}</label>
                  <select id="item-cogs-acc" value={itemCogsAccId} onChange={(e) => setItemCogsAccId(e.target.value)}>
                    <option value="">{t('inventory.none', 'None')}</option>
                    {expenseAccounts.map((a) => (
                      <option key={a.id} value={a.id}>
                        {a.accountCode} - {a.accountName}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="form-group">
                  <label htmlFor="item-sales-acc">{t('inventory.items.salesAccount', 'Sales Account')}</label>
                  <select id="item-sales-acc" value={itemSalesAccId} onChange={(e) => setItemSalesAccId(e.target.value)}>
                    <option value="">{t('inventory.none', 'None')}</option>
                    {revenueAccounts.map((a) => (
                      <option key={a.id} value={a.id}>
                        {a.accountCode} - {a.accountName}
                      </option>
                    ))}
                  </select>
                </div>
              </div>
              <div className="form-actions">
                <button type="submit" className="btn-primary">
                  {t('inventory.save', 'Save')}
                </button>
                <button type="button" className="btn-secondary" onClick={resetItemForm}>
                  {t('inventory.cancel', 'Cancel')}
                </button>
              </div>
            </form>
          )}

          {itemsPage.content.length === 0 ? (
            <p className="empty-state">{t('inventory.items.empty', 'No inventory items found.')}</p>
          ) : (
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('inventory.items.sku', 'SKU')}</th>
                  <th>{t('inventory.items.name', 'Name')}</th>
                  <th>{t('inventory.items.itemType', 'Type')}</th>
                  <th>{t('inventory.items.category', 'Category')}</th>
                  <th>{t('inventory.items.baseUnit', 'Unit')}</th>
                  <th>{t('inventory.items.purchasePrice', 'Purchase Price')}</th>
                  <th>{t('inventory.items.sellingPrice', 'Selling Price')}</th>
                  <th>{t('inventory.status', 'Status')}</th>
                  {canManage && <th>{t('inventory.actions', 'Actions')}</th>}
                </tr>
              </thead>
              <tbody>
                {itemsPage.content.map((item) => (
                  <tr key={item.id}>
                    <td>{item.sku || '—'}</td>
                    <td>{item.name}</td>
                    <td>{item.itemType}</td>
                    <td>{item.categoryName || '—'}</td>
                    <td>{item.baseUnitCode || '—'}</td>
                    <td>{Number(item.purchasePrice).toFixed(2)}</td>
                    <td>{Number(item.sellingPrice).toFixed(2)}</td>
                    <td>{item.active ? t('inventory.active', 'Active') : t('inventory.inactive', 'Inactive')}</td>
                    {canManage && (
                      <td>
                        <button type="button" className="btn-secondary" onClick={() => openEditItem(item)}>
                          {t('inventory.edit', 'Edit')}
                        </button>{' '}
                        <button type="button" className="btn-secondary" onClick={() => handleToggleItemStatus(item)}>
                          {item.active ? t('inventory.deactivate', 'Deactivate') : t('inventory.activate', 'Activate')}
                        </button>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {activeTab === 'categories' && (
        <div className="content-card">
          <h3>{t('inventory.categories.heading', 'Product Categories')}</h3>
          {canManage && (
            <form onSubmit={handleSaveCategory} className="org-form" style={{ marginBottom: '20px' }}>
              <div className="form-row">
                <div className="form-group">
                  <label htmlFor="cat-name">{t('inventory.categories.name', 'Category Name')}</label>
                  <input id="cat-name" required value={catName} onChange={(e) => setCatName(e.target.value)} />
                </div>
                <div className="form-group">
                  <label htmlFor="cat-parent">{t('inventory.categories.parent', 'Parent Category')}</label>
                  <select id="cat-parent" value={catParentId} onChange={(e) => setCatParentId(e.target.value)}>
                    <option value="">{t('inventory.none', 'None')}</option>
                    {categories
                      .filter((c) => c.id !== editingCategoryId)
                      .map((c) => (
                        <option key={c.id} value={c.id}>
                          {c.name}
                        </option>
                      ))}
                  </select>
                </div>
                <div className="form-group">
                  <label htmlFor="cat-desc">{t('inventory.description', 'Description')}</label>
                  <input id="cat-desc" value={catDesc} onChange={(e) => setCatDesc(e.target.value)} />
                </div>
              </div>
              <div className="form-actions">
                <button type="submit" className="btn-primary">
                  {editingCategoryId ? t('inventory.categories.updateBtn', 'Update Category') : t('inventory.categories.addBtn', 'Add Category')}
                </button>
                {editingCategoryId && (
                  <button
                    type="button"
                    className="btn-secondary"
                    onClick={() => {
                      setEditingCategoryId(null);
                      setCatName('');
                      setCatDesc('');
                      setCatParentId('');
                    }}
                  >
                    {t('inventory.cancel', 'Cancel')}
                  </button>
                )}
              </div>
            </form>
          )}

          {categories.length === 0 ? (
            <p className="empty-state">{t('inventory.categories.empty', 'No categories configured yet.')}</p>
          ) : (
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('inventory.categories.name', 'Name')}</th>
                  <th>{t('inventory.categories.parent', 'Parent')}</th>
                  <th>{t('inventory.description', 'Description')}</th>
                  <th>{t('inventory.status', 'Status')}</th>
                  {canManage && <th>{t('inventory.actions', 'Actions')}</th>}
                </tr>
              </thead>
              <tbody>
                {categories.map((c) => (
                  <tr key={c.id}>
                    <td>{c.name}</td>
                    <td>{c.parentCategoryName || '—'}</td>
                    <td>{c.description || '—'}</td>
                    <td>{c.active ? t('inventory.active', 'Active') : t('inventory.inactive', 'Inactive')}</td>
                    {canManage && (
                      <td>
                        <button
                          type="button"
                          className="btn-secondary"
                          onClick={() => {
                            setEditingCategoryId(c.id);
                            setCatName(c.name);
                            setCatDesc(c.description || '');
                            setCatParentId(c.parentCategoryId || '');
                          }}
                        >
                          {t('inventory.edit', 'Edit')}
                        </button>{' '}
                        <button type="button" className="btn-secondary" onClick={() => handleToggleCategoryStatus(c)}>
                          {c.active ? t('inventory.deactivate', 'Deactivate') : t('inventory.activate', 'Activate')}
                        </button>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {activeTab === 'units' && (
        <div className="content-card">
          <h3>{t('inventory.units.heading', 'Units of Measurement')}</h3>
          {canManage && (
            <form onSubmit={handleSaveUnit} className="org-form" style={{ marginBottom: '20px' }}>
              <div className="form-row">
                <div className="form-group">
                  <label htmlFor="unit-code">{t('inventory.units.code', 'Unit Code')}</label>
                  <input id="unit-code" required value={unitCode} onChange={(e) => setUnitCode(e.target.value)} placeholder="PCS, KG, BOX" />
                </div>
                <div className="form-group">
                  <label htmlFor="unit-name">{t('inventory.units.name', 'Unit Name')}</label>
                  <input id="unit-name" required value={unitName} onChange={(e) => setUnitName(e.target.value)} placeholder="Pieces" />
                </div>
                <div className="form-group">
                  <label htmlFor="unit-desc">{t('inventory.description', 'Description')}</label>
                  <input id="unit-desc" value={unitDesc} onChange={(e) => setUnitDesc(e.target.value)} />
                </div>
              </div>
              <div className="form-actions">
                <button type="submit" className="btn-primary">
                  {editingUnitId ? t('inventory.units.updateBtn', 'Update Unit') : t('inventory.units.addBtn', 'Add Unit')}
                </button>
              </div>
            </form>
          )}

          {units.length === 0 ? (
            <p className="empty-state">{t('inventory.units.empty', 'No units configured yet.')}</p>
          ) : (
            <table className="data-table" style={{ marginBottom: '24px' }}>
              <thead>
                <tr>
                  <th>{t('inventory.units.code', 'Code')}</th>
                  <th>{t('inventory.units.name', 'Name')}</th>
                  <th>{t('inventory.status', 'Status')}</th>
                  {canManage && <th>{t('inventory.actions', 'Actions')}</th>}
                </tr>
              </thead>
              <tbody>
                {units.map((u) => (
                  <tr key={u.id}>
                    <td>{u.code}</td>
                    <td>{u.name}</td>
                    <td>{u.active ? t('inventory.active', 'Active') : t('inventory.inactive', 'Inactive')}</td>
                    {canManage && (
                      <td>
                        <button
                          type="button"
                          className="btn-secondary"
                          onClick={() => {
                            setEditingUnitId(u.id);
                            setUnitCode(u.code);
                            setUnitName(u.name);
                            setUnitDesc(u.description || '');
                          }}
                        >
                          {t('inventory.edit', 'Edit')}
                        </button>{' '}
                        <button type="button" className="btn-secondary" onClick={() => handleToggleUnitStatus(u)}>
                          {u.active ? t('inventory.deactivate', 'Deactivate') : t('inventory.activate', 'Activate')}
                        </button>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          )}

          <h3>{t('inventory.conversions.heading', 'Unit Conversions')}</h3>
          {canManage && (
            <form onSubmit={handleSaveConversion} className="org-form" style={{ marginBottom: '20px' }}>
              <div className="form-row">
                <div className="form-group">
                  <label htmlFor="conv-from">{t('inventory.conversions.fromUnit', 'From Unit')}</label>
                  <select id="conv-from" required value={convFromUnitId} onChange={(e) => setConvFromUnitId(e.target.value)}>
                    <option value="">{t('inventory.select', 'Select unit')}</option>
                    {units.map((u) => (
                      <option key={u.id} value={u.id}>
                        {u.code} - {u.name}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="form-group">
                  <label htmlFor="conv-to">{t('inventory.conversions.toUnit', 'To Unit')}</label>
                  <select id="conv-to" required value={convToUnitId} onChange={(e) => setConvToUnitId(e.target.value)}>
                    <option value="">{t('inventory.select', 'Select unit')}</option>
                    {units.map((u) => (
                      <option key={u.id} value={u.id}>
                        {u.code} - {u.name}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="form-group">
                  <label htmlFor="conv-factor">{t('inventory.conversions.factor', 'Conversion Factor')}</label>
                  <input
                    id="conv-factor"
                    type="number"
                    step="0.000001"
                    min="0.000001"
                    required
                    value={convFactor}
                    onChange={(e) => setConvFactor(e.target.value)}
                  />
                </div>
              </div>
              <div className="form-actions">
                <button type="submit" className="btn-primary">
                  {editingConvId ? t('inventory.conversions.updateBtn', 'Update Conversion') : t('inventory.conversions.addBtn', 'Add Conversion')}
                </button>
              </div>
            </form>
          )}

          {conversions.length === 0 ? (
            <p className="empty-state">{t('inventory.conversions.empty', 'No unit conversions defined yet.')}</p>
          ) : (
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('inventory.conversions.rule', 'Conversion Rule')}</th>
                  {canManage && <th>{t('inventory.actions', 'Actions')}</th>}
                </tr>
              </thead>
              <tbody>
                {conversions.map((conv) => (
                  <tr key={conv.id}>
                    <td>
                      1 {conv.fromUnitCode} = {conv.conversionFactor} {conv.toUnitCode}
                    </td>
                    {canManage && (
                      <td>
                        <button
                          type="button"
                          className="btn-secondary"
                          onClick={() => {
                            setEditingConvId(conv.id);
                            setConvFromUnitId(conv.fromUnitId);
                            setConvToUnitId(conv.toUnitId);
                            setConvFactor(String(conv.conversionFactor));
                          }}
                        >
                          {t('inventory.edit', 'Edit')}
                        </button>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {activeTab === 'warehouses' && (
        <div className="content-card">
          <h3>{t('inventory.warehouses.heading', 'Warehouses')}</h3>
          {canManage && (
            <form onSubmit={handleSaveWarehouse} className="org-form" style={{ marginBottom: '20px' }}>
              <div className="form-row">
                <div className="form-group">
                  <label htmlFor="wh-code">{t('inventory.warehouses.code', 'Warehouse Code')}</label>
                  <input id="wh-code" required value={whCode} onChange={(e) => setWhCode(e.target.value)} placeholder="WH-MAIN" />
                </div>
                <div className="form-group">
                  <label htmlFor="wh-name">{t('inventory.warehouses.name', 'Warehouse Name')}</label>
                  <input id="wh-name" required value={whName} onChange={(e) => setWhName(e.target.value)} placeholder="Main Warehouse" />
                </div>
                <div className="form-group">
                  <label htmlFor="wh-address">{t('inventory.warehouses.address', 'Address')}</label>
                  <input id="wh-address" value={whAddress} onChange={(e) => setWhAddress(e.target.value)} />
                </div>
              </div>
              <div className="form-row">
                <div className="form-group" style={{ flex: 2 }}>
                  <label htmlFor="wh-desc">{t('inventory.description', 'Description')}</label>
                  <input id="wh-desc" value={whDesc} onChange={(e) => setWhDesc(e.target.value)} />
                </div>
                <div className="form-group" style={{ display: 'flex', alignItems: 'center' }}>
                  <label htmlFor="wh-default">
                    <input
                      id="wh-default"
                      type="checkbox"
                      checked={whIsDefault}
                      onChange={(e) => setWhIsDefault(e.target.checked)}
                      style={{ marginRight: '8px' }}
                    />
                    {t('inventory.warehouses.defaultLabel', 'Default Warehouse')}
                  </label>
                </div>
              </div>
              <div className="form-actions">
                <button type="submit" className="btn-primary">
                  {editingWhId ? t('inventory.warehouses.updateBtn', 'Update Warehouse') : t('inventory.warehouses.addBtn', 'Add Warehouse')}
                </button>
                {editingWhId && (
                  <button
                    type="button"
                    className="btn-secondary"
                    onClick={() => {
                      setEditingWhId(null);
                      setWhCode('');
                      setWhName('');
                      setWhAddress('');
                      setWhDesc('');
                      setWhIsDefault(false);
                    }}
                  >
                    {t('inventory.cancel', 'Cancel')}
                  </button>
                )}
              </div>
            </form>
          )}

          {warehouses.length === 0 ? (
            <p className="empty-state">{t('inventory.warehouses.empty', 'No warehouses configured yet.')}</p>
          ) : (
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('inventory.warehouses.code', 'Code')}</th>
                  <th>{t('inventory.warehouses.name', 'Name')}</th>
                  <th>{t('inventory.warehouses.address', 'Address')}</th>
                  <th>{t('inventory.warehouses.defaultLabel', 'Default')}</th>
                  <th>{t('inventory.status', 'Status')}</th>
                  {canManage && <th>{t('inventory.actions', 'Actions')}</th>}
                </tr>
              </thead>
              <tbody>
                {warehouses.map((w) => (
                  <tr key={w.id}>
                    <td>{w.code}</td>
                    <td>{w.name}</td>
                    <td>{w.address || '—'}</td>
                    <td>{w.default ? t('inventory.warehouses.defaultBadge', 'Default') : '—'}</td>
                    <td>{w.active ? t('inventory.active', 'Active') : t('inventory.inactive', 'Inactive')}</td>
                    {canManage && (
                      <td>
                        <button
                          type="button"
                          className="btn-secondary"
                          onClick={() => {
                            setEditingWhId(w.id);
                            setWhCode(w.code);
                            setWhName(w.name);
                            setWhAddress(w.address || '');
                            setWhDesc(w.description || '');
                            setWhIsDefault(w.default);
                          }}
                        >
                          {t('inventory.edit', 'Edit')}
                        </button>{' '}
                        {!w.default && w.active && (
                          <>
                            <button type="button" className="btn-secondary" onClick={() => handleSetDefaultWarehouse(w)}>
                              {t('inventory.warehouses.setDefaultBtn', 'Set Default')}
                            </button>{' '}
                          </>
                        )}
                        <button type="button" className="btn-secondary" onClick={() => handleToggleWarehouseStatus(w)}>
                          {w.active ? t('inventory.deactivate', 'Deactivate') : t('inventory.activate', 'Activate')}
                        </button>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {activeTab === 'openingStock' && (
        <div className="content-card">
          <h3>{t('inventory.openingStock.heading', 'Opening Stock')}</h3>
          {canManage && (
            <form onSubmit={handleSaveOpeningStock} className="org-form" style={{ marginBottom: '20px' }}>
              <div className="form-row">
                <div className="form-group">
                  <label htmlFor="os-item">{t('inventory.openingStock.item', 'Stock Item')}</label>
                  <select
                    id="os-item"
                    required
                    value={osItemId}
                    onChange={(e) => {
                      const nextItemId = e.target.value;
                      setOsItemId(nextItemId);
                      const found = stockItems.find((i) => i.id === nextItemId);
                      if (found) setOsUnitId(found.baseUnitId);
                    }}
                  >
                    <option value="">{t('inventory.openingStock.selectItem', 'Select STOCK item')}</option>
                    {stockItems.map((i) => (
                      <option key={i.id} value={i.id}>
                        {i.sku ? `${i.sku} - ` : ''}{i.name}
                      </option>
                    ))}
                  </select>
                </div>
                <div className="form-group">
                  <label htmlFor="os-wh">{t('inventory.openingStock.warehouse', 'Warehouse')}</label>
                  <select id="os-wh" required value={osWhId} onChange={(e) => setOsWhId(e.target.value)}>
                    <option value="">{t('inventory.openingStock.selectWarehouse', 'Select warehouse')}</option>
                    {warehouses
                      .filter((w) => w.active || w.id === osWhId)
                      .map((w) => (
                        <option key={w.id} value={w.id}>
                          {w.code} - {w.name}
                        </option>
                      ))}
                  </select>
                </div>
                <div className="form-group">
                  <label htmlFor="os-unit">{t('inventory.openingStock.unit', 'Unit')}</label>
                  <select id="os-unit" required value={osUnitId} onChange={(e) => setOsUnitId(e.target.value)}>
                    <option value="">{t('inventory.select', 'Select unit')}</option>
                    {units
                      .filter((u) => u.active || u.id === osUnitId)
                      .map((u) => (
                        <option key={u.id} value={u.id}>
                          {u.code} - {u.name}
                        </option>
                      ))}
                  </select>
                </div>
              </div>
              <div className="form-row">
                <div className="form-group">
                  <label htmlFor="os-qty">{t('inventory.openingStock.quantity', 'Quantity')}</label>
                  <input id="os-qty" type="number" step="0.0001" min="0.0001" required value={osQty} onChange={(e) => setOsQty(e.target.value)} />
                </div>
                <div className="form-group">
                  <label htmlFor="os-cost">{t('inventory.openingStock.unitCost', 'Unit Cost (Base Unit)')}</label>
                  <input id="os-cost" type="number" step="0.0001" min="0" required value={osUnitCost} onChange={(e) => setOsUnitCost(e.target.value)} />
                </div>
                <div className="form-group">
                  <label htmlFor="os-date">{t('inventory.openingStock.openingDate', 'Opening Date')}</label>
                  <input id="os-date" type="date" required value={osDate} onChange={(e) => setOsDate(e.target.value)} />
                </div>
                <div className="form-group">
                  <label htmlFor="os-equity">{t('inventory.openingStock.equityAccount', 'Opening Equity Account')}</label>
                  <select id="os-equity" required value={osEquityAccId} onChange={(e) => setOsEquityAccId(e.target.value)}>
                    <option value="">{t('inventory.openingStock.selectEquity', 'Select EQUITY account')}</option>
                    {equityAccounts.map((a) => (
                      <option key={a.id} value={a.id}>
                        {a.accountCode} - {a.accountName}
                      </option>
                    ))}
                  </select>
                </div>
              </div>
              <div className="form-row">
                <div className="form-group">
                  <label htmlFor="os-ref">{t('inventory.openingStock.referenceNumber', 'Reference # (Optional)')}</label>
                  <input id="os-ref" value={osRef} onChange={(e) => setOsRef(e.target.value)} />
                </div>
                <div className="form-group" style={{ flex: 2 }}>
                  <label htmlFor="os-notes">{t('inventory.openingStock.notes', 'Notes')}</label>
                  <input id="os-notes" value={osNotes} onChange={(e) => setOsNotes(e.target.value)} />
                </div>
                <div className="form-group" style={{ display: 'flex', alignItems: 'center' }}>
                  <strong>
                    {t('inventory.openingStock.calculatedTotal', 'Total Value')}: {osPreviewTotal.toFixed(2)}
                  </strong>
                </div>
              </div>
              <div className="form-actions">
                <button type="submit" className="btn-primary">
                  {editingOsId ? t('inventory.openingStock.updateDraftBtn', 'Update Draft') : t('inventory.openingStock.saveDraftBtn', 'Save Draft')}
                </button>
                {editingOsId && (
                  <button type="button" className="btn-secondary" onClick={resetOsForm}>
                    {t('inventory.cancel', 'Cancel')}
                  </button>
                )}
              </div>
            </form>
          )}

          <div className="form-row" style={{ marginBottom: '16px' }}>
            <div className="form-group">
              <select
                value={osFilterWhId}
                onChange={(e) => {
                  setOsFilterWhId(e.target.value);
                  setOsPage(0);
                }}
                aria-label={t('inventory.openingStock.warehouse', 'Warehouse')}
              >
                <option value="">{t('inventory.openingStock.allWarehouses', 'All Warehouses')}</option>
                {warehouses.map((w) => (
                  <option key={w.id} value={w.id}>
                    {w.code} - {w.name}
                  </option>
                ))}
              </select>
            </div>
            <div className="form-group">
              <select
                value={osFilterStatus}
                onChange={(e) => {
                  setOsFilterStatus(e.target.value);
                  setOsPage(0);
                }}
                aria-label={t('inventory.status', 'Status')}
              >
                <option value="">{t('inventory.openingStock.allStatuses', 'All Statuses')}</option>
                <option value="DRAFT">DRAFT</option>
                <option value="POSTED">POSTED</option>
                <option value="REVERSED">REVERSED</option>
              </select>
            </div>
          </div>

          {openingStockPage.content.length === 0 ? (
            <p className="empty-state">{t('inventory.openingStock.empty', 'No opening stock records found.')}</p>
          ) : (
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('inventory.openingStock.referenceNumber', 'Reference')}</th>
                  <th>{t('inventory.openingStock.item', 'Item')}</th>
                  <th>{t('inventory.openingStock.warehouse', 'Warehouse')}</th>
                  <th>{t('inventory.openingStock.quantity', 'Qty (Base)')}</th>
                  <th>{t('inventory.openingStock.unitCost', 'Unit Cost')}</th>
                  <th>{t('inventory.openingStock.calculatedTotal', 'Total Value')}</th>
                  <th>{t('inventory.openingStock.openingDate', 'Date')}</th>
                  <th>{t('inventory.status', 'Status')}</th>
                  {canManage && <th>{t('inventory.actions', 'Actions')}</th>}
                </tr>
              </thead>
              <tbody>
                {openingStockPage.content.map((os: InventoryOpeningStock) => (
                  <tr key={os.id}>
                    <td>{os.referenceNumber}</td>
                    <td>{os.itemName || os.itemId}</td>
                    <td>{os.warehouseName || os.warehouseCode || os.warehouseId}</td>
                    <td>
                      {os.baseQuantity} {os.baseUnitCode || ''}
                    </td>
                    <td>{Number(os.unitCost).toFixed(2)}</td>
                    <td>{Number(os.totalValue).toFixed(2)}</td>
                    <td>{os.openingDate}</td>
                    <td>{os.status}</td>
                    {canManage && (
                      <td>
                        {os.status === 'DRAFT' && (
                          <>
                            <button
                              type="button"
                              className="btn-secondary"
                              onClick={() => {
                                setEditingOsId(os.id);
                                setOsRef(os.referenceNumber);
                                setOsItemId(os.itemId);
                                setOsWhId(os.warehouseId);
                                setOsUnitId(os.unitId);
                                setOsQty(String(os.enteredQuantity));
                                setOsUnitCost(String(os.unitCost));
                                setOsDate(os.openingDate);
                                setOsEquityAccId(os.equityAccountId);
                                setOsNotes(os.notes || '');
                              }}
                            >
                              {t('inventory.edit', 'Edit')}
                            </button>{' '}
                            <button type="button" className="btn-primary" onClick={() => handlePostOpeningStock(os.id)}>
                              {t('inventory.openingStock.postBtn', 'Post')}
                            </button>
                          </>
                        )}
                        {os.status === 'POSTED' && (
                          <button type="button" className="btn-secondary" onClick={() => handleReverseOpeningStock(os.id)}>
                            {t('inventory.openingStock.reverseBtn', 'Reverse')}
                          </button>
                        )}
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {activeTab === 'stockBalances' && (
        <StockMovementsAndBalancesView
          mode="balances"
          organizationId={activeOrgId}
          canManage={canManage}
          items={itemsPage.content}
          warehouses={warehouses}
          units={units}
          accounts={accounts}
          onDataChanged={() => {
            loadMasterData();
            loadDashboard();
          }}
        />
      )}

      {activeTab === 'stockMovements' && (
        <StockMovementsAndBalancesView
          mode="movements"
          organizationId={activeOrgId}
          canManage={canManage}
          items={itemsPage.content}
          warehouses={warehouses}
          units={units}
          accounts={accounts}
          onDataChanged={() => {
            loadMasterData();
            loadDashboard();
          }}
        />
      )}

      {activeTab === 'reports' && (
        <InventoryReportsView
          activeOrgId={activeOrgId}
          items={itemsPage.content}
          warehouses={warehouses}
          categories={categories}
          initialSubTab={reportInitialSubTab}
          initialStatusFilter={reportInitialStatusFilter}
          initialWarehouseId={dashboardWarehouseId}
        />
      )}

      {activeTab === 'settings' && (
        <div className="content-card">
          <h3>{t('inventory.settings.heading', 'Inventory Settings')}</h3>
          <p className="content-subtitle">
            {t(
              'inventory.settings.costingNotice',
              'Costing method (WEIGHTED_AVERAGE or FIFO) can be selected before posted stock movements exist; once stock movements are introduced, changing the costing method becomes restricted.'
            )}
          </p>
          <form onSubmit={handleSaveSettings} className="org-form">
            <div className="form-row">
              <div className="form-group">
                <label htmlFor="inv-costing-method">{t('inventory.settings.costingMethod', 'Costing Method')}</label>
                <select
                  id="inv-costing-method"
                  value={costingMethod}
                  disabled={!canManage || !!settings?.costingMethodLocked}
                  onChange={(e) => setCostingMethod(e.target.value as InventoryCostingMethod)}
                >
                  <option value="WEIGHTED_AVERAGE">WEIGHTED_AVERAGE</option>
                  <option value="FIFO">FIFO</option>
                </select>
              </div>
              <div className="form-group">
                <label htmlFor="inv-negative-stock">
                  <input
                    id="inv-negative-stock"
                    type="checkbox"
                    checked={allowNegativeStock}
                    disabled={!canManage}
                    onChange={(e) => setAllowNegativeStock(e.target.checked)}
                    style={{ marginRight: '8px' }}
                  />
                  {t('inventory.settings.allowNegativeStock', 'Allow Negative Stock (disabled by default)')}
                </label>
              </div>
            </div>
            <div className="form-row">
              <div className="form-group">
                <label htmlFor="set-inv-acc">{t('inventory.settings.defaultInventoryAccount', 'Default Inventory Account')}</label>
                <select
                  id="set-inv-acc"
                  value={defaultInvAccId}
                  disabled={!canManage}
                  onChange={(e) => setDefaultInvAccId(e.target.value)}
                >
                  <option value="">{t('inventory.none', 'None')}</option>
                  {assetAccounts.map((a) => (
                    <option key={a.id} value={a.id}>
                      {a.accountCode} - {a.accountName}
                    </option>
                  ))}
                </select>
              </div>
              <div className="form-group">
                <label htmlFor="set-cogs-acc">{t('inventory.settings.defaultCogsAccount', 'Default COGS Account')}</label>
                <select
                  id="set-cogs-acc"
                  value={defaultCogsAccId}
                  disabled={!canManage}
                  onChange={(e) => setDefaultCogsAccId(e.target.value)}
                >
                  <option value="">{t('inventory.none', 'None')}</option>
                  {expenseAccounts.map((a) => (
                    <option key={a.id} value={a.id}>
                      {a.accountCode} - {a.accountName}
                    </option>
                  ))}
                </select>
              </div>
              <div className="form-group">
                <label htmlFor="set-adj-acc">{t('inventory.settings.defaultAdjustmentAccount', 'Default Adjustment Account')}</label>
                <select
                  id="set-adj-acc"
                  value={defaultAdjAccId}
                  disabled={!canManage}
                  onChange={(e) => setDefaultAdjAccId(e.target.value)}
                >
                  <option value="">{t('inventory.none', 'None')}</option>
                  {[...expenseAccounts, ...revenueAccounts].map((a) => (
                    <option key={a.id} value={a.id}>
                      {a.accountCode} - {a.accountName}
                    </option>
                  ))}
                </select>
              </div>
            </div>
            {canManage && (
              <div className="form-actions">
                <button type="submit" className="btn-primary">
                  {t('inventory.settings.saveBtn', 'Save Inventory Settings')}
                </button>
              </div>
            )}
          </form>
        </div>
      )}
    </div>
  );
};
