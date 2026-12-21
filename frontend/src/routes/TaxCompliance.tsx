import React, { useCallback, useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { useApi } from '../hooks/useApi';
import { Alert, Badge, Button, Card, EmptyState, PageHeader } from '../components/ui';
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
  const { activeOrgId, userOrganizations } = useAuth();
  const { request } = useApi();
  const currentOrg = userOrganizations?.find((o) => o.id === activeOrgId);

  const [activeTab, setActiveTab] = useState<GstTab>('settings');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const loadRequestIdRef = useRef(0);

  const [settings, setSettings] = useState<GstSettings | null>(null);
  const [accounts, setAccounts] = useState<ChartOfAccount[]>([]);
  const [taxRates, setTaxRates] = useState<GstTaxRate[]>([]);
  const [hsnCodes, setHsnCodes] = useState<GstHsnSacCode[]>([]);

  // Clear previous organization data immediately on org switch
  useEffect(() => {
    setSettings(null);
    setAccounts([]);
    setTaxRates([]);
    setHsnCodes([]);
    setError(null);
  }, [activeOrgId]);

  const loadGstData = useCallback(async () => {
    if (!activeOrgId) return;
    const requestId = ++loadRequestIdRef.current;
    setLoading(true);
    setError(null);
    try {
      const [settingsRes, accountsRes, ratesRes, hsnRes] = await Promise.all([
        request('GET', `/api/gst/settings?organizationId=${activeOrgId}`),
        request('GET', `/api/accounting/accounts?organizationId=${activeOrgId}`),
        request('GET', `/api/gst/tax-rates?organizationId=${activeOrgId}`),
        request('GET', `/api/gst/hsn-sac?organizationId=${activeOrgId}`),
      ]);
      if (requestId !== loadRequestIdRef.current) return;
      setSettings(settingsRes || null);
      setAccounts(Array.isArray(accountsRes) ? accountsRes : []);
      setTaxRates(Array.isArray(ratesRes) ? ratesRes : []);
      setHsnCodes(Array.isArray(hsnRes) ? hsnRes : []);
    } catch (err: unknown) {
      if (requestId !== loadRequestIdRef.current) return;
      setError(err instanceof Error ? err.message : 'Failed to load GST data');
    } finally {
      if (requestId === loadRequestIdRef.current) {
        setLoading(false);
      }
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
      <Card>
        <EmptyState
          title={t('gst.title', 'GST & Tax Compliance')}
          description={t('gst.selectOrgFirst', 'Please select or create an organization first to configure GST settings.')}
        />
      </Card>
    );
  }

  return (
    <div className="accounting-container vca-op-module">
      <PageHeader
        title={t('gst.title', 'GST & Tax Compliance')}
        description={t('gst.subtitle', 'Manage GST registration, effective-dated tax slabs, and HSN/SAC master codes.')}
        actions={
          <div style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
            {settings?.gstin && <Badge variant="success">{settings.gstin}</Badge>}
            {currentOrg?.currentRole && <Badge variant="neutral">{currentOrg.currentRole}</Badge>}
          </div>
        }
      />

      <div className="vca-op-tabs-card">
        <div className="vca-op-tabs" role="tablist">
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'settings'}
            className={`vca-op-tab-btn ${activeTab === 'settings' ? 'active' : ''}`}
            onClick={() => setActiveTab('settings')}
          >
            {t('gst.tabs.settings', 'GST Settings')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'taxRates'}
            className={`vca-op-tab-btn ${activeTab === 'taxRates' ? 'active' : ''}`}
            onClick={() => setActiveTab('taxRates')}
          >
            {t('gst.tabs.taxRates', 'Tax Rates')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'hsnSac'}
            className={`vca-op-tab-btn ${activeTab === 'hsnSac' ? 'active' : ''}`}
            onClick={() => setActiveTab('hsnSac')}
          >
            {t('gst.tabs.hsnSac', 'HSN / SAC Master')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'itc'}
            className={`vca-op-tab-btn ${activeTab === 'itc' ? 'active' : ''}`}
            onClick={() => setActiveTab('itc')}
          >
            {t('gst.tabs.itc', 'ITC Register & Reconciliation')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'gstr1'}
            className={`vca-op-tab-btn ${activeTab === 'gstr1' ? 'active' : ''}`}
            onClick={() => setActiveTab('gstr1')}
          >
            {t('gst.tabs.gstr1', 'GSTR-1 Preparation')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'gstr3b'}
            className={`vca-op-tab-btn ${activeTab === 'gstr3b' ? 'active' : ''}`}
            onClick={() => setActiveTab('gstr3b')}
          >
            {t('gst.tabs.gstr3b', 'GSTR-3B Preparation')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'returnHistory'}
            className={`vca-op-tab-btn ${activeTab === 'returnHistory' ? 'active' : ''}`}
            onClick={() => setActiveTab('returnHistory')}
          >
            {t('gst.tabs.returnHistory', 'Reconciliation & History')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'eInvoice'}
            className={`vca-op-tab-btn ${activeTab === 'eInvoice' ? 'active' : ''}`}
            onClick={() => setActiveTab('eInvoice')}
          >
            {t('gst.tabs.eInvoice', 'E-Invoice')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'eWayBill'}
            className={`vca-op-tab-btn ${activeTab === 'eWayBill' ? 'active' : ''}`}
            onClick={() => setActiveTab('eWayBill')}
          >
            {t('gst.tabs.ewayBill', 'E-Way Bill')}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === 'complianceSettings'}
            className={`vca-op-tab-btn ${activeTab === 'complianceSettings' ? 'active' : ''}`}
            onClick={() => setActiveTab('complianceSettings')}
          >
            {t('gst.tabs.complianceSettings', 'Compliance Settings')}
          </button>
        </div>
      </div>

      {error && (
        <Alert variant="error">
          <div className="vca-op-alert-row">
            <span>{error}</span>
            <Button variant="secondary" size="sm" onClick={() => loadGstData()}>
              {t('accounting.workspace.retry', 'Retry')}
            </Button>
          </div>
        </Alert>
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
