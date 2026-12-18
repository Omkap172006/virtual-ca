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
