import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useApi } from '../../hooks/useApi';
import {
  BankAccountResponse,
  BankMatchSuggestionResponse,
  BankMatchingSummaryResponse,
  BankStatementTransactionResponse,
  BankTransactionDirection,
  BankTransactionMatchResponse,
  BookEntryCandidateResponse,
} from '../../types/banking';

interface BankMatchingViewProps {
  organizationId: string;
  currencySymbol: string;
  canManage: boolean;
  bankAccounts: BankAccountResponse[];
}

interface SelectedAllocation {
  bookEntry: BookEntryCandidateResponse;
  amount: string;
  source: 'MANUAL' | 'SUGGESTED';
}

const formatInr = (val: number | undefined | null, symbol = '₹') => {
  const num = typeof val === 'number' && !Number.isNaN(val) ? val : 0;
  return `${symbol}${num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
};

export const BankMatchingView: React.FC<BankMatchingViewProps> = ({
  organizationId,
  currencySymbol,
  canManage,
  bankAccounts,
}) => {
  const { t } = useTranslation();
  const { request } = useApi();

  const [selectedAccountId, setSelectedAccountId] = useState<string>('');
  const [summary, setSummary] = useState<BankMatchingSummaryResponse | null>(null);

  const [transactions, setTransactions] = useState<BankStatementTransactionResponse[]>([]);
  const [txDirectionFilter, setTxDirectionFilter] = useState<'' | BankTransactionDirection>('');
  const [txSearch, setTxSearch] = useState<string>('');
  const [selectedTxId, setSelectedTxId] = useState<string>('');

  const [suggestions, setSuggestions] = useState<BankMatchSuggestionResponse[]>([]);
  const [bookEntries, setBookEntries] = useState<BookEntryCandidateResponse[]>([]);
  const [bookSearch, setBookSearch] = useState<string>('');

  const [selectedAllocations, setSelectedAllocations] = useState<Record<string, SelectedAllocation>>({});
  const [matchNotes, setMatchNotes] = useState<string>('');

  const [matches, setMatches] = useState<BankTransactionMatchResponse[]>([]);
  const [historyFilter, setHistoryFilter] = useState<'ALL' | 'ACTIVE' | 'REVERSED'>('ALL');
  const [reversingMatch, setReversingMatch] = useState<BankTransactionMatchResponse | null>(null);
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

  const selectedTx = useMemo(
    () => transactions.find((tx) => tx.id === selectedTxId) || null,
    [transactions, selectedTxId]
  );

  const txRemaining = useMemo(() => {
    if (!selectedTx) return 0;
    return Math.max(0, Number((selectedTx.amount - (selectedTx.matchedAmount || 0)).toFixed(4)));
  }, [selectedTx]);

  const loadWorkbenchData = useCallback(async () => {
    if (!organizationId || !selectedAccountId) return;
    setLoading(true);
    setError(null);
    try {
      const txParams = new URLSearchParams({
        organizationId,
        page: '0',
        size: '50',
      });
      if (txDirectionFilter) txParams.set('direction', txDirectionFilter);
      if (txSearch.trim()) txParams.set('search', txSearch.trim());

      const bookParams = new URLSearchParams({
        organizationId,
        unmatchedOnly: 'true',
        page: '0',
        size: '50',
      });
      if (bookSearch.trim()) bookParams.set('search', bookSearch.trim());

      const matchParams = new URLSearchParams({
        organizationId,
        page: '0',
        size: '50',
      });
      if (historyFilter !== 'ALL') matchParams.set('status', historyFilter);

      const [summaryRes, txRes, bookRes, matchRes] = await Promise.all([
        request('GET', `/api/accounting/banking/accounts/${selectedAccountId}/matching-summary?organizationId=${organizationId}`),
        request('GET', `/api/accounting/banking/accounts/${selectedAccountId}/transactions?${txParams.toString()}`),
        request('GET', `/api/accounting/banking/accounts/${selectedAccountId}/book-entries?${bookParams.toString()}`),
        request('GET', `/api/accounting/banking/accounts/${selectedAccountId}/matches?${matchParams.toString()}`),
      ]);

      setSummary(summaryRes || null);
      const txItems: BankStatementTransactionResponse[] = (txRes?.content || []).filter(
        (item: BankStatementTransactionResponse) => item.status === 'UNMATCHED' || item.status === 'PARTIAL'
      );
      setTransactions(txItems);
      setBookEntries(bookRes?.content || []);
      setMatches(matchRes?.content || []);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.matching.loadError', 'Failed to load matching workbench.'));
    } finally {
      setLoading(false);
    }
  }, [organizationId, selectedAccountId, txDirectionFilter, txSearch, bookSearch, historyFilter, request, t]);

  useEffect(() => {
    loadWorkbenchData();
  }, [loadWorkbenchData]);

  useEffect(() => {
    const loadSuggestions = async () => {
      if (!organizationId || !selectedAccountId || !selectedTxId) {
        setSuggestions([]);
        return;
      }
      try {
        const sugRes = await request(
          'GET',
          `/api/accounting/banking/accounts/${selectedAccountId}/transactions/${selectedTxId}/suggestions?organizationId=${organizationId}`
        );
        setSuggestions(sugRes || []);
      } catch {
        setSuggestions([]);
      }
    };
    loadSuggestions();
  }, [organizationId, selectedAccountId, selectedTxId, request]);

  const handleSelectTransaction = (tx: BankStatementTransactionResponse) => {
    setSelectedTxId(tx.id);
    setSelectedAllocations({});
    setMatchNotes('');
    setSuccessMsg(null);
    setError(null);
  };

  const toggleBookEntrySelection = (
    entry: BookEntryCandidateResponse,
    source: 'MANUAL' | 'SUGGESTED',
    suggestedAmt?: number
  ) => {
    if (!selectedTx) return;
    setSelectedAllocations((prev) => {
      const next = { ...prev };
      if (next[entry.journalEntryLineId]) {
        delete next[entry.journalEntryLineId];
      } else {
        const defaultAmt =
          typeof suggestedAmt === 'number' && suggestedAmt > 0
            ? suggestedAmt
            : Math.min(txRemaining, entry.unmatchedAmount);
        next[entry.journalEntryLineId] = {
          bookEntry: entry,
          amount: defaultAmt > 0 ? defaultAmt.toFixed(2) : '',
          source,
        };
      }
      return next;
    });
  };

  const updateAllocationAmount = (lineId: string, val: string) => {
    setSelectedAllocations((prev) => {
      const existing = prev[lineId];
      if (!existing) return prev;
      return {
        ...prev,
        [lineId]: { ...existing, amount: val },
      };
    });
  };

  const selectedList = useMemo(() => Object.values(selectedAllocations), [selectedAllocations]);

  const totalSelectedAmount = useMemo(
    () =>
      selectedList.reduce((sum, item) => {
        const parsed = parseFloat(item.amount);
        return sum + (Number.isFinite(parsed) && parsed > 0 ? parsed : 0);
      }, 0),
    [selectedList]
  );

  const hasInvalidAllocation = useMemo(() => {
    if (!selectedTx || selectedList.length === 0) return true;
    if (totalSelectedAmount <= 0 || totalSelectedAmount > txRemaining + 0.0001) return true;
    return selectedList.some((item) => {
      const parsed = parseFloat(item.amount);
      return !Number.isFinite(parsed) || parsed <= 0 || parsed > item.bookEntry.unmatchedAmount + 0.0001;
    });
  }, [selectedTx, selectedList, totalSelectedAmount, txRemaining]);

  const compatibleBookEntries = useMemo(() => {
    if (!selectedTx) return bookEntries;
    return bookEntries.filter((b) => b.expectedStatementDirection === selectedTx.direction);
  }, [bookEntries, selectedTx]);

  const handleCreateMatches = async () => {
    if (!selectedTx || hasInvalidAllocation || !canManage) return;
    setSubmitting(true);
    setError(null);
    setSuccessMsg(null);
    try {
      const payload = {
        lines: selectedList.map((item) => ({
          journalEntryLineId: item.bookEntry.journalEntryLineId,
          matchedAmount: Number(parseFloat(item.amount).toFixed(4)),
          matchSource: item.source,
          notes: matchNotes.trim() || undefined,
        })),
      };
      await request(
        'POST',
        `/api/accounting/banking/transactions/${selectedTx.id}/matches?organizationId=${organizationId}`,
        payload
      );
      setSuccessMsg(t('accounting.banking.matching.matchSuccess', 'Bank transaction matched successfully.'));
      setSelectedAllocations({});
      setMatchNotes('');
      setSelectedTxId('');
      setSuggestions([]);
      await loadWorkbenchData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.matching.matchError', 'Failed to match transaction.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleReverseMatch = async () => {
    if (!reversingMatch || !reverseReason.trim() || !canManage) return;
    setSubmitting(true);
    setError(null);
    setSuccessMsg(null);
    try {
      await request(
        'POST',
        `/api/accounting/banking/matches/${reversingMatch.id}/reverse?organizationId=${organizationId}`,
        { reason: reverseReason.trim() }
      );
      setSuccessMsg(t('accounting.banking.matching.reverseSuccess', 'Match reversed and unmatched balances restored.'));
      setReversingMatch(null);
      setReverseReason('');
      await loadWorkbenchData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.matching.reverseError', 'Failed to reverse match.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '1.25rem' }}>
      <div style={{ display: 'flex', flexWrap: 'wrap', justifyContent: 'space-between', alignItems: 'center', gap: '1rem' }}>
        <div>
          <h2 style={{ margin: 0, fontSize: '1.3rem', color: '#111827' }}>
            {t('accounting.banking.matching.title', 'Bank Transaction Matching Workbench')}
          </h2>
          <p style={{ margin: '0.25rem 0 0', fontSize: '0.875rem', color: '#6B7280' }}>
            {t('accounting.banking.matching.subtitle', 'Match imported bank statement lines with posted book journal entries (1:1, 1:N, N:1, and partial).')}
          </p>
        </div>
        <select
          aria-label={t('accounting.banking.matching.selectAccount', 'Bank Account')}
          value={selectedAccountId}
          onChange={(e) => {
            setSelectedAccountId(e.target.value);
            setSelectedTxId('');
            setSelectedAllocations({});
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

      {summary && (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(190px, 1fr))', gap: '0.75rem' }}>
          <div style={{ padding: '0.9rem', borderRadius: '10px', border: '1px solid #E5E7EB', background: '#FFFFFF' }}>
            <div style={{ fontSize: '0.75rem', color: '#6B7280' }}>{t('accounting.banking.matching.unmatchedStmt', 'Unmatched Statement')}</div>
            <div style={{ fontSize: '1.15rem', fontWeight: 700, color: '#EA580C' }}>{formatInr(summary.unmatchedStatementAmount, currencySymbol)}</div>
            <div style={{ fontSize: '0.75rem', color: '#6B7280' }}>
              {summary.unmatchedCount} {t('accounting.banking.matching.unmatched', 'Unmatched')} · {summary.partialCount} {t('accounting.banking.matching.partial', 'Partial')}
            </div>
          </div>
          <div style={{ padding: '0.9rem', borderRadius: '10px', border: '1px solid #E5E7EB', background: '#FFFFFF' }}>
            <div style={{ fontSize: '0.75rem', color: '#6B7280' }}>{t('accounting.banking.matching.matchedStmt', 'Matched Statement')}</div>
            <div style={{ fontSize: '1.15rem', fontWeight: 700, color: '#059669' }}>{formatInr(summary.matchedStatementAmount, currencySymbol)}</div>
            <div style={{ fontSize: '0.75rem', color: '#6B7280' }}>
              {summary.matchedCount} {t('accounting.banking.matching.matched', 'Matched')}
            </div>
          </div>
          <div style={{ padding: '0.9rem', borderRadius: '10px', border: '1px solid #E5E7EB', background: '#FFFFFF' }}>
            <div style={{ fontSize: '0.75rem', color: '#6B7280' }}>{t('accounting.banking.matching.unmatchedBook', 'Unmatched Book Entries')}</div>
            <div style={{ fontSize: '1.15rem', fontWeight: 700, color: '#111827' }}>{formatInr(summary.unmatchedBookAmount, currencySymbol)}</div>
            <div style={{ fontSize: '0.75rem', color: '#6B7280' }}>
              {summary.eligibleBookEntriesCount} {t('accounting.banking.matching.eligibleLines', 'Eligible Lines')}
            </div>
          </div>
        </div>
      )}

      {loading ? (
        <div style={{ padding: '2rem', textAlign: 'center', color: '#6B7280' }}>
          {t('common.loading', 'Loading...')}
        </div>
      ) : (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(360px, 1fr))', gap: '1rem', alignItems: 'start' }}>
          {/* Left: Unmatched/Partial Statement Transactions */}
          <div style={{ border: '1px solid #E5E7EB', borderRadius: '10px', background: '#FFFFFF', padding: '1rem' }}>
            <h3 style={{ margin: '0 0 0.75rem', fontSize: '1rem', color: '#111827' }}>
              {t('accounting.banking.matching.statementListTitle', 'Unmatched Statement Transactions')}
            </h3>
            <div style={{ display: 'flex', gap: '0.5rem', marginBottom: '0.75rem' }}>
              <input
                type="text"
                placeholder={t('accounting.banking.matching.searchPlaceholder', 'Search description or ref...')}
                value={txSearch}
                onChange={(e) => setTxSearch(e.target.value)}
                style={{ flex: 1, padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #D1D5DB', fontSize: '0.85rem' }}
              />
              <select
                aria-label={t('accounting.banking.matching.directionFilter', 'Direction')}
                value={txDirectionFilter}
                onChange={(e) => setTxDirectionFilter(e.target.value as '' | BankTransactionDirection)}
                style={{ padding: '0.45rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB', fontSize: '0.85rem' }}
              >
                <option value="">{t('common.all', 'All')}</option>
                <option value="CREDIT">CREDIT</option>
                <option value="DEBIT">DEBIT</option>
              </select>
            </div>

            {transactions.length === 0 ? (
              <div style={{ padding: '1.5rem', textAlign: 'center', color: '#6B7280', fontSize: '0.875rem' }}>
                {t('accounting.banking.matching.noUnmatchedTx', 'No unmatched or partial statement transactions.')}
              </div>
            ) : (
              <div style={{ display: 'flex', flexDirection: 'column', gap: '0.5rem', maxHeight: '420px', overflowY: 'auto' }}>
                {transactions.map((tx) => {
                  const rem = Math.max(0, tx.amount - (tx.matchedAmount || 0));
                  const isSelected = tx.id === selectedTxId;
                  return (
                    <button
                      key={tx.id}
                      type="button"
                      onClick={() => handleSelectTransaction(tx)}
                      style={{
                        textAlign: 'left',
                        padding: '0.75rem',
                        borderRadius: '8px',
                        border: isSelected ? '2px solid #FF6600' : '1px solid #E5E7EB',
                        background: isSelected ? '#FFF7ED' : '#FFFFFF',
                        cursor: 'pointer',
                      }}
                    >
                      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem' }}>
                        <span style={{ fontSize: '0.78rem', color: '#6B7280' }}>{tx.transactionDate}</span>
                        <span
                          style={{
                            fontSize: '0.72rem',
                            fontWeight: 700,
                            padding: '0.15rem 0.45rem',
                            borderRadius: '999px',
                            background: tx.direction === 'CREDIT' ? '#DCFCE7' : '#FEE2E2',
                            color: tx.direction === 'CREDIT' ? '#166534' : '#991B1B',
                          }}
                        >
                          {tx.direction}
                        </span>
                      </div>
                      <div style={{ fontWeight: 600, color: '#111827', marginTop: '0.25rem', fontSize: '0.9rem' }}>
                        {tx.description}
                      </div>
                      <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: '0.35rem', fontSize: '0.8rem', color: '#4B5563' }}>
                        <span>{tx.referenceNumber || '—'}</span>
                        <span>
                          {t('accounting.banking.matching.remaining', 'Remaining')}:{' '}
                          <strong>{formatInr(rem, currencySymbol)}</strong> ({tx.status})
                        </span>
                      </div>
                    </button>
                  );
                })}
              </div>
            )}
          </div>

          {/* Right: Suggestions, Book Entries & Allocation */}
          <div style={{ border: '1px solid #E5E7EB', borderRadius: '10px', background: '#FFFFFF', padding: '1rem', display: 'flex', flexDirection: 'column', gap: '1rem' }}>
            {!selectedTx ? (
              <div style={{ padding: '2rem', textAlign: 'center', color: '#6B7280', fontSize: '0.9rem' }}>
                {t('accounting.banking.matching.selectTxPrompt', 'Select a statement transaction on the left to view suggestions and match book entries.')}
              </div>
            ) : (
              <>
                <div style={{ padding: '0.75rem', borderRadius: '8px', background: '#FFF7ED', border: '1px solid #FED7AA' }}>
                  <div style={{ fontSize: '0.8rem', color: '#9A3412', fontWeight: 600 }}>
                    {t('accounting.banking.matching.selectedTx', 'Selected Statement Transaction')} ({selectedTx.direction})
                  </div>
                  <div style={{ fontWeight: 700, color: '#111827' }}>{selectedTx.description}</div>
                  <div style={{ fontSize: '0.85rem', color: '#374151', marginTop: '0.2rem' }}>
                    {selectedTx.transactionDate} · {t('accounting.banking.matching.remaining', 'Remaining')}:{' '}
                    <strong>{formatInr(txRemaining, currencySymbol)}</strong>
                  </div>
                </div>

                {/* Suggested Matches */}
                <div>
                  <h4 style={{ margin: '0 0 0.5rem', fontSize: '0.92rem', color: '#111827' }}>
                    {t('accounting.banking.matching.suggestionsTitle', 'Suggested Matches (Advisory)')}
                  </h4>
                  {suggestions.length === 0 ? (
                    <div style={{ fontSize: '0.82rem', color: '#6B7280' }}>
                      {t('accounting.banking.matching.noSuggestions', 'No automatic suggestions found.')}
                    </div>
                  ) : (
                    <div style={{ display: 'flex', flexDirection: 'column', gap: '0.45rem' }}>
                      {suggestions.slice(0, 5).map((sug) => {
                        const checked = Boolean(selectedAllocations[sug.bookEntry.journalEntryLineId]);
                        return (
                          <div
                            key={sug.bookEntry.journalEntryLineId}
                            style={{
                              display: 'flex',
                              justifyContent: 'space-between',
                              alignItems: 'center',
                              gap: '0.5rem',
                              padding: '0.55rem 0.7rem',
                              borderRadius: '8px',
                              border: '1px solid #E5E7EB',
                              background: '#F9FAFB',
                            }}
                          >
                            <div>
                              <div style={{ fontWeight: 600, fontSize: '0.85rem', color: '#111827' }}>
                                {sug.bookEntry.voucherNumber || sug.bookEntry.entryNumber} · {sug.bookEntry.entryDate}
                              </div>
                              <div style={{ fontSize: '0.78rem', color: '#4B5563' }}>
                                {sug.bookEntry.description || '—'} · {sug.matchReasons.join(', ')}
                              </div>
                            </div>
                            <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                              <span style={{ fontWeight: 700, fontSize: '0.85rem' }}>
                                {formatInr(sug.suggestedMatchAmount, currencySymbol)}
                              </span>
                              <button
                                type="button"
                                onClick={() => toggleBookEntrySelection(sug.bookEntry, 'SUGGESTED', sug.suggestedMatchAmount)}
                                style={{
                                  padding: '0.3rem 0.65rem',
                                  borderRadius: '6px',
                                  border: '1px solid #FF6600',
                                  background: checked ? '#FF6600' : '#FFFFFF',
                                  color: checked ? '#FFFFFF' : '#FF6600',
                                  fontWeight: 600,
                                  fontSize: '0.78rem',
                                  cursor: 'pointer',
                                }}
                              >
                                {checked ? t('common.selected', 'Selected') : t('common.select', 'Select')}
                              </button>
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  )}
                </div>

                {/* Eligible Book Entries */}
                <div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem', marginBottom: '0.5rem' }}>
                    <h4 style={{ margin: 0, fontSize: '0.92rem', color: '#111827' }}>
                      {t('accounting.banking.matching.bookEntriesTitle', 'Eligible Book Entries')}
                    </h4>
                    <input
                      type="text"
                      placeholder={t('accounting.banking.matching.searchBook', 'Search entry/voucher...')}
                      value={bookSearch}
                      onChange={(e) => setBookSearch(e.target.value)}
                      style={{ padding: '0.35rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB', fontSize: '0.82rem' }}
                    />
                  </div>
                  {compatibleBookEntries.length === 0 ? (
                    <div style={{ fontSize: '0.82rem', color: '#6B7280' }}>
                      {t('accounting.banking.matching.noBookEntries', 'No eligible unmatched book entries for this direction.')}
                    </div>
                  ) : (
                    <div style={{ display: 'flex', flexDirection: 'column', gap: '0.45rem', maxHeight: '220px', overflowY: 'auto' }}>
                      {compatibleBookEntries.map((entry) => {
                        const checked = Boolean(selectedAllocations[entry.journalEntryLineId]);
                        return (
                          <label
                            key={entry.journalEntryLineId}
                            style={{
                              display: 'flex',
                              justifyContent: 'space-between',
                              alignItems: 'center',
                              gap: '0.5rem',
                              padding: '0.5rem 0.65rem',
                              borderRadius: '6px',
                              border: checked ? '1px solid #FF6600' : '1px solid #E5E7EB',
                              background: checked ? '#FFF7ED' : '#FFFFFF',
                              cursor: 'pointer',
                            }}
                          >
                            <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                              <input
                                type="checkbox"
                                checked={checked}
                                onChange={() => toggleBookEntrySelection(entry, 'MANUAL')}
                              />
                              <div>
                                <div style={{ fontWeight: 600, fontSize: '0.83rem', color: '#111827' }}>
                                  {entry.voucherNumber || entry.entryNumber} ({entry.bookSide}) · {entry.entryDate}
                                </div>
                                <div style={{ fontSize: '0.76rem', color: '#6B7280' }}>
                                  {entry.description || entry.referenceNumber || '—'}
                                </div>
                              </div>
                            </div>
                            <span style={{ fontWeight: 600, fontSize: '0.83rem' }}>
                              {formatInr(entry.unmatchedAmount, currencySymbol)}
                            </span>
                          </label>
                        );
                      })}
                    </div>
                  )}
                </div>

                {/* Allocation Cart & Confirm */}
                {selectedList.length > 0 && (
                  <div style={{ padding: '0.75rem', borderRadius: '8px', border: '1px solid #E5E7EB', background: '#F9FAFB', display: 'flex', flexDirection: 'column', gap: '0.6rem' }}>
                    <h4 style={{ margin: 0, fontSize: '0.9rem', color: '#111827' }}>
                      {t('accounting.banking.matching.allocationCart', 'Match Allocation')}
                    </h4>
                    {selectedList.map((item) => (
                      <div key={item.bookEntry.journalEntryLineId} style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '0.5rem' }}>
                        <span style={{ fontSize: '0.82rem', color: '#374151' }}>
                          {item.bookEntry.voucherNumber || item.bookEntry.entryNumber} ({t('accounting.banking.matching.max', 'Max')}: {formatInr(item.bookEntry.unmatchedAmount, currencySymbol)})
                        </span>
                        <input
                          type="number"
                          step="0.01"
                          min="0.01"
                          aria-label={`Amount for ${item.bookEntry.entryNumber}`}
                          value={item.amount}
                          onChange={(e) => updateAllocationAmount(item.bookEntry.journalEntryLineId, e.target.value)}
                          style={{ width: '130px', padding: '0.35rem 0.5rem', borderRadius: '6px', border: '1px solid #D1D5DB', textAlign: 'right' }}
                        />
                      </div>
                    ))}
                    <input
                      type="text"
                      placeholder={t('accounting.banking.matching.notesPlaceholder', 'Optional match note...')}
                      value={matchNotes}
                      onChange={(e) => setMatchNotes(e.target.value)}
                      style={{ padding: '0.4rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB', fontSize: '0.82rem' }}
                    />
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                      <span style={{ fontSize: '0.84rem', color: totalSelectedAmount > txRemaining + 0.0001 ? '#B91C1C' : '#111827', fontWeight: 600 }}>
                        {t('accounting.banking.matching.totalAllocating', 'Total')}: {formatInr(totalSelectedAmount, currencySymbol)} / {formatInr(txRemaining, currencySymbol)}
                      </span>
                      {canManage && (
                        <button
                          type="button"
                          disabled={hasInvalidAllocation || submitting}
                          onClick={handleCreateMatches}
                          style={{
                            padding: '0.45rem 0.9rem',
                            borderRadius: '8px',
                            border: 'none',
                            background: hasInvalidAllocation || submitting ? '#D1D5DB' : '#FF6600',
                            color: '#FFFFFF',
                            fontWeight: 600,
                            cursor: hasInvalidAllocation || submitting ? 'not-allowed' : 'pointer',
                          }}
                        >
                          {submitting
                            ? t('common.saving', 'Saving...')
                            : t('accounting.banking.matching.confirmBtn', 'Confirm Match')}
                        </button>
                      )}
                    </div>
                  </div>
                )}
              </>
            )}
          </div>
        </div>
      )}

      {/* Match History & Unmatching */}
      <div style={{ border: '1px solid #E5E7EB', borderRadius: '10px', background: '#FFFFFF', padding: '1rem' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem' }}>
          <h3 style={{ margin: 0, fontSize: '1rem', color: '#111827' }}>
            {t('accounting.banking.matching.historyTitle', 'Match History')}
          </h3>
          <select
            aria-label={t('accounting.banking.matching.historyFilter', 'Match Status')}
            value={historyFilter}
            onChange={(e) => setHistoryFilter(e.target.value as 'ALL' | 'ACTIVE' | 'REVERSED')}
            style={{ padding: '0.4rem 0.65rem', borderRadius: '6px', border: '1px solid #D1D5DB', fontSize: '0.85rem' }}
          >
            <option value="ALL">{t('common.all', 'All')}</option>
            <option value="ACTIVE">ACTIVE</option>
            <option value="REVERSED">REVERSED</option>
          </select>
        </div>

        {reversingMatch && (
          <div style={{ marginBottom: '0.9rem', padding: '0.85rem', borderRadius: '8px', background: '#FEF2F2', border: '1px solid #FECACA', display: 'flex', flexWrap: 'wrap', gap: '0.6rem', alignItems: 'center', justifyContent: 'space-between' }}>
            <div style={{ fontSize: '0.85rem', color: '#991B1B' }}>
              {t('accounting.banking.matching.reverseConfirmPrompt', 'Enter reason to unmatch')} ({reversingMatch.entryNumber} · {formatInr(reversingMatch.matchedAmount, currencySymbol)}):
            </div>
            <div style={{ display: 'flex', gap: '0.5rem', flex: 1, minWidth: '240px' }}>
              <input
                type="text"
                placeholder={t('accounting.banking.matching.reverseReasonPlaceholder', 'Reversal reason...')}
                value={reverseReason}
                onChange={(e) => setReverseReason(e.target.value)}
                style={{ flex: 1, padding: '0.4rem 0.6rem', borderRadius: '6px', border: '1px solid #FCA5A5' }}
              />
              <button
                type="button"
                disabled={!reverseReason.trim() || submitting}
                onClick={handleReverseMatch}
                style={{ padding: '0.4rem 0.8rem', borderRadius: '6px', border: 'none', background: '#DC2626', color: '#FFFFFF', fontWeight: 600, cursor: 'pointer' }}
              >
                {t('accounting.banking.matching.confirmUnmatch', 'Confirm Unmatch')}
              </button>
              <button
                type="button"
                onClick={() => {
                  setReversingMatch(null);
                  setReverseReason('');
                }}
                style={{ padding: '0.4rem 0.7rem', borderRadius: '6px', border: '1px solid #D1D5DB', background: '#FFFFFF', cursor: 'pointer' }}
              >
                {t('common.cancel', 'Cancel')}
              </button>
            </div>
          </div>
        )}

        {matches.length === 0 ? (
          <div style={{ padding: '1.25rem', textAlign: 'center', color: '#6B7280', fontSize: '0.875rem' }}>
            {t('accounting.banking.matching.noMatches', 'No bank transaction matches recorded yet.')}
          </div>
        ) : (
          <div style={{ overflowX: 'auto' }}>
            <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.84rem' }}>
              <thead>
                <tr style={{ borderBottom: '1px solid #E5E7EB', textAlign: 'left', color: '#6B7280' }}>
                  <th style={{ padding: '0.55rem' }}>{t('accounting.banking.matching.colStmtTx', 'Statement Tx')}</th>
                  <th style={{ padding: '0.55rem' }}>{t('accounting.banking.matching.colBookEntry', 'Book Entry')}</th>
                  <th style={{ padding: '0.55rem', textAlign: 'right' }}>{t('accounting.banking.matching.colAmount', 'Matched Amount')}</th>
                  <th style={{ padding: '0.55rem' }}>{t('accounting.banking.matching.colStatus', 'Status')}</th>
                  <th style={{ padding: '0.55rem' }}>{t('accounting.banking.matching.colActions', 'Actions')}</th>
                </tr>
              </thead>
              <tbody>
                {matches.map((m) => (
                  <tr key={m.id} style={{ borderBottom: '1px solid #F3F4F6' }}>
                    <td style={{ padding: '0.55rem' }}>
                      <div style={{ fontWeight: 600 }}>{m.transactionDate} · {m.transactionDirection}</div>
                      <div style={{ fontSize: '0.78rem', color: '#6B7280' }}>{m.transactionDescription}</div>
                    </td>
                    <td style={{ padding: '0.55rem' }}>
                      <div style={{ fontWeight: 600 }}>{m.voucherNumber || m.entryNumber} ({m.bookSide})</div>
                      <div style={{ fontSize: '0.78rem', color: '#6B7280' }}>{m.entryDate} · {m.matchSource}</div>
                    </td>
                    <td style={{ padding: '0.55rem', textAlign: 'right', fontWeight: 600 }}>
                      {formatInr(m.matchedAmount, currencySymbol)}
                    </td>
                    <td style={{ padding: '0.55rem' }}>
                      <span
                        style={{
                          fontSize: '0.75rem',
                          fontWeight: 700,
                          padding: '0.15rem 0.5rem',
                          borderRadius: '999px',
                          background: m.status === 'ACTIVE' ? '#DCFCE7' : '#F3F4F6',
                          color: m.status === 'ACTIVE' ? '#166534' : '#4B5563',
                        }}
                      >
                        {m.status}
                      </span>
                      {m.reversalReason && (
                        <div style={{ fontSize: '0.74rem', color: '#6B7280', marginTop: '0.2rem' }}>
                          {m.reversalReason}
                        </div>
                      )}
                    </td>
                    <td style={{ padding: '0.55rem' }}>
                      {canManage && m.status === 'ACTIVE' && (
                        <button
                          type="button"
                          onClick={() => {
                            setReversingMatch(m);
                            setReverseReason('');
                          }}
                          style={{
                            padding: '0.3rem 0.6rem',
                            borderRadius: '6px',
                            border: '1px solid #DC2626',
                            background: '#FFFFFF',
                            color: '#DC2626',
                            fontSize: '0.78rem',
                            fontWeight: 600,
                            cursor: 'pointer',
                          }}
                        >
                          {t('accounting.banking.matching.unmatchBtn', 'Unmatch')}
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
