import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useApi } from '../../hooks/useApi';
import { useAuth } from '../../context/AuthContext';
import {
  FinancialYear,
  FinancialYearCloseResult,
  FinancialYearClosingPreview,
  FinancialYearClosingReadiness,
} from '../../types/accounting';

interface FinancialYearClosingModalProps {
  financialYear: FinancialYear;
  onClose: () => void;
  onClosedSuccess: () => Promise<void>;
  onViewJournalEntry?: (journalEntryId: string) => void;
}

const formatInr = (val: number) =>
  new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(val || 0);

export const FinancialYearClosingModal: React.FC<FinancialYearClosingModalProps> = ({
  financialYear,
  onClose,
  onClosedSuccess,
  onViewJournalEntry,
}) => {
  const { t } = useTranslation();
  const { request } = useApi();
  const { activeOrgId } = useAuth();

  const [readiness, setReadiness] = useState<FinancialYearClosingReadiness | null>(null);
  const [selectedReAccountId, setSelectedReAccountId] = useState<string>('');
  const [preview, setPreview] = useState<FinancialYearClosingPreview | null>(null);
  const [notes, setNotes] = useState('');
  const [confirmChecked, setConfirmChecked] = useState(false);
  const [loadingReadiness, setLoadingReadiness] = useState(true);
  const [loadingPreview, setLoadingPreview] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [closeResult, setCloseResult] = useState<FinancialYearCloseResult | null>(null);

  const loadReadiness = async () => {
    if (!activeOrgId) return;
    setLoadingReadiness(true);
    setErrorMsg('');
    try {
      if (financialYear.isClosed) {
        const summary = (await request(
          'GET',
          `/api/accounting/financial-years/${financialYear.id}/closing-summary?organizationId=${activeOrgId}`
        )) as FinancialYearCloseResult;
        setCloseResult(summary);
        return;
      }
      const data = (await request(
        'GET',
        `/api/accounting/financial-years/${financialYear.id}/closing-readiness?organizationId=${activeOrgId}`
      )) as FinancialYearClosingReadiness;
      setReadiness(data);
      const initialReId =
        data.suggestedRetainedEarningsAccountId ||
        (data.eligibleEquityAccounts?.length > 0 ? data.eligibleEquityAccounts[0].id : '');
      setSelectedReAccountId(initialReId);
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to evaluate year-end readiness');
    } finally {
      setLoadingReadiness(false);
    }
  };

  const loadPreview = async (accountId: string) => {
    if (!activeOrgId || !accountId) {
      setPreview(null);
      return;
    }
    setLoadingPreview(true);
    setErrorMsg('');
    try {
      const data = (await request(
        'GET',
        `/api/accounting/financial-years/${financialYear.id}/closing-preview?organizationId=${activeOrgId}&retainedEarningsAccountId=${accountId}`
      )) as FinancialYearClosingPreview;
      setPreview(data);
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to calculate closing preview');
      setPreview(null);
    } finally {
      setLoadingPreview(false);
    }
  };

  useEffect(() => {
    loadReadiness();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [financialYear.id, activeOrgId]);

  useEffect(() => {
    if (selectedReAccountId) {
      loadPreview(selectedReAccountId);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selectedReAccountId]);

  const handleConfirmYearEndClose = async () => {
    if (!activeOrgId || !selectedReAccountId || !readiness?.readyToClose || !confirmChecked) return;
    setSubmitting(true);
    setErrorMsg('');
    try {
      const result = (await request(
        'POST',
        `/api/accounting/financial-years/${financialYear.id}/close?organizationId=${activeOrgId}`,
        {
          retainedEarningsAccountId: selectedReAccountId,
          notes: notes.trim() || undefined,
        }
      )) as FinancialYearCloseResult;
      setCloseResult(result);
      await onClosedSuccess();
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to close financial year');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="modal-backdrop" onClick={() => !submitting && onClose()}>
      <div
        className="modal-content"
        style={{ maxWidth: '860px', width: '95%', maxHeight: '90vh', overflowY: 'auto' }}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="modal-header">
          <div>
            <h3>
              {t('accounting.fy.yearEndCloseTitle', 'Financial Year-End Closing')}: {financialYear.yearName}
            </h3>
            <span className="text-xs text-muted">
              {financialYear.startDate} {t('to', 'to')} {financialYear.endDate}
            </span>
          </div>
          <button className="btn-close" onClick={() => !submitting && onClose()}>
            ✕
          </button>
        </div>

        <div className="modal-body">
          {errorMsg && (
            <div className="alert alert-danger mb-3" role="alert">
              {errorMsg}
            </div>
          )}

          {closeResult ? (
            <div className="alert alert-success" role="status">
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '8px' }}>
                <h4 style={{ marginTop: 0, marginBottom: '8px' }}>
                  {t('accounting.fy.yearEndCloseSuccess', 'Executed Year-End Closing (Locked)')}
                </h4>
                <span className="badge badge-posted">
                  {t('accounting.fy.executedBadge', 'POSTED & LOCKED')}
                </span>
              </div>
              <p>
                {t('accounting.fy.retainedEarningsAccount', 'Retained Earnings Account')}:{' '}
                <strong>
                  {closeResult.retainedEarningsAccountCode} - {closeResult.retainedEarningsAccountName}
                </strong>
              </p>
              <p>
                {t('accounting.fy.totalIncome', 'Total Income')}:{' '}
                <strong>{formatInr(closeResult.totalIncome)}</strong> |{' '}
                {t('accounting.fy.totalExpenses', 'Total Expenses')}:{' '}
                <strong>{formatInr(closeResult.totalExpense)}</strong> |{' '}
                {t('accounting.fy.netProfitOrLoss', 'Net Profit / (Loss)')}:{' '}
                <strong>{formatInr(closeResult.netProfitOrLoss)}</strong>
              </p>
              <p>
                {t('accounting.fy.closedAtLabel', 'Closed At')}:{' '}
                <strong>{new Date(closeResult.closedAt).toLocaleString()}</strong>
              </p>
              {closeResult.notes && (
                <p>
                  {t('accounting.fy.closingNotes', 'Closing Notes')}: <strong>{closeResult.notes}</strong>
                </p>
              )}
              <p style={{ marginBottom: 0 }}>
                {t('accounting.fy.closingJournalRef', 'Closing Journal Reference')}:{' '}
                <strong>
                  {closeResult.closingEntryPosted
                    ? `${closeResult.closingJournalEntryNumber || ''} (${closeResult.closingJournalEntryId})`
                    : t('accounting.fy.noZeroJournalNeeded', 'Zero P&L balances — no closing journal required')}
                </strong>
                {closeResult.closingEntryPosted && closeResult.closingJournalEntryId && onViewJournalEntry && (
                  <button
                    type="button"
                    className="btn btn-outline btn-xs ml-2"
                    onClick={() => {
                      onViewJournalEntry(closeResult.closingJournalEntryId!);
                      onClose();
                    }}
                  >
                    {t('accounting.fy.viewClosingJournal', 'View Closing Journal')}
                  </button>
                )}
              </p>
            </div>
          ) : loadingReadiness ? (
            <div className="loading-spinner">
              {t('accounting.fy.evaluatingReadiness', 'Evaluating year-end readiness…')}
            </div>
          ) : (
            readiness && (
              <div>
                {/* Readiness Summary */}
                <div
                  className="mb-4"
                  style={{
                    padding: '12px 16px',
                    borderRadius: '8px',
                    border: '1px solid #e5e7eb',
                    backgroundColor: '#fafafa',
                  }}
                >
                  <div
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                      flexWrap: 'wrap',
                      gap: '8px',
                    }}
                  >
                    <div>
                      <strong>{t('accounting.fy.readinessStatus', 'Year-End Readiness')}: </strong>
                      <span
                        className={`badge ${readiness.readyToClose ? 'badge-posted' : 'badge-reversed'}`}
                      >
                        {readiness.readyToClose
                          ? t('accounting.fy.readyToClose', 'Ready for Year-End Close')
                          : t('accounting.fy.notReadyToClose', 'Blocked / Warnings Pending')}
                      </span>
                    </div>
                    <div className="text-sm text-muted">
                      {t('accounting.fy.periodsClosedCount', 'Periods Closed')}: {readiness.closedPeriods}/
                      {readiness.totalPeriods} ({t('accounting.fy.openPeriodsCount', 'Open')}:{' '}
                      {readiness.openPeriods})
                    </div>
                  </div>

                  <div className="table-responsive mt-3">
                    <table className="data-table">
                      <thead>
                        <tr>
                          <th>{t('accounting.fy.checkTitle', 'Check')}</th>
                          <th>{t('status', 'Status')}</th>
                          <th>{t('details', 'Details')}</th>
                        </tr>
                      </thead>
                      <tbody>
                        {readiness.items.map((item) => (
                          <tr key={item.code}>
                            <td>
                              <div className="font-bold">{item.title}</div>
                              <div className="text-xs text-muted">{item.code}</div>
                            </td>
                            <td>
                              <span
                                className={`badge ${
                                  item.status === 'PASS' ? 'badge-posted' : 'badge-reversed'
                                }`}
                              >
                                {item.status}
                              </span>
                            </td>
                            <td>
                              <div>{item.details}</div>
                              {item.status !== 'PASS' && (
                                <div className="text-xs text-muted mt-1">{item.correctiveAction}</div>
                              )}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>

                {/* Retained Earnings Account Selection */}
                <div className="form-group mb-3">
                  <label htmlFor="retained-earnings-select">
                    {t('accounting.fy.retainedEarningsAccount', 'Retained Earnings Equity Account')} *
                  </label>
                  <select
                    id="retained-earnings-select"
                    className="form-control"
                    value={selectedReAccountId}
                    onChange={(e) => setSelectedReAccountId(e.target.value)}
                    disabled={submitting}
                  >
                    <option value="">
                      {t('accounting.fy.selectEquityAccount', '-- Select Equity Account --')}
                    </option>
                    {readiness.eligibleEquityAccounts.map((acc) => (
                      <option key={acc.id} value={acc.id}>
                        {acc.accountCode} - {acc.accountName}
                      </option>
                    ))}
                  </select>
                </div>

                {/* Closing Balance Preview */}
                {loadingPreview ? (
                  <div className="loading-spinner">
                    {t('accounting.fy.calculatingPreview', 'Calculating closing balances…')}
                  </div>
                ) : (
                  preview && (
                    <div
                      className="mb-4"
                      style={{
                        padding: '12px 16px',
                        borderRadius: '8px',
                        border: '1px solid #fed7aa',
                        backgroundColor: '#fff7ed',
                      }}
                    >
                      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '8px' }}>
                        <h4 style={{ marginTop: 0, marginBottom: 0, color: '#9a3412' }}>
                          {t('accounting.fy.closingPreviewTitle', 'Closing Balance & Transfer Preview')}
                        </h4>
                        <span className="badge badge-draft">
                          {t('accounting.fy.previewOnlyBadge', 'Preview Only — Not Yet Posted')}
                        </span>
                      </div>
                      <div
                        style={{
                          display: 'grid',
                          gridTemplateColumns: 'repeat(auto-fit, minmax(170px, 1fr))',
                          gap: '12px',
                          marginBottom: '12px',
                        }}
                      >
                        <div>
                          <div className="text-xs text-muted">
                            {t('accounting.fy.totalIncome', 'Total Income')}
                          </div>
                          <div className="font-bold">{formatInr(preview.totalIncome)}</div>
                        </div>
                        <div>
                          <div className="text-xs text-muted">
                            {t('accounting.fy.totalExpenses', 'Total Expenses')}
                          </div>
                          <div className="font-bold">{formatInr(preview.totalExpenses)}</div>
                        </div>
                        <div>
                          <div className="text-xs text-muted">
                            {t('accounting.fy.netProfitOrLoss', 'Net Profit / (Loss)')}
                          </div>
                          <div className="font-bold">{formatInr(preview.netProfitOrLoss)}</div>
                        </div>
                        <div>
                          <div className="text-xs text-muted">
                            {t('accounting.fy.reconciliation', 'Closing Debit / Credit')}
                          </div>
                          <div className="font-bold">
                            {formatInr(preview.totalClosingDebit)} / {formatInr(preview.totalClosingCredit)}{' '}
                            {preview.balanced ? '✓' : '✗'}
                          </div>
                        </div>
                      </div>

                      {preview.closingEntryRequired ? (
                        <div className="table-responsive">
                          <table className="data-table">
                            <thead>
                              <tr>
                                <th>{t('accounting.account', 'Account')}</th>
                                <th className="text-right">{t('accounting.debit', 'Debit')}</th>
                                <th className="text-right">{t('accounting.credit', 'Credit')}</th>
                              </tr>
                            </thead>
                            <tbody>
                              {preview.journalLines.map((line, idx) => (
                                <tr key={`${line.accountId}-${idx}`}>
                                  <td>
                                    <div className="font-bold">
                                      {line.accountCode} - {line.accountName}
                                    </div>
                                    <div className="text-xs text-muted">{line.description}</div>
                                  </td>
                                  <td className="text-right">{formatInr(line.debitAmount)}</td>
                                  <td className="text-right">{formatInr(line.creditAmount)}</td>
                                </tr>
                              ))}
                            </tbody>
                          </table>
                        </div>
                      ) : (
                        <p className="text-sm text-muted">
                          {t(
                            'accounting.fy.zeroClosingNotice',
                            'All income and expense balances for this financial year are zero. No closing journal entry will be created.'
                          )}
                        </p>
                      )}
                    </div>
                  )
                )}

                {readiness.readyToClose && (
                  <>
                    <div className="form-group mb-3">
                      <label htmlFor="fy-close-notes">
                        {t('accounting.fy.closingNotes', 'Closing Notes (Optional)')}
                      </label>
                      <input
                        id="fy-close-notes"
                        type="text"
                        className="form-control"
                        value={notes}
                        onChange={(e) => setNotes(e.target.value)}
                        maxLength={1000}
                        placeholder={t(
                          'accounting.fy.closingNotesPlaceholder',
                          'e.g. Approved by statutory auditor'
                        )}
                      />
                    </div>

                    <label
                      style={{ display: 'flex', alignItems: 'center', gap: '8px', cursor: 'pointer' }}
                    >
                      <input
                        type="checkbox"
                        checked={confirmChecked}
                        onChange={(e) => setConfirmChecked(e.target.checked)}
                      />
                      <span>
                        {t(
                          'accounting.fy.confirmYearEndCheckbox',
                          'I confirm that all period balances are reviewed and understand that closing this financial year will post the closing journal and lock all periods.'
                        )}
                      </span>
                    </label>
                  </>
                )}
              </div>
            )
          )}
        </div>

        <div className="modal-footer">
          <button
            type="button"
            className="btn btn-outline"
            disabled={submitting}
            onClick={onClose}
          >
            {closeResult ? t('close', 'Close') : t('cancel', 'Cancel')}
          </button>
          {!closeResult && (
            <button
              type="button"
              className="btn btn-primary"
              style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
              disabled={
                submitting ||
                loadingReadiness ||
                loadingPreview ||
                !readiness?.readyToClose ||
                !selectedReAccountId ||
                !confirmChecked
              }
              onClick={handleConfirmYearEndClose}
            >
              {submitting
                ? t('form.saving', 'Closing Financial Year…')
                : t('accounting.fy.confirmYearEndCloseBtn', 'Post Closing Journal & Close Year')}
            </button>
          )}
        </div>
      </div>
    </div>
  );
};
