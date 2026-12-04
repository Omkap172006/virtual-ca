import React, { useState, useEffect, useCallback } from 'react';
import { useTranslation } from 'react-i18next';
import { ChartOfAccount, GeneralLedgerResponse } from '../../types/accounting';
import { ExportButtons, ExportFormat } from '../../components/ExportButtons';

interface GeneralLedgerViewProps {
  accounts: ChartOfAccount[];
  currencySymbol: string;
  initialAccountId?: string;
  onFetchLedger: (accountId: string, startDate?: string, endDate?: string, search?: string) => Promise<GeneralLedgerResponse>;
  onExport?: (dataset: string, format: ExportFormat, params?: Record<string, string | boolean | undefined>) => Promise<void>;
}

export const GeneralLedgerView: React.FC<GeneralLedgerViewProps> = ({
  accounts,
  currencySymbol,
  initialAccountId,
  onFetchLedger,
  onExport,
}) => {
  const { t } = useTranslation();
  const [selectedAccountId, setSelectedAccountId] = useState<string>(initialAccountId || accounts[0]?.id || '');
  const [startDate, setStartDate] = useState<string>('');
  const [endDate, setEndDate] = useState<string>('');
  const [searchQuery, setSearchQuery] = useState<string>('');
  const [ledgerData, setLedgerData] = useState<GeneralLedgerResponse | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (initialAccountId && initialAccountId !== selectedAccountId) {
      setSelectedAccountId(initialAccountId);
    } else if (!selectedAccountId && accounts.length > 0) {
      setSelectedAccountId(accounts[0].id);
    }
  }, [accounts, initialAccountId, selectedAccountId]);

  const loadLedger = useCallback(async () => {
    if (!selectedAccountId) return;
    setLoading(true);
    try {
      const data = await onFetchLedger(
        selectedAccountId,
        startDate || undefined,
        endDate || undefined,
        searchQuery.trim() || undefined
      );
      setLedgerData(data);
    } catch (err) {
      console.error('Failed to fetch ledger:', err);
    } finally {
      setLoading(false);
    }
  }, [selectedAccountId, startDate, endDate, searchQuery, onFetchLedger]);

  useEffect(() => {
    if (selectedAccountId) {
      loadLedger();
    }
  }, [selectedAccountId, loadLedger]);

  const formatCurrency = (val: number | undefined | null) => {
    const num = val || 0;
    return `${currencySymbol} ${num.toLocaleString('en-IN', {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })}`;
  };

  return (
    <div className="general-ledger-view">
      <div className="view-header">
        <div>
          <h2>{t('accounting.ledger.title', 'General Ledger')}</h2>
          <p className="subtitle">
            {t(
              'accounting.ledger.subtitle',
              'Detailed historical transaction ledger and running balances for every account.'
            )}
          </p>
        </div>
        {onExport && (
          <ExportButtons
            disabled={!selectedAccountId}
            onExport={(fmt) =>
              onExport(`general-ledger/${selectedAccountId}`, fmt, {
                startDate: startDate || undefined,
                endDate: endDate || undefined,
              })
            }
          />
        )}
      </div>

      {/* Filter Header */}
      <div className="filter-bar ledger-filters">
        <div className="filter-item">
          <label>{t('accounting.ledger.selectAccount', 'Select Account')}:</label>
          <select
            className="form-control"
            value={selectedAccountId}
            onChange={(e) => setSelectedAccountId(e.target.value)}
          >
            {accounts.map((a) => (
              <option key={a.id} value={a.id}>
                {a.accountCode} - {a.accountName} ({a.accountType})
              </option>
            ))}
          </select>
        </div>

        <div className="filter-item">
          <label>{t('from', 'From')}:</label>
          <input
            type="date"
            className="form-control"
            value={startDate}
            onChange={(e) => setStartDate(e.target.value)}
          />
        </div>

        <div className="filter-item">
          <label>{t('to', 'To')}:</label>
          <input
            type="date"
            className="form-control"
            value={endDate}
            onChange={(e) => setEndDate(e.target.value)}
          />
        </div>

        <div className="filter-item flex-1">
          <label>{t('search', 'Search')}:</label>
          <input
            type="text"
            className="form-control"
            placeholder="Search entry #, voucher #, description..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            onKeyDown={(e) => { if (e.key === 'Enter') loadLedger(); }}
          />
        </div>

        <button className="btn btn-outline filter-apply-btn" onClick={loadLedger} disabled={loading}>
          {loading ? t('loading', 'Loading…') : t('apply', 'Apply Filter')}
        </button>
      </div>

      {/* Account Summary Banner */}
      {ledgerData && (
        <div className="ledger-summary-banner">
          <div className="account-info">
            <span className="account-badge">{ledgerData.accountCode}</span>
            <div>
              <h3>{ledgerData.accountName}</h3>
              <span className="text-muted">
                {ledgerData.accountType} • Normal Balance: {ledgerData.normalBalance}
              </span>
            </div>
          </div>
          <div className="balances-row">
            <div className="bal-card">
              <span className="label">{t('accounting.ledger.openingBalance', 'Opening Balance')}</span>
              <span className="val font-mono">{formatCurrency(ledgerData.openingBalance)}</span>
            </div>
            <div className="bal-card">
              <span className="label">{t('accounting.table.debit', 'Total Debits')}</span>
              <span className="val font-mono text-primary">{formatCurrency(ledgerData.totalDebit)}</span>
            </div>
            <div className="bal-card">
              <span className="label">{t('accounting.table.credit', 'Total Credits')}</span>
              <span className="val font-mono text-primary">{formatCurrency(ledgerData.totalCredit)}</span>
            </div>
            <div className="bal-card highlight-card">
              <span className="label">{t('accounting.ledger.closingBalance', 'Closing Balance')}</span>
              <span className="val font-mono font-bold">{formatCurrency(ledgerData.closingBalance)}</span>
            </div>
          </div>
        </div>
      )}

      {/* Ledger Lines Table */}
      {loading ? (
        <div className="loading-spinner">{t('loading', 'Loading ledger data…')}</div>
      ) : ledgerData ? (
        <div className="table-responsive">
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('accounting.table.date', 'Date')}</th>
                <th>{t('accounting.table.entryNo', 'Entry #')}</th>
                <th>{t('accounting.ledger.voucherNo', 'Voucher #')}</th>
                <th>{t('accounting.table.ref', 'Ref #')}</th>
                <th>{t('accounting.table.description', 'Description')}</th>
                <th className="text-right">{t('accounting.table.debit', 'Debit')}</th>
                <th className="text-right">{t('accounting.table.credit', 'Credit')}</th>
                <th className="text-right">{t('accounting.ledger.runningBalance', 'Running Balance')}</th>
              </tr>
            </thead>
            <tbody>
              {/* Opening Balance Row */}
              <tr className="row-opening">
                <td>—</td>
                <td colSpan={4}>
                  <em>{t('accounting.ledger.openingBalance', 'Opening Balance')}</em>
                </td>
                <td className="text-right font-mono">—</td>
                <td className="text-right font-mono">—</td>
                <td className="text-right font-mono font-bold">
                  {formatCurrency(ledgerData.openingBalance)}
                </td>
              </tr>

              {ledgerData.entries.length > 0 ? (
                ledgerData.entries.map((entry, idx) => (
                  <tr key={idx}>
                    <td>{entry.entryDate}</td>
                    <td className="font-mono font-bold">{entry.entryNumber}</td>
                    <td>
                      {entry.voucherNumber ? (
                        <span className={`badge ${entry.voucherType ? `badge-voucher-${entry.voucherType.toLowerCase()}` : 'badge-outline'}`}>
                          {entry.voucherNumber}
                        </span>
                      ) : (
                        <span className="text-muted">—</span>
                      )}
                    </td>
                    <td>{entry.referenceNumber || '—'}</td>
                    <td>{entry.description || '—'}</td>
                    <td className="text-right font-mono">
                      {entry.debit > 0 ? formatCurrency(entry.debit) : '—'}
                    </td>
                    <td className="text-right font-mono">
                      {entry.credit > 0 ? formatCurrency(entry.credit) : '—'}
                    </td>
                    <td className="text-right font-mono font-bold">
                      {formatCurrency(entry.runningBalance)}
                    </td>
                  </tr>
                ))
              ) : (
                <tr>
                  <td colSpan={8} className="text-center py-4 text-muted">
                    {t('accounting.ledger.noEntries', 'No transactions recorded in this date range.')}
                  </td>
                </tr>
              )}
            </tbody>
            <tfoot>
              <tr className="font-bold">
                <td colSpan={5} className="text-right">
                  {t('total', 'Period Totals')}:
                </td>
                <td className="text-right font-mono">{formatCurrency(ledgerData.totalDebit)}</td>
                <td className="text-right font-mono">{formatCurrency(ledgerData.totalCredit)}</td>
                <td className="text-right font-mono">{formatCurrency(ledgerData.closingBalance)}</td>
              </tr>
            </tfoot>
          </table>
        </div>
      ) : (
        <div className="empty-state">
          <p>{t('accounting.ledger.promptSelect', 'Select an account to view its ledger.')}</p>
        </div>
      )}
    </div>
  );
};

