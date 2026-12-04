import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';

export type ExportFormat = 'csv' | 'xlsx' | 'pdf';

interface ExportButtonsProps {
  onExport: (format: ExportFormat) => Promise<void> | void;
  disabled?: boolean;
  compact?: boolean;
}

export const ExportButtons: React.FC<ExportButtonsProps> = ({
  onExport,
  disabled = false,
  compact = false,
}) => {
  const { t } = useTranslation();
  const [downloading, setDownloading] = useState<ExportFormat | null>(null);

  const handleClick = async (fmt: ExportFormat) => {
    if (disabled || downloading) return;
    setDownloading(fmt);
    try {
      await onExport(fmt);
    } finally {
      setDownloading(null);
    }
  };

  const sizeClass = compact ? 'btn-sm' : '';

  return (
    <div className="export-buttons-group" style={{ display: 'inline-flex', gap: '0.4rem', flexWrap: 'wrap' }}>
      <button
        type="button"
        className={`btn btn-outline ${sizeClass}`.trim()}
        disabled={disabled || downloading !== null}
        onClick={() => handleClick('csv')}
        title={t('exportCSV', 'Export CSV')}
      >
        {downloading === 'csv' ? '…' : '📥'} {t('exportCSV', 'Export CSV')}
      </button>
      <button
        type="button"
        className={`btn btn-outline ${sizeClass}`.trim()}
        disabled={disabled || downloading !== null}
        onClick={() => handleClick('xlsx')}
        title={t('exportExcel', 'Export Excel (.xlsx)')}
      >
        {downloading === 'xlsx' ? '…' : '📊'} {t('exportExcel', 'Excel')}
      </button>
      <button
        type="button"
        className={`btn btn-outline ${sizeClass}`.trim()}
        disabled={disabled || downloading !== null}
        onClick={() => handleClick('pdf')}
        title={t('exportPDF', 'Export PDF')}
      >
        {downloading === 'pdf' ? '…' : '📄'} {t('exportPDF', 'PDF')}
      </button>
    </div>
  );
};
