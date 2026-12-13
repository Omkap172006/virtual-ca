import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useGstComplianceApi } from '../../hooks/useGstComplianceApi';
import {
  GstComplianceConfigResponse,
  GstComplianceTestAuthResponse,
  GstSettings,
} from '../../types/gst';

interface GstComplianceSettingsViewProps {
  gstSettings?: GstSettings | null;
  onNavigateTab?: (tab: 'eInvoice' | 'eWayBill') => void;
}

export const GstComplianceSettingsView: React.FC<GstComplianceSettingsViewProps> = ({
  gstSettings,
  onNavigateTab,
}) => {
  const { t } = useTranslation();
  const { activeOrgId, userOrganizations } = useAuth();
  const { listConfigs, upsertConfig, testAuth } = useGstComplianceApi();

  const currentOrg = userOrganizations.find((o) => o.id === activeOrgId);
  const canManage =
    !currentOrg?.currentRole ||
    currentOrg.currentRole.toUpperCase() === 'OWNER' ||
    currentOrg.currentRole.toUpperCase() === 'ADMIN';

  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [testingKey, setTestingKey] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const [configs, setConfigs] = useState<GstComplianceConfigResponse[]>([]);
  const [testResult, setTestResult] = useState<GstComplianceTestAuthResponse | null>(null);

  const [gstin, setGstin] = useState(gstSettings?.gstin || '');
  const [einvoiceEnabled, setEinvoiceEnabled] = useState(true);
  const [ewayBillEnabled, setEwayBillEnabled] = useState(true);
  const [isActive, setIsActive] = useState(true);

  const loadConfigs = useCallback(async () => {
    if (!activeOrgId) return;
    setLoading(true);
    setError(null);
    try {
      const list = await listConfigs(activeOrgId);
      setConfigs(list);
      if (list.length > 0 && !gstin) {
        setGstin(list[0].gstin);
      } else if (gstSettings?.gstin && !gstin) {
        setGstin(gstSettings.gstin);
      }
    } catch (err: unknown) {
      setError(
        err instanceof Error
          ? err.message
          : t('complianceSettings.errors.loadFailed', 'Failed to load GST compliance configurations')
      );
    } finally {
      setLoading(false);
    }
  }, [activeOrgId, gstSettings?.gstin, gstin, listConfigs, t]);

  useEffect(() => {
    loadConfigs();
  }, [loadConfigs]);

  const handleSelectForEdit = (cfg: GstComplianceConfigResponse) => {
    setGstin(cfg.gstin);
    setEinvoiceEnabled(cfg.einvoiceEnabled);
    setEwayBillEnabled(cfg.ewayBillEnabled);
    setIsActive(cfg.active);
    setError(null);
    setSuccessMsg(null);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !canManage || saving) return;

    const normalizedGstin = gstin.trim().toUpperCase();
    if (normalizedGstin.length !== 15) {
      setError(t('complianceSettings.validation.gstinLength', 'GSTIN must be exactly 15 characters'));
      return;
    }

    setSaving(true);
    setError(null);
    setSuccessMsg(null);
    try {
      const saved = await upsertConfig(activeOrgId, {
        gstin: normalizedGstin,
        environment: 'MOCK',
        providerCode: 'MOCK',
        einvoiceEnabled,
        ewayBillEnabled,
        isActive,
      });
      setConfigs((prev) => {
        const idx = prev.findIndex((c) => c.id === saved.id);
        if (idx >= 0) {
          const next = [...prev];
          next[idx] = saved;
          return next;
        }
        return [...prev, saved];
      });
      setSuccessMsg(
        t('complianceSettings.messages.saved', 'Saved MOCK compliance configuration for {{gstin}}', {
          gstin: saved.gstin,
        })
      );
    } catch (err: unknown) {
      setError(
        err instanceof Error
          ? err.message
          : t('complianceSettings.errors.saveFailed', 'Failed to save compliance configuration')
      );
    } finally {
      setSaving(false);
    }
  };

  const handleTestAuth = async (cfg: GstComplianceConfigResponse) => {
    if (!activeOrgId || !canManage || testingKey) return;
    if (cfg.environment !== 'MOCK') return;

    setTestingKey(cfg.id);
    setError(null);
    setSuccessMsg(null);
    try {
      const res = await testAuth(activeOrgId, {
        gstin: cfg.gstin,
        environment: 'MOCK',
      });
      setTestResult(res);
    } catch (err: unknown) {
      setError(
        err instanceof Error
          ? err.message
          : t('complianceSettings.errors.testFailed', 'Authentication test failed')
      );
    } finally {
      setTestingKey(null);
    }
  };

  return (
    <div>
      <div className="content-card" style={{ marginBottom: '16px', borderTop: '3px solid #FF6600' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px' }}>
          <div>
            <h2 style={{ margin: 0 }}>{t('complianceSettings.title', 'GST Compliance Integration Settings')}</h2>
            <p style={{ margin: '4px 0 0', color: '#64748b' }}>
              {t(
                'complianceSettings.subtitle',
                'Manage E-Invoice and E-Way Bill provider configuration per GST registration.'
              )}
            </p>
          </div>
          <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
            <span className="badge" style={{ backgroundColor: '#fff7ed', color: '#c2410c', border: '1px solid #fed7aa' }}>
              {t('complianceSettings.mockBanner', 'MOCK — Simulated Integration')}
            </span>
            {onNavigateTab && (
              <>
                <button type="button" className="btn-secondary btn-sm" onClick={() => onNavigateTab('eInvoice')}>
                  {t('gst.tabs.eInvoice', 'E-Invoice')}
                </button>
                <button type="button" className="btn-secondary btn-sm" onClick={() => onNavigateTab('eWayBill')}>
                  {t('gst.tabs.ewayBill', 'E-Way Bill')}
                </button>
              </>
            )}
          </div>
        </div>

        <div
          style={{
            marginTop: '14px',
            padding: '12px',
            background: '#fffaf5',
            borderRadius: '8px',
            border: '1px solid #fed7aa',
            fontSize: '0.92em',
          }}
        >
          <div>
            <strong>{t('complianceSettings.envNoticeTitle', 'Active Environment Policy')}:</strong>{' '}
            {t(
              'complianceSettings.envNoticeBody',
              'Only MOCK simulated integration is enabled in this phase. Real GSP provider credentials are not supported or stored.'
            )}
          </div>
          <div style={{ display: 'flex', gap: '12px', flexWrap: 'wrap', marginTop: '8px' }}>
            <span className="badge" style={{ backgroundColor: '#dcfce7', color: '#166534' }}>
              MOCK: {t('complianceSettings.envAvailable', 'Available (Simulated)')}
            </span>
            <span className="badge" style={{ backgroundColor: '#f1f5f9', color: '#64748b' }}>
              SANDBOX: {t('complianceSettings.envUnavailable', 'Unavailable in this phase')}
            </span>
            <span className="badge" style={{ backgroundColor: '#f1f5f9', color: '#64748b' }}>
              PRODUCTION: {t('complianceSettings.envUnavailable', 'Unavailable in this phase')}
            </span>
          </div>
        </div>
      </div>

      {error && <div className="message error" role="alert">{error}</div>}
      {successMsg && <div className="message success" role="status">{successMsg}</div>}

      {testResult && (
        <div className="content-card" style={{ marginBottom: '16px', border: '2px solid #FF6600' }}>
          <h3 style={{ marginTop: 0 }}>{t('complianceSettings.testResult.title', 'Authentication Test Result')}</h3>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '10px', fontSize: '0.92em' }}>
            <div><strong>{t('complianceSettings.table.gstin', 'GSTIN')}:</strong> {testResult.gstin}</div>
            <div><strong>{t('complianceSettings.table.environment', 'Environment')}:</strong> {testResult.environment}</div>
            <div><strong>{t('complianceSettings.testResult.outcome', 'Outcome')}:</strong> {testResult.outcome}</div>
            <div>
              <strong>{t('complianceSettings.testResult.mode', 'Mode')}:</strong>{' '}
              {testResult.simulated
                ? t('einvoice.simulatedBadge', 'MOCK (Simulated)')
                : testResult.providerCode}
            </div>
            <div><strong>{t('complianceSettings.testResult.ref', 'Reference')}:</strong> <code>{testResult.referenceId || '—'}</code></div>
            <div><strong>{t('complianceSettings.testResult.message', 'Message')}:</strong> {testResult.message || '—'}</div>
          </div>
        </div>
      )}

      {canManage && (
        <div className="content-card" style={{ marginBottom: '16px' }}>
          <h3 style={{ marginTop: 0 }}>{t('complianceSettings.form.title', 'Configure MOCK Compliance Registration')}</h3>
          <form onSubmit={handleSave} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: '12px', alignItems: 'end' }}>
            <div>
              <label htmlFor="comp-gstin">{t('complianceSettings.form.gstin', 'GSTIN')}</label>
              <input
                id="comp-gstin"
                type="text"
                maxLength={15}
                value={gstin}
                onChange={(e) => setGstin(e.target.value.toUpperCase())}
                required
                placeholder="27AABCU9603R1ZM"
              />
            </div>
            <div>
              <label htmlFor="comp-env">{t('complianceSettings.form.environment', 'Environment')}</label>
              <select id="comp-env" value="MOCK" disabled aria-label={t('complianceSettings.form.environment', 'Environment')}>
                <option value="MOCK">{t('complianceSettings.mockBanner', 'MOCK — Simulated Integration')}</option>
                <option value="SANDBOX" disabled>{t('complianceSettings.sandboxDisabled', 'SANDBOX (Unavailable)')}</option>
                <option value="PRODUCTION" disabled>{t('complianceSettings.prodDisabled', 'PRODUCTION (Unavailable)')}</option>
              </select>
            </div>
            <div>
              <label htmlFor="comp-provider">{t('complianceSettings.form.provider', 'Provider Code')}</label>
              <input id="comp-provider" type="text" value="MOCK" readOnly />
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
              <label style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                <input
                  type="checkbox"
                  checked={einvoiceEnabled}
                  onChange={(e) => setEinvoiceEnabled(e.target.checked)}
                />
                {t('complianceSettings.form.einvoiceEnabled', 'E-Invoice Enabled')}
              </label>
              <label style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                <input
                  type="checkbox"
                  checked={ewayBillEnabled}
                  onChange={(e) => setEwayBillEnabled(e.target.checked)}
                />
                {t('complianceSettings.form.ewayBillEnabled', 'E-Way Bill Enabled')}
              </label>
              <label style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                <input
                  type="checkbox"
                  checked={isActive}
                  onChange={(e) => setIsActive(e.target.checked)}
                />
                {t('complianceSettings.form.active', 'Configuration Active')}
              </label>
            </div>
            <div>
              <button type="submit" className="btn-primary" disabled={saving}>
                {saving
                  ? t('form.saving', 'Saving…')
                  : t('complianceSettings.form.saveBtn', 'Save MOCK Configuration')}
              </button>
            </div>
          </form>
        </div>
      )}

      <div className="content-card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '10px' }}>
          <h3 style={{ margin: 0 }}>{t('complianceSettings.list.title', 'Configured Registrations')}</h3>
          <button type="button" className="btn-secondary btn-sm" onClick={loadConfigs} disabled={loading}>
            {t('einvoice.actions.refresh', 'Refresh')}
          </button>
        </div>

        {loading ? (
          <p>{t('complianceSettings.loading', 'Loading compliance configurations...')}</p>
        ) : configs.length === 0 ? (
          <p style={{ color: '#64748b' }}>
            {t(
              'complianceSettings.empty',
              'No GST compliance configuration found yet. Create a MOCK configuration above to test E-Invoice and E-Way Bill workflows.'
            )}
          </p>
        ) : (
          <div className="table-responsive">
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('complianceSettings.table.gstin', 'GSTIN')}</th>
                  <th>{t('complianceSettings.table.environment', 'Environment')}</th>
                  <th>{t('complianceSettings.table.provider', 'Provider')}</th>
                  <th>{t('complianceSettings.table.status', 'Status')}</th>
                  <th>{t('complianceSettings.table.einvoice', 'E-Invoice')}</th>
                  <th>{t('complianceSettings.table.ewayBill', 'E-Way Bill')}</th>
                  <th>{t('complianceSettings.table.credentials', 'Credentials')}</th>
                  <th>{t('complianceSettings.table.updatedAt', 'Last Updated')}</th>
                  {canManage && <th>{t('einvoice.table.actions', 'Actions')}</th>}
                </tr>
              </thead>
              <tbody>
                {configs.map((cfg) => (
                  <tr key={cfg.id}>
                    <td><strong>{cfg.gstin}</strong></td>
                    <td>
                      {cfg.environment === 'MOCK'
                        ? t('complianceSettings.mockBanner', 'MOCK — Simulated Integration')
                        : `${cfg.environment} (${t('complianceSettings.unavailableTag', 'Unavailable')})`}
                    </td>
                    <td>{cfg.providerCode}</td>
                    <td>
                      <span className="badge" style={{ backgroundColor: cfg.active ? '#dcfce7' : '#f1f5f9', color: cfg.active ? '#166534' : '#475569' }}>
                        {cfg.active ? t('inventory.active', 'Active') : t('inventory.inactive', 'Inactive')}
                      </span>
                    </td>
                    <td>{cfg.einvoiceEnabled ? t('complianceSettings.enabled', 'Enabled') : t('complianceSettings.disabled', 'Disabled')}</td>
                    <td>{cfg.ewayBillEnabled ? t('complianceSettings.enabled', 'Enabled') : t('complianceSettings.disabled', 'Disabled')}</td>
                    <td>
                      {cfg.hasCredentials
                        ? `${t('complianceSettings.maskedCreds', 'Configured (Masked)')}${cfg.maskedApiUsername ? ` (${cfg.maskedApiUsername})` : ''}`
                        : t('complianceSettings.noCredsMock', 'Not required (MOCK)')}
                    </td>
                    <td>{cfg.updatedAt || '—'}</td>
                    {canManage && (
                      <td>
                        <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                          {cfg.environment === 'MOCK' && (
                            <>
                              <button type="button" className="btn-secondary btn-sm" onClick={() => handleSelectForEdit(cfg)}>
                                {t('gst.common.edit', 'Edit')}
                              </button>
                              <button
                                type="button"
                                className="btn-primary btn-sm"
                                disabled={!cfg.active || testingKey === cfg.id}
                                onClick={() => handleTestAuth(cfg)}
                              >
                                {testingKey === cfg.id
                                  ? t('einvoice.actions.working', 'Working...')
                                  : t('complianceSettings.actions.testAuth', 'Test MOCK Auth')}
                              </button>
                            </>
                          )}
                        </div>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
};

export default GstComplianceSettingsView;
