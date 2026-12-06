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
