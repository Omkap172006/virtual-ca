import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { FinancialYear } from '../../types/accounting';
import PeriodCloseChecklistPanel from './PeriodCloseChecklistPanel';

interface FinancialYearViewProps {
  financialYears: FinancialYear[];
  loading: boolean;
  onCreateFinancialYear: (req: Record<string, unknown>) => Promise<void>;
  onClosePeriod: (periodId: string) => Promise<void>;
  onReopenPeriod: (periodId: string) => Promise<void>;
  onCreatePeriod?: (req: Record<string, unknown>) => Promise<void>;
}

export const FinancialYearView: React.FC<FinancialYearViewProps> = ({
  financialYears,
  loading,
  onCreateFinancialYear,
  onClosePeriod,
  onReopenPeriod,
  onCreatePeriod,
}) => {
  const { t } = useTranslation();
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [isPeriodModalOpen, setIsPeriodModalOpen] = useState(false);
  const [selectedFyId, setSelectedFyId] = useState<string>('');

  // FY Form
  const [yearName, setYearName] = useState('');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');

  // Period Form
  const [periodNumber, setPeriodNumber] = useState<number>(1);
  const [periodName, setPeriodName] = useState('');
  const [periodStartDate, setPeriodStartDate] = useState('');
  const [periodEndDate, setPeriodEndDate] = useState('');

  const setIndiaPreset = () => {
    const currentYear = new Date().getFullYear();
    setYearName(`FY ${currentYear}-${String(currentYear + 1).slice(2)}`);
    setStartDate(`${currentYear}-04-01`);
    setEndDate(`${currentYear + 1}-03-31`);
  };

  const setCalendarPreset = () => {
    const currentYear = new Date().getFullYear();
    setYearName(`FY ${currentYear}`);
    setStartDate(`${currentYear}-01-01`);
    setEndDate(`${currentYear}-12-31`);
  };

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!yearName.trim() || !startDate || !endDate) {
      setErrorMsg(t('validation.required', 'Please fill all required fields.'));
      return;
    }

    if (new Date(startDate) > new Date(endDate)) {
      setErrorMsg(t('accounting.fy.dateOrderError', 'Start date cannot be after end date.'));
      return;
    }

    // Overlap check against existing FY
    const overlaps = financialYears.some((fy) => {
      const existingStart = new Date(fy.startDate);
      const existingEnd = new Date(fy.endDate);
      const newStart = new Date(startDate);
      const newEnd = new Date(endDate);
      return !(newEnd < existingStart || newStart > existingEnd);
    });

    if (overlaps) {
      setErrorMsg(
        t(
          'accounting.fy.overlapError',
          'Dates overlap with an existing financial year. Each financial year must have non-overlapping dates.'
        )
      );
      return;
    }

    setSubmitting(true);
    setErrorMsg('');
    try {
      await onCreateFinancialYear({
        name: yearName.trim(),
        startDate,
        endDate,
      });
      setIsModalOpen(false);
      setYearName('');
      setStartDate('');
      setEndDate('');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to create financial year');
    } finally {
      setSubmitting(false);
    }
  };

  const handleCreatePeriodSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedFyId || !periodName.trim() || !periodStartDate || !periodEndDate) {
      setErrorMsg(t('validation.required', 'Please fill all required period fields.'));
      return;
    }

    setSubmitting(true);
    setErrorMsg('');
    try {
      if (onCreatePeriod) {
        await onCreatePeriod({
          financialYearId: selectedFyId,
          periodNumber: Number(periodNumber) || 1,
          periodName: periodName.trim(),
          startDate: periodStartDate,
          endDate: periodEndDate,
        });
      }
      setIsPeriodModalOpen(false);
      setPeriodName('');
      setPeriodStartDate('');
      setPeriodEndDate('');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to create accounting period');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="financial-years-view">
      <div className="view-header">
        <div>
          <h2>{t('accounting.fy.title', 'Financial Years & Accounting Periods')}</h2>
          <p className="subtitle">
            {t(
              'accounting.fy.subtitle',
              'Manage accounting calendars, monthly periods, and lock closed periods to prevent backdated entries.'
            )}
          </p>
        </div>
        <div className="header-actions">
          <button className="btn btn-primary" onClick={() => setIsModalOpen(true)}>
            + {t('accounting.fy.newYear', 'Add Financial Year')}
          </button>
        </div>
      </div>

      {loading ? (
        <div className="loading-spinner">{t('loading', 'Loading financial periods…')}</div>
      ) : financialYears.length > 0 ? (
        financialYears.map((fy) => (
          <div key={fy.id} className="section-card mb-4">
            <div className="section-header">
              <div>
                <h3>{fy.yearName}</h3>
                <span className="text-muted">
                  📅 {fy.startDate} {t('to', 'to')} {fy.endDate}
                </span>
              </div>
              <div className="fy-header-meta">
                <span className={`badge ${fy.isClosed ? 'badge-reversed' : 'badge-posted'}`}>
                  {fy.isClosed
                    ? t('accounting.fy.closed', 'Fiscal Year Closed')
                    : t('accounting.fy.open', 'Fiscal Year Open')}
                </span>
                {onCreatePeriod && !fy.isClosed && (
                  <button
                    className="btn btn-outline btn-xs ml-2"
                    onClick={() => {
                      setSelectedFyId(fy.id);
                      setPeriodNumber((fy.periods?.length || 0) + 1);
                      setIsPeriodModalOpen(true);
                    }}
                  >
                    + {t('accounting.fy.addPeriod', 'Add Period')}
                  </button>
                )}
              </div>
            </div>

            {fy.periods && fy.periods.length > 0 && (
              <div className="table-responsive mt-3">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>#</th>
                      <th>{t('accounting.fy.periodName', 'Period Name')}</th>
                      <th>{t('from', 'Start Date')}</th>
                      <th>{t('to', 'End Date')}</th>
                      <th>{t('status', 'Status')}</th>
                      <th className="text-right">{t('actions', 'Actions')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {fy.periods.map((p) => (
                      <tr key={p.id}>
                        <td>{p.periodNumber}</td>
                        <td className="font-bold">{p.periodName}</td>
                        <td>{p.startDate}</td>
                        <td>{p.endDate}</td>
                        <td>
                          <span className={`badge ${p.isClosed ? 'badge-reversed' : 'badge-posted'}`}>
                            {p.isClosed ? t('closed', 'Closed (Locked)') : t('open', 'Open for Posting')}
                          </span>
                        </td>
                        <td className="text-right table-actions">
                          {p.isClosed ? (
                            <button
                              className="btn btn-sm btn-outline"
                              onClick={() => onReopenPeriod(p.id)}
                            >
                              🔓 {t('accounting.fy.reopen', 'Reopen Period')}
                            </button>
                          ) : (
                            <button
                              className="btn btn-sm btn-outline text-danger"
                              onClick={() => onClosePeriod(p.id)}
                            >
                              🔒 {t('accounting.fy.closePeriod', 'Close Period')}
                            </button>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        ))
      ) : (
        <div className="empty-state">
          <p>{t('accounting.fy.noYears', 'No financial years configured yet.')}</p>
        </div>
      )}

      {/* Add FY Modal */}
      {isModalOpen && (
        <div className="modal-backdrop" onClick={() => setIsModalOpen(false)}>
          <div className="modal-content" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <h3>{t('accounting.fy.createTitle', 'Create Financial Year')}</h3>
              <button className="btn-close" onClick={() => setIsModalOpen(false)}>
                ✕
              </button>
            </div>
            <form onSubmit={handleCreate}>
              <div className="modal-body">
                {errorMsg && <div className="alert alert-danger">{errorMsg}</div>}

                {/* Preset Helpers */}
                <div className="preset-buttons mb-3">
                  <span className="text-xs text-muted mr-2">{t('accounting.fy.presets', 'Presets:')}</span>
                  <button
                    type="button"
                    className="btn btn-outline btn-xs mr-2"
                    onClick={setIndiaPreset}
                  >
                    🇮🇳 {t('accounting.fy.presetIndia', 'India (1 Apr - 31 Mar)')}
                  </button>
                  <button
                    type="button"
                    className="btn btn-outline btn-xs"
                    onClick={setCalendarPreset}
                  >
                    🌐 {t('accounting.fy.presetCalendar', 'Calendar Year (1 Jan - 31 Dec)')}
                  </button>
                </div>

                <div className="form-group">
                  <label>{t('accounting.fy.yearName', 'Financial Year Name')} *</label>
                  <input
                    type="text"
                    className="form-control"
                    value={yearName}
                    onChange={(e) => setYearName(e.target.value)}
                    placeholder="e.g. FY 2026-27"
                    required
                  />
                </div>

                <div className="form-group-row">
                  <div className="form-group">
                    <label>{t('from', 'Start Date')} *</label>
                    <input
                      type="date"
                      className="form-control"
                      value={startDate}
                      onChange={(e) => setStartDate(e.target.value)}
                      required
                    />
                  </div>
                  <div className="form-group">
                    <label>{t('to', 'End Date')} *</label>
                    <input
                      type="date"
                      className="form-control"
                      value={endDate}
                      onChange={(e) => setEndDate(e.target.value)}
                      required
                    />
                  </div>
                </div>
              </div>

              <div className="modal-footer">
                <button
                  type="button"
                  className="btn btn-outline"
                  onClick={() => setIsModalOpen(false)}
                >
                  {t('cancel', 'Cancel')}
                </button>
                <button type="submit" className="btn btn-primary" disabled={submitting}>
                  {submitting ? t('form.saving', 'Creating…') : t('create', 'Create Financial Year')}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Add Period Modal */}
      {isPeriodModalOpen && (
        <div className="modal-backdrop" onClick={() => setIsPeriodModalOpen(false)}>
          <div className="modal-content" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <h3>{t('accounting.fy.addPeriod', 'Add Accounting Period')}</h3>
              <button className="btn-close" onClick={() => setIsPeriodModalOpen(false)}>
                ✕
              </button>
            </div>
            <form onSubmit={handleCreatePeriodSubmit}>
              <div className="modal-body">
                {errorMsg && <div className="alert alert-danger">{errorMsg}</div>}

                <div className="form-group-row">
                  <div className="form-group">
                    <label>{t('accounting.fy.periodNumber', 'Period #')} *</label>
                    <input
                      type="number"
                      min="1"
                      className="form-control"
                      value={periodNumber}
                      onChange={(e) => setPeriodNumber(parseInt(e.target.value) || 1)}
                      required
                    />
                  </div>
                  <div className="form-group">
                    <label>{t('accounting.fy.periodName', 'Period Name')} *</label>
                    <input
                      type="text"
                      className="form-control"
                      value={periodName}
                      onChange={(e) => setPeriodName(e.target.value)}
                      placeholder="e.g. April 2026 or Q1 Special"
                      required
                    />
                  </div>
                </div>

                <div className="form-group-row">
                  <div className="form-group">
                    <label>{t('from', 'Start Date')} *</label>
                    <input
                      type="date"
                      className="form-control"
                      value={periodStartDate}
                      onChange={(e) => setPeriodStartDate(e.target.value)}
                      required
                    />
                  </div>
                  <div className="form-group">
                    <label>{t('to', 'End Date')} *</label>
                    <input
                      type="date"
                      className="form-control"
                      value={periodEndDate}
                      onChange={(e) => setPeriodEndDate(e.target.value)}
                      required
                    />
                  </div>
                </div>
              </div>

              <div className="modal-footer">
                <button
                  type="button"
                  className="btn btn-outline"
                  onClick={() => setIsPeriodModalOpen(false)}
                >
                  {t('cancel', 'Cancel')}
                </button>
                <button type="submit" className="btn btn-primary" disabled={submitting}>
                  {submitting ? t('form.saving', 'Creating…') : t('create', 'Create Period')}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
      <PeriodCloseChecklistPanel financialYears={financialYears} />
    </div>
  );
};

