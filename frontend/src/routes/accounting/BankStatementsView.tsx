import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useApi } from '../../hooks/useApi';
import { PaginatedResponse } from '../../types/arap';
import {
  BankAccountResponse,
  BankCsvColumnMapping,
  BankStatementImportResponse,
  BankStatementTransactionResponse,
  BankTransactionDirection,
  BankTransactionStatus,
} from '../../types/banking';

interface BankStatementsViewProps {
  organizationId: string;
  currencySymbol: string;
  canManage: boolean;
  bankAccounts: BankAccountResponse[];
}

const formatInr = (val: number | undefined | null, symbol = '₹') => {
  const num = typeof val === 'number' && !Number.isNaN(val) ? val : 0;
  return `${symbol}${num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
};

export const BankStatementsView: React.FC<BankStatementsViewProps> = ({
  organizationId,
  currencySymbol,
  canManage,
  bankAccounts,
}) => {
  const { t } = useTranslation();
  const { request, downloadFile } = useApi();

  const [selectedAccountId, setSelectedAccountId] = useState<string>('');
  const [subTab, setSubTab] = useState<'import' | 'history' | 'register'>('import');
  const [error, setError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  // Import state
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [mapping, setMapping] = useState<BankCsvColumnMapping>({
    dateColumn: 'Date',
    descriptionColumn: 'Description',
    debitColumn: 'Debit',
    creditColumn: 'Credit',
    signedAmountColumn: 'Amount',
    referenceColumn: 'Reference',
    valueDateColumn: 'Value Date',
    balanceColumn: 'Balance',
    dateFormat: '',
    useSignedAmount: false,
  });
  const [preview, setPreview] = useState<BankStatementImportResponse | null>(null);
  const [confirmChecked, setConfirmChecked] = useState<boolean>(false);
  const [importing, setImporting] = useState<boolean>(false);

  // History & Register state
  const [imports, setImports] = useState<PaginatedResponse<BankStatementImportResponse> | null>(null);
  const [importPage, setImportPage] = useState<number>(0);

  const [transactions, setTransactions] = useState<PaginatedResponse<BankStatementTransactionResponse> | null>(null);
  const [txPage, setTxPage] = useState<number>(0);
  const [txBatchId, setTxBatchId] = useState<string>('');
  const [txDirection, setTxDirection] = useState<BankTransactionDirection | ''>('');
  const [txStatus, setTxStatus] = useState<BankTransactionStatus | ''>('');
  const [txFromDate, setTxFromDate] = useState<string>('');
  const [txToDate, setTxToDate] = useState<string>('');
  const [txSearch, setTxSearch] = useState<string>('');
  const [loadingList, setLoadingList] = useState<boolean>(false);
  const [detailTx, setDetailTx] = useState<BankStatementTransactionResponse | null>(null);

  useEffect(() => {
    if (bankAccounts.length > 0 && !bankAccounts.some((b) => b.id === selectedAccountId)) {
      const def = bankAccounts.find((b) => b.isDefault && b.isActive) || bankAccounts[0];
      setSelectedAccountId(def.id);
    } else if (bankAccounts.length === 0) {
      setSelectedAccountId('');
    }
  }, [bankAccounts, selectedAccountId]);

  const loadImports = useCallback(async () => {
    if (!organizationId || !selectedAccountId) return;
    setLoadingList(true);
    setError(null);
    try {
      const res = await request(
        'GET',
        `/api/accounting/banking/accounts/${selectedAccountId}/imports?organizationId=${organizationId}&page=${importPage}&size=10`
      );
      setImports(res);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.statements.loadError', 'Failed to load import history.'));
    } finally {
      setLoadingList(false);
    }
  }, [organizationId, selectedAccountId, importPage, request, t]);

  const loadTransactions = useCallback(async () => {
    if (!organizationId || !selectedAccountId) return;
    setLoadingList(true);
    setError(null);
    try {
      const params = new URLSearchParams({
        organizationId,
        page: String(txPage),
        size: '15',
      });
      if (txBatchId) params.set('importBatchId', txBatchId);
      if (txDirection) params.set('direction', txDirection);
      if (txStatus) params.set('status', txStatus);
      if (txFromDate) params.set('fromDate', txFromDate);
      if (txToDate) params.set('toDate', txToDate);
      if (txSearch.trim()) params.set('search', txSearch.trim());

      const res = await request(
        'GET',
        `/api/accounting/banking/accounts/${selectedAccountId}/transactions?${params.toString()}`
      );
      setTransactions(res);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.statements.loadError', 'Failed to load transactions.'));
    } finally {
      setLoadingList(false);
    }
  }, [organizationId, selectedAccountId, txPage, txBatchId, txDirection, txStatus, txFromDate, txToDate, txSearch, request, t]);

  useEffect(() => {
    if (subTab === 'history') loadImports();
    if (subTab === 'register') loadTransactions();
  }, [subTab, loadImports, loadTransactions]);

  const buildMultipartBody = () => {
    const fd = new FormData();
    if (selectedFile) fd.append('file', selectedFile);
    fd.append('mapping', JSON.stringify(mapping));
    return fd;
  };

  const handlePreview = async () => {
    if (!selectedAccountId || !selectedFile) {
      setError(t('accounting.banking.statements.fileRequired', 'Select a bank account and CSV file first.'));
      return;
    }
    setImporting(true);
    setError(null);
    setSuccessMsg(null);
    setConfirmChecked(false);
    try {
      const res: BankStatementImportResponse = await request(
        'POST',
        `/api/accounting/banking/accounts/${selectedAccountId}/imports/preview?organizationId=${organizationId}`,
        buildMultipartBody()
      );
      setPreview(res);
    } catch (err: unknown) {
      setPreview(null);
      setError(err instanceof Error ? err.message : t('accounting.banking.statements.previewError', 'CSV preview failed.'));
    } finally {
      setImporting(false);
    }
  };

  const handleCommit = async () => {
    if (!canManage || !selectedAccountId || !selectedFile || !confirmChecked) return;
    setImporting(true);
    setError(null);
    setSuccessMsg(null);
    try {
      const res: BankStatementImportResponse = await request(
        'POST',
        `/api/accounting/banking/accounts/${selectedAccountId}/imports/commit?organizationId=${organizationId}`,
        buildMultipartBody()
      );
      setPreview(res);
      setConfirmChecked(false);
      setSuccessMsg(
        `${t('accounting.banking.statements.commitSuccess', 'Statement import committed')}: ${res.acceptedRows} ${t('accounting.banking.statements.accepted', 'accepted')}, ${res.duplicateRows} ${t('accounting.banking.statements.duplicates', 'duplicates')}, ${res.rejectedRows} ${t('accounting.banking.statements.rejected', 'rejected')}`
      );
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.statements.commitError', 'CSV import commit failed.'));
    } finally {
      setImporting(false);
    }
  };

  const handleExportCsv = async () => {
    if (!selectedAccountId) return;
    setError(null);
    try {
      const params = new URLSearchParams({ organizationId });
      if (txBatchId) params.set('importBatchId', txBatchId);
      if (txDirection) params.set('direction', txDirection);
      if (txStatus) params.set('status', txStatus);
      if (txFromDate) params.set('fromDate', txFromDate);
      if (txToDate) params.set('toDate', txToDate);
      if (txSearch.trim()) params.set('search', txSearch.trim());
      await downloadFile(
        `/api/accounting/banking/accounts/${selectedAccountId}/transactions/export?${params.toString()}`,
        'bank-transactions.csv'
      );
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.statements.exportError', 'CSV export failed.'));
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '1.1rem' }}>
      <div style={{ display: 'flex', flexWrap: 'wrap', justifyContent: 'space-between', alignItems: 'center', gap: '0.85rem' }}>
        <div>
          <label htmlFor="stmt-bank-select" style={{ fontSize: '0.78rem', fontWeight: 600, color: '#374151', marginRight: '0.5rem' }}>
            {t('accounting.banking.statements.selectAccount', 'Bank Account')}:
          </label>
          <select
            id="stmt-bank-select"
            value={selectedAccountId}
            onChange={(e) => {
              setSelectedAccountId(e.target.value);
              setPreview(null);
              setImportPage(0);
              setTxPage(0);
              setTxBatchId('');
            }}
            style={{ padding: '0.45rem 0.7rem', borderRadius: '6px', border: '1px solid #D1D5DB', minWidth: '240px' }}
          >
            {bankAccounts.length === 0 && (
              <option value="">{t('accounting.banking.empty', 'No bank accounts configured yet.')}</option>
            )}
            {bankAccounts.map((b) => (
              <option key={b.id} value={b.id}>
                {b.bankName} ({b.accountNumberMasked})
              </option>
            ))}
          </select>
        </div>

        <div style={{ display: 'flex', gap: '0.45rem', flexWrap: 'wrap' }}>
          {(['import', 'history', 'register'] as const).map((tab) => (
            <button
              key={tab}
              type="button"
              onClick={() => setSubTab(tab)}
              style={{
                padding: '0.45rem 0.9rem',
                borderRadius: '8px',
                border: '1px solid #FF6600',
                background: subTab === tab ? '#FF6600' : '#FFFFFF',
                color: subTab === tab ? '#FFFFFF' : '#FF6600',
                fontWeight: 600,
                cursor: 'pointer',
              }}
            >
              {tab === 'import'
                ? t('accounting.banking.statements.tabs.import', 'CSV Import')
                : tab === 'history'
                ? t('accounting.banking.statements.tabs.history', 'Import History')
                : t('accounting.banking.statements.tabs.register', 'Transaction Register')}
            </button>
          ))}
        </div>
      </div>

      {error && (
        <div role="alert" style={{ padding: '0.75rem 1rem', borderRadius: '8px', background: '#FEF2F2', border: '1px solid #FECACA', color: '#B91C1C' }}>
          {error}
        </div>
      )}
      {successMsg && (
        <div role="status" style={{ padding: '0.75rem 1rem', borderRadius: '8px', background: '#ECFDF5', border: '1px solid #A7F3D0', color: '#065F46' }}>
          {successMsg}
        </div>
      )}

      {/* CSV Import & Preview */}
      {subTab === 'import' && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
          <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1rem', display: 'flex', flexDirection: 'column', gap: '0.85rem' }}>
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.85rem', alignItems: 'flex-end' }}>
              <div>
                <label htmlFor="csv-file-input" style={{ fontSize: '0.78rem', fontWeight: 600 }}>
                  {t('accounting.banking.statements.uploadLabel', 'Bank Statement CSV (max 5 MB, 5,000 rows)')}
                </label>
                <input
                  id="csv-file-input"
                  type="file"
                  accept=".csv,text/csv"
                  onChange={(e) => {
                    setSelectedFile(e.target.files?.[0] || null);
                    setPreview(null);
                    setConfirmChecked(false);
                  }}
                  style={{ display: 'block', marginTop: '0.25rem' }}
                />
              </div>
              <button
                type="button"
                disabled={importing || !selectedAccountId || !selectedFile}
                onClick={handlePreview}
                style={{ padding: '0.5rem 1rem', borderRadius: '8px', border: '1px solid #FF6600', background: '#FFF7ED', color: '#C2410C', fontWeight: 600, cursor: 'pointer' }}
              >
                {t('accounting.banking.statements.previewBtn', 'Preview CSV')}
              </button>
            </div>

            {/* Column Mapping */}
            <div style={{ borderTop: '1px solid #F3F4F6', paddingTop: '0.75rem' }}>
              <div style={{ fontSize: '0.82rem', fontWeight: 600, color: '#374151', marginBottom: '0.5rem' }}>
                {t('accounting.banking.statements.mappingTitle', 'CSV Column Mapping')}
              </div>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: '0.6rem' }}>
                <div>
                  <label style={{ fontSize: '0.73rem', fontWeight: 600 }}>{t('accounting.banking.statements.colDate', 'Date Column')}</label>
                  <input value={mapping.dateColumn} onChange={(e) => setMapping({ ...mapping, dateColumn: e.target.value })} style={{ width: '100%', padding: '0.35rem', borderRadius: '6px', border: '1px solid #D1D5DB' }} />
                </div>
                <div>
                  <label style={{ fontSize: '0.73rem', fontWeight: 600 }}>{t('accounting.banking.statements.colDesc', 'Description Column')}</label>
                  <input value={mapping.descriptionColumn} onChange={(e) => setMapping({ ...mapping, descriptionColumn: e.target.value })} style={{ width: '100%', padding: '0.35rem', borderRadius: '6px', border: '1px solid #D1D5DB' }} />
                </div>
                {!mapping.useSignedAmount ? (
                  <>
                    <div>
                      <label style={{ fontSize: '0.73rem', fontWeight: 600 }}>{t('accounting.banking.statements.colDebit', 'Debit Column')}</label>
                      <input value={mapping.debitColumn} onChange={(e) => setMapping({ ...mapping, debitColumn: e.target.value })} style={{ width: '100%', padding: '0.35rem', borderRadius: '6px', border: '1px solid #D1D5DB' }} />
                    </div>
                    <div>
                      <label style={{ fontSize: '0.73rem', fontWeight: 600 }}>{t('accounting.banking.statements.colCredit', 'Credit Column')}</label>
                      <input value={mapping.creditColumn} onChange={(e) => setMapping({ ...mapping, creditColumn: e.target.value })} style={{ width: '100%', padding: '0.35rem', borderRadius: '6px', border: '1px solid #D1D5DB' }} />
                    </div>
                  </>
                ) : (
                  <div>
                    <label style={{ fontSize: '0.73rem', fontWeight: 600 }}>{t('accounting.banking.statements.colSigned', 'Signed Amount Column')}</label>
                    <input value={mapping.signedAmountColumn || ''} onChange={(e) => setMapping({ ...mapping, signedAmountColumn: e.target.value })} style={{ width: '100%', padding: '0.35rem', borderRadius: '6px', border: '1px solid #D1D5DB' }} />
                  </div>
                )}
                <div>
                  <label style={{ fontSize: '0.73rem', fontWeight: 600 }}>{t('accounting.banking.statements.colRef', 'Reference Column')}</label>
                  <input value={mapping.referenceColumn} onChange={(e) => setMapping({ ...mapping, referenceColumn: e.target.value })} style={{ width: '100%', padding: '0.35rem', borderRadius: '6px', border: '1px solid #D1D5DB' }} />
                </div>
                <div>
                  <label style={{ fontSize: '0.73rem', fontWeight: 600 }}>{t('accounting.banking.statements.colBalance', 'Balance Column')}</label>
                  <input value={mapping.balanceColumn} onChange={(e) => setMapping({ ...mapping, balanceColumn: e.target.value })} style={{ width: '100%', padding: '0.35rem', borderRadius: '6px', border: '1px solid #D1D5DB' }} />
                </div>
              </div>
              <label style={{ display: 'inline-flex', alignItems: 'center', gap: '0.4rem', fontSize: '0.8rem', marginTop: '0.5rem', cursor: 'pointer' }}>
                <input type="checkbox" checked={mapping.useSignedAmount} onChange={(e) => setMapping({ ...mapping, useSignedAmount: e.target.checked })} />
                {t('accounting.banking.statements.useSignedLabel', 'Single signed amount column (+ credit / - debit)')}
              </label>
            </div>
          </div>

          {preview && (
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1rem', display: 'flex', flexDirection: 'column', gap: '0.85rem' }}>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(140px, 1fr))', gap: '0.7rem' }}>
                <div style={{ padding: '0.65rem', background: '#F9FAFB', borderRadius: '8px' }}>
                  <div style={{ fontSize: '0.74rem', color: '#6B7280' }}>{t('accounting.banking.statements.totalRows', 'Total Rows')}</div>
                  <div style={{ fontSize: '1.15rem', fontWeight: 700 }}>{preview.totalRows}</div>
                </div>
                <div style={{ padding: '0.65rem', background: '#ECFDF5', borderRadius: '8px' }}>
                  <div style={{ fontSize: '0.74rem', color: '#065F46' }}>{t('accounting.banking.statements.accepted', 'Accepted')}</div>
                  <div style={{ fontSize: '1.15rem', fontWeight: 700, color: '#059669' }}>{preview.acceptedRows}</div>
                </div>
                <div style={{ padding: '0.65rem', background: '#FFFBEB', borderRadius: '8px' }}>
                  <div style={{ fontSize: '0.74rem', color: '#92400E' }}>{t('accounting.banking.statements.duplicates', 'Duplicates')}</div>
                  <div style={{ fontSize: '1.15rem', fontWeight: 700, color: '#D97706' }}>{preview.duplicateRows}</div>
                </div>
                <div style={{ padding: '0.65rem', background: '#FEF2F2', borderRadius: '8px' }}>
                  <div style={{ fontSize: '0.74rem', color: '#991B1B' }}>{t('accounting.banking.statements.rejected', 'Rejected')}</div>
                  <div style={{ fontSize: '1.15rem', fontWeight: 700, color: '#DC2626' }}>{preview.rejectedRows}</div>
                </div>
              </div>

              {canManage && preview.status === 'PREVIEWED' && preview.acceptedRows > 0 && (
                <div style={{ display: 'flex', flexWrap: 'wrap', justifyContent: 'space-between', alignItems: 'center', gap: '0.75rem', padding: '0.75rem', background: '#FFF7ED', border: '1px solid #FED7AA', borderRadius: '8px' }}>
                  <label style={{ display: 'flex', alignItems: 'center', gap: '0.45rem', fontSize: '0.84rem', cursor: 'pointer' }}>
                    <input type="checkbox" checked={confirmChecked} onChange={(e) => setConfirmChecked(e.target.checked)} />
                    {t('accounting.banking.statements.confirmCheck', 'I have reviewed the preview and confirm importing valid statement rows (no GL entries will be posted).')}
                  </label>
                  <button
                    type="button"
                    disabled={!confirmChecked || importing}
                    onClick={handleCommit}
                    style={{ padding: '0.5rem 1.1rem', borderRadius: '8px', border: 'none', background: '#FF6600', color: '#FFFFFF', fontWeight: 600, cursor: 'pointer' }}
                  >
                    {t('accounting.banking.statements.commitBtn', 'Commit Import')}
                  </button>
                </div>
              )}

              <div style={{ overflowX: 'auto' }}>
                <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.82rem' }}>
                  <thead>
                    <tr style={{ borderBottom: '2px solid #E5E7EB', textAlign: 'left' }}>
                      <th style={{ padding: '0.4rem' }}>#</th>
                      <th style={{ padding: '0.4rem' }}>{t('accounting.banking.statements.dateCol', 'Date')}</th>
                      <th style={{ padding: '0.4rem' }}>{t('accounting.banking.statements.descCol', 'Description')}</th>
                      <th style={{ padding: '0.4rem' }}>{t('accounting.banking.statements.refCol', 'Reference')}</th>
                      <th style={{ padding: '0.4rem' }}>{t('accounting.banking.statements.dirCol', 'Direction')}</th>
                      <th style={{ padding: '0.4rem', textAlign: 'right' }}>{t('accounting.banking.statements.amtCol', 'Amount')}</th>
                      <th style={{ padding: '0.4rem' }}>{t('accounting.banking.cols.status', 'Status')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {preview.rows.slice(0, 100).map((r) => (
                      <tr key={r.rowNumber} style={{ borderBottom: '1px solid #F3F4F6' }}>
                        <td style={{ padding: '0.4rem' }}>{r.rowNumber}</td>
                        <td style={{ padding: '0.4rem' }}>{r.transactionDate || '—'}</td>
                        <td style={{ padding: '0.4rem' }}>{r.description || '—'}</td>
                        <td style={{ padding: '0.4rem' }}>{r.referenceNumber || '—'}</td>
                        <td style={{ padding: '0.4rem' }}>{r.direction || '—'}</td>
                        <td style={{ padding: '0.4rem', textAlign: 'right' }}>{r.amount != null ? formatInr(r.amount, currencySymbol) : '—'}</td>
                        <td style={{ padding: '0.4rem' }}>
                          <span style={{
                            padding: '0.1rem 0.45rem',
                            borderRadius: '999px',
                            fontSize: '0.72rem',
                            fontWeight: 600,
                            background: r.rowStatus === 'VALID' ? '#ECFDF5' : r.rowStatus === 'DUPLICATE' ? '#FEF3C7' : '#FEE2E2',
                            color: r.rowStatus === 'VALID' ? '#065F46' : r.rowStatus === 'DUPLICATE' ? '#92400E' : '#B91C1C',
                          }}>
                            {r.rowStatus}
                          </span>
                          {r.message && <span style={{ marginLeft: '0.4rem', fontSize: '0.74rem', color: '#6B7280' }}>{r.message}</span>}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </div>
      )}

      {/* Import History */}
      {subTab === 'history' && (
        <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1rem', overflowX: 'auto' }}>
          {loadingList ? (
            <div style={{ color: '#6B7280', textAlign: 'center', padding: '1rem' }}>{t('accounting.banking.loading', 'Loading...')}</div>
          ) : !imports || imports.content.length === 0 ? (
            <div style={{ color: '#6B7280', textAlign: 'center', padding: '1rem' }}>{t('accounting.banking.statements.noHistory', 'No statement imports recorded yet.')}</div>
          ) : (
            <>
              <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.83rem' }}>
                <thead>
                  <tr style={{ borderBottom: '2px solid #E5E7EB', textAlign: 'left' }}>
                    <th style={{ padding: '0.45rem' }}>{t('accounting.banking.statements.fileCol', 'File')}</th>
                    <th style={{ padding: '0.45rem' }}>{t('accounting.banking.statements.rangeCol', 'Statement Range')}</th>
                    <th style={{ padding: '0.45rem', textAlign: 'right' }}>{t('accounting.banking.statements.accepted', 'Accepted')}</th>
                    <th style={{ padding: '0.45rem', textAlign: 'right' }}>{t('accounting.banking.statements.duplicates', 'Duplicates')}</th>
                    <th style={{ padding: '0.45rem', textAlign: 'right' }}>{t('accounting.banking.statements.rejected', 'Rejected')}</th>
                    <th style={{ padding: '0.45rem' }}>{t('accounting.banking.cols.status', 'Status')}</th>
                    <th style={{ padding: '0.45rem' }}>{t('accounting.banking.cols.actions', 'Actions')}</th>
                  </tr>
                </thead>
                <tbody>
                  {imports.content.map((imp) => (
                    <tr key={imp.importId} style={{ borderBottom: '1px solid #F3F4F6' }}>
                      <td style={{ padding: '0.45rem', fontWeight: 600 }}>{imp.originalFilename}</td>
                      <td style={{ padding: '0.45rem' }}>{imp.statementFromDate && imp.statementToDate ? `${imp.statementFromDate} → ${imp.statementToDate}` : '—'}</td>
                      <td style={{ padding: '0.45rem', textAlign: 'right', color: '#059669', fontWeight: 600 }}>{imp.acceptedRows}</td>
                      <td style={{ padding: '0.45rem', textAlign: 'right', color: '#D97706' }}>{imp.duplicateRows}</td>
                      <td style={{ padding: '0.45rem', textAlign: 'right', color: '#DC2626' }}>{imp.rejectedRows}</td>
                      <td style={{ padding: '0.45rem' }}>{imp.status}</td>
                      <td style={{ padding: '0.45rem' }}>
                        <button
                          type="button"
                          onClick={() => {
                            setTxBatchId(imp.importId || '');
                            setTxPage(0);
                            setSubTab('register');
                          }}
                          style={{ padding: '0.25rem 0.55rem', borderRadius: '6px', border: '1px solid #FF6600', color: '#FF6600', background: '#FFFFFF', cursor: 'pointer', fontSize: '0.75rem' }}
                        >
                          {t('accounting.banking.statements.viewBatchTx', 'View Transactions')}
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '0.75rem', fontSize: '0.8rem', color: '#6B7280' }}>
                <span>Page {imports.page + 1} / {Math.max(1, imports.totalPages)}</span>
                <div style={{ display: 'flex', gap: '0.4rem' }}>
                  <button type="button" disabled={imports.page <= 0} onClick={() => setImportPage((p) => Math.max(0, p - 1))}>Previous</button>
                  <button type="button" disabled={imports.last} onClick={() => setImportPage((p) => p + 1)}>Next</button>
                </div>
              </div>
            </>
          )}
        </div>
      )}

      {/* Transaction Register */}
      {subTab === 'register' && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.85rem' }}>
          <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '0.85rem', display: 'flex', flexWrap: 'wrap', gap: '0.65rem', alignItems: 'flex-end' }}>
            <input
              type="text"
              value={txSearch}
              placeholder={t('accounting.banking.statements.searchPlaceholder', 'Search description or ref #...')}
              onChange={(e) => { setTxSearch(e.target.value); setTxPage(0); }}
              style={{ flex: '1 1 190px', padding: '0.4rem 0.6rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
            />
            <select value={txDirection} onChange={(e) => { setTxDirection(e.target.value as BankTransactionDirection | ''); setTxPage(0); }} style={{ padding: '0.4rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}>
              <option value="">{t('accounting.banking.statements.allDirections', 'All Directions')}</option>
              <option value="CREDIT">CREDIT</option>
              <option value="DEBIT">DEBIT</option>
            </select>
            <select value={txStatus} onChange={(e) => { setTxStatus(e.target.value as BankTransactionStatus | ''); setTxPage(0); }} style={{ padding: '0.4rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}>
              <option value="">{t('accounting.banking.statements.allStatuses', 'All Statuses')}</option>
              <option value="UNMATCHED">UNMATCHED</option>
              <option value="PARTIAL">PARTIAL</option>
              <option value="MATCHED">MATCHED</option>
              <option value="IGNORED">IGNORED</option>
            </select>
            <input type="date" value={txFromDate} onChange={(e) => { setTxFromDate(e.target.value); setTxPage(0); }} style={{ padding: '0.4rem', borderRadius: '6px', border: '1px solid #D1D5DB' }} />
            <input type="date" value={txToDate} onChange={(e) => { setTxToDate(e.target.value); setTxPage(0); }} style={{ padding: '0.4rem', borderRadius: '6px', border: '1px solid #D1D5DB' }} />
            <button type="button" onClick={handleExportCsv} style={{ padding: '0.45rem 0.85rem', borderRadius: '6px', border: '1px solid #D1D5DB', background: '#FFF7ED', color: '#C2410C', fontWeight: 600, cursor: 'pointer' }}>
              {t('accounting.banking.statements.exportCsv', 'Export CSV')}
            </button>
          </div>

          <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1rem', overflowX: 'auto' }}>
            {loadingList ? (
              <div style={{ color: '#6B7280', textAlign: 'center', padding: '1rem' }}>{t('accounting.banking.loading', 'Loading...')}</div>
            ) : !transactions || transactions.content.length === 0 ? (
              <div style={{ color: '#6B7280', textAlign: 'center', padding: '1rem' }}>{t('accounting.banking.statements.noTx', 'No bank transactions match the selected filters.')}</div>
            ) : (
              <>
                <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.83rem' }}>
                  <thead>
                    <tr style={{ borderBottom: '2px solid #E5E7EB', textAlign: 'left' }}>
                      <th style={{ padding: '0.45rem' }}>{t('accounting.banking.statements.dateCol', 'Date')}</th>
                      <th style={{ padding: '0.45rem' }}>{t('accounting.banking.statements.descCol', 'Description')}</th>
                      <th style={{ padding: '0.45rem' }}>{t('accounting.banking.statements.refCol', 'Reference')}</th>
                      <th style={{ padding: '0.45rem' }}>{t('accounting.banking.statements.dirCol', 'Direction')}</th>
                      <th style={{ padding: '0.45rem', textAlign: 'right' }}>{t('accounting.banking.statements.amtCol', 'Amount')}</th>
                      <th style={{ padding: '0.45rem' }}>{t('accounting.banking.cols.status', 'Status')}</th>
                      <th style={{ padding: '0.45rem' }}>{t('accounting.banking.cols.actions', 'Details')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {transactions.content.map((tx) => (
                      <tr key={tx.id} style={{ borderBottom: '1px solid #F3F4F6' }}>
                        <td style={{ padding: '0.45rem' }}>{tx.transactionDate}</td>
                        <td style={{ padding: '0.45rem' }}>{tx.description}</td>
                        <td style={{ padding: '0.45rem' }}>{tx.referenceNumber || '—'}</td>
                        <td style={{ padding: '0.45rem', color: tx.direction === 'CREDIT' ? '#059669' : '#DC2626', fontWeight: 600 }}>{tx.direction}</td>
                        <td style={{ padding: '0.45rem', textAlign: 'right', fontWeight: 600 }}>{formatInr(tx.amount, currencySymbol)}</td>
                        <td style={{ padding: '0.45rem' }}>{tx.status}</td>
                        <td style={{ padding: '0.45rem' }}>
                          <button type="button" onClick={() => setDetailTx(tx)} style={{ padding: '0.2rem 0.5rem', borderRadius: '6px', border: '1px solid #D1D5DB', cursor: 'pointer', fontSize: '0.75rem' }}>
                            {t('accounting.banking.statements.detailsBtn', 'View')}
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '0.75rem', fontSize: '0.8rem', color: '#6B7280' }}>
                  <span>Page {transactions.page + 1} / {Math.max(1, transactions.totalPages)}</span>
                  <div style={{ display: 'flex', gap: '0.4rem' }}>
                    <button type="button" disabled={transactions.page <= 0} onClick={() => setTxPage((p) => Math.max(0, p - 1))}>Previous</button>
                    <button type="button" disabled={transactions.last} onClick={() => setTxPage((p) => p + 1)}>Next</button>
                  </div>
                </div>
              </>
            )}
          </div>
        </div>
      )}

      {detailTx && (
        <div role="dialog" aria-modal="true" style={{ position: 'fixed', inset: 0, background: 'rgba(17, 24, 39, 0.45)', display: 'flex', alignItems: 'center', justifyContent: 'center', padding: '1rem', zIndex: 60 }}>
          <div style={{ background: '#FFFFFF', borderRadius: '12px', maxWidth: '500px', width: '100%', padding: '1.25rem', display: 'flex', flexDirection: 'column', gap: '0.6rem', fontSize: '0.85rem' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <h3 style={{ margin: 0 }}>{t('accounting.banking.statements.detailTitle', 'Bank Transaction Details')}</h3>
              <button type="button" onClick={() => setDetailTx(null)}>Close</button>
            </div>
            <div><strong>Bank:</strong> {detailTx.bankName} ({detailTx.accountNumberMasked})</div>
            <div><strong>Date:</strong> {detailTx.transactionDate} {detailTx.valueDate ? `(Value: ${detailTx.valueDate})` : ''}</div>
            <div><strong>Direction / Amount:</strong> {detailTx.direction} • {formatInr(detailTx.amount, currencySymbol)}</div>
            <div><strong>Reference:</strong> {detailTx.referenceNumber || '—'}</div>
            <div><strong>Description:</strong> {detailTx.description}</div>
            <div><strong>Running Balance:</strong> {detailTx.runningBalance != null ? formatInr(detailTx.runningBalance, currencySymbol) : '—'}</div>
            <div><strong>Status:</strong> {detailTx.status}</div>
          </div>
        </div>
      )}
    </div>
  );
};
