import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { FinancialYear } from '../../types/accounting';
import PeriodCloseChecklistPanel from './PeriodCloseChecklistPanel';
import { FinancialYearClosingModal } from './FinancialYearClosingModal';

interface FinancialYearViewProps {
  financialYears: FinancialYear[];
  loading: boolean;
  onCreateFinancialYear: (req: Record<string, unknown>) => Promise<void>;
  onClosePeriod: (periodId: string) => Promise<void>;
  onReopenPeriod: (periodId: string, reason: string) => Promise<void>;
  onCreatePeriod?: (req: Record<string, unknown>) => Promise<void>;
  onFinancialYearClosed?: () => Promise<void>;
  onViewJournalEntry?: (journalEntryId: string) => void;
}

interface PeriodActionTarget {
  id: string;
  periodName: string;
  fyName: string;
  fyClosed: boolean;
}

export const FinancialYearView: React.FC<FinancialYearViewProps> = ({
  financialYears,
  loading,
  onCreateFinancialYear,
  onClosePeriod,
  onReopenPeriod,
  onCreatePeriod,
  onFinancialYearClosed,
  onViewJournalEntry,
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

  // Close / Reopen controls
  const [closeTarget, setCloseTarget] = useState<PeriodActionTarget | null>(null);
  const [reopenTarget, setReopenTarget] = useState<PeriodActionTarget | null>(null);
  const [reopenReason, setReopenReason] = useState('');
  const [actionError, setActionError] = useState('');
  const [actionSuccess, setActionSuccess] = useState('');
  const [actionBusy, setActionBusy] = useState(false);
  const [yearEndCloseTarget, setYearEndCloseTarget] = useState<FinancialYear | null>(null);

  const handleConfirmClose = async () => {
    if (!closeTarget) return;
    setActionBusy(true);
    setActionError('');
    setActionSuccess('');
    try {
      await onClosePeriod(closeTarget.id);
      setActionSuccess(
        t('accounting.fy.closeSuccess', 'Accounting period closed successfully.')
      );
      setCloseTarget(null);
    } catch (err: unknown) {
      setActionError(err instanceof Error ? err.message : 'Failed to close accounting period');
      setCloseTarget(null);
    } finally {
      setActionBusy(false);
    }
  };

  const handleConfirmReopen = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!reopenTarget) return;
    const trimmed = reopenReason.trim();
    if (trimmed.length < 5) {
      setActionError(
        t('accounting.fy.reopenReasonRequired', 'Reopen reason is required (minimum 5 characters).')
      );
      return;
    }
    setActionBusy(true);
    setActionError('');
    setActionSuccess('');
    try {
      await onReopenPeriod(reopenTarget.id, trimmed);
      setActionSuccess(
        t('accounting.fy.reopenSuccess', 'Accounting period reopened successfully.')
      );
      setReopenTarget(null);
      setReopenReason('');
    } catch (err: unknown) {
      setActionError(err instanceof Error ? err.message : 'Failed to reopen accounting period');
    } finally {
      setActionBusy(false);
    }
  };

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

      {actionError && <div className="alert alert-danger mb-3" role="alert">{actionError}</div>}
      {actionSuccess && <div className="alert alert-success mb-3" role="status">{actionSuccess}</div>}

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
                {fy.isClosed ? (
                  <button
                    className="btn btn-sm btn-outline ml-2"
                    onClick={() => setYearEndCloseTarget(fy)}
                  >
                    {t('accounting.fy.viewClosingSummaryBtn', 'View Closing Summary')}
                  </button>
                ) : (
                  <button
                    className="btn btn-sm btn-primary ml-2"
                    style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
                    onClick={() => setYearEndCloseTarget(fy)}
                  >
                    {t('accounting.fy.yearEndCloseBtn', 'Year-End Close')}
                  </button>
                )}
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
                              disabled={fy.isClosed}
                              title={fy.isClosed ? t('accounting.fy.cannotReopenClosedFy', 'Cannot reopen period in a closed financial year') : undefined}
                              onClick={() => {
                                setActionError('');
                                setActionSuccess('');
                                setReopenReason('');
                                setReopenTarget({
                                  id: p.id,
                                  periodName: p.periodName,
                                  fyName: fy.yearName,
                                  fyClosed: fy.isClosed,
                                });
                              }}
                            >
                              🔓 {t('accounting.fy.reopen', 'Reopen Period')}
                            </button>
                          ) : (
                            <button
                              className="btn btn-sm btn-outline text-danger"
                              disabled={fy.isClosed}
                              onClick={() => {
                                setActionError('');
                                setActionSuccess('');
                                setCloseTarget({
                                  id: p.id,
                                  periodName: p.periodName,
                                  fyName: fy.yearName,
                                  fyClosed: fy.isClosed,
                                });
                              }}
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
      {/* Close Period Confirmation Modal */}
      {closeTarget && (
        <div className="modal-backdrop" onClick={() => !actionBusy && setCloseTarget(null)}>
          <div className="modal-content" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <h3>{t('accounting.fy.confirmCloseTitle', 'Close Accounting Period')}</h3>
              <button className="btn-close" onClick={() => !actionBusy && setCloseTarget(null)}>
                ✕
              </button>
            </div>
            <div className="modal-body">
              <p>
                {t(
                  'accounting.fy.confirmCloseDesc',
                  'Close "{{period}}" ({{fy}})? The close checklist will be re-evaluated before locking. Hard blockers and unacknowledged warnings will prevent closure.',
                  { period: closeTarget.periodName, fy: closeTarget.fyName }
                )}
              </p>
            </div>
            <div className="modal-footer">
              <button
                type="button"
                className="btn btn-outline"
                disabled={actionBusy}
                onClick={() => setCloseTarget(null)}
              >
                {t('cancel', 'Cancel')}
              </button>
              <button
                type="button"
                className="btn btn-primary"
                disabled={actionBusy}
                onClick={handleConfirmClose}
              >
                {actionBusy
                  ? t('form.saving', 'Closing…')
                  : t('accounting.fy.closePeriod', 'Close Period')}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Reopen Period Modal */}
      {reopenTarget && (
        <div className="modal-backdrop" onClick={() => !actionBusy && setReopenTarget(null)}>
          <div className="modal-content" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <h3>{t('accounting.fy.reopenTitle', 'Reopen Accounting Period')}</h3>
              <button className="btn-close" onClick={() => !actionBusy && setReopenTarget(null)}>
                ✕
              </button>
            </div>
            <form onSubmit={handleConfirmReopen}>
              <div className="modal-body">
                {actionError && <div className="alert alert-danger mb-3" role="alert">{actionError}</div>}
                <p className="mb-3">
                  {t(
                    'accounting.fy.reopenDesc',
                    'Provide a mandatory audit reason to reopen "{{period}}" ({{fy}}).',
                    { period: reopenTarget.periodName, fy: reopenTarget.fyName }
                  )}
                </p>
                <div className="form-group">
                  <label htmlFor="reopen-reason-input">
                    {t('accounting.fy.reopenReasonLabel', 'Reason for Reopening')} *
                  </label>
                  <textarea
                    id="reopen-reason-input"
                    className="form-control"
                    rows={3}
                    value={reopenReason}
                    onChange={(e) => setReopenReason(e.target.value)}
                    placeholder={t('accounting.fy.reopenReasonPlaceholder', 'e.g. Late supplier invoice adjustment approved by CA')}
                    minLength={5}
                    maxLength={1000}
                    required
                  />
                </div>
              </div>
              <div className="modal-footer">
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={actionBusy}
                  onClick={() => setReopenTarget(null)}
                >
                  {t('cancel', 'Cancel')}
                </button>
                <button type="submit" className="btn btn-primary" disabled={actionBusy}>
                  {actionBusy
                    ? t('form.saving', 'Reopening…')
                    : t('accounting.fy.reopen', 'Reopen Period')}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {yearEndCloseTarget && (
        <FinancialYearClosingModal
          financialYear={yearEndCloseTarget}
          onClose={() => setYearEndCloseTarget(null)}
          onClosedSuccess={async () => {
            if (onFinancialYearClosed) {
              await onFinancialYearClosed();
            }
          }}
          onViewJournalEntry={onViewJournalEntry}
        />
      )}

      <PeriodCloseChecklistPanel financialYears={financialYears} />
    </div>
  );
};

