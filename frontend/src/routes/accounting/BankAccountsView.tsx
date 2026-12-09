import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useApi } from '../../hooks/useApi';
import { ChartOfAccount } from '../../types/accounting';
import { BankAccountResponse, BankAccountType } from '../../types/banking';
import { BankStatementsView } from './BankStatementsView';
import { BankMatchingView } from './BankMatchingView';
import { BankReconciliationView } from './BankReconciliationView';
import { BankAdjustmentsView } from './BankAdjustmentsView';
import { BankingReportsView } from './BankingReportsView';

interface BankAccountsViewProps {
  organizationId: string;
  currencySymbol: string;
  canManage: boolean;
  accounts: ChartOfAccount[];
}

const formatInr = (val: number | undefined | null, symbol = '₹') => {
  const num = typeof val === 'number' && !Number.isNaN(val) ? val : 0;
  return `${symbol}${num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
};

export const BankAccountsView: React.FC<BankAccountsViewProps> = ({
  organizationId,
  currencySymbol,
  canManage,
  accounts,
}) => {
  const { t } = useTranslation();
  const { request } = useApi();

  const [bankAccounts, setBankAccounts] = useState<BankAccountResponse[]>([]);
  const [bankingSubTab, setBankingSubTab] = useState<'accounts' | 'statements' | 'matching' | 'reconciliation' | 'adjustments' | 'reports'>('accounts');
  const [activeOnly, setActiveOnly] = useState<boolean>(false);
  const [loading, setLoading] = useState<boolean>(false);
  const [saving, setSaving] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const [modalOpen, setModalOpen] = useState<boolean>(false);
  const [editingId, setEditingId] = useState<string | null>(null);

  const [ledgerAccountId, setLedgerAccountId] = useState<string>('');
  const [accountHolderName, setAccountHolderName] = useState<string>('');
  const [bankName, setBankName] = useState<string>('');
  const [branchName, setBranchName] = useState<string>('');
  const [accountNumber, setAccountNumber] = useState<string>('');
  const [ifscCode, setIfscCode] = useState<string>('');
  const [accountType, setAccountType] = useState<BankAccountType>('CURRENT');
  const [openingBalance, setOpeningBalance] = useState<string>('0');
  const [openingBalanceDate, setOpeningBalanceDate] = useState<string>('');
  const [isDefault, setIsDefault] = useState<boolean>(false);

  const bankLedgers = accounts.filter(
    (a) =>
      a.isActive &&
      a.accountType === 'ASSET' &&
      (a.accountSubtype || '').toUpperCase().includes('BANK')
  );

  const loadBankAccounts = useCallback(async () => {
    if (!organizationId) return;
    setLoading(true);
    setError(null);
    try {
      const res = await request(
        'GET',
        `/api/accounting/banking/accounts?organizationId=${organizationId}&activeOnly=${activeOnly}`
      );
      setBankAccounts(res || []);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.loadError', 'Failed to load bank accounts.'));
    } finally {
      setLoading(false);
    }
  }, [organizationId, activeOnly, request, t]);

  useEffect(() => {
    loadBankAccounts();
  }, [loadBankAccounts]);

  const openCreateModal = () => {
    setEditingId(null);
    setLedgerAccountId(bankLedgers[0]?.id || '');
    setAccountHolderName('');
    setBankName('');
    setBranchName('');
    setAccountNumber('');
    setIfscCode('');
    setAccountType('CURRENT');
    setOpeningBalance('0');
    setOpeningBalanceDate('');
    setIsDefault(bankAccounts.length === 0);
    setError(null);
    setModalOpen(true);
  };

  const openEditModal = (b: BankAccountResponse) => {
    setEditingId(b.id);
    setLedgerAccountId(b.ledgerAccountId);
    setAccountHolderName(b.accountHolderName);
    setBankName(b.bankName);
    setBranchName(b.branchName || '');
    setAccountNumber('');
    setIfscCode(b.ifscCode || '');
    setAccountType(b.accountType);
    setOpeningBalance(String(b.openingBalance ?? 0));
    setOpeningBalanceDate(b.openingBalanceDate || '');
    setIsDefault(b.isDefault);
    setError(null);
    setModalOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!canManage) return;
    if (!ledgerAccountId) {
      setError(t('accounting.banking.ledgerRequired', 'Select a BANK-subtype Chart of Accounts ledger.'));
      return;
    }
    if (!editingId && accountNumber.trim().length < 4) {
      setError(t('accounting.banking.accNumRequired', 'Account number must be at least 4 characters.'));
      return;
    }

    setSaving(true);
    setError(null);
    setSuccessMsg(null);
    try {
      const payload: Record<string, unknown> = {
        ledgerAccountId,
        accountHolderName: accountHolderName.trim(),
        bankName: bankName.trim(),
        branchName: branchName.trim() || null,
        ifscCode: ifscCode.trim() ? ifscCode.trim().toUpperCase() : null,
        accountType,
        currency: 'INR',
        openingBalance: Number(openingBalance) || 0,
        openingBalanceDate: openingBalanceDate || null,
        isDefault,
      };
      if (accountNumber.trim()) {
        payload.accountNumber = accountNumber.trim();
      }
      if (editingId) {
        await request('PUT', `/api/accounting/banking/accounts/${editingId}?organizationId=${organizationId}`, payload);
        setSuccessMsg(t('accounting.banking.updatedSuccess', 'Bank account updated.'));
      } else {
        await request('POST', `/api/accounting/banking/accounts?organizationId=${organizationId}`, payload);
        setSuccessMsg(t('accounting.banking.createdSuccess', 'Bank account created.'));
      }
      setModalOpen(false);
      await loadBankAccounts();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.saveError', 'Failed to save bank account.'));
    } finally {
      setSaving(false);
    }
  };

  const handleSetDefault = async (id: string) => {
    if (!canManage) return;
    setError(null);
    try {
      await request('POST', `/api/accounting/banking/accounts/${id}/default?organizationId=${organizationId}`);
      await loadBankAccounts();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.saveError', 'Failed to set default bank account.'));
    }
  };

  const handleToggleStatus = async (b: BankAccountResponse) => {
    if (!canManage) return;
    setError(null);
    try {
      await request(
        'POST',
        `/api/accounting/banking/accounts/${b.id}/status?organizationId=${organizationId}&active=${!b.isActive}`
      );
      await loadBankAccounts();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.banking.saveError', 'Failed to update status.'));
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '1.25rem' }}>
      <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', borderBottom: '1px solid #E5E7EB', paddingBottom: '0.6rem' }}>
        <button
          type="button"
          onClick={() => setBankingSubTab('accounts')}
          style={{
            padding: '0.45rem 0.9rem',
            borderRadius: '8px',
            border: '1px solid #FF6600',
            background: bankingSubTab === 'accounts' ? '#FF6600' : '#FFFFFF',
            color: bankingSubTab === 'accounts' ? '#FFFFFF' : '#FF6600',
            fontWeight: 600,
            cursor: 'pointer',
          }}
        >
          {t('accounting.banking.title', 'Bank Accounts')}
        </button>
        <button
          type="button"
          onClick={() => setBankingSubTab('statements')}
          style={{
            padding: '0.45rem 0.9rem',
            borderRadius: '8px',
            border: '1px solid #FF6600',
            background: bankingSubTab === 'statements' ? '#FF6600' : '#FFFFFF',
            color: bankingSubTab === 'statements' ? '#FFFFFF' : '#FF6600',
            fontWeight: 600,
            cursor: 'pointer',
          }}
        >
          {t('accounting.banking.statements.navTitle', 'Bank Statements & Register')}
        </button>
        <button
          type="button"
          onClick={() => setBankingSubTab('matching')}
          style={{
            padding: '0.45rem 0.9rem',
            borderRadius: '8px',
            border: '1px solid #FF6600',
            background: bankingSubTab === 'matching' ? '#FF6600' : '#FFFFFF',
            color: bankingSubTab === 'matching' ? '#FFFFFF' : '#FF6600',
            fontWeight: 600,
            cursor: 'pointer',
          }}
        >
          {t('accounting.banking.matching.navTitle', 'Transaction Matching')}
        </button>
        <button
          type="button"
          onClick={() => setBankingSubTab('reconciliation')}
          style={{
            padding: '0.45rem 0.9rem',
            borderRadius: '8px',
            border: '1px solid #FF6600',
            background: bankingSubTab === 'reconciliation' ? '#FF6600' : '#FFFFFF',
            color: bankingSubTab === 'reconciliation' ? '#FFFFFF' : '#FF6600',
            fontWeight: 600,
            cursor: 'pointer',
          }}
        >
          {t('accounting.banking.brs.navTitle', 'Reconciliation (BRS)')}
        </button>
        <button
          type="button"
          onClick={() => setBankingSubTab('adjustments')}
          style={{
            padding: '0.45rem 0.9rem',
            borderRadius: '8px',
            border: '1px solid #FF6600',
            background: bankingSubTab === 'adjustments' ? '#FF6600' : '#FFFFFF',
            color: bankingSubTab === 'adjustments' ? '#FFFFFF' : '#FF6600',
            fontWeight: 600,
            cursor: 'pointer',
          }}
        >
          {t('accounting.banking.adjustments.navTitle', 'Bank Adjustments')}
        </button>
        <button
          type="button"
          onClick={() => setBankingSubTab('reports')}
          style={{
            padding: '0.45rem 0.9rem',
            borderRadius: '8px',
            border: '1px solid #FF6600',
            background: bankingSubTab === 'reports' ? '#FF6600' : '#FFFFFF',
            color: bankingSubTab === 'reports' ? '#FFFFFF' : '#FF6600',
            fontWeight: 600,
            cursor: 'pointer',
          }}
        >
          {t('accounting.banking.reports.navTitle', 'Banking Reports')}
        </button>
      </div>

      {bankingSubTab === 'statements' ? (
        <BankStatementsView
          organizationId={organizationId}
          currencySymbol={currencySymbol}
          canManage={canManage}
          bankAccounts={bankAccounts}
        />
      ) : bankingSubTab === 'matching' ? (
        <BankMatchingView
          organizationId={organizationId}
          currencySymbol={currencySymbol}
          canManage={canManage}
          bankAccounts={bankAccounts}
        />
      ) : bankingSubTab === 'reconciliation' ? (
        <BankReconciliationView
          organizationId={organizationId}
          currencySymbol={currencySymbol}
          canManage={canManage}
          bankAccounts={bankAccounts}
        />
      ) : bankingSubTab === 'adjustments' ? (
        <BankAdjustmentsView
          organizationId={organizationId}
          currencySymbol={currencySymbol}
          canManage={canManage}
          bankAccounts={bankAccounts}
          accounts={accounts}
        />
      ) : bankingSubTab === 'reports' ? (
        <BankingReportsView
          organizationId={organizationId}
          currencySymbol={currencySymbol}
          bankAccounts={bankAccounts}
        />
      ) : (
        <>
      <div style={{ display: 'flex', flexWrap: 'wrap', justifyContent: 'space-between', alignItems: 'center', gap: '1rem' }}>
        <div>
          <h2 style={{ margin: 0, fontSize: '1.35rem', color: '#111827' }}>
            {t('accounting.banking.title', 'Bank Accounts')}
          </h2>
          <p style={{ margin: '0.25rem 0 0', fontSize: '0.875rem', color: '#6B7280' }}>
            {t('accounting.banking.subtitle', 'Manage organization bank accounts linked to BANK-subtype Chart of Accounts ledgers.')}
          </p>
        </div>
        <div style={{ display: 'flex', gap: '0.75rem', alignItems: 'center' }}>
          <label style={{ display: 'flex', alignItems: 'center', gap: '0.4rem', fontSize: '0.85rem', cursor: 'pointer' }}>
            <input type="checkbox" checked={activeOnly} onChange={(e) => setActiveOnly(e.target.checked)} />
            {t('accounting.banking.activeOnly', 'Active Only')}
          </label>
          {canManage && (
            <button
              type="button"
              onClick={openCreateModal}
              style={{
                padding: '0.5rem 1rem',
                borderRadius: '8px',
                border: 'none',
                background: '#FF6600',
                color: '#FFFFFF',
                fontWeight: 600,
                cursor: 'pointer',
              }}
            >
              + {t('accounting.banking.addBtn', 'Add Bank Account')}
            </button>
          )}
        </div>
      </div>

      {!canManage && (
        <div style={{ padding: '0.7rem 1rem', borderRadius: '8px', background: '#FFFBEB', border: '1px solid #FDE68A', color: '#92400E', fontSize: '0.85rem' }}>
          {t('accounting.banking.readOnlyNotice', 'Read-only mode: Only OWNER or ADMIN users can create or modify bank accounts.')}
        </div>
      )}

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

      {loading ? (
        <div style={{ padding: '1rem', textAlign: 'center', color: '#6B7280' }}>
          {t('accounting.banking.loading', 'Loading bank accounts...')}
        </div>
      ) : bankAccounts.length === 0 ? (
        <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1.5rem', textAlign: 'center', color: '#6B7280' }}>
          {t('accounting.banking.empty', 'No bank accounts configured yet.')}
        </div>
      ) : (
        <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1rem', overflowX: 'auto' }}>
          <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.85rem' }}>
            <thead>
              <tr style={{ borderBottom: '2px solid #E5E7EB', textAlign: 'left', color: '#374151' }}>
                <th style={{ padding: '0.5rem' }}>{t('accounting.banking.cols.bank', 'Bank & Account')}</th>
                <th style={{ padding: '0.5rem' }}>{t('accounting.banking.cols.ledger', 'Linked Ledger')}</th>
                <th style={{ padding: '0.5rem' }}>{t('accounting.banking.cols.ifsc', 'IFSC / Type')}</th>
                <th style={{ padding: '0.5rem', textAlign: 'right' }}>{t('accounting.banking.cols.bookBalance', 'Book Balance')}</th>
                <th style={{ padding: '0.5rem' }}>{t('accounting.banking.cols.status', 'Status')}</th>
                {canManage && <th style={{ padding: '0.5rem' }}>{t('accounting.banking.cols.actions', 'Actions')}</th>}
              </tr>
            </thead>
            <tbody>
              {bankAccounts.map((b) => (
                <tr key={b.id} style={{ borderBottom: '1px solid #F3F4F6', opacity: b.isActive ? 1 : 0.65 }}>
                  <td style={{ padding: '0.5rem' }}>
                    <div style={{ fontWeight: 600, color: '#111827' }}>
                      {b.bankName}
                      {b.isDefault && (
                        <span style={{ marginLeft: '0.4rem', padding: '0.1rem 0.45rem', borderRadius: '999px', background: '#FFF7ED', color: '#C2410C', fontSize: '0.72rem', fontWeight: 600 }}>
                          {t('accounting.banking.defaultBadge', 'Default')}
                        </span>
                      )}
                    </div>
                    <div style={{ fontSize: '0.76rem', color: '#6B7280' }}>
                      {b.accountNumberMasked} • {b.accountHolderName}
                    </div>
                  </td>
                  <td style={{ padding: '0.5rem' }}>
                    {b.ledgerAccountCode ? `${b.ledgerAccountCode} - ${b.ledgerAccountName}` : b.ledgerAccountId}
                  </td>
                  <td style={{ padding: '0.5rem' }}>
                    <div>{b.ifscCode || '—'}</div>
                    <div style={{ fontSize: '0.74rem', color: '#6B7280' }}>{b.accountType} ({b.currency})</div>
                  </td>
                  <td style={{ padding: '0.5rem', textAlign: 'right', fontWeight: 600 }}>
                    {formatInr(b.bookBalance, currencySymbol)}
                  </td>
                  <td style={{ padding: '0.5rem' }}>
                    <span style={{
                      padding: '0.12rem 0.45rem',
                      borderRadius: '999px',
                      fontSize: '0.73rem',
                      fontWeight: 600,
                      background: b.isActive ? '#ECFDF5' : '#F3F4F6',
                      color: b.isActive ? '#065F46' : '#4B5563',
                    }}>
                      {b.isActive ? t('accounting.banking.active', 'Active') : t('accounting.banking.inactive', 'Inactive')}
                    </span>
                  </td>
                  {canManage && (
                    <td style={{ padding: '0.5rem', display: 'flex', gap: '0.4rem', flexWrap: 'wrap' }}>
                      <button
                        type="button"
                        onClick={() => openEditModal(b)}
                        style={{ padding: '0.25rem 0.55rem', borderRadius: '6px', border: '1px solid #D1D5DB', cursor: 'pointer', fontSize: '0.76rem' }}
                      >
                        {t('accounting.banking.editBtn', 'Edit')}
                      </button>
                      {b.isActive && !b.isDefault && (
                        <button
                          type="button"
                          onClick={() => handleSetDefault(b.id)}
                          style={{ padding: '0.25rem 0.55rem', borderRadius: '6px', border: '1px solid #FF6600', color: '#FF6600', background: '#FFFFFF', cursor: 'pointer', fontSize: '0.76rem' }}
                        >
                          {t('accounting.banking.setDefaultBtn', 'Set Default')}
                        </button>
                      )}
                      <button
                        type="button"
                        onClick={() => handleToggleStatus(b)}
                        style={{ padding: '0.25rem 0.55rem', borderRadius: '6px', border: '1px solid #D1D5DB', cursor: 'pointer', fontSize: '0.76rem' }}
                      >
                        {b.isActive ? t('accounting.banking.deactivateBtn', 'Deactivate') : t('accounting.banking.activateBtn', 'Activate')}
                      </button>
                    </td>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {modalOpen && (
        <div
          role="dialog"
          aria-modal="true"
          style={{ position: 'fixed', inset: 0, background: 'rgba(17, 24, 39, 0.45)', display: 'flex', alignItems: 'center', justifyContent: 'center', padding: '1rem', zIndex: 60 }}
        >
          <form
            onSubmit={handleSave}
            style={{ background: '#FFFFFF', borderRadius: '12px', maxWidth: '540px', width: '100%', padding: '1.25rem', display: 'flex', flexDirection: 'column', gap: '0.8rem', maxHeight: '90vh', overflowY: 'auto' }}
          >
            <h3 style={{ margin: 0 }}>
              {editingId ? t('accounting.banking.editTitle', 'Edit Bank Account') : t('accounting.banking.createTitle', 'Add Bank Account')}
            </h3>

            <div>
              <label htmlFor="bank-ledger-select" style={{ fontSize: '0.78rem', fontWeight: 600 }}>
                {t('accounting.banking.form.ledger', 'Linked BANK Ledger')} *
              </label>
              <select
                id="bank-ledger-select"
                required
                value={ledgerAccountId}
                onChange={(e) => setLedgerAccountId(e.target.value)}
                style={{ width: '100%', padding: '0.45rem', borderRadius: '6px', border: '1px solid #D1D5DB', marginTop: '0.2rem' }}
              >
                {bankLedgers.length === 0 && (
                  <option value="">{t('accounting.banking.form.noBankLedgers', 'No active BANK-subtype ledger found')}</option>
                )}
                {bankLedgers.map((a) => (
                  <option key={a.id} value={a.id}>
                    {a.accountCode} - {a.accountName}
                  </option>
                ))}
              </select>
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '0.7rem' }}>
              <div>
                <label htmlFor="bank-name-input" style={{ fontSize: '0.78rem', fontWeight: 600 }}>
                  {t('accounting.banking.form.bankName', 'Bank Name')} *
                </label>
                <input
                  id="bank-name-input"
                  required
                  value={bankName}
                  onChange={(e) => setBankName(e.target.value)}
                  placeholder="HDFC Bank"
                  style={{ width: '100%', padding: '0.45rem', borderRadius: '6px', border: '1px solid #D1D5DB', marginTop: '0.2rem' }}
                />
              </div>
              <div>
                <label htmlFor="bank-holder-input" style={{ fontSize: '0.78rem', fontWeight: 600 }}>
                  {t('accounting.banking.form.holderName', 'Account Holder Name')} *
                </label>
                <input
                  id="bank-holder-input"
                  required
                  value={accountHolderName}
                  onChange={(e) => setAccountHolderName(e.target.value)}
                  style={{ width: '100%', padding: '0.45rem', borderRadius: '6px', border: '1px solid #D1D5DB', marginTop: '0.2rem' }}
                />
              </div>
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '0.7rem' }}>
              <div>
                <label htmlFor="bank-accnum-input" style={{ fontSize: '0.78rem', fontWeight: 600 }}>
                  {editingId ? t('accounting.banking.form.accNumEdit', 'New Account # (optional)') : `${t('accounting.banking.form.accNum', 'Account Number')} *`}
                </label>
                <input
                  id="bank-accnum-input"
                  required={!editingId}
                  value={accountNumber}
                  onChange={(e) => setAccountNumber(e.target.value)}
                  placeholder={editingId ? 'Leave blank to keep existing' : '50200012345678'}
                  style={{ width: '100%', padding: '0.45rem', borderRadius: '6px', border: '1px solid #D1D5DB', marginTop: '0.2rem' }}
                />
              </div>
              <div>
                <label htmlFor="bank-ifsc-input" style={{ fontSize: '0.78rem', fontWeight: 600 }}>
                  {t('accounting.banking.form.ifsc', 'IFSC Code')}
                </label>
                <input
                  id="bank-ifsc-input"
                  value={ifscCode}
                  onChange={(e) => setIfscCode(e.target.value)}
                  placeholder="HDFC0001234"
                  maxLength={11}
                  style={{ width: '100%', padding: '0.45rem', borderRadius: '6px', border: '1px solid #D1D5DB', marginTop: '0.2rem' }}
                />
              </div>
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr', gap: '0.7rem' }}>
              <div>
                <label htmlFor="bank-type-select" style={{ fontSize: '0.78rem', fontWeight: 600 }}>
                  {t('accounting.banking.form.type', 'Account Type')}
                </label>
                <select
                  id="bank-type-select"
                  value={accountType}
                  onChange={(e) => setAccountType(e.target.value as BankAccountType)}
                  style={{ width: '100%', padding: '0.45rem', borderRadius: '6px', border: '1px solid #D1D5DB', marginTop: '0.2rem' }}
                >
                  <option value="CURRENT">CURRENT</option>
                  <option value="SAVINGS">SAVINGS</option>
                  <option value="OVERDRAFT">OVERDRAFT</option>
                  <option value="CC">CC</option>
                </select>
              </div>
              <div>
                <label htmlFor="bank-open-bal" style={{ fontSize: '0.78rem', fontWeight: 600 }}>
                  {t('accounting.banking.form.openingBalance', 'Opening Balance')}
                </label>
                <input
                  id="bank-open-bal"
                  type="number"
                  step="0.01"
                  value={openingBalance}
                  onChange={(e) => setOpeningBalance(e.target.value)}
                  style={{ width: '100%', padding: '0.45rem', borderRadius: '6px', border: '1px solid #D1D5DB', marginTop: '0.2rem' }}
                />
              </div>
              <div>
                <label htmlFor="bank-branch-input" style={{ fontSize: '0.78rem', fontWeight: 600 }}>
                  {t('accounting.banking.form.branch', 'Branch')}
                </label>
                <input
                  id="bank-branch-input"
                  value={branchName}
                  onChange={(e) => setBranchName(e.target.value)}
                  style={{ width: '100%', padding: '0.45rem', borderRadius: '6px', border: '1px solid #D1D5DB', marginTop: '0.2rem' }}
                />
              </div>
            </div>

            <label style={{ display: 'flex', alignItems: 'center', gap: '0.45rem', fontSize: '0.84rem', cursor: 'pointer' }}>
              <input type="checkbox" checked={isDefault} onChange={(e) => setIsDefault(e.target.checked)} />
              {t('accounting.banking.form.isDefault', 'Set as default bank account')}
            </label>

            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem', marginTop: '0.4rem' }}>
              <button type="button" onClick={() => setModalOpen(false)} style={{ padding: '0.45rem 0.9rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}>
                {t('accounting.banking.form.cancel', 'Cancel')}
              </button>
              <button type="submit" disabled={saving} style={{ padding: '0.45rem 1rem', borderRadius: '6px', border: 'none', background: '#FF6600', color: '#FFFFFF', fontWeight: 600, cursor: 'pointer' }}>
                {t('accounting.banking.form.save', 'Save Bank Account')}
              </button>
            </div>
          </form>
        </div>
      )}
        </>
      )}
    </div>
  );
};
