import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useApi } from '../../hooks/useApi';
import { ChartOfAccount } from '../../types/accounting';
import {
  InventoryItem,
  InventoryUnit,
  InventoryWarehouse,
  PaginatedStockBalances,
  PaginatedStockMovements,
  StockMovement,
} from '../../types/inventory';

interface Props {
  mode: 'balances' | 'movements';
  organizationId: string;
  canManage: boolean;
  items: InventoryItem[];
  warehouses: InventoryWarehouse[];
  units: InventoryUnit[];
  accounts: ChartOfAccount[];
  onDataChanged?: () => void;
}

type MovementFormKind = 'none' | 'receipt' | 'issue' | 'transfer' | 'adjustment';

export const StockMovementsAndBalancesView: React.FC<Props> = ({
  mode,
  organizationId,
  canManage,
  items,
  warehouses,
  units,
  accounts,
  onDataChanged,
}) => {
  const { t } = useTranslation();
  const { request } = useApi();

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);

  // Balances state
  const [balWarehouseId, setBalWarehouseId] = useState('');
  const [balItemId, setBalItemId] = useState('');
  const [balPage, setBalPage] = useState(0);
  const [balances, setBalances] = useState<PaginatedStockBalances>({
    content: [],
    page: 0,
    size: 20,
    totalElements: 0,
    totalPages: 0,
    last: true,
  });

  // Movements state
  const [movType, setMovType] = useState('');
  const [movStatus, setMovStatus] = useState('');
  const [movWhId, setMovWhId] = useState('');
  const [movItemId, setMovItemId] = useState('');
  const [movFromDate, setMovFromDate] = useState('');
  const [movToDate, setMovToDate] = useState('');
  const [movPage, setMovPage] = useState(0);
  const [movements, setMovements] = useState<PaginatedStockMovements>({
    content: [],
    page: 0,
    size: 20,
    totalElements: 0,
    totalPages: 0,
    last: true,
  });
  const [selectedMovement, setSelectedMovement] = useState<StockMovement | null>(null);

  // Form state
  const [formKind, setFormKind] = useState<MovementFormKind>('none');
  const [formDate, setFormDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [formNotes, setFormNotes] = useState('');
  const [formAutoPost, setFormAutoPost] = useState(false);
  const [formItemId, setFormItemId] = useState('');
  const [formWhId, setFormWhId] = useState('');
  const [formTargetWhId, setFormTargetWhId] = useState('');
  const [formUnitId, setFormUnitId] = useState('');
  const [formQty, setFormQty] = useState('1');
  const [formUnitCost, setFormUnitCost] = useState('0');
  const [formPostAccounting, setFormPostAccounting] = useState(false);
  const [formAdjDir, setFormAdjDir] = useState<'GAIN' | 'LOSS'>('GAIN');
  const [formAdjAccountId, setFormAdjAccountId] = useState('');

  const stockItems = items.filter((i) => i.itemType === 'STOCK' && i.active);
  const activeWarehouses = warehouses.filter((w) => w.active);
  const activeUnits = units.filter((u) => u.active);
  const adjustmentAccounts = accounts.filter(
    (a) => a.isActive && (a.accountType === 'EXPENSE' || a.accountType === 'REVENUE')
  );

  const loadBalances = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({
        organizationId,
        page: String(balPage),
        size: '20',
      });
      if (balWarehouseId) params.set('warehouseId', balWarehouseId);
      if (balItemId) params.set('itemId', balItemId);
      const res = await request('GET', `/api/inventory/balances?${params.toString()}`);
      if (res && Array.isArray(res.content)) {
        setBalances(res);
      }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load stock balances');
    } finally {
      setLoading(false);
    }
  }, [organizationId, balPage, balWarehouseId, balItemId, request]);

  const loadMovements = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({
        organizationId,
        page: String(movPage),
        size: '20',
      });
      if (movType) params.set('movementType', movType);
      if (movStatus) params.set('status', movStatus);
      if (movWhId) params.set('warehouseId', movWhId);
      if (movItemId) params.set('itemId', movItemId);
      if (movFromDate) params.set('fromDate', movFromDate);
      if (movToDate) params.set('toDate', movToDate);
      const res = await request('GET', `/api/inventory/movements?${params.toString()}`);
      if (res && Array.isArray(res.content)) {
        setMovements(res);
      }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load stock movements');
    } finally {
      setLoading(false);
    }
  }, [organizationId, movPage, movType, movStatus, movWhId, movItemId, movFromDate, movToDate, request]);

  useEffect(() => {
    if (mode === 'balances') {
      loadBalances();
    } else {
      loadMovements();
    }
  }, [mode, loadBalances, loadMovements]);

  const handleViewDetail = async (id: string) => {
    setError(null);
    try {
      const detail = await request('GET', `/api/inventory/movements/${id}?organizationId=${organizationId}`);
      setSelectedMovement(detail);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load movement details');
    }
  };

  const handleSubmitMovement = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setMessage(null);

    if (formKind === 'transfer' && formWhId === formTargetWhId) {
      setError(t('inventory.movements.sameWarehouseError', 'Source and destination warehouses must be different.'));
      return;
    }
    if (formKind === 'adjustment' && !formNotes.trim()) {
      setError(t('inventory.movements.reasonRequiredError', 'Adjustment reason is required in notes.'));
      return;
    }
    if (formAutoPost && !window.confirm(t('inventory.movements.confirmPost', 'Confirm posting this stock movement?'))) {
      return;
    }

    try {
      const qty = Number(formQty);
      if (formKind === 'receipt') {
        await request('POST', `/api/inventory/movements/receipt?organizationId=${organizationId}`, {
          movementDate: formDate,
          notes: formNotes.trim() || undefined,
          autoPost: formAutoPost,
          lines: [
            {
              itemId: formItemId,
              warehouseId: formWhId,
              unitId: formUnitId,
              quantity: qty,
              unitCost: Number(formUnitCost || 0),
            },
          ],
        });
      } else if (formKind === 'issue') {
        await request('POST', `/api/inventory/movements/issue?organizationId=${organizationId}`, {
          movementDate: formDate,
          postAccounting: formPostAccounting,
          notes: formNotes.trim() || undefined,
          autoPost: formAutoPost,
          lines: [{ itemId: formItemId, warehouseId: formWhId, unitId: formUnitId, quantity: qty }],
        });
      } else if (formKind === 'transfer') {
        await request('POST', `/api/inventory/movements/transfer?organizationId=${organizationId}`, {
          sourceWarehouseId: formWhId,
          targetWarehouseId: formTargetWhId,
          movementDate: formDate,
          notes: formNotes.trim() || undefined,
          autoPost: formAutoPost,
          lines: [{ itemId: formItemId, unitId: formUnitId, quantity: qty }],
        });
      } else if (formKind === 'adjustment') {
        await request('POST', `/api/inventory/movements/adjustment?organizationId=${organizationId}`, {
          adjustmentType: formAdjDir,
          itemId: formItemId,
          warehouseId: formWhId,
          unitId: formUnitId,
          quantity: qty,
          unitCost: formAdjDir === 'GAIN' ? Number(formUnitCost || 0) : undefined,
          adjustmentAccountId: formAdjAccountId,
          movementDate: formDate,
          notes: formNotes.trim(),
          autoPost: formAutoPost,
        });
      }
      setMessage(t('inventory.movements.saved', 'Stock movement saved.'));
      setFormKind('none');
      setFormNotes('');
      await loadMovements();
      onDataChanged?.();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save stock movement');
    }
  };

  const handlePostMovement = async (id: string) => {
    if (!window.confirm(t('inventory.movements.confirmPost', 'Confirm posting this stock movement?'))) return;
    setError(null);
    setMessage(null);
    try {
      const updated = await request('POST', `/api/inventory/movements/${id}/post?organizationId=${organizationId}`);
      setMessage(t('inventory.movements.posted', 'Stock movement posted.'));
      if (selectedMovement?.id === id) setSelectedMovement(updated);
      await loadMovements();
      onDataChanged?.();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to post stock movement');
    }
  };

  const handleReverseMovement = async (id: string) => {
    if (!window.confirm(t('inventory.movements.confirmReverse', 'Confirm reversing this posted stock movement?'))) return;
    setError(null);
    setMessage(null);
    try {
      const rev = await request('POST', `/api/inventory/movements/${id}/reverse?organizationId=${organizationId}`, {
        reason: 'Controlled reversal from Inventory UI',
      });
      setMessage(t('inventory.movements.reversed', 'Stock movement reversed.'));
      if (selectedMovement?.id === id) setSelectedMovement(rev);
      await loadMovements();
      onDataChanged?.();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to reverse stock movement');
    }
  };

  if (mode === 'balances') {
    return (
      <div className="content-card">
        <h3>{t('inventory.balances.heading', 'Stock Balances')}</h3>
        {error && <div className="message error" role="alert">{error}</div>}
        <div className="form-row" style={{ marginBottom: '16px' }}>
          <div className="form-group">
            <select
              value={balWarehouseId}
              onChange={(e) => { setBalWarehouseId(e.target.value); setBalPage(0); }}
              aria-label={t('inventory.openingStock.warehouse', 'Warehouse')}
            >
              <option value="">{t('inventory.openingStock.allWarehouses', 'All Warehouses')}</option>
              {warehouses.map((w) => (
                <option key={w.id} value={w.id}>{w.code} - {w.name}</option>
              ))}
            </select>
          </div>
          <div className="form-group">
            <select
              value={balItemId}
              onChange={(e) => { setBalItemId(e.target.value); setBalPage(0); }}
              aria-label={t('inventory.openingStock.item', 'Stock Item')}
            >
              <option value="">{t('inventory.balances.allItems', 'All Items')}</option>
              {items.filter((i) => i.itemType === 'STOCK').map((i) => (
                <option key={i.id} value={i.id}>{i.sku ? `${i.sku} - ` : ''}{i.name}</option>
              ))}
            </select>
          </div>
        </div>
        {loading && <p className="loading-text">{t('loading', 'Loading…')}</p>}
        {balances.content.length === 0 ? (
          <p className="empty-state">{t('inventory.balances.empty', 'No stock balances found.')}</p>
        ) : (
          <>
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('inventory.items.sku', 'SKU')}</th>
                  <th>{t('inventory.items.name', 'Item')}</th>
                  <th>{t('inventory.openingStock.warehouse', 'Warehouse')}</th>
                  <th>{t('inventory.balances.qtyOnHand', 'Qty on Hand')}</th>
                  <th>{t('inventory.balances.avgCost', 'Avg Unit Cost')}</th>
                  <th>{t('inventory.openingStock.calculatedTotal', 'Total Value')}</th>
                </tr>
              </thead>
              <tbody>
                {balances.content.map((b) => (
                  <tr key={b.id}>
                    <td>{b.itemSku || '—'}</td>
                    <td>{b.itemName || b.itemId}</td>
                    <td>{b.warehouseCode ? `${b.warehouseCode} - ${b.warehouseName}` : b.warehouseId}</td>
                    <td>{b.quantityOnHand} {b.baseUnitCode || ''}</td>
                    <td>{Number(b.averageUnitCost).toFixed(2)}</td>
                    <td>{Number(b.totalValue).toFixed(2)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            <div className="form-actions" style={{ marginTop: '12px' }}>
              <button type="button" className="btn-secondary" disabled={balPage <= 0} onClick={() => setBalPage((p) => p - 1)}>
                {t('inventory.prev', 'Previous')}
              </button>
              <button type="button" className="btn-secondary" disabled={balances.last} onClick={() => setBalPage((p) => p + 1)}>
                {t('inventory.next', 'Next')}
              </button>
            </div>
          </>
        )}
      </div>
    );
  }

  return (
    <div className="content-card">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '8px', marginBottom: '16px' }}>
        <h3 style={{ margin: 0 }}>{t('inventory.movements.heading', 'Stock Movements & Ledger')}</h3>
        {canManage && (
          <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
            <button type="button" className="btn-primary" onClick={() => setFormKind('receipt')}>
              {t('inventory.movements.newReceipt', '+ Stock Receipt')}
            </button>
            <button type="button" className="btn-primary" onClick={() => setFormKind('issue')}>
              {t('inventory.movements.newIssue', '+ Stock Issue')}
            </button>
            <button type="button" className="btn-primary" onClick={() => setFormKind('transfer')}>
              {t('inventory.movements.newTransfer', '+ Warehouse Transfer')}
            </button>
            <button type="button" className="btn-primary" onClick={() => setFormKind('adjustment')}>
              {t('inventory.movements.newAdjustment', '+ Stock Adjustment')}
            </button>
          </div>
        )}
      </div>

      {error && <div className="message error" role="alert">{error}</div>}
      {message && <div className="message success" role="status">{message}</div>}

      {formKind !== 'none' && canManage && (
        <form onSubmit={handleSubmitMovement} className="org-form" style={{ marginBottom: '20px' }}>
          <h4>{t(`inventory.movements.formTitle.${formKind}`, `Create ${formKind}`)}</h4>
          <div className="form-row">
            <div className="form-group">
              <label htmlFor="mov-item">{t('inventory.openingStock.item', 'Stock Item')}</label>
              <select
                id="mov-item"
                required
                value={formItemId}
                onChange={(e) => {
                  const id = e.target.value;
                  setFormItemId(id);
                  const found = stockItems.find((i) => i.id === id);
                  if (found) setFormUnitId(found.baseUnitId);
                }}
              >
                <option value="">{t('inventory.openingStock.selectItem', 'Select STOCK item')}</option>
                {stockItems.map((i) => (
                  <option key={i.id} value={i.id}>{i.sku ? `${i.sku} - ` : ''}{i.name}</option>
                ))}
              </select>
            </div>
            <div className="form-group">
              <label htmlFor="mov-wh">
                {formKind === 'transfer'
                  ? t('inventory.movements.sourceWarehouse', 'Source Warehouse')
                  : t('inventory.openingStock.warehouse', 'Warehouse')}
              </label>
              <select id="mov-wh" required value={formWhId} onChange={(e) => setFormWhId(e.target.value)}>
                <option value="">{t('inventory.openingStock.selectWarehouse', 'Select warehouse')}</option>
                {activeWarehouses.map((w) => (
                  <option key={w.id} value={w.id}>{w.code} - {w.name}</option>
                ))}
              </select>
            </div>
            {formKind === 'transfer' && (
              <div className="form-group">
                <label htmlFor="mov-target-wh">{t('inventory.movements.targetWarehouse', 'Target Warehouse')}</label>
                <select id="mov-target-wh" required value={formTargetWhId} onChange={(e) => setFormTargetWhId(e.target.value)}>
                  <option value="">{t('inventory.openingStock.selectWarehouse', 'Select warehouse')}</option>
                  {activeWarehouses.map((w) => (
                    <option key={w.id} value={w.id}>{w.code} - {w.name}</option>
                  ))}
                </select>
              </div>
            )}
            <div className="form-group">
              <label htmlFor="mov-unit">{t('inventory.openingStock.unit', 'Unit')}</label>
              <select id="mov-unit" required value={formUnitId} onChange={(e) => setFormUnitId(e.target.value)}>
                <option value="">{t('inventory.select', 'Select unit')}</option>
                {activeUnits.map((u) => (
                  <option key={u.id} value={u.id}>{u.code} - {u.name}</option>
                ))}
              </select>
            </div>
          </div>

          <div className="form-row">
            <div className="form-group">
              <label htmlFor="mov-qty">{t('inventory.openingStock.quantity', 'Quantity')}</label>
              <input id="mov-qty" type="number" step="0.0001" min="0.0001" required value={formQty} onChange={(e) => setFormQty(e.target.value)} />
            </div>
            {formKind === 'adjustment' && (
              <div className="form-group">
                <label htmlFor="mov-adj-dir">{t('inventory.movements.adjustmentType', 'Adjustment Type')}</label>
                <select id="mov-adj-dir" value={formAdjDir} onChange={(e) => setFormAdjDir(e.target.value as 'GAIN' | 'LOSS')}>
                  <option value="GAIN">GAIN</option>
                  <option value="LOSS">LOSS</option>
                </select>
              </div>
            )}
            {(formKind === 'receipt' || (formKind === 'adjustment' && formAdjDir === 'GAIN')) && (
              <div className="form-group">
                <label htmlFor="mov-cost">{t('inventory.openingStock.unitCost', 'Unit Cost (Base Unit)')}</label>
                <input id="mov-cost" type="number" step="0.0001" min="0" required value={formUnitCost} onChange={(e) => setFormUnitCost(e.target.value)} />
              </div>
            )}
            {formKind === 'adjustment' && (
              <div className="form-group">
                <label htmlFor="mov-adj-acc">{t('inventory.movements.adjustmentAccount', 'Adjustment Account')}</label>
                <select id="mov-adj-acc" required value={formAdjAccountId} onChange={(e) => setFormAdjAccountId(e.target.value)}>
                  <option value="">{t('inventory.none', 'Select account')}</option>
                  {adjustmentAccounts.map((a) => (
                    <option key={a.id} value={a.id}>{a.accountCode} - {a.accountName}</option>
                  ))}
                </select>
              </div>
            )}
            <div className="form-group">
              <label htmlFor="mov-date">{t('inventory.movements.date', 'Movement Date')}</label>
              <input id="mov-date" type="date" required value={formDate} onChange={(e) => setFormDate(e.target.value)} />
            </div>
          </div>

          <div className="form-row">
            <div className="form-group" style={{ flex: 2 }}>
              <label htmlFor="mov-notes">{t('inventory.openingStock.notes', 'Notes / Reason')}</label>
              <input id="mov-notes" required={formKind === 'adjustment'} value={formNotes} onChange={(e) => setFormNotes(e.target.value)} />
            </div>
            {formKind === 'issue' && (
              <div className="form-group" style={{ display: 'flex', alignItems: 'center' }}>
                <label htmlFor="mov-post-acct">
                  <input id="mov-post-acct" type="checkbox" checked={formPostAccounting} onChange={(e) => setFormPostAccounting(e.target.checked)} style={{ marginRight: '8px' }} />
                  {t('inventory.movements.postCogs', 'Post COGS Journal')}
                </label>
              </div>
            )}
            <div className="form-group" style={{ display: 'flex', alignItems: 'center' }}>
              <label htmlFor="mov-autopost">
                <input id="mov-autopost" type="checkbox" checked={formAutoPost} onChange={(e) => setFormAutoPost(e.target.checked)} style={{ marginRight: '8px' }} />
                {t('inventory.movements.autoPost', 'Post Immediately')}
              </label>
            </div>
          </div>

          <div className="form-actions">
            <button type="submit" className="btn-primary">{t('inventory.save', 'Save')}</button>
            <button type="button" className="btn-secondary" onClick={() => setFormKind('none')}>{t('inventory.cancel', 'Cancel')}</button>
          </div>
        </form>
      )}

      <div className="form-row" style={{ marginBottom: '16px' }}>
        <div className="form-group">
          <select value={movType} onChange={(e) => { setMovType(e.target.value); setMovPage(0); }} aria-label={t('inventory.movements.type', 'Movement Type')}>
            <option value="">{t('inventory.items.allTypes', 'All Types')}</option>
            <option value="OPENING_STOCK">OPENING_STOCK</option>
            <option value="PURCHASE_RECEIPT">PURCHASE_RECEIPT</option>
            <option value="SALES_ISSUE">SALES_ISSUE</option>
            <option value="WAREHOUSE_TRANSFER">WAREHOUSE_TRANSFER</option>
            <option value="STOCK_ADJUSTMENT">STOCK_ADJUSTMENT</option>
            <option value="REVERSAL">REVERSAL</option>
          </select>
        </div>
        <div className="form-group">
          <select value={movStatus} onChange={(e) => { setMovStatus(e.target.value); setMovPage(0); }} aria-label={t('inventory.status', 'Status')}>
            <option value="">{t('inventory.openingStock.allStatuses', 'All Statuses')}</option>
            <option value="DRAFT">DRAFT</option>
            <option value="POSTED">POSTED</option>
            <option value="REVERSED">REVERSED</option>
          </select>
        </div>
        <div className="form-group">
          <select value={movWhId} onChange={(e) => { setMovWhId(e.target.value); setMovPage(0); }} aria-label={t('inventory.openingStock.warehouse', 'Warehouse')}>
            <option value="">{t('inventory.openingStock.allWarehouses', 'All Warehouses')}</option>
            {warehouses.map((w) => (
              <option key={w.id} value={w.id}>{w.code} - {w.name}</option>
            ))}
          </select>
        </div>
        <div className="form-group">
          <select value={movItemId} onChange={(e) => { setMovItemId(e.target.value); setMovPage(0); }} aria-label={t('inventory.openingStock.item', 'Stock Item')}>
            <option value="">{t('inventory.balances.allItems', 'All Items')}</option>
            {items.filter((i) => i.itemType === 'STOCK').map((i) => (
              <option key={i.id} value={i.id}>{i.name}</option>
            ))}
          </select>
        </div>
        <div className="form-group">
          <input type="date" value={movFromDate} onChange={(e) => { setMovFromDate(e.target.value); setMovPage(0); }} aria-label="From Date" />
        </div>
        <div className="form-group">
          <input type="date" value={movToDate} onChange={(e) => { setMovToDate(e.target.value); setMovPage(0); }} aria-label="To Date" />
        </div>
      </div>

      {loading && <p className="loading-text">{t('loading', 'Loading…')}</p>}
      {movements.content.length === 0 ? (
        <p className="empty-state">{t('inventory.movements.empty', 'No stock movements found.')}</p>
      ) : (
        <>
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('inventory.movements.number', 'Movement #')}</th>
                <th>{t('inventory.movements.type', 'Type')}</th>
                <th>{t('inventory.movements.date', 'Date')}</th>
                <th>{t('inventory.status', 'Status')}</th>
                <th>{t('inventory.openingStock.notes', 'Notes')}</th>
                <th>{t('inventory.actions', 'Actions')}</th>
              </tr>
            </thead>
            <tbody>
              {movements.content.map((m) => (
                <tr key={m.id}>
                  <td>{m.movementNumber}</td>
                  <td>{m.movementType}</td>
                  <td>{m.movementDate}</td>
                  <td>
                    <span className="badge">{m.status}</span>
                  </td>
                  <td>{m.notes || '—'}</td>
                  <td>
                    <button type="button" className="btn-secondary" onClick={() => handleViewDetail(m.id)}>
                      {t('inventory.movements.detailsBtn', 'Details')}
                    </button>{' '}
                    {canManage && m.status === 'DRAFT' && (
                      <button type="button" className="btn-primary" onClick={() => handlePostMovement(m.id)}>
                        {t('inventory.openingStock.postBtn', 'Post')}
                      </button>
                    )}{' '}
                    {canManage && m.status === 'POSTED' && m.movementType !== 'OPENING_STOCK' && m.movementType !== 'REVERSAL' && (
                      <button type="button" className="btn-secondary" onClick={() => handleReverseMovement(m.id)}>
                        {t('inventory.openingStock.reverseBtn', 'Reverse')}
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <div className="form-actions" style={{ marginTop: '12px' }}>
            <button type="button" className="btn-secondary" disabled={movPage <= 0} onClick={() => setMovPage((p) => p - 1)}>
              {t('inventory.prev', 'Previous')}
            </button>
            <button type="button" className="btn-secondary" disabled={movements.last} onClick={() => setMovPage((p) => p + 1)}>
              {t('inventory.next', 'Next')}
            </button>
          </div>
        </>
      )}

      {selectedMovement && (
        <div className="content-card" style={{ marginTop: '20px' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <h4>
              {t('inventory.movements.detailHeading', 'Movement Details')}: {selectedMovement.movementNumber} ({selectedMovement.status})
            </h4>
            <button type="button" className="btn-secondary" onClick={() => setSelectedMovement(null)}>
              {t('inventory.cancel', 'Close')}
            </button>
          </div>
          <p>
            <strong>{t('inventory.movements.type', 'Type')}:</strong> {selectedMovement.movementType} |{' '}
            <strong>{t('inventory.movements.date', 'Date')}:</strong> {selectedMovement.movementDate}
            {selectedMovement.journalEntryId ? ` | Journal: ${selectedMovement.journalEntryId}` : ''}
          </p>
          {selectedMovement.lines && selectedMovement.lines.length > 0 && (
            <table className="data-table">
              <thead>
                <tr>
                  <th>#</th>
                  <th>{t('inventory.openingStock.item', 'Item')}</th>
                  <th>{t('inventory.openingStock.warehouse', 'Warehouse')}</th>
                  <th>{t('inventory.movements.direction', 'Direction')}</th>
                  <th>{t('inventory.openingStock.quantity', 'Qty (Base)')}</th>
                  <th>{t('inventory.openingStock.unitCost', 'Unit Cost')}</th>
                  <th>{t('inventory.openingStock.calculatedTotal', 'Total Value')}</th>
                </tr>
              </thead>
              <tbody>
                {selectedMovement.lines.map((l) => (
                  <tr key={l.id}>
                    <td>{l.lineNumber}</td>
                    <td>{l.itemName || l.itemId}</td>
                    <td>{l.warehouseCode ? `${l.warehouseCode} - ${l.warehouseName}` : l.warehouseId}</td>
                    <td>{l.direction}</td>
                    <td>{l.quantity} {l.baseUnitCode || ''}</td>
                    <td>{Number(l.unitCost).toFixed(2)}</td>
                    <td>{Number(l.totalValue).toFixed(2)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}
    </div>
  );
};
