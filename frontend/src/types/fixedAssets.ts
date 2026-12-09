export type DepreciationMethod = 'SLM' | 'WDV';

export type FixedAssetStatus =
  | 'DRAFT'
  | 'ACTIVE'
  | 'FULLY_DEPRECIATED'
  | 'DISPOSED'
  | 'WRITTEN_OFF';

export interface FixedAssetCategoryResponse {
  id: string;
  organizationId: string;
  code: string;
  name: string;
  description?: string | null;
  defaultMethod: DepreciationMethod;
  defaultUsefulLifeMonths: number;
  defaultResidualPercent: number;
  assetAccountId: string;
  assetAccountName?: string | null;
  accumDeprAccountId: string;
  accumDeprAccountName?: string | null;
  deprExpenseAccountId: string;
  deprExpenseAccountName?: string | null;
  disposalGainLossAccountId: string;
  disposalGainLossAccountName?: string | null;
  active: boolean;
  isActive?: boolean;
  version: number;
  createdAt?: string;
  updatedAt?: string;
}

export interface FixedAssetCategoryRequest {
  code: string;
  name: string;
  description?: string;
  defaultMethod: DepreciationMethod;
  defaultUsefulLifeMonths: number;
  defaultResidualPercent: number;
  assetAccountId: string;
  accumDeprAccountId: string;
  deprExpenseAccountId: string;
  disposalGainLossAccountId: string;
  isActive?: boolean;
  version?: number;
}

export interface FixedAssetResponse {
  id: string;
  organizationId: string;
  categoryId: string;
  categoryCode?: string | null;
  categoryName?: string | null;
  assetCode: string;
  name: string;
  description?: string | null;
  serialNumber?: string | null;
  supplierId?: string | null;
  supplierName?: string | null;
  acquisitionDate: string;
  capitalizationDate?: string | null;
  cost: number;
  residualValue: number;
  usefulLifeMonths: number;
  depreciationMethod: DepreciationMethod;
  wdvAnnualRate?: number | null;
  accumulatedDepreciation: number;
  netBookValue: number;
  status: FixedAssetStatus;
  capitalizationJournalEntryId?: string | null;
  version: number;
  createdAt?: string;
  updatedAt?: string;
}

export interface FixedAssetRequest {
  categoryId: string;
  assetCode: string;
  name: string;
  description?: string;
  serialNumber?: string;
  supplierId?: string | null;
  acquisitionDate: string;
  capitalizationDate?: string | null;
  cost: number;
  residualValue?: number | null;
  usefulLifeMonths?: number | null;
  depreciationMethod?: DepreciationMethod | null;
  wdvAnnualRate?: number | null;
  version?: number;
}

export interface PaginatedFixedAssetResponse {
  content: FixedAssetResponse[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}
