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
export type GstDebitAdjustmentMode = 'VALUE_ONLY' | 'QUANTITY_ADDITION';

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
  supplyCategory?: GstSupplyCategory;
  itemId?: string | null;
  warehouseId?: string | null;
  unitId?: string | null;
  originalDocumentLineId?: string | null;
  debitAdjustmentMode?: GstDebitAdjustmentMode | null;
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
  supplyCategory?: GstSupplyCategory;
  itemId?: string | null;
  itemSku?: string | null;
  itemName?: string | null;
  warehouseId?: string | null;
  warehouseCode?: string | null;
  unitId?: string | null;
  unitCode?: string | null;
  originalDocumentLineId?: string | null;
  debitAdjustmentMode?: GstDebitAdjustmentMode | null;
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
  stockMovementId?: string | null;
  cogsJournalEntryId?: string | null;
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
  dispatchFromAddressLine1?: string | null;
  dispatchFromAddressLine2?: string | null;
  dispatchFromCity?: string | null;
  dispatchFromPincode?: string | null;
  dispatchFromStateCode?: string | null;
  shipToAddressLine1?: string | null;
  shipToAddressLine2?: string | null;
  shipToCity?: string | null;
  shipToPincode?: string | null;
  shipToStateCode?: string | null;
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

export interface GstReturnableLineResponse {
  originalDocumentLineId: string;
  lineNumber: number;
  description: string;
  hsnSacCode?: string | null;
  itemId?: string | null;
  itemSku?: string | null;
  itemName?: string | null;
  itemType?: string | null;
  warehouseId?: string | null;
  warehouseCode?: string | null;
  unitId?: string | null;
  unitCode?: string | null;
  originalQuantity: number;
  returnedQuantity: number;
  remainingReturnableQuantity: number;
  unitPrice: number;
  discount: number;
  taxRateId?: string | null;
  taxRatePercent: number;
  cessPercent: number;
  accountId: string;
  itcEligible: boolean;
  supplyCategory?: GstSupplyCategory;
  originalIssueUnitCost?: number | null;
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

export type GstReturnType = 'GSTR1' | 'GSTR3B';

export interface GstReturnSubmission {
  id: string;
  organizationId: string;
  returnPeriodId: string;
  returnType: GstReturnType;
  revisionNumber: number;
  status: GstReturnSubmissionStatus;
  payloadJson?: string | null;
  filingReference?: string | null;
  generatedBy?: string | null;
  generatedAt?: string | null;
  finalizedBy?: string | null;
  finalizedAt?: string | null;
}

export interface Gstr1B2bSupplyRow {
  documentId: string;
  documentNumber: string;
  documentDate: string;
  receiverGstin: string;
  receiverName: string;
  placeOfSupplyStateCode: string;
  supplyType: GstSupplyType;
  reverseCharge: boolean;
  taxableValue: number;
  cgst: number;
  sgst: number;
  igst: number;
  cess: number;
  invoiceValue: number;
}

export interface Gstr1B2cLargeRow {
  documentId: string;
  documentNumber: string;
  documentDate: string;
  placeOfSupplyStateCode: string;
  taxableValue: number;
  igst: number;
  cess: number;
  invoiceValue: number;
}

export interface Gstr1B2cSmallRow {
  placeOfSupplyStateCode: string;
  supplyType: GstSupplyType;
  taxableValue: number;
  cgst: number;
  sgst: number;
  igst: number;
  cess: number;
  documentCount: number;
}

export interface Gstr1CreditDebitNoteRow {
  documentId: string;
  documentType: GstDocumentType;
  documentNumber: string;
  documentDate: string;
  originalDocumentId?: string | null;
  receiverGstin?: string | null;
  receiverName: string;
  placeOfSupplyStateCode: string;
  registeredParty: boolean;
  taxableValue: number;
  cgst: number;
  sgst: number;
  igst: number;
  cess: number;
  noteValue: number;
}

export interface Gstr1HsnSummaryRow {
  hsnSacCode: string;
  taxRatePercent: number;
  totalQuantity: number;
  taxableValue: number;
  cgst: number;
  sgst: number;
  igst: number;
  cess: number;
}

export interface Gstr1DocumentSummaryRow {
  documentType: GstDocumentType;
  totalIssuedCount: number;
  postedCount: number;
  cancelledCount: number;
  reversedCount: number;
  minDocumentNumber?: string | null;
  maxDocumentNumber?: string | null;
}

export type GstSupplyCategory =
  | 'TAXABLE'
  | 'ZERO_RATED_EXPORT'
  | 'ZERO_RATED_SEZ'
  | 'NIL_RATED'
  | 'EXEMPT'
  | 'NON_GST';

export interface Gstr1UnsupportedSupplyRow {
  documentId: string;
  documentNumber: string;
  documentType: GstDocumentType;
  status: GstDocumentStatus;
  supplyCategory: GstSupplyCategory;
  reason: string;
}

export interface Gstr1ReportResponse {
  returnPeriodId: string;
  periodCode: string;
  startDate: string;
  endDate: string;
  b2bSupplies: Gstr1B2bSupplyRow[];
  b2cLargeSupplies: Gstr1B2cLargeRow[];
  b2cSmallSupplies: Gstr1B2cSmallRow[];
  creditDebitNotes: Gstr1CreditDebitNoteRow[];
  hsnSummary: Gstr1HsnSummaryRow[];
  documentSummary: Gstr1DocumentSummaryRow[];
  unsupportedOrIncompleteSupplies: Gstr1UnsupportedSupplyRow[];
  totalTaxableValue: number;
  totalCgst: number;
  totalSgst: number;
  totalIgst: number;
  totalCess: number;
}

export interface Gstr3bTaxBreakup {
  taxableValue: number;
  igst: number;
  cgst: number;
  sgst: number;
  cess: number;
}

export interface Gstr3bUtilizationResult {
  igstPaidByIgstItc: number;
  cgstPaidByIgstItc: number;
  sgstPaidByIgstItc: number;
  cgstPaidByCgstItc: number;
  igstPaidByCgstItc: number;
  sgstPaidBySgstItc: number;
  igstPaidBySgstItc: number;
  cessPaidByCessItc: number;
  totalItcUtilized: number;
  cashPayableOutputCgst: number;
  cashPayableOutputSgst: number;
  cashPayableOutputIgst: number;
  cashPayableOutputCess: number;
  cashPayableRcmCgst: number;
  cashPayableRcmSgst: number;
  cashPayableRcmIgst: number;
  cashPayableRcmCess: number;
  totalCashPayable: number;
  remainingItcCgst: number;
  remainingItcSgst: number;
  remainingItcIgst: number;
  remainingItcCess: number;
}

export interface Gstr3bReportResponse {
  returnPeriodId: string;
  periodCode: string;
  startDate: string;
  endDate: string;
  table31: {
    outwardTaxableSupplies: Gstr3bTaxBreakup;
    outwardZeroRatedSupplies: Gstr3bTaxBreakup;
    outwardNilExemptNonGstSupplies: Gstr3bTaxBreakup;
    inwardReverseChargeSupplies: Gstr3bTaxBreakup;
  };
  table32: {
    unregisteredInterStateTaxableValue: number;
    unregisteredInterStateIgst: number;
  };
  table4: {
    rcmEligibleItcCgst: number;
    rcmEligibleItcSgst: number;
    rcmEligibleItcIgst: number;
    rcmEligibleItcCess: number;
    otherEligibleItcCgst: number;
    otherEligibleItcSgst: number;
    otherEligibleItcIgst: number;
    otherEligibleItcCess: number;
    reversedItcCgst: number;
    reversedItcSgst: number;
    reversedItcIgst: number;
    reversedItcCess: number;
    netClaimableItcCgst: number;
    netClaimableItcSgst: number;
    netClaimableItcIgst: number;
    netClaimableItcCess: number;
    pendingReviewItcCgst: number;
    pendingReviewItcSgst: number;
    pendingReviewItcIgst: number;
    pendingReviewItcCess: number;
    ineligibleItcCgst: number;
    ineligibleItcSgst: number;
    ineligibleItcIgst: number;
    ineligibleItcCess: number;
  };
  table5: {
    inwardExemptSupplies: number;
    inwardNilRatedSupplies: number;
    inwardNonGstSupplies: number;
  };
  table61Utilization: Gstr3bUtilizationResult;
  statutoryReviewComplete: boolean;
}

export interface GstGlReconciliationLine {
  taxHead: string;
  glAccountId?: string | null;
  accountingLedgerBalance: number;
  statutoryReturnAmount: number;
  difference: number;
  status: 'MATCHED' | 'MISMATCH' | 'UNMAPPED' | string;
  sourceDocumentIds: string[];
}

export interface GstGlReconciliationResponse {
  returnPeriodId: string;
  periodCode: string;
  lines: GstGlReconciliationLine[];
  allMatched: boolean;
}

export type GstComplianceEnvironment = 'MOCK' | 'SANDBOX' | 'PRODUCTION';

export type GstEInvoiceStatus =
  | 'NOT_GENERATED'
  | 'PENDING'
  | 'GENERATED'
  | 'FAILED'
  | 'UNKNOWN'
  | 'CANCEL_PENDING'
  | 'CANCELLED';

export type GstComplianceOperationType =
  | 'AUTH_TEST'
  | 'GENERATE_IRN'
  | 'CANCEL_IRN'
  | 'GET_IRN'
  | 'GENERATE_EWB'
  | 'GENERATE_EWB_BY_IRN'
  | 'UPDATE_EWB_VEHICLE'
  | 'UPDATE_EWB_TRANSPORTER'
  | 'EXTEND_EWB'
  | 'GET_EWB'
  | 'CANCEL_EWB';

export type GstEInvoiceAttemptOutcome = 'PENDING' | 'SUCCESS' | 'FAILURE' | 'UNKNOWN';

export interface GstComplianceConfigResponse {
  id: string;
  organizationId: string;
  gstin: string;
  environment: GstComplianceEnvironment;
  providerCode: string;
  clientId?: string | null;
  hasClientSecret: boolean;
  maskedApiUsername?: string | null;
  hasApiPassword: boolean;
  hasCredentials: boolean;
  einvoiceEnabled: boolean;
  ewayBillEnabled: boolean;
  active: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface GstEInvoiceGenerateRequest {
  complianceConfigId?: string;
  idempotencyKey?: string;
}

export interface GstEInvoiceCancelRequest {
  cancelReasonCode: string;
  cancelRemark: string;
  idempotencyKey?: string;
}

export interface GstEInvoiceResponse {
  id: string;
  organizationId: string;
  complianceConfigId: string;
  documentId: string;
  documentType: GstDocumentType;
  documentNumber: string;
  documentDate: string;
  sellerGstin: string;
  buyerGstin?: string | null;
  providerCode: string;
  environment: GstComplianceEnvironment;
  status: GstEInvoiceStatus;
  irn?: string | null;
  ackNo?: string | null;
  ackDate?: string | null;
  signedInvoice?: string | null;
  signedQrCode?: string | null;
  attemptCount: number;
  lastErrorCode?: string | null;
  lastErrorMessage?: string | null;
  cancelReasonCode?: string | null;
  cancelRemark?: string | null;
  cancelledAt?: string | null;
  simulated: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface GstEInvoiceAttemptResponse {
  id: string;
  operationType: GstComplianceOperationType;
  idempotencyKey?: string | null;
  providerCode: string;
  environment: GstComplianceEnvironment;
  outcome: GstEInvoiceAttemptOutcome;
  simulated: boolean;
  httpStatus?: number | null;
  irn?: string | null;
  ackNo?: string | null;
  ackDate?: string | null;
  errorCode?: string | null;
  errorMessage?: string | null;
  redactedRequest?: string | null;
  redactedResponse?: string | null;
  actorEmail?: string | null;
  createdAt?: string;
}

export interface GstComplianceConfigRequest {
  gstin: string;
  environment: GstComplianceEnvironment;
  providerCode: string;
  einvoiceEnabled?: boolean;
  ewayBillEnabled?: boolean;
  isActive?: boolean;
}

export interface GstComplianceTestAuthRequest {
  gstin: string;
  environment: GstComplianceEnvironment;
}

export interface GstComplianceTestAuthResponse {
  gstin: string;
  environment: GstComplianceEnvironment;
  providerCode: string;
  outcome: 'SUCCESS' | 'FAILURE' | 'UNKNOWN';
  simulated: boolean;
  httpStatus?: number | null;
  errorCode?: string | null;
  message?: string | null;
  referenceId?: string | null;
  attemptedAt?: string | null;
}

export type GstEwayBillStatus =
  | 'NOT_GENERATED'
  | 'PENDING'
  | 'GENERATED'
  | 'ACTIVE'
  | 'EXPIRED'
  | 'FAILED'
  | 'UNKNOWN'
  | 'UPDATE_PENDING'
  | 'EXTENSION_PENDING'
  | 'CANCEL_PENDING'
  | 'CANCELLED';

export type GstEwayBillTransportMode = 'ROAD' | 'RAIL' | 'AIR' | 'SHIP';
export type GstEwayBillVehicleType = 'REGULAR' | 'ODC';
export type GstEwayBillTransactionType =
  | 'REGULAR'
  | 'BILL_TO_SHIP_TO'
  | 'BILL_FROM_DISPATCH_FROM'
  | 'COMBINATION';

export type GstEwayBillOperationType =
  | 'GENERATE_EWB'
  | 'GENERATE_EWB_BY_IRN'
  | 'UPDATE_VEHICLE'
  | 'UPDATE_TRANSPORTER'
  | 'EXTEND_EWB'
  | 'GET_EWB'
  | 'CANCEL_EWB';

export interface GstEwayBillGenerateRequest {
  complianceConfigId?: string;
  transactionType?: GstEwayBillTransactionType;
  distanceKm: number;
  transMode?: GstEwayBillTransportMode;
  transporterId?: string;
  transporterName?: string;
  transDocNo?: string;
  transDocDate?: string;
  vehicleNo?: string;
  vehicleType?: GstEwayBillVehicleType;
  dispatchFromAddress?: string;
  dispatchFromCity?: string;
  fromPincode?: string;
  dispatchFromStateCode?: string;
  shipToAddress?: string;
  shipToCity?: string;
  toPincode?: string;
  shipToStateCode?: string;
  idempotencyKey?: string;
}

export interface GstEwayBillVehicleUpdateRequest {
  transMode: GstEwayBillTransportMode;
  vehicleNo?: string;
  vehicleType?: GstEwayBillVehicleType;
  transDocNo?: string;
  transDocDate?: string;
  reasonCode: string;
  reasonRemark: string;
  idempotencyKey?: string;
}

export interface GstEwayBillTransporterUpdateRequest {
  transporterId: string;
  transporterName?: string;
  idempotencyKey?: string;
}

export interface GstEwayBillExtendRequest {
  remainingDistanceKm: number;
  transMode?: GstEwayBillTransportMode;
  vehicleNo?: string;
  transDocNo?: string;
  transDocDate?: string;
  reasonCode: string;
  reasonRemark: string;
  idempotencyKey?: string;
}

export interface GstEwayBillCancelRequest {
  cancelReasonCode: string;
  cancelRemark: string;
  idempotencyKey?: string;
}

export interface GstEwayBillResponse {
  id: string;
  organizationId: string;
  complianceConfigId: string;
  documentId: string;
  einvoiceId?: string | null;
  ewbNo?: string | null;
  documentNumber: string;
  documentType: GstDocumentType;
  documentDate: string;
  supplyType: GstSupplyType;
  transactionType: GstEwayBillTransactionType;
  fromGstin?: string | null;
  toGstin?: string | null;
  dispatchFromAddress?: string | null;
  dispatchFromCity?: string | null;
  fromPincode: string;
  dispatchFromStateCode: string;
  shipToAddress?: string | null;
  shipToCity?: string | null;
  toPincode: string;
  shipToStateCode: string;
  distanceKm: number;
  transMode?: GstEwayBillTransportMode | null;
  transporterId?: string | null;
  transporterName?: string | null;
  transDocNo?: string | null;
  transDocDate?: string | null;
  vehicleNo?: string | null;
  vehicleType?: GstEwayBillVehicleType | null;
  generatedAt?: string | null;
  validFrom?: string | null;
  validUntil?: string | null;
  estimatedValidUntil?: string | null;
  status: GstEwayBillStatus;
  cancelReasonCode?: string | null;
  cancelRemark?: string | null;
  cancelledAt?: string | null;
  extensionCount: number;
  lastExtensionReasonCode?: string | null;
  lastExtensionRemark?: string | null;
  lastExtendedAt?: string | null;
  providerCode: string;
  environment: GstComplianceEnvironment;
  attemptCount: number;
  lastErrorCode?: string | null;
  lastErrorMessage?: string | null;
  simulated: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface GstEwayBillAttemptResponse {
  id: string;
  operationType: GstEwayBillOperationType;
  idempotencyKey?: string | null;
  providerCode: string;
  environment: GstComplianceEnvironment;
  outcome: GstEInvoiceAttemptOutcome;
  simulated: boolean;
  httpStatus?: number | null;
  ewbNo?: string | null;
  previousVehicleNo?: string | null;
  newVehicleNo?: string | null;
  previousTransporterId?: string | null;
  newTransporterId?: string | null;
  previousValidUntil?: string | null;
  newValidUntil?: string | null;
  errorCode?: string | null;
  errorMessage?: string | null;
  redactedRequest?: string | null;
  redactedResponse?: string | null;
  actorEmail?: string | null;
  createdAt?: string;
}

export interface GstComplianceConfigRequest {
  gstin: string;
  environment: GstComplianceEnvironment;
  providerCode: string;
  einvoiceEnabled?: boolean;
  ewayBillEnabled?: boolean;
  isActive?: boolean;
}

export interface GstComplianceTestAuthRequest {
  gstin: string;
  environment: GstComplianceEnvironment;
}

export interface GstComplianceTestAuthResponse {
  gstin: string;
  environment: GstComplianceEnvironment;
  providerCode: string;
  outcome: 'SUCCESS' | 'FAILURE' | 'UNKNOWN';
  simulated: boolean;
  httpStatus?: number | null;
  errorCode?: string | null;
  message?: string | null;
  referenceId?: string | null;
  attemptedAt?: string | null;
}
