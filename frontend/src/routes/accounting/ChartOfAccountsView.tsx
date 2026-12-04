import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { ChartOfAccount, AccountType, NormalBalance } from '../../types/accounting';
import { ExportButtons, ExportFormat } from '../../components/ExportButtons';

interface ChartOfAccountsViewProps {
  accounts: ChartOfAccount[];
  loading: boolean;
  currencySymbol: string;
  onCreateAccount: (req: Record<string, unknown>) => Promise<void>;
  onUpdateAccount: (id: string, req: Record<string, unknown>) => Promise<void>;
  onDeactivateAccount: (id: string) => Promise<void>;
  onDeleteAccount: (id: string) => Promise<void>;
  onExport?: (dataset: string, format: ExportFormat) => Promise<void>;
}

export const ChartOfAccountsView: React.FC<ChartOfAccountsViewProps> = ({
  accounts,
  loading,
  currencySymbol,
  onCreateAccount,
  onUpdateAccount,
  onDeactivateAccount,
  onDeleteAccount,
  onExport,
}) => {
  const { t } = useTranslation();
  const [selectedType, setSelectedType] = useState<string>('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [editingAccount, setEditingAccount] = useState<ChartOfAccount | null>(null);

  // Form state
  const [accountCode, setAccountCode] = useState('');
  const [accountName, setAccountName] = useState('');
  const [accountType, setAccountType] = useState<AccountType>('ASSET');
  const [accountSubtype, setAccountSubtype] = useState('');
  const [parentAccountId, setParentAccountId] = useState<string>('');
  const [normalBalance, setNormalBalance] = useState<NormalBalance>('DEBIT');
  const [openingBalance, setOpeningBalance] = useState<number>(0);
  const [description, setDescription] = useState('');
  const [errorMsg, setErrorMsg] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const formatCurrency = (val: number | undefined | null) => {
    const num = val || 0;
    return `${currencySymbol} ${num.toLocaleString('en-IN', {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })}`;
  };

  const handleTypeChange = (type: AccountType) => {
    setAccountType(type);
    if (type === 'ASSET' || type === 'EXPENSE') {
      setNormalBalance('DEBIT');
    } else {
      setNormalBalance('CREDIT');
    }
  };

  const openCreateModal = () => {
    setEditingAccount(null);
    setAccountCode('');
    setAccountName('');
    setAccountType('ASSET');
    setAccountSubtype('');
    setParentAccountId('');
    setNormalBalance('DEBIT');
    setOpeningBalance(0);
    setDescription('');
    setErrorMsg('');
    setIsModalOpen(true);
  };

  const openEditModal = (acc: ChartOfAccount) => {
    setEditingAccount(acc);
    setAccountCode(acc.accountCode);
    setAccountName(acc.accountName);
    setAccountType(acc.accountType);
    setAccountSubtype(acc.accountSubtype || '');
    setParentAccountId(acc.parentAccountId || '');
    setNormalBalance(acc.normalBalance);
    setOpeningBalance(acc.openingBalance || 0);
    setDescription(acc.description || '');
    setErrorMsg('');
    setIsModalOpen(true);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!accountCode.trim() || !accountName.trim()) {
      setErrorMsg(t('validation.required', 'Please fill all required fields'));
      return;
    }

    setSubmitting(true);
    setErrorMsg('');
    try {
      const payload = {
        accountCode: accountCode.trim(),
        accountName: accountName.trim(),
        accountType,
        accountSubtype: accountSubtype.trim() || undefined,
        parentAccountId: parentAccountId ? parentAccountId : undefined,
        normalBalance,
        openingBalance: Number(openingBalance) || 0,
        description: description.trim() || undefined,
      };

      if (editingAccount) {
        await onUpdateAccount(editingAccount.id, payload);
      } else {
        await onCreateAccount(payload);
      }
      setIsModalOpen(false);
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Operation failed');
    } finally {
      setSubmitting(false);
    }
  };

  const filteredAccounts = accounts.filter((acc) => {
    let matchesType = false;
    if (selectedType === 'ALL') {
      matchesType = true;
    } else if (selectedType === 'INCOME' || selectedType === 'REVENUE') {
      matchesType = acc.accountType === 'INCOME' || acc.accountType === 'REVENUE';
    } else {
      matchesType = acc.accountType === selectedType;
    }

    const matchesSearch =
      acc.accountCode.toLowerCase().includes(searchQuery.toLowerCase()) ||
      acc.accountName.toLowerCase().includes(searchQuery.toLowerCase()) ||
      (acc.accountSubtype && acc.accountSubtype.toLowerCase().includes(searchQuery.toLowerCase()));
    return matchesType && matchesSearch;
  });

  return (
    <div className="coa-view">
      <div className="view-header">
        <div>
          <h2>{t('accounting.coa.title', 'Chart of Accounts')}</h2>
          <p className="subtitle">
            {t(
              'accounting.coa.subtitle',
              'Organize and track your double-entry accounts across Assets, Liabilities, Equity, Revenue, and Expenses.'
            )}
          </p>
        </div>
        <div className="header-actions" style={{ display: 'flex', gap: '0.6rem', alignItems: 'center', flexWrap: 'wrap' }}>
          {onExport && (
            <ExportButtons
              onExport={(fmt) => onExport('chart-of-accounts', fmt)}
              disabled={accounts.length === 0}
            />
          )}
          <button className="btn btn-primary" onClick={openCreateModal}>
            + {t('accounting.coa.addAccount', 'Add Account')}
          </button>
        </div>
      </div>

      {/* Filter and Search Bar */}
      <div className="filter-bar">
        <div className="type-pills">
          {['ALL', 'ASSET', 'LIABILITY', 'EQUITY', 'INCOME', 'EXPENSE'].map((tType) => (
            <button
              key={tType}
              className={`pill-btn ${selectedType === tType ? 'active' : ''}`}
              onClick={() => setSelectedType(tType)}
            >
              {tType === 'ALL' ? t('accounting.filter.all', 'All Accounts') : tType}
            </button>
          ))}
        </div>
        <input
          type="text"
          className="search-input"
          placeholder={t('accounting.coa.searchPlaceholder', 'Search by code, name, subtype…')}
          value={searchQuery}
          onChange={(e) => setSearchQuery(e.target.value)}
        />
      </div>

      {/* Accounts Table */}
      {loading ? (
        <div className="loading-spinner">{t('loading', 'Loading accounts…')}</div>
      ) : (
        <div className="table-responsive">
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('accounting.coa.code', 'Code')}</th>
                <th>{t('accounting.coa.name', 'Account Name')}</th>
                <th>{t('accounting.coa.type', 'Classification')}</th>
                <th>{t('accounting.coa.subtype', 'Subtype')}</th>
                <th>{t('accounting.coa.normalBalance', 'Normal Balance')}</th>
                <th className="text-right">{t('accounting.coa.balance', 'Current Balance')}</th>
                <th>{t('accounting.coa.status', 'Status')}</th>
                <th className="text-right">{t('accounting.coa.actions', 'Actions')}</th>
              </tr>
            </thead>
            <tbody>
              {filteredAccounts.length > 0 ? (
                filteredAccounts.map((acc) => {
                  const parentAcc = acc.parentAccountId
                    ? accounts.find((a) => a.id === acc.parentAccountId)
                    : undefined;
                  return (
                    <tr key={acc.id} className={!acc.isActive ? 'row-inactive' : ''}>
                      <td className="font-mono font-bold">{acc.accountCode}</td>
                      <td>
                        <div className="account-title-cell">
                          {acc.parentAccountId && (
                            <span className="hierarchy-bullet" title="Sub-account">↳ </span>
                          )}
                          <span className={acc.parentAccountId ? 'text-subaccount font-medium' : 'font-semibold'}>
                            {acc.accountName}
                          </span>
                          {parentAcc && (
                            <span className="badge-parent text-xs text-muted ml-2">
                              [Parent: {parentAcc.accountCode}]
                            </span>
                          )}
                        </div>
                      </td>
                      <td>
                        <span className={`badge badge-type-${acc.accountType.toLowerCase()}`}>
                          {acc.accountType}
                        </span>
                      </td>
                      <td>{acc.accountSubtype || '—'}</td>
                      <td>
                        <span className="badge-nb">{acc.normalBalance}</span>
                      </td>
                      <td className="text-right font-mono font-bold">
                        {formatCurrency(acc.currentBalance)}
                      </td>
                      <td>
                        <span className={`badge ${acc.isActive ? 'badge-posted' : 'badge-reversed'}`}>
                          {acc.isActive ? t('organization.statusActive', 'Active') : t('organization.statusInactive', 'Inactive')}
                        </span>
                      </td>
                      <td className="text-right table-actions">
                        <button
                          className="btn-action"
                          onClick={() => openEditModal(acc)}
                          title="Edit Account"
                        >
                          ✏️
                        </button>
                        {acc.isActive && (
                          <button
                            className="btn-action text-warning"
                            onClick={() => onDeactivateAccount(acc.id)}
                            title="Deactivate Account"
                          >
                            ⏸️
                          </button>
                        )}
                        {!acc.isSystemAccount && (
                          <button
                            className="btn-action text-danger"
                            onClick={() => onDeleteAccount(acc.id)}
                            title="Delete Account"
                          >
                            🗑️
                          </button>
                        )}
                      </td>
                    </tr>
                  );
                })
              ) : (
                <tr>
                  <td colSpan={8} className="text-center py-4 text-muted">
                    {t('accounting.coa.noAccountsFound', 'No accounts found for selected filters.')}
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      )}

      {/* Account Modal */}
      {isModalOpen && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <div className="modal-header">
              <h3>
                {editingAccount
                  ? t('accounting.coa.editAccount', 'Edit Account')
                  : t('accounting.coa.newAccount', 'Create New Account')}
              </h3>
              <button className="btn-close" onClick={() => setIsModalOpen(false)}>
                ✕
              </button>
            </div>
            <form onSubmit={handleSubmit}>
              <div className="modal-body">
                {errorMsg && <div className="alert alert-danger">{errorMsg}</div>}

                <div className="form-group-row">
                  <div className="form-group">
                    <label>{t('accounting.coa.code', 'Account Code')} *</label>
                    <input
                      type="text"
                      className="form-control"
                      value={accountCode}
                      onChange={(e) => setAccountCode(e.target.value)}
                      placeholder="e.g. 1001"
                      required
                    />
                  </div>
                  <div className="form-group">
                    <label>{t('accounting.coa.type', 'Classification')} *</label>
                    <select
                      className="form-control"
                      value={accountType}
                      onChange={(e) => handleTypeChange(e.target.value as AccountType)}
                      disabled={!!editingAccount}
                    >
                      <option value="ASSET">ASSET</option>
                      <option value="LIABILITY">LIABILITY</option>
                      <option value="EQUITY">EQUITY</option>
                      <option value="INCOME">INCOME</option>
                      <option value="EXPENSE">EXPENSE</option>
                    </select>
                  </div>
                </div>

                <div className="form-group">
                  <label>{t('accounting.coa.name', 'Account Name')} *</label>
                  <input
                    type="text"
                    className="form-control"
                    value={accountName}
                    onChange={(e) => setAccountName(e.target.value)}
                    placeholder="e.g. HDFC Current Account"
                    required
                  />
                </div>

                <div className="form-group">
                  <label>{t('accounting.coa.parentAccount', 'Parent Account (Optional - for Hierarchy)')}</label>
                  <select
                    className="form-control"
                    value={parentAccountId}
                    onChange={(e) => setParentAccountId(e.target.value)}
                  >
                    <option value="">{t('accounting.coa.noneParent', '-- None (Top-Level Account) --')}</option>
                    {accounts
                      .filter((a) => a.id !== editingAccount?.id)
                      .map((a) => (
                        <option key={a.id} value={a.id}>
                          {a.accountCode} - {a.accountName} ({a.accountType})
                        </option>
                      ))}
                  </select>
                </div>

                <div className="form-group-row">
                  <div className="form-group">
                    <label>{t('accounting.coa.subtype', 'Subtype')}</label>
                    <input
                      type="text"
                      className="form-control"
                      value={accountSubtype}
                      onChange={(e) => setAccountSubtype(e.target.value)}
                      placeholder="e.g. Bank Accounts, Current Asset"
                    />
                  </div>
                  <div className="form-group">
                    <label>{t('accounting.coa.normalBalance', 'Normal Balance')} *</label>
                    <select
                      className="form-control"
                      value={normalBalance}
                      onChange={(e) => setNormalBalance(e.target.value as NormalBalance)}
                      disabled={!!editingAccount}
                    >
                      <option value="DEBIT">DEBIT</option>
                      <option value="CREDIT">CREDIT</option>
                    </select>
                  </div>
                </div>

                {!editingAccount && (
                  <div className="form-group">
                    <label>{t('accounting.coa.openingBalance', 'Opening Balance')}</label>
                    <input
                      type="number"
                      step="0.01"
                      className="form-control"
                      value={openingBalance}
                      onChange={(e) => setOpeningBalance(parseFloat(e.target.value) || 0)}
                    />
                  </div>
                )}

                <div className="form-group">
                  <label>{t('accounting.coa.description', 'Description')}</label>
                  <textarea
                    className="form-control"
                    rows={2}
                    value={description}
                    onChange={(e) => setDescription(e.target.value)}
                    placeholder="Optional details about this account"
                  />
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
                  {submitting
                    ? t('form.saving', 'Saving…')
                    : editingAccount
                      ? t('save', 'Save Changes')
                      : t('accounting.coa.createBtn', 'Create Account')}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};

