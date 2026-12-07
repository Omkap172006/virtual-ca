import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { useApi } from '../hooks/useApi';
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
  PaginatedInventoryItems,
} from '../types/inventory';

type InventoryTab = 'dashboard' | 'items' | 'categories' | 'units' | 'settings';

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
      const [settingsRes, catRes, unitRes, convRes, accRes, taxRes] = await Promise.all([
        request('GET', `/api/inventory/settings?organizationId=${activeOrgId}`),
        request('GET', `/api/inventory/categories?organizationId=${activeOrgId}`),
        request('GET', `/api/inventory/units?organizationId=${activeOrgId}`),
        request('GET', `/api/inventory/unit-conversions?organizationId=${activeOrgId}`),
        request('GET', `/api/accounting/accounts?organizationId=${activeOrgId}`),
        request('GET', `/api/gst/tax-rates?organizationId=${activeOrgId}`),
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

  useEffect(() => {
    loadMasterData();
  }, [loadMasterData]);

  useEffect(() => {
    loadItems();
  }, [loadItems]);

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
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save inventory settings');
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

  return (
    <div className="accounting-container">
      <div className="content-card" style={{ marginBottom: '20px' }}>
        <h2 style={{ marginBottom: '6px' }}>{t('inventory.title', 'Inventory Foundation')}</h2>
        <p className="content-subtitle" style={{ marginBottom: '16px' }}>
          {t(
            'inventory.subtitle',
            'Manage items, categories, units of measurement, unit conversions, and costing settings.'
          )}
        </p>
        <div className="accounting-tabs" role="tablist">
          {(['dashboard', 'items', 'categories', 'units', 'settings'] as InventoryTab[]).map((tab) => (
            <button
              key={tab}
              type="button"
              role="tab"
              aria-selected={activeTab === tab}
              className={`tab-btn ${activeTab === tab ? 'active' : ''}`}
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
        <div className="message error" role="alert">
          {error}
        </div>
      )}
      {message && (
        <div className="message success" role="status">
          {message}
        </div>
      )}
      {loading && <p className="loading-text">{t('loading', 'Loading…')}</p>}

      {activeTab === 'dashboard' && (
        <div className="content-card">
          <h3>{t('inventory.dashboard.heading', 'Inventory Overview')}</h3>
          <div className="message" role="note" style={{ marginBottom: '16px' }}>
            {t(
              'inventory.dashboard.phaseNotice',
              'Stock quantities, warehouse balances, and inventory valuation metrics are not yet available in this phase and will be enabled in upcoming Stage 8 phases.'
            )}
          </div>
          <div className="form-row">
            <div className="content-card" style={{ flex: 1 }}>
              <strong>{t('inventory.dashboard.totalItems', 'Configured Items')}</strong>
              <p style={{ fontSize: '24px', margin: '8px 0 0', color: '#FF6600' }}>{itemsPage.totalElements}</p>
            </div>
            <div className="content-card" style={{ flex: 1 }}>
              <strong>{t('inventory.dashboard.totalCategories', 'Categories')}</strong>
              <p style={{ fontSize: '24px', margin: '8px 0 0', color: '#FF6600' }}>{categories.length}</p>
            </div>
            <div className="content-card" style={{ flex: 1 }}>
              <strong>{t('inventory.dashboard.totalUnits', 'Units')}</strong>
              <p style={{ fontSize: '24px', margin: '8px 0 0', color: '#FF6600' }}>{units.length}</p>
            </div>
            <div className="content-card" style={{ flex: 1 }}>
              <strong>{t('inventory.dashboard.costingMethod', 'Costing Method')}</strong>
              <p style={{ fontSize: '18px', margin: '8px 0 0', color: '#FF6600' }}>
                {settings?.costingMethod || 'WEIGHTED_AVERAGE'}
              </p>
            </div>
          </div>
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
