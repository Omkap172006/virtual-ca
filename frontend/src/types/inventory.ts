export type InventoryCostingMethod = 'WEIGHTED_AVERAGE' | 'FIFO';
export type InventoryItemType = 'STOCK' | 'NON_STOCK' | 'SERVICE';

export interface InventorySettings {
  organizationId: string;
  costingMethod: InventoryCostingMethod;
  allowNegativeStock: boolean;
  costingMethodLocked: boolean;
  defaultInventoryAccountId?: string | null;
  defaultCogsAccountId?: string | null;
  defaultAdjustmentAccountId?: string | null;
  updatedAt?: string;
  version: number;
}

export interface InventorySettingsRequest {
  costingMethod: InventoryCostingMethod;
  allowNegativeStock: boolean;
  defaultInventoryAccountId?: string | null;
  defaultCogsAccountId?: string | null;
  defaultAdjustmentAccountId?: string | null;
}

export interface InventoryCategory {
  id: string;
  organizationId: string;
  name: string;
  description?: string | null;
  parentCategoryId?: string | null;
  parentCategoryName?: string | null;
  active: boolean;
  createdAt?: string;
  updatedAt?: string;
  version: number;
}

export interface InventoryCategoryRequest {
  name: string;
  description?: string;
  parentCategoryId?: string | null;
}

export interface InventoryUnit {
  id: string;
  organizationId: string;
  code: string;
  name: string;
  description?: string | null;
  active: boolean;
  createdAt?: string;
  updatedAt?: string;
  version: number;
}

export interface InventoryUnitRequest {
  code: string;
  name: string;
  description?: string;
}

export interface InventoryUnitConversion {
  id: string;
  organizationId: string;
  fromUnitId: string;
  fromUnitCode?: string;
  fromUnitName?: string;
  toUnitId: string;
  toUnitCode?: string;
  toUnitName?: string;
  conversionFactor: number;
  createdAt?: string;
  updatedAt?: string;
  version: number;
}

export interface InventoryUnitConversionRequest {
  fromUnitId: string;
  toUnitId: string;
  conversionFactor: number;
}

export interface InventoryItem {
  id: string;
  organizationId: string;
  sku?: string | null;
  name: string;
  description?: string | null;
  itemType: InventoryItemType;
  categoryId?: string | null;
  categoryName?: string | null;
  baseUnitId: string;
  baseUnitCode?: string;
  baseUnitName?: string;
  hsnSacCode?: string | null;
  defaultTaxRateId?: string | null;
  defaultTaxRateName?: string | null;
  purchasePrice: number;
  sellingPrice: number;
  reorderLevel: number;
  inventoryAccountId?: string | null;
  cogsAccountId?: string | null;
  salesAccountId?: string | null;
  purchaseAccountId?: string | null;
  active: boolean;
  createdAt?: string;
  updatedAt?: string;
  version: number;
}

export interface InventoryItemRequest {
  sku?: string;
  name: string;
  description?: string;
  itemType: InventoryItemType;
  categoryId?: string | null;
  baseUnitId: string;
  hsnSacCode?: string;
  defaultTaxRateId?: string | null;
  purchasePrice: number;
  sellingPrice: number;
  reorderLevel: number;
  inventoryAccountId?: string | null;
  cogsAccountId?: string | null;
  salesAccountId?: string | null;
  purchaseAccountId?: string | null;
}

