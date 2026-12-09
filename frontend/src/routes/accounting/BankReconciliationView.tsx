import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useApi } from '../../hooks/useApi';
import {
  BankAccountResponse,
  BankReconciliationItemResponse,
  BankReconciliationResponse,
} from '../../types/banking';

interface BankReconciliationViewProps {
  organizationId: string;
  currencySymbol: string;
  canManage: boolean;
  bankAccounts: BankAccountResponse[];
}

const formatInr = (val: number | undefined | null, symbol = '₹') => {
  const num = typeof val === 'number' && !Number.isNaN(val) ? val : 0;
  return `${symbol}${num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
};

export const BankReconciliationView: React.FC<BankReconciliationViewProps> = ({
  organizationId,
  currencySymbol,
  canManage,
  bankAccounts,
}) => {
  const { t } = useTranslation();
  const { request, downloadFile } = useApi();

  const [selectedAccountId, setSelectedAccountId] = useState<string>('');
  const [asOfDate, setAsOfDate] = useState<string>(() => new Date().toISOString().slice(0, 10));
  const [stmtOpeningInput, setStmtOpeningInput] = useState<string>('');
  const [stmtClosingInput, setStmtClosingInput] = useState<string>('');
  const [notes, setNotes] = useState<string>('');

  const [activeReport, setActiveReport] = useState<BankReconciliationResponse | null>(null);
  const [history, setHistory] = useState<BankReconciliationResponse[]>([]);

  const [finalizeOpen, setFinalizeOpen] = useState<boolean>(false);
  const [discrepancyReason, setDiscrepancyReason] = useState<string>('');
  const [confirmDiff, setConfirmDiff] = useState<boolean>(false);

  const [loading, setLoading] = useState<boolean>(false);
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  useEffect(() => {
    if (bankAccounts.length > 0 && !selectedAccountId) {
      const def = bankAccounts.find((a) => a.isDefault) || bankAccounts[0];
      setSelectedAccountId(def.id);
    }
  }, [bankAccounts, selectedAccountId]);

  const loadHistory = useCallback(async () => {
    if (!organizationId || !selectedAccountId) return;
    try {
      const res = await request(
        'GET',
        `/api/accounting/banking/accounts/${selectedAccountId}/reconciliations?organizationId=${organizationId}&page=0&size=20`
      );
      setHistory(res?.content || []);
    } catch {
      setHistory([]);
    }
  }, [organizationId, selectedAccountId, request]);

  useEffect(() => {
    loadHistory();
  }, [loadHistory]);

  const handlePreview = async () => {
    if (!organizationId || !selectedAccountId || !asOfDate) return;
    setLoading(true);
    setError(null);
    setSuccessMsg(null);
    setFinalizeOpen(false);
    try {
      const params = new URLSearchParams({ organizationId, asOfDate });
      if (stmtOpeningInput.trim() !== '') params.set('statementOpeningBalance', stmtOpeningInput.trim());
      if (stmtClosingInput.trim() !== '') params.set('statementClosingBalance', stmtClosingInput.trim());
      const res: BankReconciliationResponse = await request(
        'GET',
        `/api/accounting/banking/accounts/${selectedAccountId}/reconciliations/preview?${params.toString()}`
      );
      setActiveReport(res);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.brs.previewError', 'Failed to preview reconciliation.'));
    } finally {
      setLoading(false);
    }
  };

  const handleCreateDraft = async () => {
    if (!canManage || !selectedAccountId || !asOfDate) return;
    if (stmtClosingInput.trim() === '') {
      setError(t('accounting.banking.brs.closingRequired', 'Enter the bank statement closing balance to save a draft.'));
      return;
    }
    setSubmitting(true);
    setError(null);
    setSuccessMsg(null);
    try {
      const payload = {
        asOfDate,
        statementOpeningBalance: stmtOpeningInput.trim() !== '' ? Number(stmtOpeningInput) : null,
        statementClosingBalance: Number(stmtClosingInput),
        notes: notes.trim() || null,
      };
      const saved: BankReconciliationResponse = await request(
        'POST',
        `/api/accounting/banking/accounts/${selectedAccountId}/reconciliations?organizationId=${organizationId}`,
        payload
      );
      setActiveReport(saved);
      setSuccessMsg(t('accounting.banking.brs.draftSaved', 'Reconciliation draft saved. Review and finalize when ready.'));
      await loadHistory();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.brs.draftError', 'Failed to save reconciliation draft.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleFinalize = async () => {
    if (!canManage || !activeReport?.id) return;
    const hasDiff = Math.abs(activeReport.differenceAmount || 0) > 0.0001;
    if (hasDiff && (!confirmDiff || !discrepancyReason.trim())) {
      setError(t('accounting.banking.brs.diffReasonRequired', 'Provide a discrepancy reason and confirm to finalize with a difference.'));
      return;
    }
    setSubmitting(true);
    setError(null);
    setSuccessMsg(null);
    try {
      const finalized: BankReconciliationResponse = await request(
        'POST',
        `/api/accounting/banking/reconciliations/${activeReport.id}/finalize?organizationId=${organizationId}`,
        {
          confirmDifference: confirmDiff,
          discrepancyReason: discrepancyReason.trim() || null,
        }
      );
      setActiveReport(finalized);
      setFinalizeOpen(false);
      setDiscrepancyReason('');
      setConfirmDiff(false);
      setSuccessMsg(t('accounting.banking.brs.finalizedSuccess', 'Bank reconciliation finalized successfully.'));
      await loadHistory();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.brs.finalizeError', 'Failed to finalize reconciliation.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleViewDetail = async (id: string) => {
    setLoading(true);
    setError(null);
    setSuccessMsg(null);
    setFinalizeOpen(false);
    try {
      const detail: BankReconciliationResponse = await request(
        'GET',
        `/api/accounting/banking/reconciliations/${id}?organizationId=${organizationId}`
      );
      setActiveReport(detail);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.brs.loadError', 'Failed to load reconciliation details.'));
    } finally {
      setLoading(false);
    }
  };

  const handleExport = async (id: string) => {
    try {
      await downloadFile(
        `/api/accounting/banking/reconciliations/${id}/export?organizationId=${organizationId}`,
        `bank_reconciliation_${id}.csv`
      );
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.brs.exportError', 'Failed to export reconciliation.'));
    }
  };

  const groupedItems = useMemo(() => {
    const items = activeReport?.items || [];
    return {
      depositsInTransit: items.filter((i) => i.classification === 'DEPOSIT_IN_TRANSIT'),
      outstandingPayments: items.filter((i) => i.classification === 'OUTSTANDING_PAYMENT'),
      unrecordedStatement: items.filter(
        (i) => i.classification === 'UNRECORDED_STATEMENT_CREDIT' || i.classification === 'UNRECORDED_STATEMENT_DEBIT'
      ),
      matched: items.filter((i) => i.classification === 'MATCHED'),
    };
  }, [activeReport]);

  const renderItemTable = (title: string, rows: BankReconciliationItemResponse[], emptyMsg: string) => (
    <div style={{ border: '1px solid #E5E7EB', borderRadius: '10px', background: '#FFFFFF', padding: '0.9rem' }}>
      <h4 style={{ margin: '0 0 0.6rem', fontSize: '0.95rem', color: '#111827' }}>
        {title} ({rows.length})
      </h4>
      {rows.length === 0 ? (
        <div style={{ fontSize: '0.84rem', color: '#6B7280' }}>{emptyMsg}</div>
      ) : (
        <div style={{ overflowX: 'auto' }}>
          <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.82rem' }}>
            <thead>
              <tr style={{ borderBottom: '1px solid #E5E7EB', textAlign: 'left', color: '#6B7280' }}>
                <th style={{ padding: '0.45rem' }}>{t('common.date', 'Date')}</th>
                <th style={{ padding: '0.45rem' }}>{t('accounting.banking.brs.direction', 'Direction')}</th>
                <th style={{ padding: '0.45rem' }}>{t('accounting.banking.brs.reference', 'Reference')}</th>
                <th style={{ padding: '0.45rem' }}>{t('common.description', 'Description')}</th>
                <th style={{ padding: '0.45rem', textAlign: 'right' }}>{t('common.amount', 'Amount')}</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((row, idx) => (
                <tr key={row.id || `${row.classification}-${idx}`} style={{ borderBottom: '1px solid #F3F4F6' }}>
                  <td style={{ padding: '0.45rem' }}>{row.itemDate}</td>
                  <td style={{ padding: '0.45rem' }}>{row.direction}</td>
                  <td style={{ padding: '0.45rem' }}>{row.referenceNumber || '—'}</td>
                  <td style={{ padding: '0.45rem' }}>{row.description || '—'}</td>
                  <td style={{ padding: '0.45rem', textAlign: 'right', fontWeight: 600 }}>
                    {formatInr(row.reconciledAmount, currencySymbol)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '1.25rem' }}>
      <div>
        <h2 style={{ margin: 0, fontSize: '1.3rem', color: '#111827' }}>
          {t('accounting.banking.brs.title', 'Bank Reconciliation Statement (BRS)')}
        </h2>
        <p style={{ margin: '0.25rem 0 0', fontSize: '0.875rem', color: '#6B7280' }}>
          {t('accounting.banking.brs.subtitle', 'Reconcile bank statement closing balances against book ledger balances as of a selected date.')}
        </p>
      </div>

      {/* Controls */}
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '0.75rem', padding: '1rem', borderRadius: '10px', border: '1px solid #E5E7EB', background: '#FFFFFF' }}>
        <div>
          <label style={{ display: 'block', fontSize: '0.78rem', color: '#4B5563', marginBottom: '0.25rem' }}>
            {t('accounting.banking.brs.bankAccount', 'Bank Account')}
          </label>
          <select
            aria-label={t('accounting.banking.brs.bankAccount', 'Bank Account')}
            value={selectedAccountId}
            onChange={(e) => {
              setSelectedAccountId(e.target.value);
              setActiveReport(null);
            }}
            style={{ width: '100%', padding: '0.45rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
          >
            {bankAccounts.map((acc) => (
              <option key={acc.id} value={acc.id}>
                {acc.bankName} ({acc.accountNumberMasked})
              </option>
            ))}
          </select>
        </div>

        <div>
          <label style={{ display: 'block', fontSize: '0.78rem', color: '#4B5563', marginBottom: '0.25rem' }}>
            {t('accounting.banking.brs.asOfDate', 'As-of Date')}
          </label>
          <input
            type="date"
            aria-label={t('accounting.banking.brs.asOfDate', 'As-of Date')}
            value={asOfDate}
            onChange={(e) => setAsOfDate(e.target.value)}
            style={{ width: '100%', padding: '0.42rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
          />
        </div>

        <div>
          <label style={{ display: 'block', fontSize: '0.78rem', color: '#4B5563', marginBottom: '0.25rem' }}>
            {t('accounting.banking.brs.stmtOpening', 'Statement Opening Balance')}
          </label>
          <input
            type="number"
            step="0.01"
            placeholder="0.00"
            aria-label={t('accounting.banking.brs.stmtOpening', 'Statement Opening Balance')}
            value={stmtOpeningInput}
            onChange={(e) => setStmtOpeningInput(e.target.value)}
            style={{ width: '100%', padding: '0.42rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
          />
        </div>

        <div>
          <label style={{ display: 'block', fontSize: '0.78rem', color: '#4B5563', marginBottom: '0.25rem' }}>
            {t('accounting.banking.brs.stmtClosing', 'Statement Closing Balance')}
          </label>
          <input
            type="number"
            step="0.01"
            placeholder="0.00"
            aria-label={t('accounting.banking.brs.stmtClosing', 'Statement Closing Balance')}
            value={stmtClosingInput}
            onChange={(e) => setStmtClosingInput(e.target.value)}
            style={{ width: '100%', padding: '0.42rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
          />
        </div>

        <div>
          <label style={{ display: 'block', fontSize: '0.78rem', color: '#4B5563', marginBottom: '0.25rem' }}>
            {t('common.notes', 'Notes')}
          </label>
          <input
            type="text"
            placeholder={t('accounting.banking.brs.notesPlaceholder', 'Optional notes...')}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            style={{ width: '100%', padding: '0.42rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
          />
        </div>

        <div style={{ display: 'flex', alignItems: 'flex-end', gap: '0.5rem' }}>
          <button
            type="button"
            disabled={loading || !selectedAccountId}
            onClick={handlePreview}
            style={{
              padding: '0.5rem 0.9rem',
              borderRadius: '8px',
              border: 'none',
              background: '#FF6600',
              color: '#FFFFFF',
              fontWeight: 600,
              cursor: 'pointer',
            }}
          >
            {loading ? t('common.loading', 'Loading...') : t('accounting.banking.brs.previewBtn', 'Preview BRS')}
          </button>
          {canManage && (
            <button
              type="button"
              disabled={submitting || !selectedAccountId}
              onClick={handleCreateDraft}
              style={{
                padding: '0.5rem 0.9rem',
                borderRadius: '8px',
                border: '1px solid #FF6600',
                background: '#FFFFFF',
                color: '#FF6600',
                fontWeight: 600,
                cursor: 'pointer',
              }}
            >
              {t('accounting.banking.brs.saveDraftBtn', 'Save Draft')}
            </button>
          )}
        </div>
      </div>

      {error && (
        <div role="alert" style={{ padding: '0.75rem 1rem', borderRadius: '8px', background: '#FEF2F2', color: '#B91C1C', border: '1px solid #FECACA' }}>
          {error}
        </div>
      )}
      {successMsg && (
        <div role="status" style={{ padding: '0.75rem 1rem', borderRadius: '8px', background: '#ECFDF5', color: '#065F46', border: '1px solid #A7F3D0' }}>
          {successMsg}
        </div>
      )}

      {activeReport && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
          {activeReport.statementBalanceSource === 'MISSING' && (
            <div style={{ padding: '0.7rem 1rem', borderRadius: '8px', background: '#FFFBEB', color: '#92400E', border: '1px solid #FDE68A', fontSize: '0.85rem' }}>
              {t('accounting.banking.brs.missingStmtBalance', 'Statement closing balance was not provided or found in running balances; enter the statement closing balance above.')}
            </div>
          )}

          {/* Summary Cards */}
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(190px, 1fr))', gap: '0.75rem' }}>
            <div style={{ padding: '0.9rem', borderRadius: '10px', border: '1px solid #E5E7EB', background: '#FFFFFF' }}>
              <div style={{ fontSize: '0.75rem', color: '#6B7280' }}>{t('accounting.banking.brs.stmtClosingCard', 'Statement Closing Balance')}</div>
              <div style={{ fontSize: '1.15rem', fontWeight: 700, color: '#111827' }}>{formatInr(activeReport.statementClosingBalance, currencySymbol)}</div>
              <div style={{ fontSize: '0.74rem', color: '#6B7280' }}>{t('accounting.banking.brs.adjusted', 'Adjusted')}: {formatInr(activeReport.adjustedStatementBalance, currencySymbol)}</div>
            </div>

            <div style={{ padding: '0.9rem', borderRadius: '10px', border: '1px solid #E5E7EB', background: '#FFFFFF' }}>
              <div style={{ fontSize: '0.75rem', color: '#6B7280' }}>{t('accounting.banking.brs.bookBalanceCard', 'Book Ledger Balance')}</div>
              <div style={{ fontSize: '1.15rem', fontWeight: 700, color: '#111827' }}>{formatInr(activeReport.bookBalance, currencySymbol)}</div>
              <div style={{ fontSize: '0.74rem', color: '#6B7280' }}>{t('accounting.banking.brs.adjusted', 'Adjusted')}: {formatInr(activeReport.adjustedBookBalance, currencySymbol)}</div>
            </div>

            <div style={{ padding: '0.9rem', borderRadius: '10px', border: '1px solid #E5E7EB', background: '#FFFFFF' }}>
              <div style={{ fontSize: '0.75rem', color: '#6B7280' }}>{t('accounting.banking.brs.timingCard', 'Timing Differences')}</div>
              <div style={{ fontSize: '0.85rem', color: '#059669', fontWeight: 600 }}>+{formatInr(activeReport.depositsInTransit, currencySymbol)} ({t('accounting.banking.brs.ditShort', 'DIT')})</div>
              <div style={{ fontSize: '0.85rem', color: '#DC2626', fontWeight: 600 }}>-{formatInr(activeReport.outstandingPayments, currencySymbol)} ({t('accounting.banking.brs.opShort', 'Out. Pay')})</div>
            </div>

            <div style={{ padding: '0.9rem', borderRadius: '10px', border: Math.abs(activeReport.differenceAmount) > 0.0001 ? '1px solid #FCA5A5' : '1px solid #A7F3D0', background: Math.abs(activeReport.differenceAmount) > 0.0001 ? '#FEF2F2' : '#ECFDF5' }}>
              <div style={{ fontSize: '0.75rem', color: '#4B5563' }}>{t('accounting.banking.brs.differenceCard', 'Reconciliation Difference')}</div>
              <div style={{ fontSize: '1.15rem', fontWeight: 700, color: Math.abs(activeReport.differenceAmount) > 0.0001 ? '#B91C1C' : '#065F46' }}>
                {formatInr(activeReport.differenceAmount, currencySymbol)}
              </div>
              <div style={{ fontSize: '0.75rem', fontWeight: 600, color: '#374151' }}>
                {t('accounting.banking.brs.statusLabel', 'Status')}: {activeReport.id ? activeReport.status : 'PREVIEW'}
              </div>
            </div>
          </div>

          {/* Draft Actions: Finalize & Export */}
          {activeReport.id && (
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.6rem', alignItems: 'center' }}>
              <button
                type="button"
                onClick={() => handleExport(activeReport.id!)}
                style={{ padding: '0.45rem 0.85rem', borderRadius: '8px', border: '1px solid #D1D5DB', background: '#FFFFFF', fontWeight: 600, cursor: 'pointer' }}
              >
                {t('accounting.banking.brs.exportCsv', 'Export CSV')}
              </button>
              {canManage && activeReport.status === 'DRAFT' && (
                <button
                  type="button"
                  onClick={() => setFinalizeOpen((v) => !v)}
                  style={{ padding: '0.45rem 0.9rem', borderRadius: '8px', border: 'none', background: '#FF6600', color: '#FFFFFF', fontWeight: 600, cursor: 'pointer' }}
                >
                  {t('accounting.banking.brs.finalizeBtn', 'Finalize Reconciliation')}
                </button>
              )}
            </div>
          )}

          {finalizeOpen && activeReport.id && activeReport.status === 'DRAFT' && (
            <div style={{ padding: '0.9rem', borderRadius: '8px', border: '1px solid #FED7AA', background: '#FFF7ED', display: 'flex', flexDirection: 'column', gap: '0.6rem' }}>
              <div style={{ fontWeight: 600, fontSize: '0.9rem', color: '#9A3412' }}>
                {t('accounting.banking.brs.finalizeConfirmTitle', 'Confirm Finalization (Finalized reconciliations are read-only)')}
              </div>
              {Math.abs(activeReport.differenceAmount) > 0.0001 && (
                <>
                  <label style={{ display: 'flex', alignItems: 'center', gap: '0.45rem', fontSize: '0.84rem', color: '#991B1B' }}>
                    <input type="checkbox" checked={confirmDiff} onChange={(e) => setConfirmDiff(e.target.checked)} />
                    {t('accounting.banking.brs.confirmDiffLabel', 'I acknowledge the unexplained difference')} ({formatInr(activeReport.differenceAmount, currencySymbol)})
                  </label>
                  <input
                    type="text"
                    placeholder={t('accounting.banking.brs.diffReasonPlaceholder', 'Discrepancy reason...')}
                    value={discrepancyReason}
                    onChange={(e) => setDiscrepancyReason(e.target.value)}
                    style={{ padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #FCA5A5' }}
                  />
                </>
              )}
              <div style={{ display: 'flex', gap: '0.5rem' }}>
                <button
                  type="button"
                  disabled={submitting}
                  onClick={handleFinalize}
                  style={{ padding: '0.45rem 0.9rem', borderRadius: '6px', border: 'none', background: '#FF6600', color: '#FFFFFF', fontWeight: 600, cursor: 'pointer' }}
                >
                  {t('accounting.banking.brs.confirmFinalizeBtn', 'Confirm & Finalize')}
                </button>
                <button
                  type="button"
                  onClick={() => setFinalizeOpen(false)}
                  style={{ padding: '0.45rem 0.8rem', borderRadius: '6px', border: '1px solid #D1D5DB', background: '#FFFFFF', cursor: 'pointer' }}
                >
                  {t('common.cancel', 'Cancel')}
                </button>
              </div>
            </div>
          )}

          {renderItemTable(
            t('accounting.banking.brs.ditTitle', 'Deposits in Transit (Book Debits Not in Statement)'),
            groupedItems.depositsInTransit,
            t('accounting.banking.brs.noDit', 'No deposits in transit.')
          )}
          {renderItemTable(
            t('accounting.banking.brs.opTitle', 'Outstanding Payments (Book Credits Not in Statement)'),
            groupedItems.outstandingPayments,
            t('accounting.banking.brs.noOp', 'No outstanding payments.')
          )}
          {renderItemTable(
            t('accounting.banking.brs.unrecordedTitle', 'Unrecorded Statement Items (Not Yet in Books)'),
            groupedItems.unrecordedStatement,
            t('accounting.banking.brs.noUnrecorded', 'No unrecorded statement items.')
          )}
          {renderItemTable(
            t('accounting.banking.brs.matchedTitle', 'Matched Transactions'),
            groupedItems.matched,
            t('accounting.banking.brs.noMatched', 'No matched items as of this date.')
          )}
        </div>
      )}

      {/* History */}
      <div style={{ border: '1px solid #E5E7EB', borderRadius: '10px', background: '#FFFFFF', padding: '1rem' }}>
        <h3 style={{ margin: '0 0 0.75rem', fontSize: '1rem', color: '#111827' }}>
          {t('accounting.banking.brs.historyTitle', 'Reconciliation History')}
        </h3>
        {history.length === 0 ? (
          <div style={{ padding: '1rem', textAlign: 'center', color: '#6B7280', fontSize: '0.875rem' }}>
            {t('accounting.banking.brs.noHistory', 'No bank reconciliations saved yet.')}
          </div>
        ) : (
          <div style={{ overflowX: 'auto' }}>
            <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.84rem' }}>
              <thead>
                <tr style={{ borderBottom: '1px solid #E5E7EB', textAlign: 'left', color: '#6B7280' }}>
                  <th style={{ padding: '0.5rem' }}>{t('accounting.banking.brs.asOfDate', 'As-of Date')}</th>
                  <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.banking.brs.stmtClosing', 'Statement Closing')}</th>
                  <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.banking.brs.bookBalanceCard', 'Book Balance')}</th>
                  <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.banking.brs.differenceCard', 'Difference')}</th>
                  <th style={{ padding: '0.5rem' }}>{t('accounting.banking.brs.statusLabel', 'Status')}</th>
                  <th style={{ padding: '0.5rem' }}>{t('common.actions', 'Actions')}</th>
                </tr>
              </thead>
              <tbody>
                {history.map((rec) => (
                  <tr key={rec.id} style={{ borderBottom: '1px solid #F3F4F6' }}>
                    <td style={{ padding: '0.5rem', fontWeight: 600 }}>{rec.asOfDate}</td>
                    <td style={{ padding: '0.5rem', textAlign: 'right' }}>{formatInr(rec.statementClosingBalance, currencySymbol)}</td>
                    <td style={{ padding: '0.5rem', textAlign: 'right' }}>{formatInr(rec.bookBalance, currencySymbol)}</td>
                    <td style={{ padding: '0.5rem', textAlign: 'right', fontWeight: 600, color: Math.abs(rec.differenceAmount) > 0.0001 ? '#B91C1C' : '#065F46' }}>
                      {formatInr(rec.differenceAmount, currencySymbol)}
                    </td>
                    <td style={{ padding: '0.5rem' }}>{rec.status}</td>
                    <td style={{ padding: '0.5rem', display: 'flex', gap: '0.45rem' }}>
                      <button
                        type="button"
                        onClick={() => handleViewDetail(rec.id!)}
                        style={{ padding: '0.25rem 0.6rem', borderRadius: '6px', border: '1px solid #FF6600', background: '#FFFFFF', color: '#FF6600', fontSize: '0.78rem', fontWeight: 600, cursor: 'pointer' }}
                      >
                        {t('common.view', 'View')}
                      </button>
                      <button
                        type="button"
                        onClick={() => handleExport(rec.id!)}
                        style={{ padding: '0.25rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB', background: '#FFFFFF', fontSize: '0.78rem', cursor: 'pointer' }}
                      >
                        CSV
                      </button>
                    </td>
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
