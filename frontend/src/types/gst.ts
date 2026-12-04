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
