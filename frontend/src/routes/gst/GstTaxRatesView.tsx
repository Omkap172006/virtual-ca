import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { GstTaxRate, GstTaxRateRequest } from '../../types/gst';

interface GstTaxRatesViewProps {
  taxRates: GstTaxRate[];
  onCreateTaxRate: (payload: GstTaxRateRequest) => Promise<void>;
  onUpdateTaxRate: (id: string, payload: GstTaxRateRequest) => Promise<void>;
  onToggleTaxRateStatus: (id: string, active: boolean) => Promise<void>;
}

export const GstTaxRatesView: React.FC<GstTaxRatesViewProps> = ({
  taxRates,
  onCreateTaxRate,
  onUpdateTaxRate,
  onToggleTaxRateStatus,
}) => {
  const { t } = useTranslation();

  const [showForm, setShowForm] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [ratePercent, setRatePercent] = useState('18');
  const [cessPercent, setCessPercent] = useState('0');
  const [effectiveFrom, setEffectiveFrom] = useState('');
  const [effectiveTo, setEffectiveTo] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const openCreate = () => {
    setEditingId(null);
    setName('');
    setDescription('');
    setRatePercent('18');
    setCessPercent('0');
    setEffectiveFrom('');
    setEffectiveTo('');
    setError(null);
    setSuccess(null);
    setShowForm(true);
  };

  const openEdit = (rate: GstTaxRate) => {
    setEditingId(rate.id);
    setName(rate.name);
    setDescription(rate.description || '');
    setRatePercent(String(rate.ratePercent));
    setCessPercent(String(rate.cessPercent ?? 0));
    setEffectiveFrom(rate.effectiveFrom);
    setEffectiveTo(rate.effectiveTo || '');
    setError(null);
    setSuccess(null);
    setShowForm(true);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setSuccess(null);
    setSaving(true);
    try {
      const payload: GstTaxRateRequest = {
        name: name.trim(),
        description: description.trim() || undefined,
        ratePercent: Number(ratePercent),
        cessPercent: Number(cessPercent || '0'),
        effectiveFrom,
        effectiveTo: effectiveTo || null,
      };
      if (editingId) {
        await onUpdateTaxRate(editingId, payload);
      } else {
        await onCreateTaxRate({ ...payload, isActive: true });
      }
      setShowForm(false);
      setSuccess(t('gst.rates.savedSuccess', 'Tax rate saved successfully.'));
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save tax rate');
    } finally {
      setSaving(false);
    }
  };

  const handleToggleStatus = async (rate: GstTaxRate) => {
    setError(null);
    setSuccess(null);
    try {
      await onToggleTaxRateStatus(rate.id, !rate.active);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to update tax rate status');
    }
  };

  return (
    <div className="content-card">
      <div className="section-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px', marginBottom: '16px' }}>
        <h3 style={{ margin: 0 }}>{t('gst.rates.title', 'GST Tax Rate Master')}</h3>
        <button type="button" className="btn-primary" onClick={openCreate}>
          {t('gst.rates.addBtn', '+ Add Tax Rate')}
        </button>
      </div>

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

      {showForm && (
        <form onSubmit={handleSubmit} className="org-form" style={{ marginBottom: '24px', padding: '16px', border: '1px solid #ffd5b8', borderRadius: '8px', background: '#fffaf5' }}>
          <h4 style={{ marginTop: 0 }}>
            {editingId ? t('gst.rates.editTitle', 'Edit Tax Rate') : t('gst.rates.createTitle', 'Create Tax Rate')}
          </h4>
          <div className="form-row">
            <div className="form-group">
              <label htmlFor="rate-name">{t('gst.rates.name', 'Rate Name')} *</label>
              <input id="rate-name" type="text" value={name} onChange={(e) => setName(e.target.value)} placeholder="GST 18%" required />
            </div>
            <div className="form-group">
              <label htmlFor="rate-percent">{t('gst.rates.ratePercent', 'GST Rate (%)')} *</label>
              <input id="rate-percent" type="number" step="0.01" min="0" max="100" value={ratePercent} onChange={(e) => setRatePercent(e.target.value)} required />
            </div>
            <div className="form-group">
              <label htmlFor="cess-percent">{t('gst.rates.cessPercent', 'Cess (%)')}</label>
              <input id="cess-percent" type="number" step="0.01" min="0" max="100" value={cessPercent} onChange={(e) => setCessPercent(e.target.value)} />
            </div>
          </div>
          <div className="form-row">
            <div className="form-group">
              <label htmlFor="rate-eff-from">{t('gst.rates.effectiveFrom', 'Effective From')} *</label>
              <input id="rate-eff-from" type="date" value={effectiveFrom} onChange={(e) => setEffectiveFrom(e.target.value)} required />
            </div>
            <div className="form-group">
              <label htmlFor="rate-eff-to">{t('gst.rates.effectiveTo', 'Effective To')}</label>
              <input id="rate-eff-to" type="date" value={effectiveTo} onChange={(e) => setEffectiveTo(e.target.value)} />
            </div>
            <div className="form-group">
              <label htmlFor="rate-desc">{t('gst.rates.description', 'Description')}</label>
              <input id="rate-desc" type="text" value={description} onChange={(e) => setDescription(e.target.value)} />
            </div>
          </div>
          <div className="form-actions" style={{ display: 'flex', gap: '8px' }}>
            <button type="submit" className="btn-primary" disabled={saving}>
              {t('save', 'Save')}
            </button>
            <button type="button" className="btn-secondary" onClick={() => setShowForm(false)}>
              {t('cancel', 'Cancel')}
            </button>
          </div>
        </form>
      )}

      {taxRates.length === 0 ? (
        <p className="empty-state">{t('gst.rates.empty', 'No GST tax rates configured yet.')}</p>
      ) : (
        <div className="table-responsive">
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('gst.rates.name', 'Rate Name')}</th>
                <th>{t('gst.rates.ratePercent', 'GST Rate (%)')}</th>
                <th>{t('gst.rates.cessPercent', 'Cess (%)')}</th>
                <th>{t('gst.rates.effectiveFrom', 'Effective From')}</th>
                <th>{t('gst.rates.effectiveTo', 'Effective To')}</th>
                <th>{t('gst.common.status', 'Status')}</th>
                <th>{t('gst.common.actions', 'Actions')}</th>
              </tr>
            </thead>
            <tbody>
              {taxRates.map((rate) => (
                <tr key={rate.id} className={!rate.active ? 'row-inactive' : ''}>
                  <td>
                    <strong>{rate.name}</strong>
                    {rate.description && <div style={{ fontSize: '0.85em', color: '#666' }}>{rate.description}</div>}
                  </td>
                  <td>{Number(rate.ratePercent).toFixed(2)}%</td>
                  <td>{Number(rate.cessPercent ?? 0).toFixed(2)}%</td>
                  <td>{rate.effectiveFrom}</td>
                  <td>{rate.effectiveTo || '—'}</td>
                  <td>
                    <span className={`badge ${rate.active ? 'badge-posted' : 'badge-reversed'}`}>
                      {rate.active ? t('gst.common.active', 'Active') : t('gst.common.inactive', 'Inactive')}
                    </span>
                  </td>
                  <td style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                    <button type="button" className="btn-secondary btn-sm" onClick={() => openEdit(rate)}>
                      {t('gst.common.edit', 'Edit')}
                    </button>
                    <button type="button" className="btn-secondary btn-sm" onClick={() => handleToggleStatus(rate)}>
                      {rate.active ? t('gst.common.deactivate', 'Deactivate') : t('gst.common.activate', 'Activate')}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};
