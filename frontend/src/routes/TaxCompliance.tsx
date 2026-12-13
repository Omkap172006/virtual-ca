import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { useApi } from '../hooks/useApi';
import { ChartOfAccount } from '../types/accounting';
import {
  GstHsnSacCode,
  GstHsnSacRequest,
  GstSettings,
  GstSettingsRequest,
  GstTaxRate,
  GstTaxRateRequest,
  GstinValidationResponse,
} from '../types/gst';
import { GstSettingsView } from './gst/GstSettingsView';
import { GstTaxRatesView } from './gst/GstTaxRatesView';
import { GstHsnSacView } from './gst/GstHsnSacView';
import { GstItcView } from './gst/GstItcView';
import { Gstr1View } from './gst/Gstr1View';
import { Gstr3bView } from './gst/Gstr3bView';
import { GstReturnHistoryAndReconView } from './gst/GstReturnHistoryAndReconView';
import { GstEInvoiceView } from './gst/GstEInvoiceView';
import { GstEwayBillView } from './gst/GstEwayBillView';
import { GstComplianceSettingsView } from './gst/GstComplianceSettingsView';

type GstTab =
  | 'settings'
  | 'taxRates'
  | 'hsnSac'
  | 'itc'
  | 'gstr1'
  | 'gstr3b'
  | 'returnHistory'
  | 'eInvoice'
  | 'eWayBill'
  | 'complianceSettings';

