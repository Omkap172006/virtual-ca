export type EmploymentStatus = 'ACTIVE' | 'ON_LEAVE' | 'EXITED';
export type EmploymentType = 'FULL_TIME' | 'PART_TIME' | 'CONTRACT' | 'INTERN';

export interface DepartmentResponse {
  id: string;
  organizationId: string;
  code: string;
  name: string;
  description?: string | null;
  active: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface DepartmentRequest {
  code: string;
  name: string;
  description?: string;
  active?: boolean;
}

export interface DesignationResponse {
  id: string;
  organizationId: string;
  code: string;
  name: string;
  description?: string | null;
  active: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface DesignationRequest {
  code: string;
  name: string;
  description?: string;
  active?: boolean;
}

export interface EmployeeResponse {
  id: string;
  organizationId: string;
  employeeCode: string;
  firstName: string;
  middleName?: string | null;
  lastName: string;
  fullName: string;
  dateOfBirth?: string | null;
  gender?: string | null;
  workEmail: string;
  personalEmail?: string | null;
  phone: string;
  alternatePhone?: string | null;
  addressLine1?: string | null;
  addressLine2?: string | null;
  city?: string | null;
  stateCode?: string | null;
  pincode?: string | null;
  departmentId?: string | null;
  departmentName?: string | null;
  designationId?: string | null;
  designationName?: string | null;
  joiningDate: string;
  exitDate?: string | null;
  employmentStatus: EmploymentStatus;
  employmentType: EmploymentType;
  workLocation?: string | null;
  userId?: string | null;
  hasBankAccount: boolean;
  bankAccountMasked?: string | null;
  bankIfsc?: string | null;
  bankAccountHolderName?: string | null;
  hasPan: boolean;
  panMasked?: string | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface EmployeeRequest {
  employeeCode: string;
  firstName: string;
  middleName?: string;
  lastName: string;
  dateOfBirth?: string;
  gender?: string;
  workEmail: string;
  personalEmail?: string;
  phone: string;
  alternatePhone?: string;
  addressLine1?: string;
  addressLine2?: string;
  city?: string;
  stateCode?: string;
  pincode?: string;
  departmentId?: string;
  designationId?: string;
  joiningDate: string;
  exitDate?: string;
  employmentStatus?: EmploymentStatus;
  employmentType?: EmploymentType;
  workLocation?: string;
  userId?: string;
  bankAccountNumber?: string;
  bankIfsc?: string;
  bankAccountHolderName?: string;
  clearBankAccount?: boolean;
  pan?: string;
  clearPan?: boolean;
}

export interface EmployeeStatusRequest {
  employmentStatus: EmploymentStatus;
  exitDate?: string;
}

export interface EmployeeSensitiveDetailsResponse {
  employeeId: string;
  employeeCode: string;
  pan?: string | null;
  bankAccountNumber?: string | null;
  bankIfsc?: string | null;
  bankAccountHolderName?: string | null;
}

export interface PaginatedEmployees {
  content: EmployeeResponse[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export type SalaryComponentCategory = 'EARNING' | 'DEDUCTION' | 'EMPLOYER_CONTRIBUTION';
export type SalaryCalculationMethod = 'FIXED' | 'PERCENT_OF_BASIC';
export type SalaryAssignmentStatus = 'ACTIVE' | 'ENDED' | 'CANCELLED';

export interface SalaryComponentRequest {
  code: string;
  name: string;
  description?: string;
  category: SalaryComponentCategory;
  calculationMethod: SalaryCalculationMethod;
  defaultAmount?: number;
  defaultPercentage?: number;
  taxable?: boolean;
  active?: boolean;
  glAccountId?: string;
}

export interface SalaryComponentResponse {
  id: string;
  organizationId: string;
  code: string;
  name: string;
  description?: string | null;
  category: SalaryComponentCategory;
  calculationMethod: SalaryCalculationMethod;
  defaultAmount?: number | null;
  defaultPercentage?: number | null;
  taxable: boolean;
  active: boolean;
  glAccountId?: string | null;
  glAccountCode?: string | null;
  glAccountName?: string | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface SalaryStructureLineRequest {
  salaryComponentId: string;
  calculationMethod: SalaryCalculationMethod;
  amount?: number;
  percentage?: number;
  displayOrder?: number;
}

export interface SalaryStructureRequest {
  code: string;
  name: string;
  description?: string;
  active?: boolean;
  lines: SalaryStructureLineRequest[];
}

export interface SalaryStructureLineResponse {
  id: string;
  salaryComponentId: string;
  componentCode: string;
  componentName: string;
  category: SalaryComponentCategory;
  calculationMethod: SalaryCalculationMethod;
  amount?: number | null;
  percentage?: number | null;
  displayOrder: number;
  componentActive: boolean;
}

export interface SalaryStructureResponse {
  id: string;
  organizationId: string;
  code: string;
  name: string;
  description?: string | null;
  active: boolean;
  lines: SalaryStructureLineResponse[];
  createdAt?: string;
  updatedAt?: string;
}

export interface EmployeeSalaryAssignmentRequest {
  salaryStructureId: string;
  effectiveFrom: string;
  effectiveTo?: string;
  notes?: string;
}

export interface EmployeeSalaryAssignmentEndRequest {
  effectiveTo: string;
}

export interface EmployeeSalaryAssignmentLineResponse {
  id: string;
  salaryComponentId: string;
  componentCode: string;
  componentName: string;
  category: SalaryComponentCategory;
  calculationMethod: SalaryCalculationMethod;
  taxable: boolean;
  amount?: number | null;
  percentage?: number | null;
  displayOrder: number;
  glAccountId?: string | null;
}

export interface EmployeeSalaryAssignmentResponse {
  id: string;
  organizationId: string;
  employeeId: string;
  salaryStructureId: string;
  structureCode: string;
  structureName: string;
  effectiveFrom: string;
  effectiveTo?: string | null;
  status: SalaryAssignmentStatus;
  notes?: string | null;
  lines: EmployeeSalaryAssignmentLineResponse[];
  createdAt?: string;
  updatedAt?: string;
}

export interface CoaAccountOption {
  id: string;
  accountCode: string;
  accountName: string;
  accountType: string;
  active?: boolean;
  isActive?: boolean;
}

export type PayrollPeriodStatus = 'OPEN' | 'CLOSED';
export type PayrollRunStatus = 'DRAFT' | 'CALCULATED' | 'SUBMITTED' | 'APPROVED' | 'FINALIZED' | 'CANCELLED';
export type PayrollItemCalculationStatus = 'CALCULATED' | 'FAILED';

export interface PayrollPeriodRequest {
  payrollYear: number;
  payrollMonth: number;
  periodName?: string;
}

export interface PayrollPeriodResponse {
  id: string;
  organizationId: string;
  periodName: string;
  payrollYear: number;
  payrollMonth: number;
  periodStart: string;
  periodEnd: string;
  status: PayrollPeriodStatus;
  createdAt?: string;
  updatedAt?: string;
}

export interface PayrollRunCreateRequest {
  payrollPeriodId: string;
}

export interface PayrollReasonRequest {
  reason: string;
}

export interface PayrollRunItemLineResponse {
  id: string;
  assignmentId?: string | null;
  segmentStart: string;
  segmentEnd: string;
  segmentDays: number;
  salaryComponentId: string;
  componentCode: string;
  componentName: string;
  category: SalaryComponentCategory;
  calculationMethod: SalaryCalculationMethod;
  taxable: boolean;
  configuredAmount?: number | null;
  configuredPercentage?: number | null;
  calculatedAmount: number;
  glAccountId?: string | null;
  displayOrder: number;
}

export interface PayrollRunItemResponse {
  id: string;
  payrollRunId: string;
  employeeId: string;
  employeeCode: string;
  employeeName: string;
  primaryAssignmentId?: string | null;
  salaryStructureId?: string | null;
  structureCode?: string | null;
  eligibleDays: number;
  totalPeriodDays: number;
  totalEarnings: number;
  totalDeductions: number;
  totalEmployerContributions: number;
  netPayable: number;
  taxableEarnings: number;
  calculationStatus: PayrollItemCalculationStatus;
  errorMessage?: string | null;
  lines: PayrollRunItemLineResponse[];
}

export interface PayrollRunResponse {
  id: string;
  organizationId: string;
  payrollPeriodId: string;
  periodName: string;
  periodStart: string;
  periodEnd: string;
  runNumber: number;
  status: PayrollRunStatus;
  employeeCount: number;
  failedCount: number;
  totalEarnings: number;
  totalDeductions: number;
  totalEmployerContributions: number;
  totalNetPayable: number;
  totalTaxableEarnings: number;
  calculatedAt?: string | null;
  submittedAt?: string | null;
  approvedAt?: string | null;
  finalizedAt?: string | null;
  cancelledAt?: string | null;
  rejectionReason?: string | null;
  cancellationReason?: string | null;
  createdAt?: string;
  updatedAt?: string;
}

export type PayrollAccountingStatus = 'POSTED' | 'REVERSED';
export type PayrollPaymentStatus = 'POSTED' | 'REVERSED';

export interface PayrollAccrualPostRequest {
  postingDate?: string;
  netSalaryPayableAccountId: string;
  employerContributionExpenseAccountId?: string;
  employerContributionPayableAccountId?: string;
  narration?: string;
}

export interface PayrollAccountingRecordResponse {
  id: string;
  organizationId: string;
  payrollRunId: string;
  periodName?: string | null;
  runNumber: number;
  journalEntryId: string;
  journalEntryNumber?: string | null;
  accountingPeriodId?: string | null;
  postingDate: string;
  postingStatus: PayrollAccountingStatus;
  netSalaryPayableAccountId: string;
  netSalaryPayableAccountCode?: string | null;
  netSalaryPayableAccountName?: string | null;
  employerContribExpenseAccountId?: string | null;
  employerContribPayableAccountId?: string | null;
  totalSalaryExpense: number;
  totalEmployerContribExpense: number;
  totalNetSalaryPayable: number;
  totalEmployeeDeductionLiability: number;
  totalEmployerContribPayable: number;
  totalDebit: number;
  totalCredit: number;
  postedBy?: string | null;
  postedAt: string;
  reversalJournalEntryId?: string | null;
  reversedBy?: string | null;
  reversedAt?: string | null;
  reversalReason?: string | null;
}

export interface PayrollDisbursementRequest {
  payrollRunId: string;
  payrollRunItemId: string;
  paymentAccountId: string;
  paymentAmount: number;
  paymentDate: string;
  paymentReference?: string;
  narration?: string;
}

export interface PayrollPaymentAllocationResponse {
  id: string;
  organizationId: string;
  payrollRunId: string;
  payrollRunItemId: string;
  employeeId: string;
  employeeCode?: string | null;
  employeeName?: string | null;
  payrollAccountingRecordId: string;
  paymentVoucherId: string;
  paymentVoucherNumber?: string | null;
  paymentAccountId: string;
  paymentAccountCode?: string | null;
  paymentAccountName?: string | null;
  paymentAmount: number;
  paymentDate: string;
  paymentReference?: string | null;
  status: PayrollPaymentStatus;
  reversalVoucherId?: string | null;
  reversalJournalEntryId?: string | null;
  reversedAt?: string | null;
  reversalReason?: string | null;
}

export interface PayrollEmployeePayableResponse {
  payrollRunId: string;
  payrollRunItemId: string;
  employeeId: string;
  employeeCode: string;
  employeeName: string;
  netPayable: number;
  paidAmount: number;
  reversedAmount: number;
  outstandingPayable: number;
  fullyPaid: boolean;
}

export interface PayrollReconciliationEmployeeRow {
  payrollRunItemId: string;
  employeeId: string;
  employeeCode: string;
  employeeName: string;
  netPayable: number;
  effectivePaid: number;
  reversedPayments: number;
  outstandingPayable: number;
}

export interface PayrollReconciliationResponse {
  payrollRunId: string;
  periodName?: string | null;
  runNumber: number;
  runStatus: PayrollRunStatus;
  accrualStatus?: PayrollAccountingStatus | null;
  journalEntryId?: string | null;
  journalEntryNumber?: string | null;
  finalizedPayrollTotal: number;
  accruedSalaryExpense: number;
  accruedEmployerContribExpense: number;
  accruedNetSalaryPayable: number;
  accruedEmployeeDeductionLiability: number;
  accruedEmployerContribPayable: number;
  totalPayments: number;
  reversedPayments: number;
  outstandingSalaryPayable: number;
  reconciliationDifference: number;
  employees: PayrollReconciliationEmployeeRow[];
}

export type TaxRegime = 'OLD_REGIME' | 'NEW_REGIME';
export type TaxConfigStatus = 'DRAFT' | 'ACTIVE' | 'ARCHIVED';
export type TaxRuleType = 'SURCHARGE_SLAB' | 'DEDUCTION_LIMIT' | 'EXEMPTION_LIMIT';
export type TaxDeclarationCategoryType = 'DEDUCTION' | 'EXEMPTION' | 'PREVIOUS_EMPLOYER' | 'OTHER_INCOME';
export type TaxDeclarationStatus = 'DRAFT' | 'SUBMITTED' | 'APPROVED' | 'REJECTED';

export interface TaxSlabDto {
  id?: string;
  lowerBound: number;
  upperBound?: number | null;
  taxRatePercent: number;
  displayOrder: number;
}

export interface TaxRuleDto {
  id?: string;
  ruleType: TaxRuleType;
  categoryCode: string;
  categoryName?: string | null;
  thresholdFrom?: number | null;
  thresholdTo?: number | null;
  ratePercent?: number | null;
  maxLimitAmount?: number | null;
  requiresApproval: boolean;
  displayOrder: number;
}

export interface PayrollTaxConfigRequest {
  financialYear: string;
  assessmentYear?: string;
  regime: TaxRegime;
  effectiveStartDate: string;
  effectiveEndDate: string;
  standardDeduction: number;
  rebateEnabled: boolean;
  rebateIncomeLimit?: number | null;
  rebateMaxAmount?: number | null;
  surchargeEnabled: boolean;
  marginalReliefEnabled: boolean;
  cessRatePercent: number;
  roundingMode?: string;
  roundingScale?: number;
  sampleConfig?: boolean;
  unsupportedRuleFlag?: boolean;
  unsupportedRuleNote?: string;
  slabs: TaxSlabDto[];
  rules: TaxRuleDto[];
}

export interface PayrollTaxConfigResponse extends PayrollTaxConfigRequest {
  id: string;
  organizationId: string;
  configVersion: number;
  status: TaxConfigStatus;
  approvedAt?: string | null;
  archivedAt?: string | null;
  createdAt?: string;
}

export interface EmployeeTaxRegimeSelectionRequest {
  employeeId: string;
  financialYear: string;
  regime: TaxRegime;
  notes?: string;
}

export interface EmployeeTaxRegimeSelectionResponse {
  id: string;
  employeeId: string;
  employeeCode?: string | null;
  employeeName?: string | null;
  financialYear: string;
  regime: TaxRegime;
  status: 'ACTIVE' | 'SUPERSEDED';
  selectedAt: string;
  notes?: string | null;
}

export interface EmployeeTaxDeclarationRequest {
  employeeId: string;
  financialYear: string;
  categoryCode: string;
  categoryType: TaxDeclarationCategoryType;
  declaredAmount: number;
  previousEmployerTds?: number;
  description?: string;
}

export interface EmployeeTaxDeclarationResponse {
  id: string;
  employeeId: string;
  employeeCode?: string | null;
  employeeName?: string | null;
  financialYear: string;
  categoryCode: string;
  categoryType: TaxDeclarationCategoryType;
  declaredAmount: number;
  approvedAmount?: number | null;
  previousEmployerTds?: number | null;
  description?: string | null;
  status: TaxDeclarationStatus;
  rejectionReason?: string | null;
  createdAt?: string;
}

export interface PayrollTdsEstimateRequest {
  employeeId: string;
  financialYear: string;
  remainingPeriods?: number;
}

export interface PayrollTdsCalculationResponse {
  id: string;
  employeeId: string;
  employeeCode?: string | null;
  employeeName?: string | null;
  financialYear: string;
  regime: TaxRegime;
  configVersion: number;
  projectedAnnualGross: number;
  projectedTaxableSalary: number;
  eligibleDeductions: number;
  exemptions: number;
  taxableIncome: number;
  taxBeforeRebate: number;
  rebateAmount: number;
  surchargeAmount: number;
  marginalReliefAmount: number;
  cessAmount: number;
  annualEstimatedTax: number;
  tdsAlreadyDeducted: number;
  remainingEstimatedTax: number;
  remainingPeriods: number;
  suggestedMonthlyTds: number;
  calculationStatus: PayrollItemCalculationStatus;
  calculatedAt: string;
}

export interface PayrollReportSummaryResponse {
  financialYear?: string | null;
  totalRuns: number;
  draftOrCalculatedRuns: number;
  approvedRuns: number;
  finalizedRuns: number;
  cancelledRuns: number;
  totalGrossEarnings: number;
  totalEmployeeDeductions: number;
  totalEmployerContributions: number;
  totalNetPayable: number;
  totalAccruedNetPayable: number;
  totalPostedPayments: number;
  totalReversedPayments: number;
  outstandingSalaryPayable: number;
  totalEstimatedAnnualTds: number;
  totalActualTdsDeducted: number;
  regimeDistribution: Record<string, number>;
  activeEmployees: number;
  joiningsInPeriod: number;
  exitsInPeriod: number;
}

export interface PayrollRegisterRowResponse {
  payrollRunItemId: string;
  payrollRunId: string;
  employeeId: string;
  employeeCode: string;
  employeeName: string;
  departmentName?: string | null;
  designationName?: string | null;
  structureCode?: string | null;
  eligibleDays: number;
  totalPeriodDays: number;
  totalEarnings: number;
  totalDeductions: number;
  employerContributions: number;
  netPayable: number;
  actualTdsDeducted: number;
  calculationStatus: PayrollItemCalculationStatus;
  runStatus: PayrollRunStatus;
}

export interface PaginatedPayrollRegister {
  content: PayrollRegisterRowResponse[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface PayrollGroupSummaryRow {
  groupId?: string | null;
  groupCode: string;
  groupName: string;
  employeeCount: number;
  totalEarnings: number;
  totalDeductions: number;
  totalEmployerContributions: number;
  totalNetPayable: number;
}

export interface PayrollComponentSummaryRow {
  componentCode: string;
  componentName: string;
  category: SalaryComponentCategory;
  totalAmount: number;
}

export interface PayrollTdsReportRow {
  employeeId: string;
  employeeCode: string;
  employeeName: string;
  financialYear: string;
  regime?: TaxRegime | null;
  projectedAnnualGross: number;
  taxableIncome: number;
  annualEstimatedTax: number;
  tdsAlreadyDeducted: number;
  suggestedMonthlyTds: number;
  actualRunTdsDeducted: number;
  remainingEstimatedTax: number;
}

export interface EmployeeJoiningExitRow {
  employeeId: string;
  employeeCode: string;
  employeeName: string;
  departmentName?: string | null;
  designationName?: string | null;
  joiningDate?: string | null;
  exitDate?: string | null;
  employmentStatus: EmploymentStatus;
  employmentType: EmploymentType;
}

export interface EmployeeSalaryStatementResponse {
  organizationName: string;
  organizationGstin?: string | null;
  payrollRunId: string;
  employeeId: string;
  employeeCode: string;
  employeeName: string;
  departmentName?: string | null;
  designationName?: string | null;
  periodName: string;
  periodStart: string;
  periodEnd: string;
  eligibleDays: number;
  totalPeriodDays: number;
  runStatus: PayrollRunStatus;
  finalizedAt?: string | null;
  generatedAt: string;
  grossEarnings: number;
  totalDeductions: number;
  employerContributions: number;
  netSalary: number;
  tdsDeducted: number;
  earningsLines: PayrollRunItemLineResponse[];
  deductionLines: PayrollRunItemLineResponse[];
  employerContributionLines: PayrollRunItemLineResponse[];
}

export interface PayrollAuditActivityRow {
  id: string;
  eventType: string;
  description: string;
  actorEmail?: string | null;
  createdAt: string;
}

export type ExpenseClaimStatus =
  | 'DRAFT'
  | 'SUBMITTED'
  | 'APPROVED'
  | 'REJECTED'
  | 'CANCELLED'
  | 'ACCRUED'
  | 'PARTIALLY_PAID'
  | 'PAID';
export type ExpenseAccountingStatus = 'POSTED' | 'REVERSED';
export type ExpenseReimbursementStatus = 'POSTED' | 'REVERSED';

export interface ExpenseCategoryRequest {
  code: string;
  name: string;
  description?: string;
  glAccountId: string;
  perClaimLimit?: number | null;
  monthlyLimit?: number | null;
  active: boolean;
}

export interface ExpenseCategoryResponse {
  id: string;
  organizationId: string;
  code: string;
  name: string;
  description?: string | null;
  glAccountId: string;
  glAccountCode?: string | null;
  glAccountName?: string | null;
  perClaimLimit?: number | null;
  monthlyLimit?: number | null;
  active: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface ExpenseClaimLineRequest {
  expenseCategoryId: string;
  expenseDate: string;
  merchantName?: string;
  description?: string;
  amount: number;
  vendorGstin?: string;
  gstAmount?: number | null;
  invoiceReference?: string;
}

export interface ExpenseClaimLineResponse {
  id: string;
  expenseCategoryId: string;
  categoryCode?: string | null;
  categoryName?: string | null;
  glAccountId: string;
  expenseDate: string;
  merchantName?: string | null;
  description?: string | null;
  amount: number;
  vendorGstin?: string | null;
  gstAmount?: number | null;
  invoiceReference?: string | null;
  displayOrder: number;
}

export interface ExpenseClaimRequest {
  employeeId: string;
  claimDate: string;
  description?: string;
  lines: ExpenseClaimLineRequest[];
}

export interface ExpenseClaimResponse {
  id: string;
  organizationId: string;
  employeeId: string;
  employeeCode?: string | null;
  employeeName?: string | null;
  claimNumber: string;
  claimDate: string;
  accountingPeriodId?: string | null;
  description?: string | null;
  totalAmount: number;
  status: ExpenseClaimStatus;
  submittedAt?: string | null;
  approvedBy?: string | null;
  approvedAt?: string | null;
  rejectedBy?: string | null;
  rejectedAt?: string | null;
  rejectionReason?: string | null;
  cancelledBy?: string | null;
  cancelledAt?: string | null;
  cancellationReason?: string | null;
  accruedAt?: string | null;
  accruedAmount?: number | null;
  paidAmount?: number | null;
  outstandingAmount?: number | null;
  version: number;
  lines: ExpenseClaimLineResponse[];
  createdAt?: string;
}

export interface PaginatedExpenseClaims {
  content: ExpenseClaimResponse[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface ExpenseDecisionRequest {
  reason: string;
}

export interface ExpenseAccrualRequest {
  payableAccountId: string;
  postingDate?: string;
}

export interface ExpenseAccountingRecordResponse {
  id: string;
  organizationId: string;
  expenseClaimId: string;
  claimNumber?: string | null;
  employeeId?: string | null;
  employeeCode?: string | null;
  employeeName?: string | null;
  journalEntryId: string;
  journalEntryNumber?: string | null;
  accountingPeriodId?: string | null;
  postingDate: string;
  payableAccountId: string;
  payableAccountCode?: string | null;
  payableAccountName?: string | null;
  accruedAmount: number;
  accountingStatus: ExpenseAccountingStatus;
  postedBy?: string | null;
  postedAt?: string | null;
  reversalJournalEntryId?: string | null;
  reversalJournalEntryNumber?: string | null;
  reversedBy?: string | null;
  reversedAt?: string | null;
  reversalReason?: string | null;
  paidAmount?: number | null;
  outstandingAmount?: number | null;
  canReverse: boolean;
  version: number;
}

export interface ExpenseReimbursementRequest {
  expenseClaimId: string;
  paymentAccountId: string;
  paymentAmount: number;
  paymentDate: string;
  paymentReference?: string;
  narration?: string;
}

export interface ExpenseReimbursementAllocationResponse {
  id: string;
  organizationId: string;
  expenseClaimId: string;
  claimNumber?: string | null;
  employeeId?: string | null;
  employeeCode?: string | null;
  employeeName?: string | null;
  expenseAccountingRecordId: string;
  paymentVoucherId: string;
  paymentVoucherNumber?: string | null;
  paymentAccountId: string;
  paymentAccountCode?: string | null;
  paymentAccountName?: string | null;
  paymentAmount: number;
  paymentDate: string;
  paymentReference?: string | null;
  status: ExpenseReimbursementStatus;
  reversalVoucherId?: string | null;
  reversalJournalEntryId?: string | null;
  reversedBy?: string | null;
  reversedAt?: string | null;
  reversalReason?: string | null;
  createdAt?: string | null;
}

export interface ExpenseReconciliationSummaryResponse {
  expenseClaimId: string;
  claimNumber: string;
  claimStatus: ExpenseClaimStatus;
  accountingStatus?: ExpenseAccountingStatus | null;
  accruedAmount: number;
  totalPaidAmount: number;
  outstandingPayable: number;
}

export interface ExpenseSummaryReportResponse {
  totalClaimsSubmitted: number;
  totalClaimsApproved: number;
  totalClaimsRejected: number;
  totalClaimsAccrued: number;
  totalClaimsPartiallyPaid: number;
  totalClaimsPaid: number;
  totalSubmittedAmount: number;
  totalApprovedAmount: number;
  totalAccruedAmount: number;
  totalPaidAmount: number;
  totalOutstandingPayable: number;
  totalReversedAccrualsCount: number;
  totalReversedAccrualsAmount: number;
  totalReversedPaymentsCount: number;
  totalReversedPaymentsAmount: number;
}

export interface ExpenseGroupReportRow {
  groupId?: string | null;
  groupCode: string;
  groupName: string;
  secondaryLabel?: string | null;
  employeeCount: number;
  claimCount: number;
  submittedAmount: number;
  approvedAmount: number;
  accruedAmount: number;
  paidAmount: number;
  outstandingAmount: number;
}

export interface ExpenseClaimRegisterRow {
  claimId: string;
  claimNumber: string;
  employeeId: string;
  employeeCode: string;
  employeeName: string;
  departmentName: string;
  claimDate: string;
  submittedAt?: string | null;
  totalAmount: number;
  status: ExpenseClaimStatus;
  approvedBy?: string | null;
  approvedAt?: string | null;
  rejectionReason?: string | null;
  accountingStatus?: ExpenseAccountingStatus | null;
  journalEntryNumber?: string | null;
  accruedAmount: number;
  paidAmount: number;
  outstandingAmount: number;
  paymentStatus: string;
}

export interface PaginatedExpenseClaimRegister {
  content: ExpenseClaimRegisterRow[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface ExpenseAgingBucketRow {
  bucketLabel: string;
  claimCount: number;
  outstandingAmount: number;
}

export interface ExpenseAgingReportResponse {
  asOfDate: string;
  agingBasis: string;
  totalOutstandingPayable: number;
  buckets: ExpenseAgingBucketRow[];
  claims: ExpenseClaimRegisterRow[];
}

export interface ExpenseReconciliationMismatchRow {
  claimId: string;
  claimNumber: string;
  claimStatus: ExpenseClaimStatus;
  accountingStatus?: ExpenseAccountingStatus | null;
  claimTotal: number;
  accruedAmount: number;
  paidAmount: number;
  outstandingAmount: number;
  issueType: string;
  issueDescription: string;
}

export interface ExpenseAccountingReconciliationResponse {
  approvedAwaitingAccrualCount: number;
  approvedAwaitingAccrualAmount: number;
  postedAccrualsCount: number;
  postedAccrualsAmount: number;
  reversedAccrualsCount: number;
  reversedAccrualsAmount: number;
  postedAllocationsCount: number;
  postedAllocationsAmount: number;
  reversedAllocationsCount: number;
  reversedAllocationsAmount: number;
  outstandingPayable: number;
  mismatches: ExpenseReconciliationMismatchRow[];
}

export type LeaveAccrualFrequency = 'ANNUAL' | 'MONTHLY' | 'QUARTERLY' | 'NONE';
export type LeaveSession = 'FULL' | 'FIRST_HALF' | 'SECOND_HALF';
export type LeaveApplicationStatus = 'DRAFT' | 'SUBMITTED' | 'APPROVED' | 'REJECTED' | 'CANCELLED';

export interface LeaveTypeRequest {
  code: string;
  name: string;
  description?: string;
  paid: boolean;
  allowHalfDay: boolean;
  requiresApproval: boolean;
  carryForwardAllowed: boolean;
  maxCarryForwardDays?: number | null;
  encashable: boolean;
  allowNegativeBalance: boolean;
  active: boolean;
}

export interface LeaveTypeResponse extends LeaveTypeRequest {
  id: string;
  organizationId: string;
  version: number;
}

export interface LeavePolicyRequest {
  leaveTypeId: string;
  policyName: string;
  effectiveFrom: string;
  effectiveTo?: string | null;
  annualEntitlementDays: number;
  accrualFrequency: LeaveAccrualFrequency;
  maxConsecutiveDays?: number | null;
  employmentType?: EmploymentType | null;
  departmentId?: string | null;
  carryForwardAllowed: boolean;
  maxCarryForwardDays?: number | null;
  active: boolean;
}

export interface LeavePolicyResponse extends LeavePolicyRequest {
  id: string;
  organizationId: string;
  leaveTypeCode?: string | null;
  leaveTypeName?: string | null;
  departmentName?: string | null;
  version: number;
}

export interface LeaveBalanceResponse {
  id: string;
  organizationId: string;
  employeeId: string;
  employeeCode?: string | null;
  employeeName?: string | null;
  leaveTypeId: string;
  leaveTypeCode?: string | null;
  leaveTypeName?: string | null;
  paid: boolean;
  allowNegativeBalance: boolean;
  leaveYear: number;
  openingBalance: number;
  accruedDays: number;
  usedDays: number;
  pendingDays: number;
  lapsedDays: number;
  closingBalance: number;
  availableDays: number;
}

export interface LeaveApplicationRequest {
  employeeId?: string;
  leaveTypeId: string;
  startDate: string;
  endDate: string;
  startSession: LeaveSession;
  endSession: LeaveSession;
  reason?: string;
}

export interface LeaveApplicationResponse {
  id: string;
  organizationId: string;
  employeeId: string;
  employeeCode?: string | null;
  employeeName?: string | null;
  leaveTypeId: string;
  leaveTypeCode?: string | null;
  leaveTypeName?: string | null;
  paid: boolean;
  applicationNumber: string;
  startDate: string;
  endDate: string;
  startSession: LeaveSession;
  endSession: LeaveSession;
  totalDays: number;
  reason?: string | null;
  status: LeaveApplicationStatus;
  submittedAt?: string | null;
}

export interface PaginatedLeaveApplications {
  content: LeaveApplicationResponse[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}
