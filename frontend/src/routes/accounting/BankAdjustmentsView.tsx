import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useApi } from '../../hooks/useApi';
import { ChartOfAccount } from '../../types/accounting';
import {
  BankAccountResponse,
  BankAdjustmentCategory,
  BankAdjustmentPreviewResponse,
  BankAdjustmentResponse,
  BankStatementTransactionResponse,
} from '../../types/banking';

interface BankAdjustmentsViewProps {
  organizationId: string;
  currencySymbol: string;
  canManage: boolean;
  bankAccounts: BankAccountResponse[];
  accounts: ChartOfAccount[];
}

const formatInr = (val: number | undefined | null, symbol = '₹') => {
  const num = typeof val === 'number' && !Number.isNaN(val) ? val : 0;
  return `${symbol}${num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
};

export const BankAdjustmentsView: React.FC<BankAdjustmentsViewProps> = ({
  organizationId,
  currencySymbol,
  canManage,
  bankAccounts,
  accounts,
}) => {
  const { t } = useTranslation();
  const { request } = useApi();

  const [selectedAccountId, setSelectedAccountId] = useState<string>('');
  const [mode, setMode] = useState<'statement' | 'manual'>('statement');

  const [transactions, setTransactions] = useState<BankStatementTransactionResponse[]>([]);
  const [selectedTxId, setSelectedTxId] = useState<string>('');

  const [category, setCategory] = useState<BankAdjustmentCategory>('BANK_CHARGE');
  const [counterpartAccountId, setCounterpartAccountId] = useState<string>('');
  const [amountInput, setAmountInput] = useState<string>('');
  const [txDate, setTxDate] = useState<string>(() => new Date().toISOString().slice(0, 10));
  const [narration, setNarration] = useState<string>('');
  const [referenceNumber, setReferenceNumber] = useState<string>('');

  const [preview, setPreview] = useState<BankAdjustmentPreviewResponse | null>(null);
  const [confirmOpen, setConfirmOpen] = useState<boolean>(false);

  const [history, setHistory] = useState<BankAdjustmentResponse[]>([]);
  const [reversingAdj, setReversingAdj] = useState<BankAdjustmentResponse | null>(null);
  const [reverseReason, setReverseReason] = useState<string>('');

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

  const selectedBankAccount = useMemo(
    () => bankAccounts.find((b) => b.id === selectedAccountId) || null,
    [bankAccounts, selectedAccountId]
  );

  const selectedTx = useMemo(
    () => transactions.find((tx) => tx.id === selectedTxId) || null,
    [transactions, selectedTxId]
  );

  const txRemaining = useMemo(() => {
    if (!selectedTx) return 0;
    return Math.max(0, Number((selectedTx.amount - (selectedTx.matchedAmount || 0)).toFixed(4)));
  }, [selectedTx]);

  const eligibleCounterpartAccounts = useMemo(() => {
    const bankLedgerId = selectedBankAccount?.ledgerAccountId;
    return accounts.filter((a) => {
      if (!a.isActive || a.id === bankLedgerId) return false;
      if (category === 'BANK_CHARGE') return a.accountType === 'EXPENSE';
      if (category === 'BANK_INTEREST') return a.accountType === 'REVENUE';
      return true;
    });
  }, [accounts, selectedBankAccount, category]);

  const loadData = useCallback(async () => {
    if (!organizationId || !selectedAccountId) return;
    setLoading(true);
    setError(null);
    try {
      const [txRes, adjRes] = await Promise.all([
        request('GET', `/api/accounting/banking/accounts/${selectedAccountId}/transactions?organizationId=${organizationId}&page=0&size=50`),
        request('GET', `/api/accounting/banking/accounts/${selectedAccountId}/adjustments?organizationId=${organizationId}&page=0&size=30`),
      ]);
      const openTxs = (txRes?.content || []).filter(
        (item: BankStatementTransactionResponse) => item.status === 'UNMATCHED' || item.status === 'PARTIAL'
      );
      setTransactions(openTxs);
      setHistory(adjRes?.content || []);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.adjustments.loadError', 'Failed to load bank adjustments.'));
    } finally {
      setLoading(false);
    }
  }, [organizationId, selectedAccountId, request, t]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleSelectTx = (tx: BankStatementTransactionResponse) => {
    setSelectedTxId(tx.id);
    setMode('statement');
    const defaultCat: BankAdjustmentCategory = tx.direction === 'DEBIT' ? 'BANK_CHARGE' : 'BANK_INTEREST';
    setCategory(defaultCat);
    setCounterpartAccountId('');
    const rem = Math.max(0, tx.amount - (tx.matchedAmount || 0));
    setAmountInput(rem > 0 ? rem.toFixed(2) : '');
    setTxDate(tx.transactionDate);
    setNarration(tx.description);
    setReferenceNumber(tx.referenceNumber || '');
    setPreview(null);
    setConfirmOpen(false);
    setError(null);
    setSuccessMsg(null);
  };

  const handlePreview = async () => {
    if (!selectedAccountId || !counterpartAccountId) {
      setError(t('accounting.banking.adjustments.selectCounterpartError', 'Select a counterpart account first.'));
      return;
    }
    const parsedAmt = parseFloat(amountInput);
    if (!Number.isFinite(parsedAmt) || parsedAmt <= 0) {
      setError(t('accounting.banking.adjustments.invalidAmount', 'Enter a positive adjustment amount.'));
      return;
    }
    setError(null);
    setConfirmOpen(false);
    try {
      if (mode === 'statement' && selectedTx) {
        const params = new URLSearchParams({
          organizationId,
          category,
          counterpartAccountId,
          amount: parsedAmt.toFixed(4),
          narration: narration.trim() || selectedTx.description,
        });
        const res: BankAdjustmentPreviewResponse = await request(
          'GET',
          `/api/accounting/banking/accounts/${selectedAccountId}/transactions/${selectedTx.id}/adjustment-preview?${params.toString()}`
        );
        setPreview(res);
      } else {
        const cp = accounts.find((a) => a.id === counterpartAccountId);
        const bankLedgerName = selectedBankAccount?.ledgerAccountName || 'Bank Ledger';
        const isDebitStmt = category === 'BANK_CHARGE' || category === 'OTHER_DEBIT';
        setPreview({
          bankAccountId: selectedAccountId,
          transactionDate: txDate,
          category,
          direction: isDebitStmt ? 'DEBIT' : 'CREDIT',
          amount: parsedAmt,
          remainingEligibleAmount: parsedAmt,
          narration: narration.trim(),
          lines: isDebitStmt
            ? [
                { accountId: counterpartAccountId, accountCode: cp?.accountCode, accountName: cp?.accountName || '', debitAmount: parsedAmt, creditAmount: 0, description: narration.trim() },
                { accountId: selectedBankAccount?.ledgerAccountId, accountCode: selectedBankAccount?.ledgerAccountCode, accountName: bankLedgerName, debitAmount: 0, creditAmount: parsedAmt, description: narration.trim() },
              ]
            : [
                { accountId: selectedBankAccount?.ledgerAccountId, accountCode: selectedBankAccount?.ledgerAccountCode, accountName: bankLedgerName, debitAmount: parsedAmt, creditAmount: 0, description: narration.trim() },
                { accountId: counterpartAccountId, accountCode: cp?.accountCode, accountName: cp?.accountName || '', debitAmount: 0, creditAmount: parsedAmt, description: narration.trim() },
              ],
        });
      }
      setConfirmOpen(true);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.adjustments.previewError', 'Failed to preview adjustment.'));
    }
  };

  const handlePost = async () => {
    if (!canManage || !selectedAccountId || !counterpartAccountId) return;
    const parsedAmt = parseFloat(amountInput);
    if (!Number.isFinite(parsedAmt) || parsedAmt <= 0) return;
    setSubmitting(true);
    setError(null);
    setSuccessMsg(null);
    try {
      const payload = {
        category,
        counterpartAccountId,
        transactionDate: txDate,
        amount: Number(parsedAmt.toFixed(4)),
        narration: narration.trim(),
        referenceNumber: referenceNumber.trim() || undefined,
      };
      const url =
        mode === 'statement' && selectedTx
          ? `/api/accounting/banking/accounts/${selectedAccountId}/transactions/${selectedTx.id}/adjustments?organizationId=${organizationId}`
          : `/api/accounting/banking/accounts/${selectedAccountId}/adjustments/manual?organizationId=${organizationId}`;

      await request('POST', url, payload);
      setSuccessMsg(t('accounting.banking.adjustments.postSuccess', 'Bank adjustment posted to voucher and general ledger.'));
      setPreview(null);
      setConfirmOpen(false);
      setSelectedTxId('');
      setAmountInput('');
      setNarration('');
      setReferenceNumber('');
      await loadData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.adjustments.postError', 'Failed to post adjustment.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleReverse = async () => {
    if (!canManage || !reversingAdj || !reverseReason.trim()) return;
    setSubmitting(true);
    setError(null);
    setSuccessMsg(null);
    try {
      await request(
        'POST',
        `/api/accounting/banking/adjustments/${reversingAdj.id}/reverse?organizationId=${organizationId}`,
        { reason: reverseReason.trim() }
      );
      setSuccessMsg(t('accounting.banking.adjustments.reverseSuccess', 'Bank adjustment reversed successfully.'));
      setReversingAdj(null);
      setReverseReason('');
      await loadData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.adjustments.reverseError', 'Failed to reverse adjustment.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '1.25rem' }}>
      <div style={{ display: 'flex', flexWrap: 'wrap', justifyContent: 'space-between', alignItems: 'center', gap: '1rem' }}>
        <div>
          <h2 style={{ margin: 0, fontSize: '1.3rem', color: '#111827' }}>
            {t('accounting.banking.adjustments.title', 'Bank-Originated Accounting Adjustments')}
          </h2>
          <p style={{ margin: '0.25rem 0 0', fontSize: '0.875rem', color: '#6B7280' }}>
            {t('accounting.banking.adjustments.subtitle', 'Record bank charges, interest credits, and other bank-originated entries through balanced vouchers.')}
          </p>
        </div>
        <select
          aria-label={t('accounting.banking.adjustments.selectAccount', 'Bank Account')}
          value={selectedAccountId}
          onChange={(e) => {
            setSelectedAccountId(e.target.value);
            setSelectedTxId('');
            setPreview(null);
          }}
          style={{ padding: '0.5rem 0.75rem', borderRadius: '8px', border: '1px solid #D1D5DB', minWidth: '240px' }}
        >
          {bankAccounts.map((acc) => (
            <option key={acc.id} value={acc.id}>
              {acc.bankName} ({acc.accountNumberMasked})
            </option>
          ))}
        </select>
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

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(360px, 1fr))', gap: '1rem', alignItems: 'start' }}>
        {/* Left: Unrecorded statement transactions */}
        <div style={{ border: '1px solid #E5E7EB', borderRadius: '10px', background: '#FFFFFF', padding: '1rem' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem' }}>
            <h3 style={{ margin: 0, fontSize: '1rem', color: '#111827' }}>
              {t('accounting.banking.adjustments.unrecordedTitle', 'Unrecorded Statement Transactions')}
            </h3>
            <button
              type="button"
              onClick={() => {
                setMode('manual');
                setSelectedTxId('');
                setPreview(null);
                setConfirmOpen(false);
              }}
              style={{ padding: '0.35rem 0.7rem', borderRadius: '6px', border: '1px solid #FF6600', background: mode === 'manual' ? '#FF6600' : '#FFFFFF', color: mode === 'manual' ? '#FFFFFF' : '#FF6600', fontSize: '0.8rem', fontWeight: 600, cursor: 'pointer' }}
            >
              {t('accounting.banking.adjustments.manualModeBtn', '+ Manual Entry')}
            </button>
          </div>
          {loading ? (
            <div style={{ padding: '1rem', color: '#6B7280' }}>{t('common.loading', 'Loading...')}</div>
          ) : transactions.length === 0 ? (
            <div style={{ padding: '1.25rem', textAlign: 'center', color: '#6B7280', fontSize: '0.875rem' }}>
              {t('accounting.banking.adjustments.noUnrecorded', 'No unrecorded statement transactions.')}
            </div>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.5rem', maxHeight: '380px', overflowY: 'auto' }}>
              {transactions.map((tx) => {
                const rem = Math.max(0, tx.amount - (tx.matchedAmount || 0));
                const selected = tx.id === selectedTxId && mode === 'statement';
                return (
                  <button
                    key={tx.id}
                    type="button"
                    onClick={() => handleSelectTx(tx)}
                    style={{
                      textAlign: 'left',
                      padding: '0.7rem',
                      borderRadius: '8px',
                      border: selected ? '2px solid #FF6600' : '1px solid #E5E7EB',
                      background: selected ? '#FFF7ED' : '#FFFFFF',
                      cursor: 'pointer',
                    }}
                  >
                    <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.78rem', color: '#6B7280' }}>
                      <span>{tx.transactionDate}</span>
                      <span style={{ fontWeight: 700, color: tx.direction === 'CREDIT' ? '#166534' : '#991B1B' }}>{tx.direction}</span>
                    </div>
                    <div style={{ fontWeight: 600, color: '#111827', marginTop: '0.2rem' }}>{tx.description}</div>
                    <div style={{ fontSize: '0.8rem', color: '#4B5563', marginTop: '0.2rem' }}>
                      {t('accounting.banking.adjustments.remaining', 'Remaining')}: <strong>{formatInr(rem, currencySymbol)}</strong>
                    </div>
                  </button>
                );
              })}
            </div>
          )}
        </div>

        {/* Right: Adjustment Form & Preview */}
        <div style={{ border: '1px solid #E5E7EB', borderRadius: '10px', background: '#FFFFFF', padding: '1rem', display: 'flex', flexDirection: 'column', gap: '0.75rem' }}>
          <h3 style={{ margin: 0, fontSize: '1rem', color: '#111827' }}>
            {mode === 'statement'
              ? t('accounting.banking.adjustments.formTitleStmt', 'Post Adjustment from Statement')
              : t('accounting.banking.adjustments.formTitleManual', 'Post Manual Bank Adjustment')}
          </h3>

          {mode === 'statement' && selectedTx && (
            <div style={{ padding: '0.6rem 0.75rem', borderRadius: '6px', background: '#FFF7ED', border: '1px solid #FED7AA', fontSize: '0.83rem' }}>
              <strong>{selectedTx.description}</strong> · {t('accounting.banking.adjustments.remaining', 'Remaining')}: {formatInr(txRemaining, currencySymbol)}
            </div>
          )}

          <div>
            <label style={{ display: 'block', fontSize: '0.78rem', color: '#4B5563', marginBottom: '0.2rem' }}>
              {t('accounting.banking.adjustments.categoryLabel', 'Adjustment Category')}
            </label>
            <select
              aria-label={t('accounting.banking.adjustments.categoryLabel', 'Adjustment Category')}
              value={category}
              onChange={(e) => {
                setCategory(e.target.value as BankAdjustmentCategory);
                setCounterpartAccountId('');
                setPreview(null);
                setConfirmOpen(false);
              }}
              style={{ width: '100%', padding: '0.45rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
            >
              <option value="BANK_CHARGE">BANK_CHARGE (Expense)</option>
              <option value="BANK_INTEREST">BANK_INTEREST (Income)</option>
              <option value="OTHER_DEBIT">OTHER_DEBIT (Bank Outflow)</option>
              <option value="OTHER_CREDIT">OTHER_CREDIT (Bank Inflow)</option>
            </select>
          </div>

          <div>
            <label style={{ display: 'block', fontSize: '0.78rem', color: '#4B5563', marginBottom: '0.2rem' }}>
              {t('accounting.banking.adjustments.counterpartLabel', 'Counterpart Ledger Account')}
            </label>
            <select
              aria-label={t('accounting.banking.adjustments.counterpartLabel', 'Counterpart Ledger Account')}
              value={counterpartAccountId}
              onChange={(e) => {
                setCounterpartAccountId(e.target.value);
                setPreview(null);
                setConfirmOpen(false);
              }}
              style={{ width: '100%', padding: '0.45rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
            >
              <option value="">{t('accounting.banking.adjustments.selectCounterpartOpt', '-- Select Account --')}</option>
              {eligibleCounterpartAccounts.map((acc) => (
                <option key={acc.id} value={acc.id}>
                  {acc.accountCode} - {acc.accountName} ({acc.accountType})
                </option>
              ))}
            </select>
          </div>

          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '0.6rem' }}>
            <div>
              <label style={{ display: 'block', fontSize: '0.78rem', color: '#4B5563', marginBottom: '0.2rem' }}>
                {t('common.amount', 'Amount')}
              </label>
              <input
                type="number"
                step="0.01"
                min="0.01"
                aria-label={t('common.amount', 'Amount')}
                value={amountInput}
                onChange={(e) => {
                  setAmountInput(e.target.value);
                  setPreview(null);
                  setConfirmOpen(false);
                }}
                style={{ width: '100%', padding: '0.45rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
              />
            </div>
            <div>
              <label style={{ display: 'block', fontSize: '0.78rem', color: '#4B5563', marginBottom: '0.2rem' }}>
                {t('common.date', 'Date')}
              </label>
              <input
                type="date"
                aria-label={t('common.date', 'Date')}
                value={txDate}
                onChange={(e) => setTxDate(e.target.value)}
                style={{ width: '100%', padding: '0.42rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
              />
            </div>
          </div>

          <div>
            <label style={{ display: 'block', fontSize: '0.78rem', color: '#4B5563', marginBottom: '0.2rem' }}>
              {t('accounting.banking.adjustments.narrationLabel', 'Narration / Description')}
            </label>
            <input
              type="text"
              aria-label={t('accounting.banking.adjustments.narrationLabel', 'Narration / Description')}
              value={narration}
              onChange={(e) => setNarration(e.target.value)}
              style={{ width: '100%', padding: '0.45rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
            />
          </div>

          <div style={{ display: 'flex', gap: '0.6rem' }}>
            <button
              type="button"
              disabled={!selectedAccountId || (mode === 'statement' && (!selectedTx || txRemaining <= 0))}
              onClick={handlePreview}
              style={{
                padding: '0.48rem 0.9rem',
                borderRadius: '8px',
                border: '1px solid #FF6600',
                background: '#FFFFFF',
                color: '#FF6600',
                fontWeight: 600,
                cursor: 'pointer',
              }}
            >
              {t('accounting.banking.adjustments.previewBtn', 'Preview Entry')}
            </button>
          </div>

          {preview && (
            <div style={{ padding: '0.75rem', borderRadius: '8px', border: '1px solid #E5E7EB', background: '#F9FAFB', display: 'flex', flexDirection: 'column', gap: '0.5rem' }}>
              <div style={{ fontWeight: 600, fontSize: '0.86rem', color: '#111827' }}>
                {t('accounting.banking.adjustments.previewEntryTitle', 'Proposed Double-Entry Voucher')}
              </div>
              <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.8rem' }}>
                <thead>
                  <tr style={{ borderBottom: '1px solid #E5E7EB', color: '#6B7280', textAlign: 'left' }}>
                    <th style={{ padding: '0.35rem' }}>{t('accounting.account', 'Account')}</th>
                    <th style={{ padding: '0.35rem', textAlign: 'right' }}>{t('accounting.debit', 'Debit')}</th>
                    <th style={{ padding: '0.35rem', textAlign: 'right' }}>{t('accounting.credit', 'Credit')}</th>
                  </tr>
                </thead>
                <tbody>
                  {preview.lines.map((line, idx) => (
                    <tr key={idx} style={{ borderBottom: '1px solid #F3F4F6' }}>
                      <td style={{ padding: '0.35rem' }}>{line.accountCode ? `${line.accountCode} - ` : ''}{line.accountName}</td>
                      <td style={{ padding: '0.35rem', textAlign: 'right' }}>{line.debitAmount > 0 ? formatInr(line.debitAmount, currencySymbol) : '—'}</td>
                      <td style={{ padding: '0.35rem', textAlign: 'right' }}>{line.creditAmount > 0 ? formatInr(line.creditAmount, currencySymbol) : '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
              {canManage && confirmOpen && (
                <button
                  type="button"
                  disabled={submitting}
                  onClick={handlePost}
                  style={{
                    alignSelf: 'flex-end',
                    padding: '0.48rem 0.95rem',
                    borderRadius: '8px',
                    border: 'none',
                    background: '#FF6600',
                    color: '#FFFFFF',
                    fontWeight: 600,
                    cursor: 'pointer',
                  }}
                >
                  {submitting ? t('common.saving', 'Saving...') : t('accounting.banking.adjustments.confirmPostBtn', 'Confirm & Post Adjustment')}
                </button>
              )}
            </div>
          )}
        </div>
      </div>

      {/* Adjustment History */}
      <div style={{ border: '1px solid #E5E7EB', borderRadius: '10px', background: '#FFFFFF', padding: '1rem' }}>
        <h3 style={{ margin: '0 0 0.75rem', fontSize: '1rem', color: '#111827' }}>
          {t('accounting.banking.adjustments.historyTitle', 'Adjustment History')}
        </h3>

        {reversingAdj && (
          <div style={{ marginBottom: '0.85rem', padding: '0.8rem', borderRadius: '8px', background: '#FEF2F2', border: '1px solid #FECACA', display: 'flex', flexWrap: 'wrap', gap: '0.5rem', alignItems: 'center' }}>
            <span style={{ fontSize: '0.84rem', color: '#991B1B' }}>
              {t('accounting.banking.adjustments.reversePrompt', 'Reason to reverse')} ({reversingAdj.voucherNumber || reversingAdj.category}):
            </span>
            <input
              type="text"
              placeholder={t('accounting.banking.adjustments.reverseReasonPlaceholder', 'Reversal reason...')}
              value={reverseReason}
              onChange={(e) => setReverseReason(e.target.value)}
              style={{ flex: 1, minWidth: '200px', padding: '0.4rem 0.6rem', borderRadius: '6px', border: '1px solid #FCA5A5' }}
            />
            <button
              type="button"
              disabled={!reverseReason.trim() || submitting}
              onClick={handleReverse}
              style={{ padding: '0.4rem 0.8rem', borderRadius: '6px', border: 'none', background: '#DC2626', color: '#FFFFFF', fontWeight: 600, cursor: 'pointer' }}
            >
              {t('accounting.banking.adjustments.confirmReverseBtn', 'Confirm Reverse')}
            </button>
            <button
              type="button"
              onClick={() => { setReversingAdj(null); setReverseReason(''); }}
              style={{ padding: '0.4rem 0.7rem', borderRadius: '6px', border: '1px solid #D1D5DB', background: '#FFFFFF', cursor: 'pointer' }}
            >
              {t('common.cancel', 'Cancel')}
            </button>
          </div>
        )}

        {history.length === 0 ? (
          <div style={{ padding: '1rem', textAlign: 'center', color: '#6B7280', fontSize: '0.875rem' }}>
            {t('accounting.banking.adjustments.noHistory', 'No bank adjustments posted yet.')}
          </div>
        ) : (
          <div style={{ overflowX: 'auto' }}>
            <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.84rem' }}>
              <thead>
                <tr style={{ borderBottom: '1px solid #E5E7EB', textAlign: 'left', color: '#6B7280' }}>
                  <th style={{ padding: '0.5rem' }}>{t('common.date', 'Date')}</th>
                  <th style={{ padding: '0.5rem' }}>{t('accounting.banking.adjustments.colVoucher', 'Voucher')}</th>
                  <th style={{ padding: '0.5rem' }}>{t('accounting.banking.adjustments.colCategory', 'Category')}</th>
                  <th style={{ padding: '0.5rem' }}>{t('accounting.banking.adjustments.colAccount', 'Counterpart')}</th>
                  <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('common.amount', 'Amount')}</th>
                  <th style={{ padding: '0.5rem' }}>{t('accounting.banking.adjustments.colStatus', 'Status')}</th>
                  <th style={{ padding: '0.5rem' }}>{t('common.actions', 'Actions')}</th>
                </tr>
              </thead>
              <tbody>
                {history.map((a) => (
                  <tr key={a.id} style={{ borderBottom: '1px solid #F3F4F6' }}>
                    <td style={{ padding: '0.5rem' }}>{a.transactionDate}</td>
                    <td style={{ padding: '0.5rem', fontWeight: 600 }}>{a.voucherNumber || '—'}</td>
                    <td style={{ padding: '0.5rem' }}>{a.category}</td>
                    <td style={{ padding: '0.5rem' }}>{a.counterpartAccountCode ? `${a.counterpartAccountCode} - ` : ''}{a.counterpartAccountName}</td>
                    <td style={{ padding: '0.5rem', textAlign: 'right', fontWeight: 600 }}>{formatInr(a.amount, currencySymbol)}</td>
                    <td style={{ padding: '0.5rem' }}>
                      <span>{a.status}</span>
                      {a.reversalReason && <div style={{ fontSize: '0.74rem', color: '#6B7280' }}>{a.reversalReason}</div>}
                    </td>
                    <td style={{ padding: '0.5rem' }}>
                      {canManage && a.status === 'POSTED' && (
                        <button
                          type="button"
                          onClick={() => { setReversingAdj(a); setReverseReason(''); }}
                          style={{ padding: '0.25rem 0.6rem', borderRadius: '6px', border: '1px solid #DC2626', background: '#FFFFFF', color: '#DC2626', fontSize: '0.78rem', fontWeight: 600, cursor: 'pointer' }}
                        >
                          {t('accounting.banking.adjustments.reverseBtn', 'Reverse')}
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
    </div>
  );
};
