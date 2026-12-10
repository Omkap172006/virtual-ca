export type DepreciationMethod = 'SLM' | 'WDV';
export type CapitalizationSource = 'EXISTING_TRANSACTION' | 'DIRECT_ACQUISITION';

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
  capitalizationSource?: CapitalizationSource | null;
  capitalizationVoucherId?: string | null;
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

export interface EligibleTransactionOption {
  id: string;
  number: string;
  date: string;
  amount: number;
  referenceNumber?: string | null;
  description?: string | null;
  journalEntryId: string;
  supplierId?: string | null;
}

export interface FundingAccountOption {
  id: string;
  accountCode: string;
  accountName: string;
  accountType: string;
  accountSubtype?: string | null;
}

export interface FixedAssetCapitalizationOptionsResponse {
  assetId: string;
  assetCode: string;
  assetName: string;
  assetCost: number;
  assetAccountId: string;
  assetAccountCode: string;
  assetAccountName: string;
  eligibleVouchers: EligibleTransactionOption[];
  eligibleJournalEntries: EligibleTransactionOption[];
  fundingAccounts: FundingAccountOption[];
}

export interface FixedAssetCapitalizeRequest {
  sourceType: CapitalizationSource;
  voucherId?: string | null;
  journalEntryId?: string | null;
  fundingAccountId?: string | null;
  capitalizationDate: string;
  capitalizationAmount: number;
  referenceNumber?: string;
  description?: string;
  idempotencyKey?: string;
}

export interface FixedAssetCapitalizationResponse {
  assetId: string;
  assetCode: string;
  assetName: string;
  status: FixedAssetStatus;
  sourceType: CapitalizationSource;
  capitalizationDate: string;
  capitalizationAmount: number;
  assetAccountId: string;
  assetAccountName?: string | null;
  fundingAccountId?: string | null;
  fundingAccountName?: string | null;
  voucherId?: string | null;
  voucherNumber?: string | null;
  journalEntryId: string;
  journalEntryNumber?: string | null;
  idempotencyKey?: string | null;
  capitalizedAt?: string | null;
  idempotentReplay: boolean;
}

export type DepreciationScheduleStatus = 'PLANNED' | 'POSTED' | 'REVERSED' | 'SUPERSEDED';

export interface DepreciationScheduleGenerateRequest {
  endDate: string;
  previewOnly: boolean;
  method?: DepreciationMethod | null;
  usefulLifeMonths?: number | null;
  residualValue?: number | null;
  wdvAnnualRate?: number | null;
}

export interface DepreciationScheduleLineResponse {
  id?: string | null;
  assetId: string;
  scheduleVersion: number;
  periodNumber: number;
  periodYear: number;
  periodMonth: number;
  periodStartDate: string;
  periodEndDate: string;
  openingNbv: number;
  depreciationAmount: number;
  closingAccumulatedDepreciation: number;
  closingNbv: number;
  calculationMethod: DepreciationMethod;
  status: DepreciationScheduleStatus;
  journalEntryId?: string | null;
}

export interface DepreciationScheduleSummaryResponse {
  assetId: string;
  assetCode: string;
  assetName: string;
  assetStatus: FixedAssetStatus;
  method: DepreciationMethod;
  usefulLifeMonths: number;
  wdvAnnualRate?: number | null;
  cost: number;
  residualValue: number;
  capitalizationDate?: string | null;
  activeScheduleVersion: number;
  plannedPeriodCount: number;
  postedPeriodCount: number;
  totalPlannedDepreciation: number;
  totalPostedDepreciation: number;
  remainingNbv: number;
}

export interface DepreciationPostRequest {
  scheduleLineIds: string[];
  postingDate?: string;
  idempotencyKey?: string;
  description?: string;
}

export interface DepreciationPostingPreviewLine {
  scheduleLineId: string;
  assetId: string;
  assetCode: string;
  assetName: string;
  periodNumber: number;
  periodStartDate: string;
  periodEndDate: string;
  depreciationAmount: number;
  debitAccountId: string;
  debitAccountName: string;
  creditAccountId: string;
  creditAccountName: string;
}

export interface DepreciationPostingPreviewResponse {
  postingDate: string;
  accountingPeriodId?: string | null;
  accountingPeriodName?: string | null;
  totalDepreciation: number;
  lines: DepreciationPostingPreviewLine[];
}

