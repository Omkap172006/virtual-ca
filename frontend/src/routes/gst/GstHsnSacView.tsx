import React, { useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { GstCodeType, GstHsnSacCode, GstHsnSacRequest, GstTaxRate } from '../../types/gst';

interface GstHsnSacViewProps {
  hsnCodes: GstHsnSacCode[];
  taxRates: GstTaxRate[];
  onCreateHsnSac: (payload: GstHsnSacRequest) => Promise<void>;
  onUpdateHsnSac: (id: string, payload: GstHsnSacRequest) => Promise<void>;
  onToggleHsnSacStatus: (id: string, active: boolean) => Promise<void>;
}

export const GstHsnSacView: React.FC<GstHsnSacViewProps> = ({
  hsnCodes,
  taxRates,
  onCreateHsnSac,
  onUpdateHsnSac,
  onToggleHsnSacStatus,
}) => {
  const { t } = useTranslation();

  const [search, setSearch] = useState('');
  const [typeFilter, setTypeFilter] = useState<'ALL' | GstCodeType>('ALL');
  const [showForm, setShowForm] = useState(false);
  const [editingId, setEditingId] = useState<string | null>(null);

  const [code, setCode] = useState('');
  const [codeType, setCodeType] = useState<GstCodeType>('HSN');
  const [description, setDescription] = useState('');
  const [defaultTaxRateId, setDefaultTaxRateId] = useState('');

  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return hsnCodes.filter((item) => {
      const matchesType = typeFilter === 'ALL' || item.codeType === typeFilter;
      const matchesSearch =
        !q ||
        item.code.toLowerCase().includes(q) ||
        item.description.toLowerCase().includes(q);
      return matchesType && matchesSearch;
    });
  }, [hsnCodes, search, typeFilter]);

  const openCreate = () => {
    setEditingId(null);
    setCode('');
    setCodeType('HSN');
    setDescription('');
    setDefaultTaxRateId('');
    setError(null);
    setSuccess(null);
    setShowForm(true);
  };

  const openEdit = (item: GstHsnSacCode) => {
    setEditingId(item.id);
    setCode(item.code);
    setCodeType(item.codeType);
    setDescription(item.description);
    setDefaultTaxRateId(item.defaultTaxRateId || '');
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
      const payload: GstHsnSacRequest = {
        code: code.trim().toUpperCase(),
        codeType,
        description: description.trim(),
        defaultTaxRateId: defaultTaxRateId || null,
      };
      if (editingId) {
        await onUpdateHsnSac(editingId, payload);
      } else {
        await onCreateHsnSac({ ...payload, isActive: true });
      }
      setShowForm(false);
      setSuccess(t('gst.hsn.savedSuccess', 'HSN/SAC code saved successfully.'));
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save HSN/SAC code');
    } finally {
      setSaving(false);
    }
  };

  const handleToggleStatus = async (item: GstHsnSacCode) => {
    setError(null);
    setSuccess(null);
    try {
      await onToggleHsnSacStatus(item.id, !item.active);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to update HSN/SAC status');
    }
  };

  return (
    <div className="content-card">
      <div className="section-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px', marginBottom: '16px' }}>
        <h3 style={{ margin: 0 }}>{t('gst.hsn.title', 'HSN / SAC Code Master')}</h3>
        <button type="button" className="btn-primary" onClick={openCreate}>
          {t('gst.hsn.addBtn', '+ Add HSN / SAC')}
        </button>
      </div>

      <div className="form-row" style={{ marginBottom: '16px' }}>
        <div className="form-group" style={{ flex: 2 }}>
          <input
            type="search"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder={t('gst.hsn.searchPlaceholder', 'Search code or description...')}
            aria-label={t('gst.hsn.searchPlaceholder', 'Search code or description...')}
          />
        </div>
        <div className="form-group" style={{ flex: 1 }}>
          <select
            value={typeFilter}
            onChange={(e) => setTypeFilter(e.target.value as 'ALL' | GstCodeType)}
            aria-label={t('gst.hsn.type', 'Type')}
          >
            <option value="ALL">{t('gst.hsn.allTypes', 'All Types')}</option>
            <option value="HSN">HSN</option>
            <option value="SAC">SAC</option>
          </select>
        </div>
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
            {editingId ? t('gst.hsn.editTitle', 'Edit HSN / SAC Code') : t('gst.hsn.createTitle', 'Create HSN / SAC Code')}
          </h4>
          <div className="form-row">
            <div className="form-group">
              <label htmlFor="hsn-code">{t('gst.hsn.code', 'Code')} *</label>
              <input id="hsn-code" type="text" maxLength={16} value={code} onChange={(e) => setCode(e.target.value.toUpperCase())} placeholder="998314" required />
            </div>
            <div className="form-group">
              <label htmlFor="hsn-type">{t('gst.hsn.type', 'Type')} *</label>
              <select id="hsn-type" value={codeType} onChange={(e) => setCodeType(e.target.value as GstCodeType)}>
                <option value="HSN">HSN</option>
                <option value="SAC">SAC</option>
              </select>
            </div>
            <div className="form-group">
              <label htmlFor="hsn-rate">{t('gst.hsn.defaultRate', 'Default GST Rate')}</label>
              <select id="hsn-rate" value={defaultTaxRateId} onChange={(e) => setDefaultTaxRateId(e.target.value)}>
                <option value="">{t('none', 'None')}</option>
                {taxRates.map((rate) => (
                  <option key={rate.id} value={rate.id}>
                    {rate.name} ({Number(rate.ratePercent).toFixed(2)}%)
                  </option>
                ))}
              </select>
            </div>
          </div>
          <div className="form-group">
            <label htmlFor="hsn-desc">{t('gst.hsn.description', 'Description')} *</label>
            <input id="hsn-desc" type="text" value={description} onChange={(e) => setDescription(e.target.value)} required />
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

      {filtered.length === 0 ? (
        <p className="empty-state">{t('gst.hsn.empty', 'No HSN/SAC codes found.')}</p>
      ) : (
        <div className="table-responsive">
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('gst.hsn.code', 'Code')}</th>
                <th>{t('gst.hsn.type', 'Type')}</th>
                <th>{t('gst.hsn.description', 'Description')}</th>
                <th>{t('gst.hsn.defaultRate', 'Default GST Rate')}</th>
                <th>{t('gst.common.status', 'Status')}</th>
                <th>{t('gst.common.actions', 'Actions')}</th>
              </tr>
            </thead>
            <tbody>
              {filtered.map((item) => (
                <tr key={item.id} className={!item.active ? 'row-inactive' : ''}>
                  <td><strong>{item.code}</strong></td>
                  <td><span className="badge">{item.codeType}</span></td>
                  <td>{item.description}</td>
                  <td>{item.defaultTaxRateName || '—'}</td>
                  <td>
                    <span className={`badge ${item.active ? 'badge-posted' : 'badge-reversed'}`}>
                      {item.active ? t('gst.common.active', 'Active') : t('gst.common.inactive', 'Inactive')}
                    </span>
                  </td>
                  <td style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                    <button type="button" className="btn-secondary btn-sm" onClick={() => openEdit(item)}>
                      {t('gst.common.edit', 'Edit')}
                    </button>
                    <button type="button" className="btn-secondary btn-sm" onClick={() => handleToggleStatus(item)}>
                      {item.active ? t('gst.common.deactivate', 'Deactivate') : t('gst.common.activate', 'Activate')}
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
