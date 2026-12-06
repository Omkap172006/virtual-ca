export type GstRegistrationType =
  | 'REGULAR'
  | 'COMPOSITION'
  | 'UNREGISTERED'
  | 'SEZ'
  | 'ISD'
  | 'CASUAL';

export type GstFilingFrequency = 'MONTHLY' | 'QUARTERLY';

export type GstCodeType = 'HSN' | 'SAC';

export interface GstSettings {
  id: string;
  organizationId: string;
  gstin: string;
  legalName: string;
  tradeName?: string | null;
  stateCode: string;
  registrationType: GstRegistrationType;
  effectiveFrom: string;
  filingFrequency: GstFilingFrequency;
  outputCgstAccountId?: string | null;
  outputSgstAccountId?: string | null;
  outputIgstAccountId?: string | null;
  outputCessAccountId?: string | null;
  inputCgstAccountId?: string | null;
  inputSgstAccountId?: string | null;
  inputIgstAccountId?: string | null;
  inputCessAccountId?: string | null;
  active: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface GstSettingsRequest {
  gstin: string;
  legalName: string;
  tradeName?: string;
  stateCode?: string;
  registrationType: GstRegistrationType;
  effectiveFrom: string;
  filingFrequency: GstFilingFrequency;
  outputCgstAccountId?: string | null;
  outputSgstAccountId?: string | null;
  outputIgstAccountId?: string | null;
  outputCessAccountId?: string | null;
  inputCgstAccountId?: string | null;
  inputSgstAccountId?: string | null;
  inputIgstAccountId?: string | null;
  inputCessAccountId?: string | null;
  isActive?: boolean;
}

export interface GstinValidationResponse {
  valid: boolean;
  normalizedGstin?: string | null;
  stateCode?: string | null;
  pan?: string | null;
  message: string;
}

export interface GstTaxRate {
  id: string;
  organizationId: string;
  name: string;
  description?: string | null;
  ratePercent: number;
  cessPercent: number;
  effectiveFrom: string;
  effectiveTo?: string | null;
  active: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface GstTaxRateRequest {
  name: string;
  description?: string;
  ratePercent: number;
  cessPercent: number;
  effectiveFrom: string;
  effectiveTo?: string | null;
  isActive?: boolean;
}

export interface GstHsnSacCode {
  id: string;
  organizationId: string;
  code: string;
  codeType: GstCodeType;
  description: string;
  defaultTaxRateId?: string | null;
  defaultTaxRateName?: string | null;
  active: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface GstHsnSacRequest {
  code: string;
  codeType: GstCodeType;
  description: string;
  defaultTaxRateId?: string | null;
  isActive?: boolean;
}

export type GstDocumentType =
  | 'SALES_INVOICE'
  | 'PURCHASE_BILL'
  | 'SALES_CREDIT_NOTE'
  | 'PURCHASE_CREDIT_NOTE'
  | 'SALES_DEBIT_NOTE'
  | 'PURCHASE_DEBIT_NOTE';

export type GstPartyType = 'CUSTOMER' | 'SUPPLIER';
export type GstSupplyType = 'INTRA_STATE' | 'INTER_STATE';
export type GstDocumentStatus = 'DRAFT' | 'APPROVED' | 'POSTED' | 'CANCELLED' | 'REVERSED';

export interface GstDocumentLineRequest {
  description: string;
  hsnSacCode?: string;
  quantity: number;
  unitPrice: number;
  discountAmount?: number;
  taxRateId?: string | null;
  taxRatePercent?: number;
  cessPercent?: number;
  accountId: string;
  itcEligible?: boolean;
}

export interface GstDocumentRequest {
  documentType: GstDocumentType;
  documentDate: string;
  dueDate?: string | null;
  partyId: string;
  supplierStateCode?: string;
  placeOfSupplyStateCode?: string;
  reverseCharge?: boolean;
  originalDocumentId?: string | null;
  notes?: string;
  lines: GstDocumentLineRequest[];
}

export interface GstDocumentLineResponse {
  id?: string;
  lineNumber: number;
  description: string;
  hsnSacCode?: string | null;
  quantity: number;
  unitPrice: number;
  discountAmount: number;
  taxRateId?: string | null;
  taxRateName?: string | null;
  taxRatePercent: number;
  cessPercent: number;
  taxableValue: number;
  cgstAmount: number;
  sgstAmount: number;
  igstAmount: number;
  cessAmount: number;
  lineTotal: number;
  accountId: string;
  itcEligible: boolean;
}

export interface GstDocumentResponse {
  id: string;
  organizationId: string;
  documentType: GstDocumentType;
  documentNumber: string;
  documentDate: string;
  dueDate?: string | null;
  partyType: GstPartyType;
  partyId: string;
  partyName: string;
  partyGstin?: string | null;
  supplierStateCode: string;
  placeOfSupplyStateCode: string;
  supplyType: GstSupplyType;
  reverseCharge: boolean;
  status: GstDocumentStatus;
  originalDocumentId?: string | null;
  reversalOfDocumentId?: string | null;
  reversedByDocumentId?: string | null;
  financialYearId?: string | null;
  accountingPeriodId?: string | null;
  journalEntryId?: string | null;
  subtotalAmount: number;
  discountTotal: number;
  taxableTotal: number;
  cgstTotal: number;
  sgstTotal: number;
  igstTotal: number;
  cessTotal: number;
  roundOffAmount: number;
  grandTotal: number;
  notes?: string | null;
  postedAt?: string | null;
  createdAt?: string;
  updatedAt?: string;
  lines: GstDocumentLineResponse[];
}

export interface GstCalculationResponse {
  supplierStateCode: string;
  placeOfSupplyStateCode: string;
  supplyType: GstSupplyType;
  subtotalAmount: number;
  discountTotal: number;
  taxableTotal: number;
  cgstTotal: number;
  sgstTotal: number;
  igstTotal: number;
  cessTotal: number;
  roundOffAmount: number;
  grandTotal: number;
  lines: GstDocumentLineResponse[];
}

export interface PaginatedGstDocuments {
  content: GstDocumentResponse[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface GstOriginalDocumentOption {
  id: string;
  documentNumber: string;
  documentType: GstDocumentType;
  partyId: string;
  partyName: string;
  documentDate: string;
  grandTotal: number;
}

export interface PaginatedGstOriginalDocuments {
  content: GstOriginalDocumentOption[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export type GstReturnPeriodStatus = 'OPEN' | 'REVIEWED' | 'FINALIZED' | 'FILED';
export type GstReturnSubmissionStatus = 'DRAFT' | 'FINALIZED' | 'FILED' | 'SUPERSEDED';

export interface GstReturnPeriod {
  id: string;
  organizationId: string;
  financialYearId?: string | null;
  periodCode: string;
  filingFrequency: GstFilingFrequency;
  startDate: string;
  endDate: string;
  dueDate?: string | null;
  status: GstReturnPeriodStatus;
  lockedAt?: string | null;
  gstr1Status?: GstReturnSubmissionStatus | null;
  gstr3bStatus?: GstReturnSubmissionStatus | null;
}

export type GstItcEntryType =
  | 'ELIGIBLE_PURCHASE'
  | 'RCM_ITC'
  | 'PURCHASE_CREDIT_NOTE'
  | 'REVERSAL_RULE_37'
  | 'REVERSAL_RULE_42_43'
  | 'REVERSAL_SEC_17_5'
  | 'RECLAIM'
  | 'MANUAL_ADJUSTMENT';

export type GstItcStatutoryStatus =
  | 'PENDING_REVIEW'
  | 'ELIGIBLE'
  | 'INELIGIBLE'
  | 'REVERSED'
  | 'RECLAIMED';

export type Gstr2bMatchStatus = 'UNMATCHED' | 'MATCHED' | 'MISMATCH' | 'MANUAL_OVERRIDE';

export interface GstItcEntry {
  id: string;
  returnPeriodId: string;
  sourceDocumentId: string;
  sourceDocumentLineId: string;
  sourceDocumentNumber?: string | null;
  sourceDocumentDate?: string | null;
  supplierName?: string | null;
  supplierGstin?: string | null;
  taxableValue: number;
  entryType: GstItcEntryType;
  accountingItcEligible: boolean;
  statutoryStatus: GstItcStatutoryStatus;
  gstr2bMatchStatus: Gstr2bMatchStatus;
  reverseCharge: boolean;
  cgstAmount: number;
  sgstAmount: number;
  igstAmount: number;
  cessAmount: number;
  reversedCgstAmount: number;
  reversedSgstAmount: number;
  reversedIgstAmount: number;
  reversedCessAmount: number;
  reclaimedCgstAmount: number;
  reclaimedSgstAmount: number;
  reclaimedIgstAmount: number;
  reclaimedCessAmount: number;
  netCgstAmount: number;
  netSgstAmount: number;
  netIgstAmount: number;
  netCessAmount: number;
  ineligibleReason?: string | null;
  notes?: string | null;
  updatedAt?: string;
}

export interface PaginatedGstItcEntries {
  content: GstItcEntry[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface GstItcRegisterResponse {
  returnPeriodId: string;
  periodCode: string;
  totalGrossCgst: number;
  totalGrossSgst: number;
  totalGrossIgst: number;
  totalGrossCess: number;
  totalReversedCgst: number;
  totalReversedSgst: number;
  totalReversedIgst: number;
  totalReversedCess: number;
  totalReclaimedCgst: number;
  totalReclaimedSgst: number;
  totalReclaimedIgst: number;
  totalReclaimedCess: number;
  totalNetCgst: number;
  totalNetSgst: number;
  totalNetIgst: number;
  totalNetCess: number;
  eligibleCgst: number;
  eligibleSgst: number;
  eligibleIgst: number;
  eligibleCess: number;
  pendingReviewCgst: number;
  pendingReviewSgst: number;
  pendingReviewIgst: number;
  pendingReviewCess: number;
  ineligibleCgst: number;
  ineligibleSgst: number;
  ineligibleIgst: number;
  ineligibleCess: number;
  entries: PaginatedGstItcEntries;
}

export interface GstItcAdjustment {
  id: string;
  returnPeriodId: string;
  itcEntryId?: string | null;
  sourceDocumentId?: string | null;
  sourceDocumentLineId?: string | null;
  entryType: GstItcEntryType;
  cgstAmount: number;
  sgstAmount: number;
  igstAmount: number;
  cessAmount: number;
  gstr2bMatchStatus?: Gstr2bMatchStatus | null;
  reason: string;
  notes?: string | null;
  createdBy?: string | null;
  createdAt: string;
}

export interface PaginatedGstItcAdjustments {
  content: GstItcAdjustment[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface GstItcAdjustmentRequest {
  returnPeriodId: string;
  itcEntryId?: string | null;
  entryType: GstItcEntryType;
  cgstAmount: number;
  sgstAmount: number;
  igstAmount: number;
  cessAmount: number;
  gstr2bMatchStatus?: Gstr2bMatchStatus | null;
  reason: string;
  notes?: string;
}

export interface GstItcMatchUpdateRequest {
  gstr2bMatchStatus?: Gstr2bMatchStatus;
  statutoryStatus?: GstItcStatutoryStatus;
  ineligibleReason?: string;
  notes?: string;
}