export interface DepreciationPostingResponse {
  scheduleLineId: string;
  assetId: string;
  assetCode?: string | null;
  assetName?: string | null;
  scheduleVersion: number;
  periodNumber: number;
  periodStartDate: string;
  periodEndDate: string;
  depreciationAmount: number;
  status: DepreciationScheduleStatus;
  postingDate?: string | null;
  journalEntryId?: string | null;
  journalEntryNumber?: string | null;
  reversalJournalEntryId?: string | null;
  reversalReason?: string | null;
  postedAt?: string | null;
  reversedAt?: string | null;
  idempotentReplay: boolean;
}

export type DisposalType = 'SALE' | 'WRITE_OFF';
export type DisposalStatus = 'POSTED' | 'REVERSED';

export interface FixedAssetDisposalRequest {
  disposalType: DisposalType;
  disposalDate: string;
  proceedsAmount?: number;
  proceedsAccountId?: string | null;
  gainLossAccountId?: string | null;
  reason: string;
  notes?: string;
  idempotencyKey?: string;
}

export interface DisposalJournalLinePreview {
  accountId: string;
  accountName: string;
  debitAmount: number;
  creditAmount: number;
  description: string;
}

export interface FixedAssetDisposalPreviewResponse {
  assetId: string;
  assetCode: string;
  assetName: string;
  disposalType: DisposalType;
  disposalDate: string;
  accountingPeriodId?: string | null;
  accountingPeriodName?: string | null;
  assetCost: number;
  accumulatedDepreciation: number;
  netBookValue: number;
  proceedsAmount: number;
  gainLossAmount: number;
  proceedsAccountId?: string | null;
  proceedsAccountName?: string | null;
  gainLossAccountId: string;
  gainLossAccountName: string;
  journalLines: DisposalJournalLinePreview[];
}

export interface FixedAssetDisposalResponse {
  id: string;
  assetId: string;
  assetCode?: string | null;
  assetName?: string | null;
  disposalType: DisposalType;
  status: DisposalStatus;
  priorAssetStatus: FixedAssetStatus;
  disposalDate: string;
  accountingPeriodId?: string | null;
  assetCost: number;
  accumulatedDepreciation: number;
  netBookValue: number;
  proceedsAmount: number;
  gainLossAmount: number;
  proceedsAccountId?: string | null;
  proceedsAccountName?: string | null;
  gainLossAccountId: string;
  gainLossAccountName?: string | null;
  journalEntryId: string;
  journalEntryNumber?: string | null;
  reversalJournalEntryId?: string | null;
  reason: string;
  notes?: string | null;
  createdAt?: string;
  reversedAt?: string | null;
  reversalReason?: string | null;
  idempotentReplay: boolean;
}

export interface PaginatedDisposalResponse {
  content: FixedAssetDisposalResponse[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface FixedAssetSummaryReportResponse {
  fromDate?: string | null;
  toDate?: string | null;
  totalAssetCost: number;
  totalAccumulatedDepreciation: number;
  totalNetBookValue: number;
  totalCount: number;
  draftCount: number;
  activeCount: number;
  fullyDepreciatedCount: number;
  disposedCount: number;
  writtenOffCount: number;
  periodDepreciationPosted: number;
  periodDisposalProceeds: number;
  periodDisposalGainLoss: number;
}

export interface FixedAssetDepreciationReportItem {
  scheduleLineId: string;
  assetId: string;
  assetCode?: string | null;
  assetName?: string | null;
  categoryName?: string | null;
  scheduleVersion: number;
  periodNumber: number;
  periodStartDate: string;
  periodEndDate: string;
  method: DepreciationMethod;
  scheduledAmount: number;
  postedAmount: number;
  closingAccumulatedDepreciation: number;
  remainingBookValue: number;
  status: DepreciationScheduleStatus;
  journalEntryId?: string | null;
  journalEntryNumber?: string | null;
  postingDate?: string | null;
}

export interface FixedAssetMovementReportItem {
  movementType: string;
  transactionDate: string;
  assetId: string;
  assetCode?: string | null;
  assetName?: string | null;
  amount: number;
  status: string;
  journalEntryId?: string | null;
  journalEntryNumber?: string | null;
  description?: string | null;
}

export interface PaginatedReportResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}
