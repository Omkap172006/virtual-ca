export type BankAccountType = 'SAVINGS' | 'CURRENT' | 'OVERDRAFT' | 'CC';

export interface BankAccountResponse {
  id: string;
  organizationId: string;
  ledgerAccountId: string;
  ledgerAccountCode?: string | null;
  ledgerAccountName?: string | null;
  accountHolderName: string;
  bankName: string;
  branchName?: string | null;
  accountNumberLast4: string;
  accountNumberMasked: string;
  ifscCode?: string | null;
  accountType: BankAccountType;
  currency: string;
  openingBalance: number;
  openingBalanceDate?: string | null;
  bookBalance: number;
  isDefault: boolean;
  isActive: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export type BankImportStatus = 'PREVIEWED' | 'COMPLETED' | 'COMPLETED_WITH_ERRORS' | 'FAILED';
export type BankTransactionDirection = 'CREDIT' | 'DEBIT';
export type BankTransactionStatus = 'UNMATCHED' | 'PARTIAL' | 'MATCHED' | 'IGNORED';

export interface BankCsvColumnMapping {
  dateColumn: string;
  descriptionColumn: string;
  debitColumn: string;
  creditColumn: string;
  signedAmountColumn?: string;
  referenceColumn: string;
  valueDateColumn: string;
  balanceColumn: string;
  dateFormat?: string;
  useSignedAmount: boolean;
}

export interface BankStatementPreviewRowDto {
  rowNumber: number;
  transactionDate?: string | null;
  valueDate?: string | null;
  description?: string | null;
  referenceNumber?: string | null;
  direction?: BankTransactionDirection | null;
  amount?: number | null;
  runningBalance?: number | null;
  rowStatus: 'VALID' | 'REJECTED' | 'DUPLICATE';
  message?: string | null;
}

export interface BankStatementImportResponse {
  importId?: string | null;
  organizationId: string;
  bankAccountId: string;
  originalFilename: string;
  sourceFormat: string;
  status: BankImportStatus;
  totalRows: number;
  acceptedRows: number;
  rejectedRows: number;
  duplicateRows: number;
  statementFromDate?: string | null;
  statementToDate?: string | null;
  importedAt?: string | null;
  detectedHeaders: string[];
  rows: BankStatementPreviewRowDto[];
}

export interface BankStatementTransactionResponse {
  id: string;
  organizationId: string;
  bankAccountId: string;
  bankName: string;
  accountNumberMasked: string;
  importBatchId: string;
  rowNumber: number;
  transactionDate: string;
  valueDate?: string | null;
  description: string;
  referenceNumber?: string | null;
  direction: BankTransactionDirection;
  amount: number;
  runningBalance?: number | null;
  matchedAmount: number;
  status: BankTransactionStatus;
  createdAt?: string;
}

export type BankMatchStatus = 'ACTIVE' | 'REVERSED';
export type BankMatchSource = 'MANUAL' | 'SUGGESTED';

export interface BookEntryCandidateResponse {
  journalEntryId: string;
  journalEntryLineId: string;
  entryNumber: string;
  entryDate: string;
  referenceNumber?: string | null;
  description?: string | null;
  voucherId?: string | null;
  voucherNumber?: string | null;
  voucherType?: string | null;
  bookSide: 'DEBIT' | 'CREDIT';
  expectedStatementDirection: BankTransactionDirection;
  lineAmount: number;
  matchedAmount: number;
  unmatchedAmount: number;
}

export interface BankMatchSuggestionResponse {
  bookEntry: BookEntryCandidateResponse;
  suggestedMatchAmount: number;
  score: number;
  matchReasons: string[];
}

export interface BankTransactionMatchResponse {
  id: string;
  bankAccountId: string;
  bankStatementTransactionId: string;
  transactionDate?: string | null;
  transactionDescription?: string | null;
  transactionReference?: string | null;
  transactionDirection?: BankTransactionDirection | null;
  transactionAmount?: number | null;
  journalEntryId: string;
  journalEntryLineId: string;
  entryNumber?: string | null;
  entryDate?: string | null;
  voucherId?: string | null;
  voucherNumber?: string | null;
  voucherType?: string | null;
  entryReference?: string | null;
  bookLineDescription?: string | null;
  bookSide?: 'DEBIT' | 'CREDIT' | null;
  bookLineAmount?: number | null;
  matchedAmount: number;
  status: BankMatchStatus;
  matchSource: BankMatchSource;
  notes?: string | null;
  createdBy?: string | null;
  createdAt?: string | null;
  reversedBy?: string | null;
  reversedAt?: string | null;
  reversalReason?: string | null;
}

export interface BankMatchingSummaryResponse {
  bankAccountId: string;
  totalTransactions: number;
  unmatchedCount: number;
  partialCount: number;
  matchedCount: number;
  ignoredCount: number;
  totalStatementAmount: number;
  matchedStatementAmount: number;
  unmatchedStatementAmount: number;
  eligibleBookEntriesCount: number;
  totalBookAmount: number;
  matchedBookAmount: number;
  unmatchedBookAmount: number;
}

export type BankReconciliationStatus = 'DRAFT' | 'FINALIZED';
export type BankReconciliationItemClassification =
  | 'MATCHED'
  | 'DEPOSIT_IN_TRANSIT'
  | 'OUTSTANDING_PAYMENT'
  | 'UNRECORDED_STATEMENT_CREDIT'
  | 'UNRECORDED_STATEMENT_DEBIT';

export interface BankReconciliationItemResponse {
  id?: string | null;
  classification: BankReconciliationItemClassification;
  bankStatementTransactionId?: string | null;
  journalEntryId?: string | null;
  journalEntryLineId?: string | null;
  itemDate: string;
  direction: BankTransactionDirection;
  originalAmount: number;
  reconciledAmount: number;
  referenceNumber?: string | null;
  description?: string | null;
}

export interface BankReconciliationResponse {
  id?: string | null;
  bankAccountId: string;
  bankName?: string | null;
  accountNumberMasked?: string | null;
  asOfDate: string;
  statementOpeningBalance?: number | null;
  statementClosingBalance: number;
  statementBalanceSource?: string | null;
  bookBalance: number;
  depositsInTransit: number;
  outstandingPayments: number;
  unrecordedStatementCredits: number;
  unrecordedStatementDebits: number;
  adjustedStatementBalance: number;
  adjustedBookBalance: number;
  differenceAmount: number;
  matchedAmountTotal: number;
  status: BankReconciliationStatus;
  notes?: string | null;
  discrepancyReason?: string | null;
  createdBy?: string | null;
  createdAt?: string | null;
  finalizedBy?: string | null;
  finalizedAt?: string | null;
  items: BankReconciliationItemResponse[];
}

export type BankAdjustmentCategory = 'BANK_CHARGE' | 'BANK_INTEREST' | 'OTHER_DEBIT' | 'OTHER_CREDIT';
export type BankAdjustmentStatus = 'POSTED' | 'REVERSED';

export interface BankAdjustmentPreviewLineDto {
  accountId?: string | null;
  accountCode?: string | null;
  accountName: string;
  debitAmount: number;
  creditAmount: number;
  description?: string | null;
}

export interface BankAdjustmentPreviewResponse {
  bankAccountId: string;
  bankStatementTransactionId?: string | null;
  transactionDate: string;
  category: BankAdjustmentCategory;
  direction: BankTransactionDirection;
  amount: number;
  remainingEligibleAmount: number;
  narration: string;
  lines: BankAdjustmentPreviewLineDto[];
}

export interface BankAdjustmentResponse {
  id: string;
  bankAccountId: string;
  bankName?: string | null;
  accountNumberMasked?: string | null;
  bankStatementTransactionId?: string | null;
  voucherId: string;
  voucherNumber?: string | null;
  journalEntryId: string;
  category: BankAdjustmentCategory;
  direction: BankTransactionDirection;
  counterpartAccountId: string;
  counterpartAccountCode?: string | null;
  counterpartAccountName?: string | null;
  transactionDate: string;
  amount: number;
  narration: string;
  referenceNumber?: string | null;
  status: BankAdjustmentStatus;
  createdBy?: string | null;
  createdAt?: string | null;
  reversedBy?: string | null;
  reversedAt?: string | null;
  reversalReason?: string | null;
}

export interface BankAccountActivityReportResponse {
  bankAccountId: string;
  bankName: string;
  accountNumberMasked: string;
  ledgerAccountId: string;
  ledgerAccountCode?: string | null;
  ledgerAccountName?: string | null;
  fromDate: string;
  toDate: string;
  openingBookBalance: number;
  bookDebits: number;
  bookCredits: number;
  closingBookBalance: number;
  statementTransactionCount: number;
  statementCredits: number;
  statementDebits: number;
  matchedStatementAmount: number;
  unmatchedStatementAmount: number;
}
