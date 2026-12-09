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
