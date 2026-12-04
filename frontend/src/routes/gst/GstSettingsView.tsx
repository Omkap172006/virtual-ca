import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { ChartOfAccount } from '../../types/accounting';
import {
  GstFilingFrequency,
  GstRegistrationType,
  GstSettings,
  GstSettingsRequest,
  GstinValidationResponse,
} from '../../types/gst';

interface GstSettingsViewProps {
  settings: GstSettings | null;
  accounts: ChartOfAccount[];
  onValidateGstin: (gstin: string) => Promise<GstinValidationResponse>;
  onSaveSettings: (payload: GstSettingsRequest) => Promise<void>;
}

const REGISTRATION_TYPES: GstRegistrationType[] = [
  'REGULAR',
  'COMPOSITION',
  'UNREGISTERED',
  'SEZ',
  'ISD',
  'CASUAL',
];

const FILING_FREQUENCIES: GstFilingFrequency[] = ['MONTHLY', 'QUARTERLY'];

export const GstSettingsView: React.FC<GstSettingsViewProps> = ({
  settings,
  accounts,
  onValidateGstin,
  onSaveSettings,
}) => {
  const { t } = useTranslation();

  const [gstin, setGstin] = useState('');
  const [legalName, setLegalName] = useState('');
  const [tradeName, setTradeName] = useState('');
  const [stateCode, setStateCode] = useState('');
  const [registrationType, setRegistrationType] = useState<GstRegistrationType>('REGULAR');
  const [effectiveFrom, setEffectiveFrom] = useState('');
  const [filingFrequency, setFilingFrequency] = useState<GstFilingFrequency>('MONTHLY');

  const [outputCgstAccountId, setOutputCgstAccountId] = useState('');
  const [outputSgstAccountId, setOutputSgstAccountId] = useState('');
  const [outputIgstAccountId, setOutputIgstAccountId] = useState('');
  const [outputCessAccountId, setOutputCessAccountId] = useState('');
  const [inputCgstAccountId, setInputCgstAccountId] = useState('');
  const [inputSgstAccountId, setInputSgstAccountId] = useState('');
  const [inputIgstAccountId, setInputIgstAccountId] = useState('');
  const [inputCessAccountId, setInputCessAccountId] = useState('');

  const [validating, setValidating] = useState(false);
  const [validationResult, setValidationResult] = useState<GstinValidationResponse | null>(null);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  useEffect(() => {
    if (settings) {
      setGstin(settings.gstin || '');
      setLegalName(settings.legalName || '');
      setTradeName(settings.tradeName || '');
      setStateCode(settings.stateCode || '');
      setRegistrationType(settings.registrationType || 'REGULAR');
      setEffectiveFrom(settings.effectiveFrom || '');
      setFilingFrequency(settings.filingFrequency || 'MONTHLY');
      setOutputCgstAccountId(settings.outputCgstAccountId || '');
      setOutputSgstAccountId(settings.outputSgstAccountId || '');
      setOutputIgstAccountId(settings.outputIgstAccountId || '');
      setOutputCessAccountId(settings.outputCessAccountId || '');
      setInputCgstAccountId(settings.inputCgstAccountId || '');
      setInputSgstAccountId(settings.inputSgstAccountId || '');
      setInputIgstAccountId(settings.inputIgstAccountId || '');
      setInputCessAccountId(settings.inputCessAccountId || '');
    } else {
      setGstin('');
      setLegalName('');
      setTradeName('');
      setStateCode('');
      setRegistrationType('REGULAR');
      setEffectiveFrom('');
      setFilingFrequency('MONTHLY');
      setOutputCgstAccountId('');
      setOutputSgstAccountId('');
      setOutputIgstAccountId('');
      setOutputCessAccountId('');
      setInputCgstAccountId('');
      setInputSgstAccountId('');
      setInputIgstAccountId('');
      setInputCessAccountId('');
    }
    setValidationResult(null);
  }, [settings]);

  const handleValidateGstin = async () => {
    setError(null);
    setSuccess(null);
    setValidating(true);
    try {
      const res = await onValidateGstin(gstin);
      setValidationResult(res);
      if (res.valid) {
        if (res.normalizedGstin) setGstin(res.normalizedGstin);
        if (res.stateCode) setStateCode(res.stateCode);
      }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to validate GSTIN');
    } finally {
      setValidating(false);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setSuccess(null);
    setSaving(true);
    try {
      await onSaveSettings({
        gstin: gstin.trim().toUpperCase(),
        legalName: legalName.trim(),
        tradeName: tradeName.trim() || undefined,
        stateCode: stateCode.trim() || undefined,
        registrationType,
        effectiveFrom,
        filingFrequency,
        outputCgstAccountId: outputCgstAccountId || null,
        outputSgstAccountId: outputSgstAccountId || null,
        outputIgstAccountId: outputIgstAccountId || null,
        outputCessAccountId: outputCessAccountId || null,
        inputCgstAccountId: inputCgstAccountId || null,
        inputSgstAccountId: inputSgstAccountId || null,
        inputIgstAccountId: inputIgstAccountId || null,
        inputCessAccountId: inputCessAccountId || null,
        isActive: true,
      });
      setSuccess(t('gst.settings.savedSuccess', 'GST settings saved successfully.'));
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save GST settings');
    } finally {
      setSaving(false);
    }
  };

  const renderAccountSelect = (
    id: string,
    label: string,
    value: string,
    onChange: (val: string) => void
  ) => (
    <div className="form-group">
      <label htmlFor={id}>{label}</label>
      <select id={id} value={value} onChange={(e) => onChange(e.target.value)}>
        <option value="">{t('none', 'None')}</option>
        {accounts.map((acc) => (
          <option key={acc.id} value={acc.id}>
            {acc.accountCode} - {acc.accountName} ({acc.accountType})
          </option>
        ))}
      </select>
    </div>
  );

  return (
    <div className="content-card">
      <h3>{t('gst.settings.title', 'Organization GST Registration')}</h3>

      {error && (
        <div className="message error" role="alert">
          {error}
        </div>
      )}
      {success && (
        <div className="message success" role="status">
          {success}
        </div>
      )}

      <form onSubmit={handleSubmit} className="org-form">
        <div className="form-row">
          <div className="form-group" style={{ flex: 2 }}>
            <label htmlFor="gst-gstin">{t('gst.settings.gstin', 'GSTIN')} *</label>
            <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
              <input
                id="gst-gstin"
                type="text"
                maxLength={15}
                value={gstin}
                onChange={(e) => {
                  setGstin(e.target.value.toUpperCase());
                  setValidationResult(null);
                }}
                placeholder="27AAACP1234A1Z5"
                required
                style={{ flex: 1, minWidth: '180px' }}
              />
              <button
                type="button"
                className="btn-secondary"
                onClick={handleValidateGstin}
                disabled={validating || !gstin.trim()}
              >
                {validating
                  ? t('gst.settings.validating', 'Validating...')
                  : t('gst.settings.validateBtn', 'Validate GSTIN')}
              </button>
            </div>
            {validationResult && (
              <div
                className={`message ${validationResult.valid ? 'success' : 'error'}`}
                style={{ marginTop: '8px', marginBottom: 0 }}
                role="status"
              >
                {validationResult.message}
                {validationResult.valid && validationResult.pan ? ` (PAN: ${validationResult.pan})` : ''}
              </div>
            )}
          </div>

          <div className="form-group" style={{ flex: 1 }}>
            <label htmlFor="gst-state-code">{t('gst.settings.stateCode', 'State Code (2-digit)')}</label>
            <input
              id="gst-state-code"
              type="text"
              maxLength={2}
              value={stateCode}
              onChange={(e) => setStateCode(e.target.value)}
              placeholder="27"
            />
          </div>
        </div>

        <div className="form-row">
          <div className="form-group">
            <label htmlFor="gst-legal-name">{t('gst.settings.legalName', 'Legal Name')} *</label>
            <input
              id="gst-legal-name"
              type="text"
              value={legalName}
              onChange={(e) => setLegalName(e.target.value)}
              required
            />
          </div>
          <div className="form-group">
            <label htmlFor="gst-trade-name">{t('gst.settings.tradeName', 'Trade Name (Optional)')}</label>
            <input
              id="gst-trade-name"
              type="text"
              value={tradeName}
              onChange={(e) => setTradeName(e.target.value)}
            />
          </div>
        </div>

        <div className="form-row">
          <div className="form-group">
            <label htmlFor="gst-reg-type">{t('gst.settings.registrationType', 'Registration Type')} *</label>
            <select
              id="gst-reg-type"
              value={registrationType}
              onChange={(e) => setRegistrationType(e.target.value as GstRegistrationType)}
            >
              {REGISTRATION_TYPES.map((rt) => (
                <option key={rt} value={rt}>
                  {rt}
                </option>
              ))}
            </select>
          </div>
          <div className="form-group">
            <label htmlFor="gst-effective-from">{t('gst.settings.effectiveFrom', 'Registration Effective Date')} *</label>
            <input
              id="gst-effective-from"
              type="date"
              value={effectiveFrom}
              onChange={(e) => setEffectiveFrom(e.target.value)}
              required
            />
          </div>
          <div className="form-group">
            <label htmlFor="gst-filing-freq">{t('gst.settings.filingFrequency', 'Filing Frequency')} *</label>
            <select
              id="gst-filing-freq"
              value={filingFrequency}
              onChange={(e) => setFilingFrequency(e.target.value as GstFilingFrequency)}
            >
              {FILING_FREQUENCIES.map((freq) => (
                <option key={freq} value={freq}>
                  {freq}
                </option>
              ))}
            </select>
          </div>
        </div>

        <h4 style={{ marginTop: '20px', marginBottom: '12px' }}>
          {t('gst.settings.ledgerMappings', 'GST Ledger Account Mappings')}
        </h4>
        <div className="form-row">
          {renderAccountSelect('gst-out-cgst', t('gst.settings.outputCgst', 'Output CGST Account'), outputCgstAccountId, setOutputCgstAccountId)}
          {renderAccountSelect('gst-out-sgst', t('gst.settings.outputSgst', 'Output SGST Account'), outputSgstAccountId, setOutputSgstAccountId)}
        </div>
        <div className="form-row">
          {renderAccountSelect('gst-out-igst', t('gst.settings.outputIgst', 'Output IGST Account'), outputIgstAccountId, setOutputIgstAccountId)}
          {renderAccountSelect('gst-out-cess', t('gst.settings.outputCess', 'Output Cess Account'), outputCessAccountId, setOutputCessAccountId)}
        </div>
        <div className="form-row">
          {renderAccountSelect('gst-in-cgst', t('gst.settings.inputCgst', 'Input CGST (ITC) Account'), inputCgstAccountId, setInputCgstAccountId)}
          {renderAccountSelect('gst-in-sgst', t('gst.settings.inputSgst', 'Input SGST (ITC) Account'), inputSgstAccountId, setInputSgstAccountId)}
        </div>
        <div className="form-row">
          {renderAccountSelect('gst-in-igst', t('gst.settings.inputIgst', 'Input IGST (ITC) Account'), inputIgstAccountId, setInputIgstAccountId)}
          {renderAccountSelect('gst-in-cess', t('gst.settings.inputCess', 'Input Cess (ITC) Account'), inputCessAccountId, setInputCessAccountId)}
        </div>

        <div className="form-actions" style={{ marginTop: '16px' }}>
          <button type="submit" className="btn-primary" disabled={saving}>
            {settings
              ? t('gst.settings.updateBtn', 'Update GST Settings')
              : t('gst.settings.saveBtn', 'Save GST Settings')}
          </button>
        </div>
      </form>
    </div>
  );
};
