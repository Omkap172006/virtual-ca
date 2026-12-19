export type AccountType = 'ASSET' | 'LIABILITY' | 'EQUITY' | 'INCOME' | 'REVENUE' | 'EXPENSE';
export type NormalBalance = 'DEBIT' | 'CREDIT';
export type JournalEntryStatus = 'DRAFT' | 'POSTED' | 'REVERSED';
export type VoucherType = 'PAYMENT' | 'RECEIPT' | 'CONTRA' | 'JOURNAL' | 'OPENING_BALANCE' | 'ADJUSTMENT';

export interface TemplateSummary {
  id: string;
  name: string;
  description: string;
  accountCount: number;
}

export interface TemplateAccountItem {
  code: string;
  name: string;
  type: AccountType;
  subtype?: string;
  normalBalance: NormalBalance;
  description?: string;
}

export interface TemplateDetail {
  id: string;
  name: string;
  description: string;
  accounts: TemplateAccountItem[];
}

export interface ApplyTemplateResult {
  templateId: string;
  templateName: string;
  accountsAdded: number;
  accountsSkipped: number;
  totalAccounts: number;
  message: string;
}

export interface ChartOfAccount {
  id: string;
  organizationId: string;
  accountCode: string;
  accountName: string;
  accountType: AccountType;
  accountSubtype?: string;
  parentAccountId?: string;
  description?: string;
  normalBalance: NormalBalance;
  openingBalance: number;
  currentBalance: number;
  isActive: boolean;
  isSystemAccount: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface JournalEntryLine {
  id?: string;
  accountId: string;
  accountCode?: string;
  accountName?: string;
  accountType?: AccountType;
  lineNumber?: number;
  debitAmount: number;
  creditAmount: number;
  description?: string;
  costCentreId?: string;
  costCentreCode?: string;
  costCentreName?: string;
  costCentreActive?: boolean;
}

export interface JournalEntry {
  id: string;
  organizationId: string;
  entryNumber: string;
  entryDate: string;
  postingDate?: string;
  financialYearId?: string;
  financialPeriodId?: string;
  referenceNumber?: string;
  description?: string;
  status: JournalEntryStatus;
  totalDebit: number;
  totalCredit: number;
  sourceVoucherId?: string;
  reversalOfEntryId?: string;
  reversedByEntryId?: string;
  createdByUserId?: string;
  postedByUserId?: string;
  lines: JournalEntryLine[];
  createdAt?: string;
  updatedAt?: string;
}

export interface JournalValidationResult {
  valid: boolean;
  balanced: boolean;
  totalDebit: number;
  totalCredit: number;
  difference: number;
  errors: string[];
  warnings: string[];
}

export interface VoucherLine {
  id?: string;
  voucherId?: string;
  accountId: string;
  accountCode?: string;
  accountName?: string;
  accountType?: AccountType;
  debitAmount: number;
  creditAmount: number;
  description?: string;
  lineNumber?: number;
}

export interface VoucherLineRequest {
  accountId: string;
  debitAmount: number;
  creditAmount: number;
  description?: string;
}

export interface VoucherRequest {
  voucherType: VoucherType;
  voucherDate: string;
  financialYearId?: string;
  accountingPeriodId?: string;
  referenceNumber?: string;
  narration?: string;
  description?: string;
  autoPost?: boolean;
  lines: VoucherLineRequest[];
  // Legacy compatibility
  primaryAccountId?: string;
  contraAccountId?: string;
  amount?: number;
  customerId?: string;
  supplierId?: string;
}

export interface AccountingVoucher {
  id: string;
  organizationId: string;
  voucherNumber: string;
  voucherType: VoucherType;
  voucherDate: string;
  financialYearId?: string;
  accountingPeriodId?: string;
  referenceNumber?: string;
  narration?: string;
  description?: string;
  status: 'DRAFT' | 'POSTED' | 'REVERSED';
  createdByUserId?: string;
  postedByUserId?: string;
  postingDate?: string;
  journalEntryId?: string;
  journalEntryNumber?: string;
  reversalOfVoucherId?: string;
  reversedByVoucherId?: string;
  amount: number;
  totalDebit?: number;
  totalCredit?: number;
  lines?: VoucherLine[];
  createdAt?: string;
  updatedAt?: string;
  // Legacy compatibility
  primaryAccountId?: string;
  contraAccountId?: string;
  customerId?: string;
  supplierId?: string;
}

export interface VoucherValidationResult {
  valid: boolean;
  balanced: boolean;
  totalDebit: number;
  totalCredit: number;
  difference: number;
  errors: string[];
  warnings: string[];
}

export interface AccountingPeriod {
  id: string;
  financialYearId: string;
  periodNumber: number;
  periodName: string;
  startDate: string;
  endDate: string;
  isClosed: boolean;
  closedAt?: string;
}

export interface FinancialYear {
  id: string;
  organizationId: string;
  yearName: string;
  startDate: string;
  endDate: string;
  isClosed: boolean;
  closedAt?: string;
  closedBy?: string;
  retainedEarningsAccountId?: string;
  closingJournalEntryId?: string;
  periods?: AccountingPeriod[];
}

export interface FinancialYearReadinessItem {
  code: string;
  title: string;
  severity: 'BLOCKER' | 'WARNING';
  status: 'PASS' | 'FAIL' | 'WARNING';
  affectedCount: number;
  details: string;
  correctiveAction: string;
}

export interface EquityAccountOption {
  id: string;
  accountCode: string;
  accountName: string;
  accountSubtype?: string;
}

export interface FinancialYearClosingReadiness {
  financialYearId: string;
  financialYearName: string;
  startDate: string;
  endDate: string;
  alreadyClosed: boolean;
  readyToClose: boolean;
  totalPeriods: number;
  closedPeriods: number;
  openPeriods: number;
  blockerCount: number;
  warningCount: number;
  suggestedRetainedEarningsAccountId?: string;
  eligibleEquityAccounts: EquityAccountOption[];
  items: FinancialYearReadinessItem[];
}

export interface ClosingAccountBalanceItem {
  accountId: string;
  accountCode: string;
  accountName: string;
  accountType: string;
  debitTotal: number;
  creditTotal: number;
  netBalance: number;
}

export interface ClosingJournalLinePreview {
  accountId: string;
  accountCode: string;
  accountName: string;
  debitAmount: number;
  creditAmount: number;
  description: string;
}

export interface FinancialYearClosingPreview {
  financialYearId: string;
  financialYearName: string;
  startDate: string;
  endDate: string;
  retainedEarningsAccountId: string;
  retainedEarningsAccountCode: string;
  retainedEarningsAccountName: string;
  totalIncome: number;
  totalExpenses: number;
  netProfitOrLoss: number;
  retainedEarningsTransferAmount: number;
  transferDirection: 'CREDIT' | 'DEBIT' | 'NONE';
  closingEntryRequired: boolean;
  totalClosingDebit: number;
  totalClosingCredit: number;
  balanced: boolean;
  incomeAccounts: ClosingAccountBalanceItem[];
  expenseAccounts: ClosingAccountBalanceItem[];
  journalLines: ClosingJournalLinePreview[];
}

export interface FinancialYearCloseResult {
  financialYearId: string;
  financialYearName: string;
  startDate?: string;
  endDate?: string;
  closed: boolean;
  closedAt: string;
  closedBy: string;
  retainedEarningsAccountId: string;
  retainedEarningsAccountCode: string;
  retainedEarningsAccountName: string;
  closingJournalEntryId?: string;
  closingJournalEntryNumber?: string;
  closingEntryPosted: boolean;
  totalIncome: number;
  totalExpense: number;
  netProfitOrLoss: number;
  notes?: string;
}

export interface CostCentre {
  id: string;
  organizationId: string;
  code: string;
  name: string;
  description?: string;
  parentId?: string;
  parentCode?: string;
  parentName?: string;
  active: boolean;
  createdBy?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface CostCentreTreeNode {
  id: string;
  code: string;
  name: string;
  description?: string;
  parentId?: string;
  active: boolean;
  children: CostCentreTreeNode[];
}

export interface Customer {
  id: string;
  organizationId: string;
  customerCode: string;
  name: string;
  companyName?: string;
  customerName?: string;
  contactPerson?: string;
  email?: string;
  phone?: string;
  address?: string;
  billingAddress?: string;
  shippingAddress?: string;
  country?: string;
  state?: string;
  taxId?: string;
  taxNumber?: string;
  gstin?: string;
  pan?: string;
  currency?: string;
  creditLimit?: number;
  openingBalance?: number;
  paymentTerms?: string;
  receivableAccountId?: string;
  receivableAccountCode?: string;
  receivableAccountName?: string;
  arAccountId?: string;
  outstandingBalance?: number;
  isActive: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface Supplier {
  id: string;
  organizationId: string;
  supplierCode: string;
  name: string;
  companyName?: string;
  supplierName?: string;
  contactPerson?: string;
  email?: string;
  phone?: string;
  address?: string;
  billingAddress?: string;
  country?: string;
  state?: string;
  taxId?: string;
  taxNumber?: string;
  gstin?: string;
  pan?: string;
  currency?: string;
  openingBalance?: number;
  paymentTerms?: string;
  payableAccountId?: string;
  payableAccountCode?: string;
  payableAccountName?: string;
  apAccountId?: string;
  outstandingBalance?: number;
  isMsme?: boolean;
  msmeUdyamNumber?: string | null;
  isActive: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface PartyTransactionItem {
  id?: string;
  entryDate: string;
  date?: string;
  entryNumber: string;
  journalEntryId?: string;
  voucherId?: string;
  voucherNumber?: string;
  voucherType?: string;
  referenceNumber?: string;
  description?: string;
  debitAmount: number;
  creditAmount: number;
  runningBalance: number;
}

export interface PartyLedgerResponse {
  partyId: string;
  partyCode: string;
  partyName: string;
  partyType: 'CUSTOMER' | 'SUPPLIER';
  linkedAccountId?: string;
  linkedAccountCode?: string;
  linkedAccountName?: string;
  creditLimit?: number;
  openingBalance: number;
  totalDebit: number;
  totalCredit: number;
  closingBalance: number;
  outstandingBalance?: number;
  transactions: PartyTransactionItem[];
  entries?: PartyTransactionItem[];
}

export interface AccountBalanceSummary {
  accountId: string;
  accountCode: string;
  accountName: string;
  accountType: AccountType;
  currentBalance: number;
  normalBalance: NormalBalance;
}

export interface PaginatedResponse<T> {
  content: T[];
  pageNumber: number;
  pageSize: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface AccountingDashboardSummary {
  totalIncome: number;
  totalExpenses: number;
  netProfitOrLoss: number;
  cashBalance?: number;
  bankBalance?: number;
  cashAndBankBalance: number;
  accountsReceivable: number;
  accountsPayable: number;
  trialBalanceBalanced: boolean;
  totalAccountsCount: number;
  postedEntriesCount: number;
  draftEntriesCount: number;
  currency?: string;
  recentTransactions?: JournalEntry[];
  totalAssets?: number;
  totalLiabilities?: number;
  totalEquity?: number;
  trialBalanceDifference?: number;
  recentVouchers?: AccountingVoucher[];
  accountBalances?: AccountBalanceSummary[];
  financialYearId?: string;
  financialYearName?: string;
  accountingPeriodId?: string;
  periodName?: string;
}

export interface GeneralLedgerEntry {
  entryDate: string;
  entryNumber: string;
  referenceNumber?: string;
  description?: string;
  voucherId?: string;
  voucherNumber?: string;
  voucherType?: VoucherType;
  debit: number;
  credit: number;
  runningBalance: number;
}

export interface GeneralLedgerResponse {
  accountId: string;
  accountCode: string;
  accountName: string;
  accountType: AccountType;
  normalBalance: NormalBalance;
  openingBalance: number;
  closingBalance: number;
  totalDebit: number;
  totalCredit: number;
  entries: GeneralLedgerEntry[];
}

export interface TrialBalanceItem {
  accountId: string;
  accountCode: string;
  accountName: string;
  accountType: AccountType;
  normalBalance?: NormalBalance;
  parentAccountId?: string;
  openingDebit?: number;
  openingCredit?: number;
  periodDebit?: number;
  periodCredit?: number;
  closingDebit?: number;
  closingCredit?: number;
  debitBalance: number;
  creditBalance: number;
}

export interface TrialBalanceResponse {
  startDate?: string;
  endDate?: string;
  asOfDate: string;
  financialYearId?: string;
  financialYearName?: string;
  accountingPeriodId?: string;
  periodName?: string;
  totalOpeningDebit?: number;
  totalOpeningCredit?: number;
  totalPeriodDebit?: number;
  totalPeriodCredit?: number;
  totalClosingDebit?: number;
  totalClosingCredit?: number;
  totalDebit: number;
  totalCredit: number;
  difference?: number;
  balanced: boolean;
  accounts: TrialBalanceItem[];
}

export interface ReportLineItem {
  accountId: string;
  accountCode: string;
  accountName: string;
  accountSubtype?: string;
  parentAccountId?: string;
  amount: number;
  previousAmount?: number;
  variance?: number;
  variancePercentage?: number;
}

export interface ProfitLossResponse {
  startDate: string;
  endDate: string;
  financialYearId?: string;
  financialYearName?: string;
  accountingPeriodId?: string;
  periodName?: string;
  totalRevenue: number;
  otherIncome: number;
  totalIncome: number;
  costOfGoodsSold: number;
  grossProfit: number;
  operatingExpenses: number;
  operatingProfit: number;
  otherExpenses: number;
  totalExpenses: number;
  netProfit: number;
  hasComparison?: boolean;
  comparisonStartDate?: string;
  comparisonEndDate?: string;
  comparisonTotalRevenue?: number;
  comparisonOtherIncome?: number;
  comparisonCostOfGoodsSold?: number;
  comparisonGrossProfit?: number;
  comparisonOperatingExpenses?: number;
  comparisonOtherExpenses?: number;
  comparisonNetProfit?: number;
  netProfitVariance?: number;
  netProfitVariancePercentage?: number;
  revenueItems: ReportLineItem[];
  cogsItems: ReportLineItem[];
  operatingExpenseItems: ReportLineItem[];
  otherIncomeItems: ReportLineItem[];
  otherExpenseItems: ReportLineItem[];
}

export interface BalanceSheetResponse {
  asOfDate: string;
  financialYearId?: string;
  financialYearName?: string;
  accountingPeriodId?: string;
  periodName?: string;
  totalAssets: number;
  currentAssetsTotal: number;
  fixedAssetsTotal: number;
  totalLiabilities: number;
  currentLiabilitiesTotal: number;
  longTermLiabilitiesTotal: number;
  capitalEquity?: number;
  priorRetainedEarnings?: number;
  retainedEarnings: number;
  currentPeriodProfit?: number;
  totalEquity: number;
  totalLiabilitiesAndEquity?: number;
  imbalanceAmount?: number;
  balanced: boolean;
  currentAssetItems: ReportLineItem[];
  fixedAssetItems: ReportLineItem[];
  currentLiabilityItems: ReportLineItem[];
  longTermLiabilityItems: ReportLineItem[];
  equityItems: ReportLineItem[];
}

export interface CashFlowResponse {
  startDate: string;
  endDate: string;
  financialYearId?: string;
  financialYearName?: string;
  accountingPeriodId?: string;
  periodName?: string;
  operatingActivitiesTotal: number;
  investingActivitiesTotal: number;
  financingActivitiesTotal: number;
  unclassifiedActivitiesTotal?: number;
  netCashFlow: number;
  openingCashBalance?: number;
  closingCashBalance?: number;
  beginningCashBalance?: number;
  endingCashBalance?: number;
  ledgerClosingCashBalance?: number;
  isReconciledWithLedger?: boolean;
  reconciliationDiscrepancy?: number;
  operatingItems: ReportLineItem[];
  investingItems: ReportLineItem[];
  financingItems: ReportLineItem[];
  unclassifiedItems?: ReportLineItem[];
}

