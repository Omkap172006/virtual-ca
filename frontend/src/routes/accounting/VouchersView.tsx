import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import {
  AccountingVoucher,
  ChartOfAccount,
  Customer,
  Supplier,
  VoucherLineRequest,
  VoucherRequest,
  VoucherType,
  VoucherValidationResult,
} from '../../types/accounting';
import { ExportButtons, ExportFormat } from '../../components/ExportButtons';

interface VouchersViewProps {
  vouchers: AccountingVoucher[];
  accounts: ChartOfAccount[];
  customers: Customer[];
  suppliers: Supplier[];
  loading: boolean;
  currencySymbol: string;
  onCreateVoucher: (req: VoucherRequest) => Promise<void>;
  onUpdateDraftVoucher?: (id: string, req: VoucherRequest) => Promise<void>;
  onDeleteDraftVoucher?: (id: string) => Promise<void>;
  onValidateDraftVoucher?: (id: string) => Promise<VoucherValidationResult | null>;
  onValidateRequest?: (req: VoucherRequest) => Promise<VoucherValidationResult | null>;
  onPostVoucher?: (id: string) => Promise<void>;
  onReverseVoucher?: (id: string, reason: string) => Promise<void>;
  onExport?: (dataset: string, format: ExportFormat, params?: Record<string, string | boolean | undefined>) => Promise<void>;
}

interface FormLine {
  accountId: string;
  debitAmount: string;
  creditAmount: string;
  description: string;
}

