import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useApi } from '../../hooks/useApi';
import { FinancialYear } from '../../types/accounting';
import { GstReturnPeriod, GstSettings } from '../../types/gst';

interface GstReturnPeriodGeneratorProps {
  onPeriodsGenerated: (periods: GstReturnPeriod[]) => void;
}

export const GstReturnPeriodGenerator: React.FC<GstReturnPeriodGeneratorProps> = ({
  onPeriodsGenerated,
}) => {
  const { t } = useTranslation();
  const { activeOrgId, userOrganizations } = useAuth();
  const { request } = useApi();

  const currentOrg = userOrganizations.find((o) => o.id === activeOrgId);
  const canManage =
    !currentOrg?.currentRole ||
    currentOrg.currentRole.toUpperCase() === 'OWNER' ||
    currentOrg.currentRole.toUpperCase() === 'ADMIN';

  const [financialYears, setFinancialYears] = useState<FinancialYear[]>([]);
  const [selectedFyId, setSelectedFyId] = useState('');
  const [gstSettings, setGstSettings] = useState<GstSettings | null>(null);
  const [showGenerator, setShowGenerator] = useState(false);
  const [generating, setGenerating] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  useEffect(() => {
    if (!activeOrgId || !canManage || !showGenerator) return;
    let cancelled = false;
    setError(null);
    Promise.all([
      request('GET', `/api/accounting/financial-years?organizationId=${activeOrgId}`),
      request('GET', `/api/gst/settings?organizationId=${activeOrgId}`),
    ])
      .then(([fyRes, settingsRes]) => {
        if (cancelled) return;
        const fyList = Array.isArray(fyRes) ? fyRes : [];
        setFinancialYears(fyList);
        setSelectedFyId((prev) =>
          prev && fyList.some((f: FinancialYear) => f.id === prev) ? prev : fyList[0]?.id || ''
        );
        setGstSettings(settingsRes || null);
      })
      .catch((err: unknown) => {
        if (!cancelled) {
          setError(err instanceof Error ? err.message : 'Failed to load financial years');
        }
      });
    return () => {
      cancelled = true;
    };
  }, [activeOrgId, canManage, showGenerator, request]);

  if (!canManage) return null;

  const handleGenerate = async () => {
    if (!activeOrgId || !selectedFyId || generating) return;
    if (
      !window.confirm(
        t(
          'gstReturns.confirmGeneratePeriods',
          'Generate GST return periods for the selected financial year using the organization GST filing frequency? Existing periods will be preserved.'
        )
      )
    ) {
      return;
    }
    setGenerating(true);
    setError(null);
    setSuccess(null);
    try {
      const generated: GstReturnPeriod[] = await request(
        'POST',
        `/api/gst/returns/periods/generate?organizationId=${activeOrgId}&financialYearId=${selectedFyId}`
      );
      const list = Array.isArray(generated) ? generated : [];
      onPeriodsGenerated(list);
      setSuccess(
        t('gstReturns.periodsGeneratedSuccess', 'GST return periods refreshed successfully.')
      );
      setShowGenerator(false);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to generate GST return periods');
    } finally {
      setGenerating(false);
    }
  };

  return (
    <div style={{ marginTop: '8px' }}>
      {!showGenerator ? (
        <button
          type="button"
          className="btn-secondary btn-sm"
          onClick={() => {
            setError(null);
            setSuccess(null);
            setShowGenerator(true);
          }}
        >
          {t('gstReturns.openGeneratePeriods', '+ Generate Return Periods')}
        </button>
      ) : (
        <div
          style={{
            padding: '12px',
            border: '1px solid #fed7aa',
            background: '#fffaf5',
            borderRadius: '8px',
            marginTop: '8px',
          }}
        >
          <div className="form-row" style={{ alignItems: 'flex-end' }}>
            <div className="form-group">
              <label htmlFor="gen-fy-select">
                {t('gstReturns.selectFinancialYear', 'Financial Year')}
              </label>
              <select
                id="gen-fy-select"
                value={selectedFyId}
                onChange={(e) => setSelectedFyId(e.target.value)}
                disabled={generating}
              >
                {financialYears.length === 0 && <option value="">--</option>}
                {financialYears.map((fy) => (
                  <option key={fy.id} value={fy.id}>
                    {fy.yearName} ({fy.startDate} → {fy.endDate})
                  </option>
                ))}
              </select>
            </div>
            <div className="form-group">
              <label>{t('gst.settings.filingFrequency', 'Filing Frequency')}</label>
              <input
                type="text"
                readOnly
                value={gstSettings?.filingFrequency || 'MONTHLY'}
                aria-label={t('gst.settings.filingFrequency', 'Filing Frequency')}
              />
            </div>
            <div style={{ display: 'flex', gap: '8px', paddingBottom: '6px' }}>
              <button
                type="button"
                className="btn-primary btn-sm"
                disabled={generating || !selectedFyId}
                onClick={handleGenerate}
              >
                {generating
                  ? t('gstReturns.generatingPeriods', 'Generating...')
                  : t('gstReturns.generatePeriodsBtn', 'Generate Periods')}
              </button>
              <button
                type="button"
                className="btn-secondary btn-sm"
                disabled={generating}
                onClick={() => setShowGenerator(false)}
              >
                {t('gst.common.cancel', 'Cancel')}
              </button>
            </div>
          </div>
          {error && (
            <div className="message error" role="alert" style={{ marginTop: '8px', marginBottom: 0 }}>
              {error}
            </div>
          )}
        </div>
      )}
      {success && (
        <div className="message success" role="status" style={{ marginTop: '8px', marginBottom: 0 }}>
          {success}
        </div>
      )}
    </div>
  );
};