export const TaxCompliance: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const { request } = useApi();

  const [activeTab, setActiveTab] = useState<GstTab>('settings');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [settings, setSettings] = useState<GstSettings | null>(null);
  const [accounts, setAccounts] = useState<ChartOfAccount[]>([]);
  const [taxRates, setTaxRates] = useState<GstTaxRate[]>([]);
  const [hsnCodes, setHsnCodes] = useState<GstHsnSacCode[]>([]);

  const loadGstData = useCallback(async () => {
    if (!activeOrgId) return;
    setLoading(true);
    setError(null);
    try {
      const [settingsRes, accountsRes, ratesRes, hsnRes] = await Promise.all([
        request('GET', `/api/gst/settings?organizationId=${activeOrgId}`),
        request('GET', `/api/accounting/accounts?organizationId=${activeOrgId}`),
        request('GET', `/api/gst/tax-rates?organizationId=${activeOrgId}`),
        request('GET', `/api/gst/hsn-sac?organizationId=${activeOrgId}`),
      ]);
      setSettings(settingsRes || null);
      setAccounts(Array.isArray(accountsRes) ? accountsRes : []);
      setTaxRates(Array.isArray(ratesRes) ? ratesRes : []);
      setHsnCodes(Array.isArray(hsnRes) ? hsnRes : []);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load GST data');
    } finally {
      setLoading(false);
    }
  }, [activeOrgId, request]);

  useEffect(() => {
    loadGstData();
  }, [loadGstData]);

  const handleValidateGstin = async (gstin: string): Promise<GstinValidationResponse> => {
    return request('POST', '/api/gst/validate-gstin', { gstin });
  };

  const handleSaveSettings = async (payload: GstSettingsRequest): Promise<void> => {
    if (!activeOrgId) return;
    const saved = await request('PUT', `/api/gst/settings?organizationId=${activeOrgId}`, payload);
    setSettings(saved);
  };

  const handleCreateTaxRate = async (payload: GstTaxRateRequest): Promise<void> => {
    if (!activeOrgId) return;
    await request('POST', `/api/gst/tax-rates?organizationId=${activeOrgId}`, payload);
    const updated = await request('GET', `/api/gst/tax-rates?organizationId=${activeOrgId}`);
    setTaxRates(Array.isArray(updated) ? updated : []);
  };

  const handleUpdateTaxRate = async (id: string, payload: GstTaxRateRequest): Promise<void> => {
    if (!activeOrgId) return;
    await request('PUT', `/api/gst/tax-rates/${id}?organizationId=${activeOrgId}`, payload);
    const updated = await request('GET', `/api/gst/tax-rates?organizationId=${activeOrgId}`);
    setTaxRates(Array.isArray(updated) ? updated : []);
  };

  const handleToggleTaxRateStatus = async (id: string, active: boolean): Promise<void> => {
    if (!activeOrgId) return;
    await request('PATCH', `/api/gst/tax-rates/${id}/status?organizationId=${activeOrgId}&active=${active}`);
    const updated = await request('GET', `/api/gst/tax-rates?organizationId=${activeOrgId}`);
    setTaxRates(Array.isArray(updated) ? updated : []);
  };

  const handleCreateHsnSac = async (payload: GstHsnSacRequest): Promise<void> => {
    if (!activeOrgId) return;
    await request('POST', `/api/gst/hsn-sac?organizationId=${activeOrgId}`, payload);
    const updated = await request('GET', `/api/gst/hsn-sac?organizationId=${activeOrgId}`);
    setHsnCodes(Array.isArray(updated) ? updated : []);
  };

  const handleUpdateHsnSac = async (id: string, payload: GstHsnSacRequest): Promise<void> => {
    if (!activeOrgId) return;
    await request('PUT', `/api/gst/hsn-sac/${id}?organizationId=${activeOrgId}`, payload);
    const updated = await request('GET', `/api/gst/hsn-sac?organizationId=${activeOrgId}`);
    setHsnCodes(Array.isArray(updated) ? updated : []);
  };

  const handleToggleHsnSacStatus = async (id: string, active: boolean): Promise<void> => {
    if (!activeOrgId) return;
    await request('PATCH', `/api/gst/hsn-sac/${id}/status?organizationId=${activeOrgId}&active=${active}`);
    const updated = await request('GET', `/api/gst/hsn-sac?organizationId=${activeOrgId}`);
    setHsnCodes(Array.isArray(updated) ? updated : []);
  };

  if (!activeOrgId) {
    return (
      <div className="content-card">
        <h2>{t('gst.title', 'GST & Tax Compliance')}</h2>
        <p className="content-subtitle">
          {t('gst.selectOrgFirst', 'Please select or create an organization first to configure GST settings.')}
        </p>
      </div>
    );
  }

  return (
    <div className="accounting-container">
      <div className="content-card" style={{ marginBottom: '20px' }}>
        <h2 style={{ marginBottom: '6px' }}>{t('gst.title', 'GST & Tax Compliance')}</h2>
        <p className="content-subtitle" style={{ marginBottom: '16px' }}>
          {t('gst.subtitle', 'Manage GST registration, effective-dated tax slabs, and HSN/SAC master codes.')}
        </p>

        <div className="accounting-tabs" role="tablist">
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'settings'}
            className={`tab-btn ${activeTab === 'settings' ? 'active' : ''}`}
            onClick={() => setActiveTab('settings')}
          >
            {t('gst.tabs.settings', 'GST Settings')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'taxRates'}
            className={`tab-btn ${activeTab === 'taxRates' ? 'active' : ''}`}
            onClick={() => setActiveTab('taxRates')}
          >
            {t('gst.tabs.taxRates', 'Tax Rates')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'hsnSac'}
            className={`tab-btn ${activeTab === 'hsnSac' ? 'active' : ''}`}
            onClick={() => setActiveTab('hsnSac')}
          >
            {t('gst.tabs.hsnSac', 'HSN / SAC Master')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'itc'}
            className={`tab-btn ${activeTab === 'itc' ? 'active' : ''}`}
            onClick={() => setActiveTab('itc')}
          >
            {t('gst.tabs.itc', 'ITC Register & Reconciliation')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'gstr1'}
            className={`tab-btn ${activeTab === 'gstr1' ? 'active' : ''}`}
            onClick={() => setActiveTab('gstr1')}
          >
            {t('gst.tabs.gstr1', 'GSTR-1 Preparation')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'gstr3b'}
            className={`tab-btn ${activeTab === 'gstr3b' ? 'active' : ''}`}
            onClick={() => setActiveTab('gstr3b')}
          >
            {t('gst.tabs.gstr3b', 'GSTR-3B Preparation')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'returnHistory'}
            className={`tab-btn ${activeTab === 'returnHistory' ? 'active' : ''}`}
            onClick={() => setActiveTab('returnHistory')}
          >
            {t('gst.tabs.returnHistory', 'Reconciliation & History')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'eInvoice'}
            className={`tab-btn ${activeTab === 'eInvoice' ? 'active' : ''}`}
            onClick={() => setActiveTab('eInvoice')}
          >
            {t('gst.tabs.eInvoice', 'E-Invoice')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'eWayBill'}
            className={`tab-btn ${activeTab === 'eWayBill' ? 'active' : ''}`}
            onClick={() => setActiveTab('eWayBill')}
          >
            {t('gst.tabs.ewayBill', 'E-Way Bill')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'complianceSettings'}
            className={`tab-btn ${activeTab === 'complianceSettings' ? 'active' : ''}`}
            onClick={() => setActiveTab('complianceSettings')}
          >
            {t('gst.tabs.complianceSettings', 'Compliance Settings')}
          </button>
        </div>
      </div>

      {error && (
        <div className="message error" role="alert">
          {error}
        </div>
      )}

      {loading ? (
        <div className="content-card">
          <p>{t('gst.common.loading', 'Loading GST data...')}</p>
        </div>
      ) : (
        <>
          {activeTab === 'settings' && (
            <GstSettingsView
              settings={settings}
              accounts={accounts}
              onValidateGstin={handleValidateGstin}
              onSaveSettings={handleSaveSettings}
            />
          )}
          {activeTab === 'taxRates' && (
            <GstTaxRatesView
              taxRates={taxRates}
              onCreateTaxRate={handleCreateTaxRate}
              onUpdateTaxRate={handleUpdateTaxRate}
              onToggleTaxRateStatus={handleToggleTaxRateStatus}
            />
          )}
          {activeTab === 'hsnSac' && (
            <GstHsnSacView
              hsnCodes={hsnCodes}
              taxRates={taxRates}
              onCreateHsnSac={handleCreateHsnSac}
              onUpdateHsnSac={handleUpdateHsnSac}
              onToggleHsnSacStatus={handleToggleHsnSacStatus}
            />
          )}
          {activeTab === 'itc' && <GstItcView />}
          {activeTab === 'gstr1' && <Gstr1View />}
          {activeTab === 'gstr3b' && <Gstr3bView />}
          {activeTab === 'returnHistory' && <GstReturnHistoryAndReconView />}
          {activeTab === 'eInvoice' && <GstEInvoiceView />}
          {activeTab === 'eWayBill' && <GstEwayBillView />}
          {activeTab === 'complianceSettings' && (
            <GstComplianceSettingsView
              gstSettings={settings}
              onNavigateTab={(tab) => setActiveTab(tab)}
            />
          )}
        </>
      )}
    </div>
  );
};

export default TaxCompliance;