export const VouchersView: React.FC<VouchersViewProps> = ({
  vouchers,
  accounts,
  customers = [],
  suppliers = [],
  loading,
  currencySymbol,
  onCreateVoucher,
  onUpdateDraftVoucher,
  onDeleteDraftVoucher,
  onValidateRequest,
  onPostVoucher,
  onReverseVoucher,
  onExport,
}) => {
  const { t } = useTranslation();

  // Filters
  const [selectedType, setSelectedType] = useState<string>('ALL');
  const [selectedStatus, setSelectedStatus] = useState<string>('ALL');
  const [searchQuery, setSearchQuery] = useState<string>('');
  const [startDate, setStartDate] = useState<string>('');
  const [endDate, setEndDate] = useState<string>('');

  // Modals
  const [isFormModalOpen, setIsFormModalOpen] = useState(false);
  const [editingVoucherId, setEditingVoucherId] = useState<string | null>(null);
  const [viewingVoucher, setViewingVoucher] = useState<AccountingVoucher | null>(null);
  const [reversingVoucher, setReversingVoucher] = useState<AccountingVoucher | null>(null);
  const [reversalReason, setReversalReason] = useState<string>('');

  // Form State
  const [voucherType, setVoucherType] = useState<VoucherType>('PAYMENT');
  const [voucherDate, setVoucherDate] = useState(new Date().toISOString().split('T')[0]);
  const [referenceNumber, setReferenceNumber] = useState('');
  const [description, setDescription] = useState('');
  const [customerId, setCustomerId] = useState('');
  const [supplierId, setSupplierId] = useState('');
  const [lines, setLines] = useState<FormLine[]>([
    { accountId: '', debitAmount: '', creditAmount: '', description: '' },
    { accountId: '', debitAmount: '', creditAmount: '', description: '' },
  ]);

  // Operational State
  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [validationResult, setValidationResult] = useState<VoucherValidationResult | null>(null);

  const formatCurrency = (val: number | undefined | null) => {
    const num = val || 0;
    return `${currencySymbol} ${num.toLocaleString('en-IN', {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })}`;
  };

  const getAccount = (id: string) => accounts.find((a) => a.id === id);

  const getAccountLabel = (id: string) => {
    const a = getAccount(id);
    return a ? `${a.accountCode} - ${a.accountName}` : id;
  };

  const isCashOrBank = (acc?: ChartOfAccount) => {
    if (!acc) return false;
    const subtype = (acc.accountSubtype || '').toUpperCase();
    const name = (acc.accountName || '').toLowerCase();
    const code = acc.accountCode || '';
    return (
      acc.accountType === 'ASSET' &&
      (subtype.includes('CASH') ||
        subtype.includes('BANK') ||
        name.includes('cash') ||
        name.includes('bank') ||
        code.startsWith('10'))
    );
  };

  // Calculations for lines equilibrium
  const totalDebit = lines.reduce((sum, l) => sum + (parseFloat(l.debitAmount) || 0), 0);
  const totalCredit = lines.reduce((sum, l) => sum + (parseFloat(l.creditAmount) || 0), 0);
  const difference = Math.abs(totalDebit - totalCredit);
  const isBalanced = difference < 0.0001 && totalDebit > 0;

  // Type helper rules explanation
  const getTypeHelperText = (type: VoucherType) => {
    switch (type) {
      case 'PAYMENT':
        return t(
          'accounting.vouchers.helperPayment',
          'Payment Voucher: Money paid out. At least one line must credit a Cash or Bank account.'
        );
      case 'RECEIPT':
        return t(
          'accounting.vouchers.helperReceipt',
          'Receipt Voucher: Money received. At least one line must debit a Cash or Bank account.'
        );
      case 'CONTRA':
        return t(
          'accounting.vouchers.helperContra',
          'Contra Voucher: Internal transfer strictly between Cash and Bank accounts.'
        );
      case 'JOURNAL':
        return t(
          'accounting.vouchers.helperJournal',
          'Journal Voucher: Non-cash adjustments, provisions, and general double-entry corrections.'
        );
      default:
        return '';
    }
  };

  const openCreateModal = (type: VoucherType = 'PAYMENT') => {
    setEditingVoucherId(null);
    setVoucherType(type);
    setVoucherDate(new Date().toISOString().split('T')[0]);
    setReferenceNumber('');
    setDescription('');
    setCustomerId('');
    setSupplierId('');
    setErrorMsg('');
    setValidationResult(null);

    // Provide default two lines
    setLines([
      { accountId: '', debitAmount: '', creditAmount: '', description: '' },
      { accountId: '', debitAmount: '', creditAmount: '', description: '' },
    ]);
    setIsFormModalOpen(true);
  };

  const openEditModal = (voucher: AccountingVoucher) => {
    if (voucher.status !== 'DRAFT') {
      alert(t('accounting.vouchers.cannotEditPosted', 'Posted vouchers are immutable and cannot be edited.'));
      return;
    }
    setEditingVoucherId(voucher.id);
    setVoucherType(voucher.voucherType);
    setVoucherDate(voucher.voucherDate);
    setReferenceNumber(voucher.referenceNumber || '');
    setDescription(voucher.description || voucher.narration || '');
    setCustomerId(voucher.customerId || '');
    setSupplierId(voucher.supplierId || '');
    setErrorMsg('');
    setValidationResult(null);

    if (voucher.lines && voucher.lines.length > 0) {
      setLines(
        voucher.lines.map((l) => ({
          accountId: l.accountId,
          debitAmount: l.debitAmount > 0 ? String(l.debitAmount) : '',
          creditAmount: l.creditAmount > 0 ? String(l.creditAmount) : '',
          description: l.description || '',
        }))
      );
    } else {
      setLines([
        { accountId: voucher.primaryAccountId || '', debitAmount: String(voucher.amount || ''), creditAmount: '', description: '' },
        { accountId: voucher.contraAccountId || '', debitAmount: '', creditAmount: String(voucher.amount || ''), description: '' },
      ]);
    }
    setIsFormModalOpen(true);
  };

  const handleAddLine = () => {
    setLines([...lines, { accountId: '', debitAmount: '', creditAmount: '', description: '' }]);
  };

  const handleRemoveLine = (idx: number) => {
    if (lines.length <= 2) {
      setErrorMsg(t('accounting.vouchers.minLines', 'A voucher must contain at least two lines for double-entry equilibrium.'));
      return;
    }
    setLines(lines.filter((_, i) => i !== idx));
  };

  const handleLineChange = (idx: number, field: keyof FormLine, value: string) => {
    const updated = [...lines];
    updated[idx] = { ...updated[idx], [field]: value };

    // Mutually exclusive debit and credit
    if (field === 'debitAmount' && value && parseFloat(value) > 0) {
      updated[idx].creditAmount = '';
    } else if (field === 'creditAmount' && value && parseFloat(value) > 0) {
      updated[idx].debitAmount = '';
    }

    setLines(updated);
    setValidationResult(null);
  };

  const buildPayload = (autoPost: boolean): VoucherRequest => {
    const lineRequests: VoucherLineRequest[] = lines.map((l) => ({
      accountId: l.accountId,
      debitAmount: parseFloat(l.debitAmount) || 0,
      creditAmount: parseFloat(l.creditAmount) || 0,
      description: l.description.trim() || undefined,
    }));

    return {
      voucherType,
      voucherDate,
      referenceNumber: referenceNumber.trim() || undefined,
      description: description.trim() || undefined,
      narration: description.trim() || undefined,
      customerId: customerId || undefined,
      supplierId: supplierId || undefined,
      lines: lineRequests,
      autoPost,
    };
  };

  const handleValidateForm = async () => {
    setErrorMsg('');
    const payload = buildPayload(false);
    if (!onValidateRequest) return;
    try {
      const res = await onValidateRequest(payload);
      setValidationResult(res);
      if (res && !res.valid && res.errors?.length) {
        setErrorMsg(res.errors[0]);
      }
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Validation request failed');
    }
  };

  const handleSaveVoucher = async (autoPost: boolean) => {
    setErrorMsg('');
    if (!isBalanced) {
      setErrorMsg(
        t('accounting.vouchers.mustBalance', 'Voucher debits must strictly equal credits before saving.')
      );
      return;
    }

    // Client-side quick rule check
    if (voucherType === 'PAYMENT') {
      const hasCreditCashBank = lines.some((l) => {
        const cr = parseFloat(l.creditAmount) || 0;
        return cr > 0 && isCashOrBank(getAccount(l.accountId));
      });
      if (!hasCreditCashBank) {
        setErrorMsg(
          t(
            'accounting.vouchers.errPaymentCash',
            'Payment Voucher rule violation: At least one credit must be to a Cash or Bank account.'
          )
        );
        return;
      }
    } else if (voucherType === 'RECEIPT') {
      const hasDebitCashBank = lines.some((l) => {
        const dr = parseFloat(l.debitAmount) || 0;
        return dr > 0 && isCashOrBank(getAccount(l.accountId));
      });
      if (!hasDebitCashBank) {
        setErrorMsg(
          t(
            'accounting.vouchers.errReceiptCash',
            'Receipt Voucher rule violation: At least one debit must be into a Cash or Bank account.'
          )
        );
        return;
      }
    } else if (voucherType === 'CONTRA') {
      const allCashBank = lines.every((l) => isCashOrBank(getAccount(l.accountId)));
      if (!allCashBank) {
        setErrorMsg(
          t(
            'accounting.vouchers.errContraCash',
            'Contra Voucher rule violation: Contra transfers are strictly for Cash and Bank accounts.'
          )
        );
        return;
      }
    }

    setSubmitting(true);
    try {
      const payload = buildPayload(autoPost);
      if (editingVoucherId && onUpdateDraftVoucher) {
        await onUpdateDraftVoucher(editingVoucherId, payload);
      } else {
        await onCreateVoucher(payload);
      }
      setIsFormModalOpen(false);
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to save voucher');
    } finally {
      setSubmitting(false);
    }
  };

  const handlePostExistingDraft = async (voucher: AccountingVoucher) => {
    if (!onPostVoucher) return;
    if (
      !window.confirm(
        t('accounting.vouchers.postConfirm', 'Are you sure you want to post this voucher? Posted vouchers become immutable double-entry journal records.')
      )
    ) {
      return;
    }
    try {
      await onPostVoucher(voucher.id);
    } catch (err: unknown) {
      alert(err instanceof Error ? err.message : 'Failed to post voucher');
    }
  };

  const handleDeleteExistingDraft = async (voucher: AccountingVoucher) => {
    if (!onDeleteDraftVoucher) return;
    if (
      !window.confirm(
        t('accounting.vouchers.deleteConfirm', 'Are you sure you want to delete this draft voucher?')
      )
    ) {
      return;
    }
    try {
      await onDeleteDraftVoucher(voucher.id);
    } catch (err: unknown) {
      alert(err instanceof Error ? err.message : 'Failed to delete draft voucher');
    }
  };

  const handleConfirmReversal = async () => {
    if (!reversingVoucher || !onReverseVoucher) return;
    setSubmitting(true);
    try {
      await onReverseVoucher(reversingVoucher.id, reversalReason.trim());
      setReversingVoucher(null);
      setReversalReason('');
    } catch (err: unknown) {
      alert(err instanceof Error ? err.message : 'Failed to reverse voucher');
    } finally {
      setSubmitting(false);
    }
  };

  // Filtered list
  const filteredVouchers = vouchers.filter((v) => {
    if (selectedType !== 'ALL' && v.voucherType !== selectedType) return false;
    if (selectedStatus !== 'ALL' && (v.status || 'DRAFT') !== selectedStatus) return false;
    if (startDate && v.voucherDate < startDate) return false;
    if (endDate && v.voucherDate > endDate) return false;
    if (searchQuery.trim()) {
      const q = searchQuery.toLowerCase();
      const numMatch = (v.voucherNumber || '').toLowerCase().includes(q);
      const refMatch = (v.referenceNumber || '').toLowerCase().includes(q);
      const descMatch = (v.description || v.narration || '').toLowerCase().includes(q);
      const jeMatch = (v.journalEntryNumber || '').toLowerCase().includes(q);
      if (!numMatch && !refMatch && !descMatch && !jeMatch) return false;
    }
    return true;
  });

  // KPI Metrics
  const totalCount = vouchers.length;
  const postedVouchers = vouchers.filter((v) => v.status === 'POSTED');
  const draftCount = vouchers.filter((v) => v.status === 'DRAFT').length;
  const reversedCount = vouchers.filter((v) => v.status === 'REVERSED').length;
  const totalPostedAmount = postedVouchers.reduce((sum, v) => sum + (v.amount || 0), 0);

  return (
    <div className="vouchers-view">
      {/* Top Header */}
      <div className="view-header">
        <div>
          <h2>{t('accounting.vouchers.title', 'Accounting Vouchers')}</h2>
          <p className="subtitle">
            {t(
              'accounting.vouchers.subtitle',
              'Record operational business payments, receipts, contra transfers, and balance adjustments.'
            )}
          </p>
        </div>
        <div className="header-actions" style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', alignItems: 'center' }}>
          {onExport && (
            <ExportButtons
              onExport={(fmt) =>
                onExport('vouchers', fmt, {
                  type: selectedType !== 'ALL' ? selectedType : undefined,
                  status: selectedStatus !== 'ALL' ? selectedStatus : undefined,
                  startDate: startDate || undefined,
                  endDate: endDate || undefined,
                })
              }
            />
          )}
          <button className="btn btn-primary" onClick={() => openCreateModal('PAYMENT')}>
            + {t('accounting.vouchers.payment', 'Payment Voucher')}
          </button>
          <button className="btn btn-outline" onClick={() => openCreateModal('RECEIPT')}>
            + {t('accounting.vouchers.receipt', 'Receipt Voucher')}
          </button>
          <button className="btn btn-outline" onClick={() => openCreateModal('CONTRA')}>
            + {t('accounting.vouchers.contra', 'Contra Voucher')}
          </button>
          <button className="btn btn-outline" onClick={() => openCreateModal('JOURNAL')}>
            + {t('accounting.vouchers.journal', 'Journal Voucher')}
          </button>
        </div>
      </div>

      {/* KPI Stats Bar */}
      <div className="stats-grid mb-4">
        <div className="stat-card">
          <span className="stat-label">{t('accounting.vouchers.totalCount', 'Total Vouchers')}</span>
          <span className="stat-value font-mono">{totalCount}</span>
        </div>
        <div className="stat-card">
          <span className="stat-label">{t('accounting.vouchers.statusPosted', 'Posted')}</span>
          <span className="stat-value font-mono text-success">{postedVouchers.length}</span>
          <span className="stat-sub font-mono">{formatCurrency(totalPostedAmount)}</span>
        </div>
        <div className="stat-card">
          <span className="stat-label">{t('accounting.vouchers.statusDraft', 'Drafts')}</span>
          <span className="stat-value font-mono text-warning">{draftCount}</span>
        </div>
        <div className="stat-card">
          <span className="stat-label">{t('accounting.vouchers.statusReversed', 'Reversed')}</span>
          <span className="stat-value font-mono text-muted">{reversedCount}</span>
        </div>
      </div>

      {/* Filters Bar */}
      <div className="filter-bar flex-wrap gap-2">
        {/* Type pills */}
        <div className="type-pills">
          {['ALL', 'PAYMENT', 'RECEIPT', 'CONTRA', 'JOURNAL'].map((vt) => (
            <button
              key={vt}
              className={`pill-btn ${selectedType === vt ? 'active' : ''}`}
              onClick={() => setSelectedType(vt)}
            >
              {vt}
            </button>
          ))}
        </div>

        {/* Status pills */}
        <div className="type-pills">
          {['ALL', 'POSTED', 'DRAFT', 'REVERSED'].map((st) => (
            <button
              key={st}
              className={`pill-btn ${selectedStatus === st ? 'active' : ''}`}
              onClick={() => setSelectedStatus(st)}
            >
              {st}
            </button>
          ))}
        </div>

        {/* Search */}
        <div className="filter-item flex-1">
          <input
            type="text"
            className="form-control"
            placeholder={t('searchPlaceholder', 'Search by voucher #, ref #, description...')}
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
          />
        </div>

        {/* Date filters */}
        <div className="filter-item">
          <input
            type="date"
            className="form-control"
            value={startDate}
            onChange={(e) => setStartDate(e.target.value)}
          />
        </div>
        <div className="filter-item">
          <input
            type="date"
            className="form-control"
            value={endDate}
            onChange={(e) => setEndDate(e.target.value)}
          />
        </div>
      </div>

      {/* Table */}
      {loading ? (
        <div className="loading-spinner">{t('loading', 'Loading vouchers…')}</div>
      ) : (
        <div className="table-responsive">
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('accounting.table.date', 'Date')}</th>
                <th>{t('accounting.vouchers.voucherNo', 'Voucher #')}</th>
                <th>{t('accounting.vouchers.type', 'Type')}</th>
                <th>{t('status', 'Status')}</th>
                <th className="text-right">{t('accounting.vouchers.amount', 'Amount')}</th>
                <th>{t('accounting.table.description', 'Narration')}</th>
                <th>{t('accounting.vouchers.linkedJournal', 'Linked Journal')}</th>
                <th className="text-right">{t('actions', 'Actions')}</th>
              </tr>
            </thead>
            <tbody>
              {filteredVouchers.length > 0 ? (
                filteredVouchers.map((v) => {
                  const status = v.status || 'DRAFT';
                  return (
                    <tr key={v.id}>
                      <td>{v.voucherDate}</td>
                      <td className="font-mono font-bold text-primary">{v.voucherNumber}</td>
                      <td>
                        <span className={`badge badge-voucher-${v.voucherType.toLowerCase()}`}>
                          {v.voucherType}
                        </span>
                      </td>
                      <td>
                        <span
                          className={`badge ${
                            status === 'POSTED'
                              ? 'badge-success'
                              : status === 'REVERSED'
                              ? 'badge-neutral'
                              : 'badge-warning'
                          }`}
                        >
                          {status}
                        </span>
                      </td>
                      <td className="text-right font-mono font-bold">
                        {formatCurrency(v.amount)}
                      </td>
                      <td>{v.description || v.narration || '—'}</td>
                      <td className="font-mono text-sm">
                        {v.journalEntryNumber || (v.journalEntryId ? 'Linked' : '—')}
                      </td>
                      <td className="text-right table-actions">
                        <button
                          className="btn btn-sm btn-outline"
                          onClick={() => setViewingVoucher(v)}
                          title={t('view', 'View details')}
                        >
                          {t('view', 'View')}
                        </button>

                        {status === 'DRAFT' && (
                          <>
                            <button
                              className="btn btn-sm btn-outline"
                              onClick={() => openEditModal(v)}
                              title={t('edit', 'Edit draft')}
                            >
                              {t('edit', 'Edit')}
                            </button>
                            <button
                              className="btn btn-sm btn-primary"
                              onClick={() => handlePostExistingDraft(v)}
                              title={t('post', 'Post to Ledger')}
                            >
                              {t('post', 'Post')}
                            </button>
                            <button
                              className="btn btn-sm btn-danger-outline"
                              onClick={() => handleDeleteExistingDraft(v)}
                              title={t('delete', 'Delete draft')}
                            >
                              ✕
                            </button>
                          </>
                        )}

                        {status === 'POSTED' && (
                          <button
                            className="btn btn-sm btn-outline text-warning"
                            onClick={() => {
                              setReversingVoucher(v);
                              setReversalReason('');
                            }}
                            title={t('accounting.vouchers.reverse', 'Reverse Voucher')}
                          >
                            {t('accounting.vouchers.reverse', 'Reverse')}
                          </button>
                        )}
                      </td>
                    </tr>
                  );
                })
              ) : (
                <tr>
                  <td colSpan={8} className="text-center py-4 text-muted">
                    {t('accounting.vouchers.noVouchers', 'No vouchers recorded yet.')}
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      )}

      {/* CREATE / EDIT VOUCHER MODAL */}
      {isFormModalOpen && (
        <div className="modal-backdrop">
          <div className="modal-card modal-lg">
            <div className="modal-header">
              <h3>
                {editingVoucherId
                  ? t('accounting.vouchers.editTitle', 'Edit Draft Voucher')
                  : t('accounting.vouchers.createTitle', 'Record Voucher')}{' '}
                — {voucherType}
              </h3>
              <button className="btn-close" onClick={() => setIsFormModalOpen(false)}>
                ✕
              </button>
            </div>

            <div className="modal-body">
              {errorMsg && <div className="alert alert-danger">{errorMsg}</div>}
              {validationResult && validationResult.valid && (
                <div className="alert alert-success">
                  ✓ {t('accounting.vouchers.validDraft', 'Voucher passed double-entry and classification rules.')}
                </div>
              )}

              {/* Type helper banner */}
              <div className="alert alert-info py-2 mb-3">
                <small>{getTypeHelperText(voucherType)}</small>
              </div>

              {/* Top Form Fields */}
              <div className="form-group-row">
                <div className="form-group">
                  <label>{t('accounting.vouchers.type', 'Voucher Type')} *</label>
                  <select
                    className="form-control"
                    value={voucherType}
                    onChange={(e) => setVoucherType(e.target.value as VoucherType)}
                  >
                    <option value="PAYMENT">PAYMENT (Money Disbursed)</option>
                    <option value="RECEIPT">RECEIPT (Money Received)</option>
                    <option value="CONTRA">CONTRA (Cash & Bank Transfer)</option>
                    <option value="JOURNAL">JOURNAL (Adjustments)</option>
                  </select>
                </div>
                <div className="form-group">
                  <label>{t('accounting.table.date', 'Date')} *</label>
                  <input
                    type="date"
                    className="form-control"
                    value={voucherDate}
                    onChange={(e) => setVoucherDate(e.target.value)}
                    required
                  />
                </div>
                <div className="form-group">
                  <label>{t('accounting.table.ref', 'Reference #')}</label>
                  <input
                    type="text"
                    className="form-control"
                    value={referenceNumber}
                    onChange={(e) => setReferenceNumber(e.target.value)}
                    placeholder="e.g. Cheque #, NEFT ID, UPI Ref"
                  />
                </div>
              </div>

              <div className="form-group mb-3">
                <label>{t('accounting.table.description', 'Narration / Description')}</label>
                <input
                  type="text"
                  className="form-control"
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  placeholder="Purpose or explanation of transaction"
                />
              </div>

              {voucherType !== 'CONTRA' && (customers.length > 0 || suppliers.length > 0) && (
                <div className="form-grid mb-3" style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '0.75rem' }}>
                  <div className="form-group">
                    <label>{t('accounting.parties.customer', 'Customer')} ({t('optional', 'Optional')})</label>
                    <select
                      className="form-control"
                      value={customerId}
                      onChange={(e) => {
                        setCustomerId(e.target.value);
                        if (e.target.value) setSupplierId('');
                      }}
                    >
                      <option value="">-- {t('none', 'None')} --</option>
                      {customers.filter((c) => c.isActive).map((c) => (
                        <option key={c.id} value={c.id}>
                          {c.customerCode} - {c.name}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div className="form-group">
                    <label>{t('accounting.parties.supplier', 'Supplier')} ({t('optional', 'Optional')})</label>
                    <select
                      className="form-control"
                      value={supplierId}
                      onChange={(e) => {
                        setSupplierId(e.target.value);
                        if (e.target.value) setCustomerId('');
                      }}
                    >
                      <option value="">-- {t('none', 'None')} --</option>
                      {suppliers.filter((s) => s.isActive).map((s) => (
                        <option key={s.id} value={s.id}>
                          {s.supplierCode} - {s.name}
                        </option>
                      ))}
                    </select>
                  </div>
                </div>
              )}

              {/* Multi-Line Double Entry Section */}
              <div className="lines-header flex-between align-center mb-2">
                <label className="font-bold">{t('accounting.vouchers.lines', 'Voucher Lines')} *</label>
                <button type="button" className="btn btn-sm btn-outline" onClick={handleAddLine}>
                  {t('accounting.vouchers.addLine', '+ Add Line')}
                </button>
              </div>

              <div className="table-responsive mb-3">
                <table className="data-table line-items-table">
                  <thead>
                    <tr>
                      <th style={{ width: '40%' }}>{t('account', 'Account')}</th>
                      <th style={{ width: '25%' }}>{t('description', 'Line Narration')}</th>
                      <th style={{ width: '15%' }} className="text-right">
                        {t('accounting.table.debit', 'Debit')} ({currencySymbol})
                      </th>
                      <th style={{ width: '15%' }} className="text-right">
                        {t('accounting.table.credit', 'Credit')} ({currencySymbol})
                      </th>
                      <th style={{ width: '5%' }}></th>
                    </tr>
                  </thead>
                  <tbody>
                    {lines.map((line, idx) => (
                      <tr key={idx}>
                        <td>
                          <select
                            className="form-control form-control-sm"
                            value={line.accountId}
                            onChange={(e) => handleLineChange(idx, 'accountId', e.target.value)}
                            required
                          >
                            <option value="">{t('selectAccount', '— Select Account —')}</option>
                            {accounts
                              .filter((a) => a.isActive)
                              .map((a) => (
                                <option key={a.id} value={a.id}>
                                  {a.accountCode} - {a.accountName} ({a.accountType})
                                </option>
                              ))}
                          </select>
                        </td>
                        <td>
                          <input
                            type="text"
                            className="form-control form-control-sm"
                            placeholder="Line detail"
                            value={line.description}
                            onChange={(e) => handleLineChange(idx, 'description', e.target.value)}
                          />
                        </td>
                        <td>
                          <input
                            type="number"
                            step="0.01"
                            min="0"
                            className="form-control form-control-sm text-right font-mono"
                            placeholder="0.00"
                            value={line.debitAmount}
                            onChange={(e) => handleLineChange(idx, 'debitAmount', e.target.value)}
                          />
                        </td>
                        <td>
                          <input
                            type="number"
                            step="0.01"
                            min="0"
                            className="form-control form-control-sm text-right font-mono"
                            placeholder="0.00"
                            value={line.creditAmount}
                            onChange={(e) => handleLineChange(idx, 'creditAmount', e.target.value)}
                          />
                        </td>
                        <td className="text-center">
                          {lines.length > 2 && (
                            <button
                              type="button"
                              className="btn btn-sm text-danger"
                              onClick={() => handleRemoveLine(idx)}
                              title={t('remove', 'Remove')}
                            >
                              ✕
                            </button>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                  <tfoot>
                    <tr className="font-bold">
                      <td colSpan={2} className="text-right">
                        {t('total', 'Totals')}:
                      </td>
                      <td className="text-right font-mono">{formatCurrency(totalDebit)}</td>
                      <td className="text-right font-mono">{formatCurrency(totalCredit)}</td>
                      <td></td>
                    </tr>
                  </tfoot>
                </table>
              </div>

              {/* Equilibrium Indicator */}
              <div
                className={`equilibrium-card p-3 rounded mb-3 ${
                  isBalanced ? 'bg-success-subtle text-success' : 'bg-warning-subtle text-warning'
                }`}
              >
                <div className="flex-between align-center">
                  <div>
                    <strong>
                      {isBalanced
                        ? `✓ ${t('accounting.vouchers.balanced', 'Voucher lines are balanced')}`
                        : `⚠ ${t('accounting.vouchers.unbalanced', 'Voucher lines are unbalanced')}`}
                    </strong>
                    {!isBalanced && (
                      <span className="ml-2 font-mono">
                        (Diff: {formatCurrency(difference)})
                      </span>
                    )}
                  </div>
                  <div>
                    <button
                      type="button"
                      className="btn btn-sm btn-outline"
                      onClick={handleValidateForm}
                      disabled={submitting}
                    >
                      {t('accounting.vouchers.validate', 'Validate Draft')}
                    </button>
                  </div>
                </div>
              </div>
            </div>

            <div className="modal-footer">
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => setIsFormModalOpen(false)}
              >
                {t('cancel', 'Cancel')}
              </button>
              <button
                type="button"
                className="btn btn-outline"
                disabled={submitting || !isBalanced}
                onClick={() => handleSaveVoucher(false)}
              >
                {submitting ? t('saving', 'Saving…') : t('accounting.vouchers.saveDraft', 'Save as Draft')}
              </button>
              <button
                type="button"
                className="btn btn-primary"
                disabled={submitting || !isBalanced}
                onClick={() => handleSaveVoucher(true)}
              >
                {submitting
                  ? t('posting', 'Posting…')
                  : t('accounting.vouchers.postNow', 'Save & Post Voucher')}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* VIEW VOUCHER DETAILS MODAL */}
      {viewingVoucher && (
        <div className="modal-backdrop">
          <div className="modal-card modal-lg">
            <div className="modal-header">
              <h3>
                {t('accounting.vouchers.detailsTitle', 'Voucher Details')} —{' '}
                <span className="font-mono text-primary">{viewingVoucher.voucherNumber}</span>
              </h3>
              <button className="btn-close" onClick={() => setViewingVoucher(null)}>
                ✕
              </button>
            </div>
            <div className="modal-body">
              <div className="details-grid mb-4">
                <div>
                  <span className="text-muted">{t('accounting.vouchers.type', 'Type')}:</span>
                  <p className="font-bold">{viewingVoucher.voucherType}</p>
                </div>
                <div>
                  <span className="text-muted">{t('status', 'Status')}:</span>
                  <p>
                    <span
                      className={`badge ${
                        viewingVoucher.status === 'POSTED'
                          ? 'badge-success'
                          : viewingVoucher.status === 'REVERSED'
                          ? 'badge-neutral'
                          : 'badge-warning'
                      }`}
                    >
                      {viewingVoucher.status}
                    </span>
                  </p>
                </div>
                <div>
                  <span className="text-muted">{t('accounting.table.date', 'Date')}:</span>
                  <p className="font-bold">{viewingVoucher.voucherDate}</p>
                </div>
                <div>
                  <span className="text-muted">{t('accounting.table.ref', 'Reference #')}:</span>
                  <p>{viewingVoucher.referenceNumber || '—'}</p>
                </div>
                <div>
                  <span className="text-muted">{t('accounting.vouchers.linkedJournal', 'Linked Journal #')}:</span>
                  <p className="font-mono">{viewingVoucher.journalEntryNumber || (viewingVoucher.journalEntryId ? 'Linked' : '—')}</p>
                </div>
                <div>
                  <span className="text-muted">{t('accounting.vouchers.amount', 'Total Amount')}:</span>
                  <p className="font-mono font-bold text-primary">{formatCurrency(viewingVoucher.amount)}</p>
                </div>
              </div>

              {viewingVoucher.reversalOfVoucherId && (
                <div className="alert alert-info py-2 mb-3">
                  <small>
                    {t('accounting.vouchers.isReversalOf', 'This voucher is a reversal of another voucher.')}
                  </small>
                </div>
              )}

              {viewingVoucher.description && (
                <div className="mb-3">
                  <span className="text-muted">{t('accounting.table.description', 'Narration')}:</span>
                  <p className="font-italic">{viewingVoucher.description}</p>
                </div>
              )}

              {/* Voucher Lines */}
              <h4 className="font-bold mb-2">{t('accounting.vouchers.lines', 'Voucher Lines')}</h4>
              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>#</th>
                      <th>{t('account', 'Account')}</th>
                      <th>{t('description', 'Description')}</th>
                      <th className="text-right">{t('accounting.table.debit', 'Debit')}</th>
                      <th className="text-right">{t('accounting.table.credit', 'Credit')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {viewingVoucher.lines && viewingVoucher.lines.length > 0 ? (
                      viewingVoucher.lines.map((line, idx) => (
                        <tr key={idx}>
                          <td>{line.lineNumber || idx + 1}</td>
                          <td className="font-bold">{getAccountLabel(line.accountId)}</td>
                          <td>{line.description || '—'}</td>
                          <td className="text-right font-mono">
                            {line.debitAmount > 0 ? formatCurrency(line.debitAmount) : '—'}
                          </td>
                          <td className="text-right font-mono">
                            {line.creditAmount > 0 ? formatCurrency(line.creditAmount) : '—'}
                          </td>
                        </tr>
                      ))
                    ) : (
                      <>
                        {viewingVoucher.primaryAccountId && (
                          <tr>
                            <td>1</td>
                            <td className="font-bold">{getAccountLabel(viewingVoucher.primaryAccountId)}</td>
                            <td>Primary</td>
                            <td className="text-right font-mono">{formatCurrency(viewingVoucher.amount)}</td>
                            <td className="text-right font-mono">—</td>
                          </tr>
                        )}
                        {viewingVoucher.contraAccountId && (
                          <tr>
                            <td>2</td>
                            <td className="font-bold">{getAccountLabel(viewingVoucher.contraAccountId)}</td>
                            <td>Contra</td>
                            <td className="text-right font-mono">—</td>
                            <td className="text-right font-mono">{formatCurrency(viewingVoucher.amount)}</td>
                          </tr>
                        )}
                      </>
                    )}
                  </tbody>
                  <tfoot>
                    <tr className="font-bold">
                      <td colSpan={3} className="text-right">
                        {t('total', 'Totals')}:
                      </td>
                      <td className="text-right font-mono">
                        {formatCurrency(viewingVoucher.totalDebit || viewingVoucher.amount)}
                      </td>
                      <td className="text-right font-mono">
                        {formatCurrency(viewingVoucher.totalCredit || viewingVoucher.amount)}
                      </td>
                    </tr>
                  </tfoot>
                </table>
              </div>
            </div>
            <div className="modal-footer">
              <button className="btn btn-outline" onClick={() => setViewingVoucher(null)}>
                {t('close', 'Close')}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* REVERSAL MODAL */}
      {reversingVoucher && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <div className="modal-header">
              <h3>
                {t('accounting.vouchers.reversalTitle', 'Reverse Voucher')} —{' '}
                <span className="font-mono text-warning">{reversingVoucher.voucherNumber}</span>
              </h3>
              <button className="btn-close" onClick={() => setReversingVoucher(null)}>
                ✕
              </button>
            </div>
            <div className="modal-body">
              <div className="alert alert-warning mb-3">
                <p className="mb-0">
                  {t(
                    'accounting.vouchers.reversalWarning',
                    'Reversing this voucher will create a mirrored reversal voucher and reverse the underlying double-entry journal record. This cannot be undone.'
                  )}
                </p>
              </div>

              <div className="form-group">
                <label>{t('accounting.vouchers.reversalReason', 'Reason for Reversal')} *</label>
                <textarea
                  className="form-control"
                  rows={3}
                  value={reversalReason}
                  onChange={(e) => setReversalReason(e.target.value)}
                  placeholder="Specify why this voucher is being reversed (e.g. Cheque bounced, Wrong account selected)..."
                  required
                />
              </div>
            </div>
            <div className="modal-footer">
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => setReversingVoucher(null)}
                disabled={submitting}
              >
                {t('cancel', 'Cancel')}
              </button>
              <button
                type="button"
                className="btn btn-warning"
                onClick={handleConfirmReversal}
                disabled={submitting || !reversalReason.trim()}
              >
                {submitting ? t('processing', 'Reversing…') : t('confirm', 'Confirm Reversal')}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
