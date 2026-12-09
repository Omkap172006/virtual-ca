import React, { useCallback, useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useApi } from '../../hooks/useApi';
import {
  BankAccountActivityReportResponse,
  BankAccountResponse,
  BankAdjustmentCategory,
  BankAdjustmentResponse,
  BankAdjustmentStatus,
  BankReconciliationResponse,
  BankStatementTransactionResponse,
  BankTransactionDirection,
  BankTransactionStatus,
} from '../../types/banking';

interface BankingReportsViewProps {
  organizationId: string;
  currencySymbol: string;
  bankAccounts: BankAccountResponse[];
}

type ReportTab = 'activity' | 'transactions' | 'reconciliations' | 'adjustments';

const formatInr = (val: number | undefined | null, symbol = '₹') => {
  const num = typeof val === 'number' && !Number.isNaN(val) ? val : 0;
  return `${symbol}${num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
};

export const BankingReportsView: React.FC<BankingReportsViewProps> = ({
  organizationId,
  currencySymbol,
  bankAccounts,
}) => {
  const { t } = useTranslation();
  const { request, downloadFile } = useApi();

  const [reportTab, setReportTab] = useState<ReportTab>('activity');
  const [selectedAccountId, setSelectedAccountId] = useState<string>('');
  const [fromDate, setFromDate] = useState<string>(() => {
    const now = new Date();
    return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-01`;
  });
  const [toDate, setToDate] = useState<string>(() => new Date().toISOString().slice(0, 10));

  // Transaction register filters
  const [txDirection, setTxDirection] = useState<'' | BankTransactionDirection>('');
  const [txStatus, setTxStatus] = useState<'' | BankTransactionStatus>('');
  const [txSearch, setTxSearch] = useState<string>('');
  const [txPage, setTxPage] = useState<number>(0);

  // Adjustment filters
  const [adjStatus, setAdjStatus] = useState<'' | BankAdjustmentStatus>('');
  const [adjCategory, setAdjCategory] = useState<'' | BankAdjustmentCategory>('');
  const [adjPage, setAdjPage] = useState<number>(0);

  // Reconciliation history & detail
  const [recPage, setRecPage] = useState<number>(0);
  const [selectedRecDetail, setSelectedRecDetail] = useState<BankReconciliationResponse | null>(null);

  const [activity, setActivity] = useState<BankAccountActivityReportResponse | null>(null);
  const [txRows, setTxRows] = useState<BankStatementTransactionResponse[]>([]);
  const [txTotalPages, setTxTotalPages] = useState<number>(0);
  const [recRows, setRecRows] = useState<BankReconciliationResponse[]>([]);
  const [recTotalPages, setRecTotalPages] = useState<number>(0);
  const [adjRows, setAdjRows] = useState<BankAdjustmentResponse[]>([]);
  const [adjTotalPages, setAdjTotalPages] = useState<number>(0);

  const [loading, setLoading] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const reqSeqRef = useRef<number>(0);

  useEffect(() => {
    if (bankAccounts.length > 0 && !selectedAccountId) {
      const def = bankAccounts.find((a) => a.isDefault) || bankAccounts[0];
      setSelectedAccountId(def.id);
    }
  }, [bankAccounts, selectedAccountId]);

  const loadCurrentReport = useCallback(async () => {
    if (!organizationId || !selectedAccountId) return;
    const seq = ++reqSeqRef.current;
    setLoading(true);
    setError(null);
    try {
      if (reportTab === 'activity') {
        const params = new URLSearchParams({ organizationId });
        if (fromDate) params.set('fromDate', fromDate);
        if (toDate) params.set('toDate', toDate);
        const res = await request(
          'GET',
          `/api/accounting/banking/accounts/${selectedAccountId}/reports/activity?${params.toString()}`
        );
        if (reqSeqRef.current === seq) setActivity(res || null);
      } else if (reportTab === 'transactions') {
        const params = new URLSearchParams({
          organizationId,
          page: String(txPage),
          size: '20',
        });
        if (txDirection) params.set('direction', txDirection);
        if (txStatus) params.set('status', txStatus);
        if (fromDate) params.set('fromDate', fromDate);
        if (toDate) params.set('toDate', toDate);
        if (txSearch.trim()) params.set('search', txSearch.trim());
        const res = await request(
          'GET',
          `/api/accounting/banking/accounts/${selectedAccountId}/reports/transactions?${params.toString()}`
        );
        if (reqSeqRef.current === seq) {
          setTxRows(res?.content || []);
          setTxTotalPages(res?.totalPages || 0);
        }
      } else if (reportTab === 'reconciliations') {
        const params = new URLSearchParams({
          organizationId,
          bankAccountId: selectedAccountId,
          page: String(recPage),
          size: '20',
        });
        const res = await request(
          'GET',
          `/api/accounting/banking/reconciliations/reports/history?${params.toString()}`
        );
        if (reqSeqRef.current === seq) {
          setRecRows(res?.content || []);
          setRecTotalPages(res?.totalPages || 0);
        }
      } else if (reportTab === 'adjustments') {
        const params = new URLSearchParams({
          organizationId,
          page: String(adjPage),
          size: '20',
        });
        if (adjStatus) params.set('status', adjStatus);
        if (adjCategory) params.set('category', adjCategory);
        if (fromDate) params.set('fromDate', fromDate);
        if (toDate) params.set('toDate', toDate);
        const res = await request(
          'GET',
          `/api/accounting/banking/accounts/${selectedAccountId}/reports/adjustments?${params.toString()}`
        );
        if (reqSeqRef.current === seq) {
          setAdjRows(res?.content || []);
          setAdjTotalPages(res?.totalPages || 0);
        }
      }
    } catch (err: unknown) {
      if (reqSeqRef.current === seq) {
        setError(err instanceof Error ? err.message : t('accounting.banking.reports.loadError', 'Failed to load banking report.'));
      }
    } finally {
      if (reqSeqRef.current === seq) setLoading(false);
    }
  }, [
    organizationId,
    selectedAccountId,
    reportTab,
    fromDate,
    toDate,
    txDirection,
    txStatus,
    txSearch,
    txPage,
    recPage,
    adjStatus,
    adjCategory,
    adjPage,
    request,
    t,
  ]);

  useEffect(() => {
    loadCurrentReport();
  }, [loadCurrentReport]);

  const handleExport = async (fmt: 'csv' | 'xlsx' | 'pdf', recId?: string) => {
    if (!organizationId || !selectedAccountId) return;
    try {
      if (recId) {
        await downloadFile(
          `/api/accounting/banking/reconciliations/${recId}/report/export?organizationId=${organizationId}&format=${fmt}`,
          `bank_reconciliation_${recId}.${fmt}`
        );
        return;
      }
      if (reportTab === 'activity') {
        const params = new URLSearchParams({ organizationId, format: fmt });
        if (fromDate) params.set('fromDate', fromDate);
        if (toDate) params.set('toDate', toDate);
        await downloadFile(
          `/api/accounting/banking/accounts/${selectedAccountId}/reports/activity/export?${params.toString()}`,
          `bank_activity.${fmt}`
        );
      } else if (reportTab === 'transactions') {
        const params = new URLSearchParams({ organizationId, format: fmt });
        if (txDirection) params.set('direction', txDirection);
        if (txStatus) params.set('status', txStatus);
        if (fromDate) params.set('fromDate', fromDate);
        if (toDate) params.set('toDate', toDate);
        if (txSearch.trim()) params.set('search', txSearch.trim());
        await downloadFile(
          `/api/accounting/banking/accounts/${selectedAccountId}/reports/transactions/export?${params.toString()}`,
          `bank_transactions.${fmt}`
        );
      } else if (reportTab === 'reconciliations') {
        await downloadFile(
          `/api/accounting/banking/reconciliations/reports/history/export?organizationId=${organizationId}&bankAccountId=${selectedAccountId}&format=${fmt}`,
          `bank_reconciliation_history.${fmt}`
        );
      } else if (reportTab === 'adjustments') {
        const params = new URLSearchParams({ organizationId, format: fmt });
        if (adjStatus) params.set('status', adjStatus);
        if (adjCategory) params.set('category', adjCategory);
        if (fromDate) params.set('fromDate', fromDate);
        if (toDate) params.set('toDate', toDate);
        await downloadFile(
          `/api/accounting/banking/accounts/${selectedAccountId}/reports/adjustments/export?${params.toString()}`,
          `bank_adjustments.${fmt}`
        );
      }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.reports.exportError', 'Failed to export report.'));
    }
  };

  const handleLoadRecDetail = async (id: string) => {
    try {
      const res = await request(
        'GET',
        `/api/accounting/banking/reconciliations/${id}/report?organizationId=${organizationId}`
      );
      setSelectedRecDetail(res || null);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.reports.loadError', 'Failed to load reconciliation report.'));
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '1.1rem' }}>
      <div style={{ display: 'flex', flexWrap: 'wrap', justifyContent: 'space-between', alignItems: 'center', gap: '0.75rem' }}>
        <div>
          <h2 style={{ margin: 0, fontSize: '1.3rem', color: '#111827' }}>
            {t('accounting.banking.reports.title', 'Banking Reports & Exports')}
          </h2>
          <p style={{ margin: '0.25rem 0 0', fontSize: '0.875rem', color: '#6B7280' }}>
            {t('accounting.banking.reports.subtitle', 'Account activity, transaction register, BRS snapshots, and adjustment audit reports.')}
          </p>
        </div>

        <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', alignItems: 'center' }}>
          <select
            aria-label={t('accounting.banking.reports.selectAccount', 'Bank Account')}
            value={selectedAccountId}
            onChange={(e) => {
              setSelectedAccountId(e.target.value);
              setTxPage(0);
              setRecPage(0);
              setAdjPage(0);
              setSelectedRecDetail(null);
            }}
            style={{ padding: '0.45rem 0.7rem', borderRadius: '8px', border: '1px solid #D1D5DB', minWidth: '210px' }}
          >
            {bankAccounts.map((acc) => (
              <option key={acc.id} value={acc.id}>
                {acc.bankName} ({acc.accountNumberMasked})
              </option>
            ))}
          </select>

          <button type="button" onClick={() => handleExport('csv')} style={{ padding: '0.42rem 0.75rem', borderRadius: '6px', border: '1px solid #D1D5DB', background: '#FFFFFF', fontWeight: 600, cursor: 'pointer' }}>CSV</button>
          <button type="button" onClick={() => handleExport('xlsx')} style={{ padding: '0.42rem 0.75rem', borderRadius: '6px', border: '1px solid #D1D5DB', background: '#FFFFFF', fontWeight: 600, cursor: 'pointer' }}>XLSX</button>
          <button type="button" onClick={() => handleExport('pdf')} style={{ padding: '0.42rem 0.75rem', borderRadius: '6px', border: '1px solid #FF6600', background: '#FF6600', color: '#FFFFFF', fontWeight: 600, cursor: 'pointer' }}>PDF</button>
        </div>
      </div>

      {/* Report Sub-Tabs */}
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.5rem' }}>
        {([
          ['activity', t('accounting.banking.reports.tabActivity', 'Bank Activity')],
          ['transactions', t('accounting.banking.reports.tabTransactions', 'Transaction Register')],
          ['reconciliations', t('accounting.banking.reports.tabReconciliations', 'Reconciliation Reports')],
          ['adjustments', t('accounting.banking.reports.tabAdjustments', 'Adjustment Reports')],
        ] as [ReportTab, string][]).map(([key, label]) => (
          <button
            key={key}
            type="button"
            onClick={() => {
              setReportTab(key);
              setSelectedRecDetail(null);
            }}
            style={{
              padding: '0.4rem 0.85rem',
              borderRadius: '8px',
              border: '1px solid #FF6600',
              background: reportTab === key ? '#FF6600' : '#FFFFFF',
              color: reportTab === key ? '#FFFFFF' : '#FF6600',
              fontWeight: 600,
              cursor: 'pointer',
              fontSize: '0.85rem',
            }}
          >
            {label}
          </button>
        ))}
      </div>

      {/* Date & Specific Filters */}
      {reportTab !== 'reconciliations' && (
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.65rem', padding: '0.85rem', borderRadius: '10px', border: '1px solid #E5E7EB', background: '#FFFFFF', alignItems: 'flex-end' }}>
          <div>
            <label style={{ display: 'block', fontSize: '0.75rem', color: '#4B5563' }}>{t('common.fromDate', 'From Date')}</label>
            <input type="date" aria-label={t('common.fromDate', 'From Date')} value={fromDate} onChange={(e) => { setFromDate(e.target.value); setTxPage(0); setAdjPage(0); }} style={{ padding: '0.4rem 0.55rem', borderRadius: '6px', border: '1px solid #D1D5DB' }} />
          </div>
          <div>
            <label style={{ display: 'block', fontSize: '0.75rem', color: '#4B5563' }}>{t('common.toDate', 'To Date')}</label>
            <input type="date" aria-label={t('common.toDate', 'To Date')} value={toDate} onChange={(e) => { setToDate(e.target.value); setTxPage(0); setAdjPage(0); }} style={{ padding: '0.4rem 0.55rem', borderRadius: '6px', border: '1px solid #D1D5DB' }} />
          </div>

          {reportTab === 'transactions' && (
            <>
              <input
                type="text"
                placeholder={t('accounting.banking.reports.searchTx', 'Search description or ref...')}
                value={txSearch}
                onChange={(e) => { setTxSearch(e.target.value); setTxPage(0); }}
                style={{ flex: 1, minWidth: '170px', padding: '0.42rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
              />
              <select aria-label="Direction" value={txDirection} onChange={(e) => { setTxDirection(e.target.value as '' | BankTransactionDirection); setTxPage(0); }} style={{ padding: '0.42rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}>
                <option value="">All Directions</option>
                <option value="CREDIT">CREDIT</option>
                <option value="DEBIT">DEBIT</option>
              </select>
              <select aria-label="Match Status" value={txStatus} onChange={(e) => { setTxStatus(e.target.value as '' | BankTransactionStatus); setTxPage(0); }} style={{ padding: '0.42rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}>
                <option value="">All Statuses</option>
                <option value="UNMATCHED">UNMATCHED</option>
                <option value="PARTIAL">PARTIAL</option>
                <option value="MATCHED">MATCHED</option>
              </select>
            </>
          )}

          {reportTab === 'adjustments' && (
            <>
              <select aria-label="Adjustment Status" value={adjStatus} onChange={(e) => { setAdjStatus(e.target.value as '' | BankAdjustmentStatus); setAdjPage(0); }} style={{ padding: '0.42rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}>
                <option value="">All Statuses</option>
                <option value="POSTED">POSTED</option>
                <option value="REVERSED">REVERSED</option>
              </select>
              <select aria-label="Adjustment Category" value={adjCategory} onChange={(e) => { setAdjCategory(e.target.value as '' | BankAdjustmentCategory); setAdjPage(0); }} style={{ padding: '0.42rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}>
                <option value="">All Categories</option>
                <option value="BANK_CHARGE">BANK_CHARGE</option>
                <option value="BANK_INTEREST">BANK_INTEREST</option>
                <option value="OTHER_DEBIT">OTHER_DEBIT</option>
                <option value="OTHER_CREDIT">OTHER_CREDIT</option>
              </select>
            </>
          )}
        </div>
      )}

      {error && (
        <div role="alert" style={{ padding: '0.75rem 1rem', borderRadius: '8px', background: '#FEF2F2', color: '#B91C1C', border: '1px solid #FECACA' }}>
          {error}
        </div>
      )}

      {loading ? (
        <div style={{ padding: '2rem', textAlign: 'center', color: '#6B7280' }}>{t('common.loading', 'Loading...')}</div>
      ) : reportTab === 'activity' ? (
        activity ? (
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: '0.85rem' }}>
            <div style={{ padding: '0.9rem', borderRadius: '10px', border: '1px solid #E5E7EB', background: '#FFFFFF' }}>
              <div style={{ fontSize: '0.76rem', color: '#6B7280' }}>{t('accounting.banking.reports.openingBook', 'Opening Book Balance')}</div>
              <div style={{ fontSize: '1.15rem', fontWeight: 700 }}>{formatInr(activity.openingBookBalance, currencySymbol)}</div>
            </div>
            <div style={{ padding: '0.9rem', borderRadius: '10px', border: '1px solid #E5E7EB', background: '#FFFFFF' }}>
              <div style={{ fontSize: '0.76rem', color: '#6B7280' }}>{t('accounting.banking.reports.bookDebitsCredits', 'Book Debits / Credits')}</div>
              <div style={{ fontSize: '0.95rem', fontWeight: 600, color: '#059669' }}>Dr: {formatInr(activity.bookDebits, currencySymbol)}</div>
              <div style={{ fontSize: '0.95rem', fontWeight: 600, color: '#DC2626' }}>Cr: {formatInr(activity.bookCredits, currencySymbol)}</div>
            </div>
            <div style={{ padding: '0.9rem', borderRadius: '10px', border: '1px solid #E5E7EB', background: '#FFFFFF' }}>
              <div style={{ fontSize: '0.76rem', color: '#6B7280' }}>{t('accounting.banking.reports.closingBook', 'Closing Book Balance')}</div>
              <div style={{ fontSize: '1.15rem', fontWeight: 700, color: '#EA580C' }}>{formatInr(activity.closingBookBalance, currencySymbol)}</div>
            </div>
            <div style={{ padding: '0.9rem', borderRadius: '10px', border: '1px solid #E5E7EB', background: '#FFFFFF' }}>
              <div style={{ fontSize: '0.76rem', color: '#6B7280' }}>{t('accounting.banking.reports.stmtSummary', 'Statement Activity')} ({activity.statementTransactionCount})</div>
              <div style={{ fontSize: '0.84rem' }}>Cr: {formatInr(activity.statementCredits, currencySymbol)} · Dr: {formatInr(activity.statementDebits, currencySymbol)}</div>
              <div style={{ fontSize: '0.8rem', color: '#4B5563' }}>Matched: {formatInr(activity.matchedStatementAmount, currencySymbol)}</div>
            </div>
          </div>
        ) : (
          <div style={{ padding: '1rem', color: '#6B7280' }}>{t('accounting.banking.reports.noData', 'No activity data available.')}</div>
        )
      ) : reportTab === 'transactions' ? (
        <div style={{ border: '1px solid #E5E7EB', borderRadius: '10px', background: '#FFFFFF', padding: '1rem' }}>
          {txRows.length === 0 ? (
            <div style={{ padding: '1rem', textAlign: 'center', color: '#6B7280' }}>{t('accounting.banking.reports.noTx', 'No transactions found.')}</div>
          ) : (
            <>
              <div style={{ overflowX: 'auto' }}>
                <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.83rem' }}>
                  <thead>
                    <tr style={{ borderBottom: '1px solid #E5E7EB', textAlign: 'left', color: '#6B7280' }}>
                      <th style={{ padding: '0.5rem' }}>Date</th>
                      <th style={{ padding: '0.5rem' }}>Direction</th>
                      <th style={{ padding: '0.5rem' }}>Reference</th>
                      <th style={{ padding: '0.5rem' }}>Description</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>Amount</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>Matched</th>
                      <th style={{ padding: '0.5rem' }}>Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {txRows.map((tx) => (
                      <tr key={tx.id} style={{ borderBottom: '1px solid #F3F4F6' }}>
                        <td style={{ padding: '0.5rem' }}>{tx.transactionDate}</td>
                        <td style={{ padding: '0.5rem' }}>{tx.direction}</td>
                        <td style={{ padding: '0.5rem' }}>{tx.referenceNumber || '—'}</td>
                        <td style={{ padding: '0.5rem' }}>{tx.description}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right', fontWeight: 600 }}>{formatInr(tx.amount, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right' }}>{formatInr(tx.matchedAmount, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem' }}>{tx.status}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              {txTotalPages > 1 && (
                <div style={{ display: 'flex', gap: '0.5rem', justifyContent: 'flex-end', marginTop: '0.75rem' }}>
                  <button type="button" disabled={txPage === 0} onClick={() => setTxPage((p) => Math.max(0, p - 1))}>Prev</button>
                  <span>{txPage + 1} / {txTotalPages}</span>
                  <button type="button" disabled={txPage + 1 >= txTotalPages} onClick={() => setTxPage((p) => p + 1)}>Next</button>
                </div>
              )}
            </>
          )}
        </div>
      ) : reportTab === 'reconciliations' ? (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
          <div style={{ border: '1px solid #E5E7EB', borderRadius: '10px', background: '#FFFFFF', padding: '1rem' }}>
            {recRows.length === 0 ? (
              <div style={{ padding: '1rem', textAlign: 'center', color: '#6B7280' }}>{t('accounting.banking.reports.noRecs', 'No reconciliation snapshots found.')}</div>
            ) : (
              <div style={{ overflowX: 'auto' }}>
                <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.83rem' }}>
                  <thead>
                    <tr style={{ borderBottom: '1px solid #E5E7EB', textAlign: 'left', color: '#6B7280' }}>
                      <th style={{ padding: '0.5rem' }}>As-of Date</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>Statement Closing</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>Book Balance</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>Difference</th>
                      <th style={{ padding: '0.5rem' }}>Status</th>
                      <th style={{ padding: '0.5rem' }}>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {recRows.map((r) => (
                      <tr key={r.id} style={{ borderBottom: '1px solid #F3F4F6' }}>
                        <td style={{ padding: '0.5rem', fontWeight: 600 }}>{r.asOfDate}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right' }}>{formatInr(r.statementClosingBalance, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right' }}>{formatInr(r.bookBalance, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right', fontWeight: 600 }}>{formatInr(r.differenceAmount, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem' }}>{r.status}</td>
                        <td style={{ padding: '0.5rem', display: 'flex', gap: '0.4rem' }}>
                          <button type="button" onClick={() => handleLoadRecDetail(r.id!)} style={{ padding: '0.25rem 0.6rem', borderRadius: '6px', border: '1px solid #FF6600', color: '#FF6600', background: '#FFFFFF', cursor: 'pointer' }}>Details</button>
                          <button type="button" onClick={() => handleExport('pdf', r.id!)} style={{ padding: '0.25rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB', background: '#FFFFFF', cursor: 'pointer' }}>PDF</button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            {recTotalPages > 1 && (
              <div style={{ display: 'flex', gap: '0.5rem', justifyContent: 'flex-end', marginTop: '0.75rem' }}>
                <button type="button" disabled={recPage === 0} onClick={() => setRecPage((p) => Math.max(0, p - 1))}>Prev</button>
                <span>{recPage + 1} / {recTotalPages}</span>
                <button type="button" disabled={recPage + 1 >= recTotalPages} onClick={() => setRecPage((p) => p + 1)}>Next</button>
              </div>
            )}
          </div>

          {selectedRecDetail && (
            <div style={{ border: '1px solid #FED7AA', borderRadius: '10px', background: '#FFF7ED', padding: '1rem' }}>
              <h4 style={{ margin: '0 0 0.5rem' }}>
                BRS Snapshot Detail ({selectedRecDetail.asOfDate} · {selectedRecDetail.status})
              </h4>
              <div style={{ fontSize: '0.84rem', marginBottom: '0.6rem' }}>
                Adjusted Statement: <strong>{formatInr(selectedRecDetail.adjustedStatementBalance, currencySymbol)}</strong> ·
                Adjusted Book: <strong>{formatInr(selectedRecDetail.adjustedBookBalance, currencySymbol)}</strong> ·
                Items: {selectedRecDetail.items.length}
              </div>
            </div>
          )}
        </div>
      ) : (
        <div style={{ border: '1px solid #E5E7EB', borderRadius: '10px', background: '#FFFFFF', padding: '1rem' }}>
          {adjRows.length === 0 ? (
            <div style={{ padding: '1rem', textAlign: 'center', color: '#6B7280' }}>{t('accounting.banking.reports.noAdjs', 'No bank adjustments found.')}</div>
          ) : (
            <>
              <div style={{ overflowX: 'auto' }}>
                <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.83rem' }}>
                  <thead>
                    <tr style={{ borderBottom: '1px solid #E5E7EB', textAlign: 'left', color: '#6B7280' }}>
                      <th style={{ padding: '0.5rem' }}>Date</th>
                      <th style={{ padding: '0.5rem' }}>Voucher</th>
                      <th style={{ padding: '0.5rem' }}>Category</th>
                      <th style={{ padding: '0.5rem' }}>Counterpart</th>
                      <th style={{ padding: '0.5rem', textAlign: 'right' }}>Amount</th>
                      <th style={{ padding: '0.5rem' }}>Status</th>
                      <th style={{ padding: '0.5rem' }}>Reversal Reason</th>
                    </tr>
                  </thead>
                  <tbody>
                    {adjRows.map((a) => (
                      <tr key={a.id} style={{ borderBottom: '1px solid #F3F4F6' }}>
                        <td style={{ padding: '0.5rem' }}>{a.transactionDate}</td>
                        <td style={{ padding: '0.5rem', fontWeight: 600 }}>{a.voucherNumber || '—'}</td>
                        <td style={{ padding: '0.5rem' }}>{a.category}</td>
                        <td style={{ padding: '0.5rem' }}>{a.counterpartAccountCode ? `${a.counterpartAccountCode} - ` : ''}{a.counterpartAccountName}</td>
                        <td style={{ padding: '0.5rem', textAlign: 'right', fontWeight: 600 }}>{formatInr(a.amount, currencySymbol)}</td>
                        <td style={{ padding: '0.5rem' }}>{a.status}</td>
                        <td style={{ padding: '0.5rem' }}>{a.reversalReason || '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              {adjTotalPages > 1 && (
                <div style={{ display: 'flex', gap: '0.5rem', justifyContent: 'flex-end', marginTop: '0.75rem' }}>
                  <button type="button" disabled={adjPage === 0} onClick={() => setAdjPage((p) => Math.max(0, p - 1))}>Prev</button>
                  <span>{adjPage + 1} / {adjTotalPages}</span>
                  <button type="button" disabled={adjPage + 1 >= adjTotalPages} onClick={() => setAdjPage((p) => p + 1)}>Next</button>
                </div>
              )}
            </>
          )}
        </div>
      )}
    </div>
  );
};
