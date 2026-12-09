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
