import React, { useState, useEffect, useCallback } from 'react';
import { useTranslation } from 'react-i18next';
import { useApi } from '../../hooks/useApi';
import { TemplateSummary, TemplateDetail, ApplyTemplateResult } from '../../types/accounting';

interface AccountTemplatesViewProps {
  organizationId: string;
  onTemplateApplied: () => Promise<void>;
}

export const AccountTemplatesView: React.FC<AccountTemplatesViewProps> = ({
  organizationId,
  onTemplateApplied,
}) => {
  const { t } = useTranslation();
  const { request } = useApi();

  const [templates, setTemplates] = useState<TemplateSummary[]>([]);
  const [loading, setLoading] = useState(false);
  const [previewTemplate, setPreviewTemplate] = useState<TemplateDetail | null>(null);
  const [previewLoading, setPreviewLoading] = useState(false);
  const [applyingId, setApplyingId] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const loadTemplates = useCallback(async () => {
    setLoading(true);
    setErrorMessage(null);
    try {
      const data = await request('GET', '/api/accounting/templates');
      setTemplates(data || []);
    } catch (err: unknown) {
      setErrorMessage(err instanceof Error ? err.message : 'Failed to load industry templates');
    } finally {
      setLoading(false);
    }
  }, [request]);

  useEffect(() => {
    loadTemplates();
  }, [loadTemplates]);

  const handlePreview = async (templateId: string) => {
    setPreviewLoading(true);
    setErrorMessage(null);
    try {
      const detail = await request('GET', `/api/accounting/templates/${templateId}`);
      setPreviewTemplate(detail);
    } catch (err: unknown) {
      setErrorMessage(err instanceof Error ? err.message : 'Failed to load template preview');
    } finally {
      setPreviewLoading(false);
    }
  };

  const handleApply = async (templateId: string) => {
    setApplyingId(templateId);
    setErrorMessage(null);
    setSuccessMessage(null);
    try {
      const result: ApplyTemplateResult = await request(
        'POST',
        `/api/accounting/templates/${templateId}/apply?organizationId=${organizationId}`
      );
      setSuccessMessage(
        result.message ||
          `Template applied: ${result.accountsAdded} added, ${result.accountsSkipped} existing preserved.`
      );
      if (previewTemplate) {
        setPreviewTemplate(null);
      }
      await onTemplateApplied();
    } catch (err: unknown) {
      setErrorMessage(err instanceof Error ? err.message : 'Failed to apply template');
    } finally {
      setApplyingId(null);
    }
  };

  const getIndustryIcon = (id: string) => {
    switch (id) {
      case 'retail-ecommerce': return '🛒';
      case 'manufacturing': return '🏭';
      case 'wholesale-distribution': return '📦';
      case 'restaurants': return '🍽️';
      case 'hotels': return '🏨';
      case 'healthcare': return '🏥';
      case 'education': return '🎓';
      case 'it-software': return '💻';
      case 'consulting': return '💼';
      case 'construction': return '🏗️';
      case 'transportation': return '🚚';
      case 'agriculture': return '🌾';
      case 'freelancers': return '🎨';
      case 'trading': return '📈';
      case 'non-profit': return '🤝';
      default: return '🏢';
    }
  };

  return (
    <div className="account-templates-view">
      <div className="view-header">
        <div>
          <h2>{t('accounting.templates.title', 'Industry Account Templates')}</h2>
          <p className="subtitle">
            {t(
              'accounting.templates.subtitle',
              'Select from 16 specialized, tax-compliant industry charts of accounts. Applying a template enriches your accounts without overwriting or deleting custom accounts.'
            )}
          </p>
        </div>
      </div>

      {successMessage && (
        <div className="alert alert-success mb-4" role="status">
          ✅ {successMessage}
        </div>
      )}

      {errorMessage && (
        <div className="alert alert-danger mb-4" role="alert">
          ⚠️ {errorMessage}
        </div>
      )}

      {loading ? (
        <div className="loading-spinner">{t('loading', 'Loading industry templates…')}</div>
      ) : (
        <div className="templates-grid">
          {templates.map((tmpl) => (
            <div key={tmpl.id} className="template-card">
              <div className="template-card-header">
                <span className="template-icon">{getIndustryIcon(tmpl.id)}</span>
                <span className="template-badge">{tmpl.accountCount} {t('accounting.templates.accountsCount', 'Accounts')}</span>
              </div>
              <h3 className="template-title">{tmpl.name}</h3>
              <p className="template-desc">{tmpl.description}</p>

              <div className="template-card-footer">
                <button
                  type="button"
                  className="btn btn-outline btn-sm"
                  onClick={() => handlePreview(tmpl.id)}
                  disabled={previewLoading || applyingId !== null}
                >
                  👁️ {t('accounting.templates.previewBtn', 'Preview')}
                </button>
                <button
                  type="button"
                  className="btn btn-primary btn-sm"
                  onClick={() => handleApply(tmpl.id)}
                  disabled={applyingId === tmpl.id}
                >
                  {applyingId === tmpl.id
                    ? t('applying', 'Applying…')
                    : `+ ${t('accounting.templates.applyBtn', 'Apply Template')}`}
                </button>
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Preview Modal */}
      {previewTemplate && (
        <div className="modal-backdrop" onClick={() => setPreviewTemplate(null)}>
          <div className="modal-content modal-lg" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <div>
                <h3>
                  {getIndustryIcon(previewTemplate.id)} {previewTemplate.name}
                </h3>
                <p className="text-muted text-sm">{previewTemplate.description}</p>
              </div>
              <button
                type="button"
                className="close-btn"
                onClick={() => setPreviewTemplate(null)}
              >
                &times;
              </button>
            </div>

            <div className="modal-body modal-scroll">
              <div className="preview-meta mb-3">
                <span className="badge badge-posted">
                  {previewTemplate.accounts.length} {t('accounting.templates.templateAccounts', 'Standard Accounts')}
                </span>
                <span className="text-muted text-xs ml-3">
                  {t('accounting.templates.preserveNote', 'Existing custom accounts with different codes are preserved.')}
                </span>
              </div>

              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>{t('accounting.coa.code', 'Code')}</th>
                      <th>{t('accounting.coa.name', 'Account Name')}</th>
                      <th>{t('accounting.coa.type', 'Classification')}</th>
                      <th>{t('accounting.coa.subtype', 'Subtype')}</th>
                      <th>{t('accounting.coa.normalBalance', 'Normal Balance')}</th>
                      <th>{t('accounting.coa.description', 'Description')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {previewTemplate.accounts.map((acc) => (
                      <tr key={acc.code}>
                        <td className="font-mono font-bold">{acc.code}</td>
                        <td>{acc.name}</td>
                        <td>
                          <span className={`badge badge-type-${acc.type.toLowerCase()}`}>
                            {acc.type}
                          </span>
                        </td>
                        <td>{acc.subtype || '—'}</td>
                        <td>
                          <span className="badge-nb">{acc.normalBalance}</span>
                        </td>
                        <td className="text-muted text-xs">{acc.description || '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>

            <div className="modal-footer">
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => setPreviewTemplate(null)}
              >
                {t('close', 'Close')}
              </button>
              <button
                type="button"
                className="btn btn-primary"
                onClick={() => handleApply(previewTemplate.id)}
                disabled={applyingId === previewTemplate.id}
              >
                {applyingId === previewTemplate.id
                  ? t('applying', 'Applying…')
                  : `+ ${t('accounting.templates.applyBtn', 'Apply Template')}`}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

