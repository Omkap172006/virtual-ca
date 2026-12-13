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