export interface PaginatedInventoryItems {
  content: InventoryItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface InventoryWarehouse {
  id: string;
  organizationId: string;
  code: string;
  name: string;
  address?: string | null;
  description?: string | null;
  default: boolean;
  active: boolean;
  createdAt?: string;
  updatedAt?: string;
  version: number;
}

export interface InventoryWarehouseRequest {
  code: string;
  name: string;
  address?: string;
  description?: string;
  isDefault: boolean;
}

export type InventoryOpeningStockStatus = 'DRAFT' | 'POSTED' | 'REVERSED' | 'CANCELLED';

export interface InventoryOpeningStock {
  id: string;
  organizationId: string;
  referenceNumber: string;
  itemId: string;
  itemSku?: string | null;
  itemName?: string;
  warehouseId: string;
  warehouseCode?: string;
  warehouseName?: string;
  unitId: string;
  unitCode?: string;
  baseUnitCode?: string;
  enteredQuantity: number;
  baseQuantity: number;
  unitCost: number;
  totalValue: number;
  openingDate: string;
  financialYearId?: string | null;
  accountingPeriodId?: string | null;
  equityAccountId: string;
  status: InventoryOpeningStockStatus;
  stockMovementId?: string | null;
  reversalMovementId?: string | null;
  journalEntryId?: string | null;
  reversalJournalEntryId?: string | null;
  notes?: string | null;
  postedAt?: string | null;
  reversedAt?: string | null;
  reversalReason?: string | null;
  version: number;
}

export interface InventoryOpeningStockRequest {
  referenceNumber?: string;
  itemId: string;
  warehouseId: string;
  unitId: string;
  quantity: number;
  unitCost: number;
  openingDate: string;
  equityAccountId: string;
  notes?: string;
}

export interface PaginatedInventoryOpeningStock {
  content: InventoryOpeningStock[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export type InventoryMovementType =
  | 'OPENING_STOCK'
  | 'PURCHASE_RECEIPT'
  | 'SALES_ISSUE'
  | 'PURCHASE_RETURN'
  | 'SALES_RETURN'
  | 'WAREHOUSE_TRANSFER'
  | 'STOCK_ADJUSTMENT'
  | 'REVERSAL';

export type InventoryMovementStatus = 'DRAFT' | 'POSTED' | 'REVERSED';

export interface StockBalance {
  id: string;
  organizationId: string;
  itemId: string;
  itemSku?: string | null;
  itemName?: string;
  baseUnitCode?: string;
  warehouseId: string;
  warehouseCode?: string;
  warehouseName?: string;
  quantityOnHand: number;
  totalValue: number;
  averageUnitCost: number;
  updatedAt?: string;
  version: number;
}

export interface PaginatedStockBalances {
  content: StockBalance[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface StockMovementLine {
  id: string;
  lineNumber: number;
  itemId: string;
  itemSku?: string | null;
  itemName?: string;
  baseUnitCode?: string;
  warehouseId: string;
  warehouseCode?: string;
  warehouseName?: string;
  direction: 'IN' | 'OUT';
  quantity: number;
  unitCost: number;
  totalValue: number;
  sourceLineId?: string | null;
}

export interface StockMovement {
  id: string;
  organizationId: string;
  movementNumber: string;
  movementType: InventoryMovementType;
  sourceType: string;
  sourceId?: string | null;
  movementDate: string;
  status: InventoryMovementStatus;
  reversalOfMovementId?: string | null;
  reversedByMovementId?: string | null;
  journalEntryId?: string | null;
  notes?: string | null;
  postedAt?: string | null;
  reversedAt?: string | null;
  createdAt?: string;
  version: number;
  lines?: StockMovementLine[];
}

export interface PaginatedStockMovements {
  content: StockMovement[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface InventoryAlertItem {
  alertType: string;
  itemId?: string | null;
  itemSku?: string | null;
  itemName?: string | null;
  warehouseId?: string | null;
  warehouseCode?: string | null;
  warehouseName?: string | null;
  quantityOnHand?: number | null;
  reorderLevel?: number | null;
  orgWideQuantityOnHand?: number | null;
  message: string;
}

export interface InventoryAlertsResponse {
  warehouseScoped: boolean;
  lowStockAlerts: InventoryAlertItem[];
  outOfStockAlerts: InventoryAlertItem[];
  negativeStockAlerts: InventoryAlertItem[];
  configurationWarnings: InventoryAlertItem[];
}

export interface AccountBalanceBreakdown {
  accountId: string;
  accountCode?: string | null;
  accountName?: string | null;
  glBalance: number;
}

export interface InventoryGlReconciliation {
  subledgerValuation: number;
  glInventoryAssetBalance: number;
  variance: number;
  status: 'MATCHED' | 'DISCREPANCY' | string;
  accountBreakdowns: AccountBalanceBreakdown[];
}

export interface WarehouseStockSummary {
  warehouseId: string;
  warehouseCode?: string | null;
  warehouseName?: string | null;
  itemCount: number;
  totalQuantity: number;
  totalValuation: number;
}

export interface InventoryDashboardResponse {
  totalStockQuantity: number;
  totalInventoryValuation: number;
  activeStockItemCount: number;
  lowStockCount: number;
  outOfStockCount: number;
  negativeStockCount: number;
  costingMethod: InventoryCostingMethod | string;
  warehouseSummaries: WarehouseStockSummary[];
  recentMovements: StockMovement[];
  alerts: InventoryAlertsResponse;
  glReconciliation: InventoryGlReconciliation;
}

export interface StockSummaryRow {
  itemId: string;
  itemSku?: string | null;
  itemName: string;
  itemType: InventoryItemType | string;
  categoryId?: string | null;
  categoryName?: string | null;
  baseUnitCode?: string | null;
  warehouseId?: string | null;
  warehouseCode?: string | null;
  warehouseName?: string | null;
  quantityOnHand: number;
  averageUnitCost: number;
  stockValuation: number;
  reorderLevel: number;
  stockStatus: 'OK' | 'LOW' | 'OUT' | 'NEGATIVE' | string;
}

export interface PaginatedStockSummary {
  content: StockSummaryRow[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface StockLedgerEntry {
  movementId: string;
  movementLineId: string;
  movementDate: string;
  movementNumber: string;
  movementType: string;
  status: string;
  warehouseId: string;
  warehouseCode?: string | null;
  inwardQuantity: number;
  outwardQuantity: number;
  unitCost: number;
  movementValue: number;
  runningQuantity: number;
  runningValue: number;
  notes?: string | null;
}

export interface PaginatedStockLedgerEntries {
  content: StockLedgerEntry[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface StockLedgerResponse {
  itemId: string;
  itemSku?: string | null;
  itemName: string;
  baseUnitCode?: string | null;
  warehouseId?: string | null;
  openingQuantity: number;
  openingValue: number;
  entries: PaginatedStockLedgerEntries;
}

export interface FifoLayerDetail {
  layerId: string;
  receivedDate: string;
  originalQuantity: number;
  remainingQuantity: number;
  unitCost: number;
  remainingValue: number;
}

export interface StockValuationRow {
  itemId: string;
  itemSku?: string | null;
  itemName: string;
  warehouseId: string;
  warehouseCode?: string | null;
  warehouseName?: string | null;
  baseUnitCode?: string | null;
  quantityOnHand: number;
  averageUnitCost: number;
  balanceTotalValue: number;
  fifoLayerTotalValue?: number | null;
  layerDiscrepancy?: number | null;
  layers: FifoLayerDetail[];
}

export interface PaginatedStockValuationRows {
  content: StockValuationRow[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface StockValuationResponse {
  reportNotice: string;
  costingMethod: InventoryCostingMethod | string;
  totalValuation: number;
  glReconciliation: InventoryGlReconciliation;
  items: PaginatedStockValuationRows;
}

export interface PurchaseSalesItemSummary {
  itemId: string;
  itemSku?: string | null;
  itemName: string;
  baseUnitCode?: string | null;
  purchaseReceiptQty: number;
  purchaseReceiptValue: number;
  purchaseReturnQty: number;
  purchaseReturnValue: number;
  salesIssueQty: number;
  salesIssueValue: number;
  salesReturnQty: number;
  salesReturnValue: number;
  adjustmentNetQty: number;
  adjustmentNetValue: number;
  transferInQty: number;
  transferOutQty: number;
  netQuantityMovement: number;
  netValueMovement: number;
  valuationBasisNote: string;
}

export interface PaginatedPurchaseSalesSummary {
  content: PurchaseSalesItemSummary[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}
