export type ArApPartyType = 'CUSTOMER' | 'SUPPLIER';

export type ArApAgingBucket =
  | 'CURRENT'
  | 'DAYS_1_30'
  | 'DAYS_31_60'
  | 'DAYS_61_90'
  | 'DAYS_OVER_90';

export interface PaginatedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface ArApAgingSummaryDto {
  organizationId: string;
  partyType: ArApPartyType;
  asOfDate: string;
  currency: string;
  totalOutstanding: number;
  totalOverdue: number;
  currentAmount: number;
  days1To30Amount: number;
  days31To60Amount: number;
  days61To90Amount: number;
  daysOver90Amount: number;
  openDocumentCount: number;
  overdueDocumentCount: number;
  partyCount: number;
}

export interface ArApPartyAgingRowDto {
  partyId: string;
  partyType: ArApPartyType;
  partyCode: string;
  partyName: string;
  isMsme: boolean;
  msmeUdyamNumber?: string | null;
  totalOutstanding: number;
  totalOverdue: number;
  currentAmount: number;
  days1To30Amount: number;
  days31To60Amount: number;
  days61To90Amount: number;
  daysOver90Amount: number;
  openDocumentCount: number;
  overdueDocumentCount: number;
  maxDaysOverdue: number;
}

export interface ArApOutstandingDocumentDto {
  documentId: string;
  documentType: string;
  documentNumber: string;
  documentDate: string;
  dueDate?: string | null;
  effectiveDueDate: string;
  dueDateFallbackUsed: boolean;
  partyType: ArApPartyType;
  partyId: string;
  partyName: string;
  reverseCharge: boolean;
  isMsme: boolean;
  msmeUdyamNumber?: string | null;
  originalPartyAmount: number;
  allocatedAmount: number;
  outstandingAmount: number;
  settlementStatus: string;
  daysOverdue: number;
  agingBucket: ArApAgingBucket;
}

export interface ArApAllocationResponse {
  id: string;
  organizationId: string;
  partyType: ArApPartyType;
  customerId?: string | null;
  supplierId?: string | null;
  sourceType: 'VOUCHER' | 'CREDIT_NOTE';
  sourceVoucherId?: string | null;
  sourceGstDocumentId?: string | null;
  targetGstDocumentId: string;
  allocatedAmount: number;
  allocationDate: string;
  status: 'ACTIVE' | 'REVERSED';
  reversalReason?: string | null;
}

export interface ArApPartyAgingDetailDto {
  organizationId: string;
  partyType: ArApPartyType;
  partyId: string;
  partyCode: string;
  partyName: string;
  isMsme: boolean;
  msmeUdyamNumber?: string | null;
  asOfDate: string;
  summary: ArApPartyAgingRowDto;
  openDocuments: PaginatedResponse<ArApOutstandingDocumentDto>;
  settlementHistory: PaginatedResponse<ArApAllocationResponse>;
}

export interface ArApMsmeSupplierRowDto {
  supplierId: string;
  supplierCode: string;
  supplierName: string;
  isMsme: boolean;
  msmeUdyamNumber?: string | null;
  msmeMetadataStatus: string;
  statutoryComplianceStatus: string;
  statutoryNote: string;
  totalOutstanding: number;
  totalOverdue: number;
  earliestDueDate?: string | null;
  maxDaysOverdue: number;
  openDocumentCount: number;
  informationalAlert: boolean;
}

export interface ArApMsmeReportDto {
  organizationId: string;
  asOfDate: string;
  currency: string;
  alertThresholdDays: number;
  totalMsmeSuppliers: number;
  totalMsmeOutstanding: number;
  totalMsmeOverdue: number;
  msmeSuppliersExceedingThreshold: number;
  statutoryDisclaimer: string;
  suppliers: PaginatedResponse<ArApMsmeSupplierRowDto>;
}
