import React, { useState, useMemo, useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { JournalEntry, ChartOfAccount, JournalValidationResult, CostCentre } from '../../types/accounting';
import { ExportButtons, ExportFormat } from '../../components/ExportButtons';
import { useAuth } from '../../context/AuthContext';
import { useApi } from '../../hooks/useApi';

interface JournalEntriesViewProps {
  entries: JournalEntry[];
  accounts: ChartOfAccount[];
  loading: boolean;
  currencySymbol: string;
  onCreateEntry: (req: Record<string, unknown>) => Promise<void>;
  onUpdateDraftEntry?: (id: string, req: Record<string, unknown>) => Promise<void>;
  onDeleteDraftEntry?: (id: string) => Promise<void>;
  onValidateEntry?: (id: string) => Promise<JournalValidationResult | null>;
  onValidateRequest?: (req: Record<string, unknown>) => Promise<JournalValidationResult | null>;
  onPostEntry: (id: string) => Promise<void>;
  onReverseEntry: (id: string, reason: string) => Promise<void>;
  onExport?: (dataset: string, format: ExportFormat, params?: Record<string, string | boolean | undefined>) => Promise<void>;
}

interface LineState {
  accountId: string;
  debitAmount: number | string;
  creditAmount: number | string;
  description: string;
  costCentreId: string;
}

export const JournalEntriesView: React.FC<JournalEntriesViewProps> = ({
  entries,
  accounts,
  loading,
  currencySymbol,
  onCreateEntry,
  onUpdateDraftEntry,
  onDeleteDraftEntry,
  onValidateEntry,
  onValidateRequest,
  onPostEntry,
  onReverseEntry,
  onExport,
}) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const { request } = useApi();
  const [costCentres, setCostCentres] = useState<CostCentre[]>([]);

  useEffect(() => {
    if (!activeOrgId) return;
    let cancelled = false;
    (request('GET', `/api/accounting/cost-centres?organizationId=${activeOrgId}&active=true&page=0&size=100`) as Promise<{ content?: CostCentre[] }>)
      .then((res) => {
        if (!cancelled && Array.isArray(res?.content)) {
          setCostCentres(res.content);
        }
      })
      .catch(() => {
        if (!cancelled) setCostCentres([]);
      });
    return () => {
      cancelled = true;
    };
  }, [activeOrgId, request]);

  // Filters
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [startDateFilter, setStartDateFilter] = useState('');
  const [endDateFilter, setEndDateFilter] = useState('');

  // Modals
  const [selectedEntry, setSelectedEntry] = useState<JournalEntry | null>(null);
  const [isEditorOpen, setIsEditorOpen] = useState(false);
  const [editingDraftId, setEditingDraftId] = useState<string | null>(null);
  const [reversalTarget, setReversalTarget] = useState<JournalEntry | null>(null);
  const [reversalReason, setReversalReason] = useState('');
  const [deleteTarget, setDeleteTarget] = useState<JournalEntry | null>(null);

  // Validation report modal/alert
  const [validationResult, setValidationResult] = useState<{
    entryNumber?: string;
    result: JournalValidationResult;
  } | null>(null);
  const [isValidating, setIsValidating] = useState(false);

  // Form State
  const [submitting, setSubmitting] = useState(false);
  const [formErrorMsg, setFormErrorMsg] = useState('');
  const [entryDate, setEntryDate] = useState(new Date().toISOString().split('T')[0]);
  const [referenceNumber, setReferenceNumber] = useState('');
  const [description, setDescription] = useState('');
  const [lines, setLines] = useState<LineState[]>([
    { accountId: '', debitAmount: '', creditAmount: '', description: '', costCentreId: '' },
    { accountId: '', debitAmount: '', creditAmount: '', description: '', costCentreId: '' },
  ]);

  const formatCurrency = (val: number | undefined | null) => {
    const num = val || 0;
    return `${currencySymbol} ${num.toLocaleString('en-IN', {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })}`;
  };

  const handleLineChange = (index: number, field: keyof LineState, value: string) => {
    const updated = [...lines];
    updated[index] = { ...updated[index], [field]: value };

    // Mutually exclusive debit and credit on same line
    if (field === 'debitAmount' && Number(value) > 0) {
      updated[index].creditAmount = '';
    } else if (field === 'creditAmount' && Number(value) > 0) {
      updated[index].debitAmount = '';
    }

    setLines(updated);
  };

  const addLine = () => {
    setLines([...lines, { accountId: '', debitAmount: '', creditAmount: '', description: '', costCentreId: '' }]);
  };

  const removeLine = (index: number) => {
    if (lines.length <= 2) return;
    setLines(lines.filter((_, i) => i !== index));
  };

  const totalDebit = useMemo(
    () => lines.reduce((acc, l) => acc + (Number(l.debitAmount) || 0), 0),
    [lines]
  );
  const totalCredit = useMemo(
    () => lines.reduce((acc, l) => acc + (Number(l.creditAmount) || 0), 0),
    [lines]
  );
  const difference = useMemo(
    () => Math.abs(totalDebit - totalCredit),
    [totalDebit, totalCredit]
  );
  const isBalanced = useMemo(
    () => totalDebit > 0 && totalCredit > 0 && difference < 0.0001,
    [totalDebit, totalCredit, difference]
  );

  const openNewEntryModal = () => {
    setEditingDraftId(null);
    setEntryDate(new Date().toISOString().split('T')[0]);
    setReferenceNumber('');
    setDescription('');
    setLines([
      { accountId: '', debitAmount: '', creditAmount: '', description: '', costCentreId: '' },
      { accountId: '', debitAmount: '', creditAmount: '', description: '', costCentreId: '' },
    ]);
    setFormErrorMsg('');
    setIsEditorOpen(true);
  };

  const openEditDraftModal = (draft: JournalEntry) => {
    setEditingDraftId(draft.id);
    setEntryDate(draft.entryDate || new Date().toISOString().split('T')[0]);
    setReferenceNumber(draft.referenceNumber || '');
    setDescription(draft.description || '');
    if (draft.lines && draft.lines.length >= 2) {
      setLines(
        draft.lines.map((l) => ({
          accountId: l.accountId,
          debitAmount: l.debitAmount > 0 ? l.debitAmount : '',
          creditAmount: l.creditAmount > 0 ? l.creditAmount : '',
          description: l.description || '',
          costCentreId: l.costCentreId || '',
        }))
      );
    } else {
      setLines([
        { accountId: '', debitAmount: '', creditAmount: '', description: '', costCentreId: '' },
        { accountId: '', debitAmount: '', creditAmount: '', description: '', costCentreId: '' },
      ]);
    }
    setFormErrorMsg('');
    setIsEditorOpen(true);
  };

  const buildPayload = (postNow: boolean) => ({
    entryDate,
    referenceNumber: referenceNumber.trim() || undefined,
    description: description.trim(),
    autoPost: postNow,
    lines: lines.map((l) => ({
      accountId: l.accountId,
      debitAmount: Number(l.debitAmount) || 0,
      creditAmount: Number(l.creditAmount) || 0,
      description: l.description.trim() || undefined,
      costCentreId: l.costCentreId || undefined,
    })),
  });

  const handleValidateForm = async () => {
    if (!onValidateRequest) return;
    setIsValidating(true);
    setFormErrorMsg('');
    try {
      const payload = buildPayload(false);
      const res = await onValidateRequest(payload);
      if (res) {
        setValidationResult({
          entryNumber: editingDraftId ? 'Draft' : 'New Transaction',
          result: res,
        });
      }
    } catch (err: unknown) {
      setFormErrorMsg(err instanceof Error ? err.message : 'Validation request failed');
    } finally {
      setIsValidating(false);
    }
  };

  const handleSaveEntry = async (postNow: boolean) => {
    if (!entryDate || !description.trim()) {
      setFormErrorMsg(t('validation.required', 'Please fill in Entry Date and Description.'));
      return;
    }

    if (lines.length < 2) {
      setFormErrorMsg(t('accounting.journal.minLines', 'At least two lines are required for double-entry.'));
      return;
    }

    for (let i = 0; i < lines.length; i++) {
      if (!lines[i].accountId) {
        setFormErrorMsg(t('accounting.journal.selectAccount', `Line ${i + 1}: Please select an account.`));
        return;
      }
      const dr = Number(lines[i].debitAmount) || 0;
      const cr = Number(lines[i].creditAmount) || 0;
      if (dr < 0 || cr < 0) {
        setFormErrorMsg(`Line ${i + 1}: Amounts cannot be negative.`);
        return;
      }
      if (dr === 0 && cr === 0) {
        setFormErrorMsg(t('accounting.journal.specifyAmount', `Line ${i + 1}: Must specify either debit or credit.`));
        return;
      }
    }

    if (postNow && !isBalanced) {
      setFormErrorMsg(
        t('accounting.journal.unbalancedError', 'Cannot post an unbalanced entry! Debits must equal Credits.')
      );
      return;
    }

    setSubmitting(true);
    setFormErrorMsg('');
    try {
      const payload = buildPayload(postNow);
      if (editingDraftId && onUpdateDraftEntry) {
        await onUpdateDraftEntry(editingDraftId, payload);
      } else {
        await onCreateEntry(payload);
      }
      setIsEditorOpen(false);
    } catch (err: unknown) {
      setFormErrorMsg(err instanceof Error ? err.message : 'Failed to save journal entry.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleValidateDraft = async (draft: JournalEntry) => {
    if (!onValidateEntry) return;
    setIsValidating(true);
    try {
      const res = await onValidateEntry(draft.id);
      if (res) {
        setValidationResult({
          entryNumber: draft.entryNumber,
          result: res,
        });
      }
    } catch (err: unknown) {
      alert(err instanceof Error ? err.message : 'Validation failed');
    } finally {
      setIsValidating(false);
    }
  };

  const handleConfirmReversal = async () => {
    if (!reversalTarget) return;
    setSubmitting(true);
    try {
      await onReverseEntry(reversalTarget.id, reversalReason.trim() || 'Correction');
      setReversalTarget(null);
      setReversalReason('');
    } catch (err: unknown) {
      alert(err instanceof Error ? err.message : 'Failed to reverse entry');
    } finally {
      setSubmitting(false);
    }
  };

  const handleConfirmDeleteDraft = async () => {
    if (!deleteTarget || !onDeleteDraftEntry) return;
    setSubmitting(true);
    try {
      await onDeleteDraftEntry(deleteTarget.id);
      setDeleteTarget(null);
    } catch (err: unknown) {
      alert(err instanceof Error ? err.message : 'Failed to delete draft');
    } finally {
      setSubmitting(false);
    }
  };

  // Filtered entries
  const filteredEntries = useMemo(() => {
    return entries.filter((e) => {
      // Status filter
      if (statusFilter !== 'ALL' && e.status !== statusFilter) return false;

      // Date range filter
      if (startDateFilter && e.entryDate < startDateFilter) return false;
      if (endDateFilter && e.entryDate > endDateFilter) return false;

      // Search query filter
      if (searchQuery.trim()) {
        const q = searchQuery.toLowerCase().trim();
        const matchesNumber = e.entryNumber.toLowerCase().includes(q);
        const matchesRef = e.referenceNumber?.toLowerCase().includes(q);
        const matchesDesc = e.description?.toLowerCase().includes(q);
        if (!matchesNumber && !matchesRef && !matchesDesc) return false;
      }

      return true;
    });
  }, [entries, statusFilter, startDateFilter, endDateFilter, searchQuery]);

  return (
    <div className="journal-entries-view">
      {/* Header */}
      <div className="view-header">
        <div>
          <h2>{t('accounting.journal.title', 'Journal Entries')}</h2>
          <p className="subtitle">
            {t(
              'accounting.journal.subtitle',
              'Double-entry audit trail ledger recording debits, credits, and financial transactions.'
            )}
          </p>
        </div>
        <div className="header-actions" style={{ display: 'flex', gap: '0.6rem', alignItems: 'center', flexWrap: 'wrap' }}>
          {onExport && (
            <ExportButtons
              onExport={(fmt) =>
                onExport('journal-entries', fmt, {
                  status: statusFilter !== 'ALL' ? statusFilter : undefined,
                  startDate: startDateFilter || undefined,
                  endDate: endDateFilter || undefined,
                })
              }
            />
          )}
          <button className="btn btn-primary" onClick={openNewEntryModal}>
            + {t('accounting.journal.newEntry', 'New Journal Entry')}
          </button>
        </div>
      </div>

      {/* Filter and Search Bar */}
      <div className="filter-bar" style={{ display: 'flex', flexWrap: 'wrap', gap: '1rem', alignItems: 'center', justifyContent: 'space-between', marginBottom: '1.25rem' }}>
        <div className="type-pills" style={{ display: 'flex', gap: '0.5rem' }}>
          {['ALL', 'POSTED', 'DRAFT', 'REVERSED'].map((st) => (
            <button
              key={st}
              className={`pill-btn ${statusFilter === st ? 'active' : ''}`}
              onClick={() => setStatusFilter(st)}
            >
              {st === 'ALL' ? t('all', 'All') : st}
            </button>
          ))}
        </div>

        <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap', alignItems: 'center' }}>
          <input
            type="text"
            className="form-control"
            style={{ width: '220px' }}
            placeholder={t('search', 'Search entry #, ref, memo…')}
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
          />
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.35rem' }}>
            <span className="text-muted" style={{ fontSize: '0.85rem' }}>{t('from', 'From')}:</span>
            <input
              type="date"
              className="form-control"
              style={{ width: '140px' }}
              value={startDateFilter}
              onChange={(e) => setStartDateFilter(e.target.value)}
            />
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.35rem' }}>
            <span className="text-muted" style={{ fontSize: '0.85rem' }}>{t('to', 'To')}:</span>
            <input
              type="date"
              className="form-control"
              style={{ width: '140px' }}
              value={endDateFilter}
              onChange={(e) => setEndDateFilter(e.target.value)}
            />
          </div>
          {(searchQuery || startDateFilter || endDateFilter) && (
            <button
              className="btn btn-sm btn-outline"
              onClick={() => {
                setSearchQuery('');
                setStartDateFilter('');
                setEndDateFilter('');
              }}
            >
              {t('clear', 'Clear')}
            </button>
          )}
        </div>
      </div>

      {/* Entries Table */}
      {loading ? (
        <div className="loading-spinner">{t('loading', 'Loading journal entries…')}</div>
      ) : (
        <div className="table-responsive">
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('accounting.table.date', 'Date')}</th>
                <th>{t('accounting.table.entryNo', 'Entry #')}</th>
                <th>{t('accounting.table.ref', 'Ref #')}</th>
                <th>{t('accounting.table.description', 'Description')}</th>
                <th className="text-right">{t('accounting.table.debit', 'Total Debit')}</th>
                <th className="text-right">{t('accounting.table.credit', 'Total Credit')}</th>
                <th>{t('accounting.table.status', 'Status')}</th>
                <th className="text-right">{t('accounting.table.actions', 'Actions')}</th>
              </tr>
            </thead>
            <tbody>
              {filteredEntries.length > 0 ? (
                filteredEntries.map((e) => (
                  <tr key={e.id}>
                    <td>{e.entryDate}</td>
                    <td className="font-mono font-bold">
                      {e.entryNumber}
                      {e.reversalOfEntryId && (
                        <div style={{ fontSize: '0.75rem', color: '#b45309', fontWeight: 'normal' }}>
                          ↪ {t('accounting.journal.reversalEntry', 'Reversal Entry')}
                        </div>
                      )}
                      {e.reversedByEntryId && (
                        <div style={{ fontSize: '0.75rem', color: '#dc2626', fontWeight: 'normal' }}>
                          ↩ {t('accounting.journal.reversed', 'Reversed')}
                        </div>
                      )}
                    </td>
                    <td>{e.referenceNumber || '—'}</td>
                    <td>{e.description || '—'}</td>
                    <td className="text-right font-mono font-bold">{formatCurrency(e.totalDebit)}</td>
                    <td className="text-right font-mono font-bold">{formatCurrency(e.totalCredit)}</td>
                    <td>
                      <span className={`badge badge-${e.status.toLowerCase()}`}>
                        {e.status}
                      </span>
                    </td>
                    <td className="text-right table-actions">
                      {/* View details */}
                      <button
                        className="btn-action"
                        onClick={() => setSelectedEntry(e)}
                        title={t('view', 'View Details')}
                      >
                        👁️
                      </button>

                      {/* Draft actions: Validate, Edit, Post, Delete */}
                      {e.status === 'DRAFT' && (
                        <>
                          <button
                            className="btn-action text-info"
                            onClick={() => handleValidateDraft(e)}
                            title={t('accounting.journal.validate', 'Validate Balance & Accounts')}
                          >
                            ⚖️
                          </button>
                          <button
                            className="btn-action"
                            onClick={() => openEditDraftModal(e)}
                            title={t('edit', 'Edit Draft')}
                          >
                            ✏️
                          </button>
                          <button
                            className="btn-action text-success"
                            onClick={() => onPostEntry(e.id)}
                            title={t('accounting.journal.post', 'Post to General Ledger')}
                          >
                            ✅
                          </button>
                          {onDeleteDraftEntry && (
                            <button
                              className="btn-action text-danger"
                              onClick={() => setDeleteTarget(e)}
                              title={t('delete', 'Delete Draft')}
                            >
                              🗑️
                            </button>
                          )}
                        </>
                      )}

                      {/* Posted action: Reverse */}
                      {e.status === 'POSTED' && !e.reversedByEntryId && (
                        <button
                          className="btn-action text-danger"
                          onClick={() => {
                            setReversalTarget(e);
                            setReversalReason('');
                          }}
                          title={t('accounting.journal.reverse', 'Reverse Posted Entry')}
                        >
                          ↩️
                        </button>
                      )}
                    </td>
                  </tr>
                ))
              ) : (
                <tr>
                  <td colSpan={8} className="text-center py-4 text-muted">
                    {t('accounting.journal.noEntriesFound', 'No journal entries found matching criteria.')}
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      )}

      {/* View Details Modal */}
      {selectedEntry && (
        <div className="modal-backdrop">
          <div className="modal-card modal-lg">
            <div className="modal-header">
              <h3>
                {selectedEntry.entryNumber} — {selectedEntry.description}
              </h3>
              <button className="btn-close" onClick={() => setSelectedEntry(null)}>
                ✕
              </button>
            </div>
            <div className="modal-body">
              <div className="entry-meta-grid" style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '1rem', padding: '1rem', background: '#f8fafc', borderRadius: '8px', border: '1px solid #e2e8f0' }}>
                <div>
                  <span className="text-muted">{t('accounting.table.date', 'Date')}: </span>
                  <strong>{selectedEntry.entryDate}</strong>
                </div>
                <div>
                  <span className="text-muted">{t('accounting.table.status', 'Status')}: </span>
                  <span className={`badge badge-${selectedEntry.status.toLowerCase()}`}>
                    {selectedEntry.status}
                  </span>
                </div>
                <div>
                  <span className="text-muted">{t('accounting.table.ref', 'Reference')}: </span>
                  <strong>{selectedEntry.referenceNumber || '—'}</strong>
                </div>
                {selectedEntry.postingDate && (
                  <div>
                    <span className="text-muted">{t('accounting.journal.postedAt', 'Posted At')}: </span>
                    <strong>{new Date(selectedEntry.postingDate).toLocaleString()}</strong>
                  </div>
                )}
                {selectedEntry.reversalOfEntryId && (
                  <div>
                    <span className="text-muted">{t('accounting.journal.reversalOf', 'Reversal of')}: </span>
                    <strong style={{ color: '#b45309' }}>Linked Entry</strong>
                  </div>
                )}
                {selectedEntry.reversedByEntryId && (
                  <div>
                    <span className="text-muted">{t('accounting.journal.reversedBy', 'Reversed by')}: </span>
                    <strong style={{ color: '#dc2626' }}>Linked Entry</strong>
                  </div>
                )}
              </div>

              <table className="data-table mt-4">
                <thead>
                  <tr>
                    <th>#</th>
                    <th>{t('accounting.coa.name', 'Account')}</th>
                    <th>{t('costCentre.label', 'Cost Centre')}</th>
                    <th>{t('accounting.table.description', 'Line Memo')}</th>
                    <th className="text-right">{t('accounting.table.debit', 'Debit')}</th>
                    <th className="text-right">{t('accounting.table.credit', 'Credit')}</th>
                  </tr>
                </thead>
                <tbody>
                  {selectedEntry.lines.map((l, idx) => (
                    <tr key={idx}>
                      <td>{idx + 1}</td>
                      <td>
                        <strong>{l.accountCode}</strong> — {l.accountName}
                      </td>
                      <td>
                        {l.costCentreCode ? (
                          <span>
                            {l.costCentreCode} - {l.costCentreName}
                            {l.costCentreActive === false && (
                              <span className="badge badge-reversed ml-1" style={{ fontSize: '0.7em' }}>
                                {t('inactive', 'Inactive')}
                              </span>
                            )}
                          </span>
                        ) : (
                          '—'
                        )}
                      </td>
                      <td>{l.description || '—'}</td>
                      <td className="text-right font-mono">
                        {l.debitAmount > 0 ? formatCurrency(l.debitAmount) : '—'}
                      </td>
                      <td className="text-right font-mono">
                        {l.creditAmount > 0 ? formatCurrency(l.creditAmount) : '—'}
                      </td>
                    </tr>
                  ))}
                </tbody>
                <tfoot>
                  <tr className="font-bold">
                    <td colSpan={4} className="text-right">
                      {t('total', 'Totals')}:
                    </td>
                    <td className="text-right font-mono">{formatCurrency(selectedEntry.totalDebit)}</td>
                    <td className="text-right font-mono">{formatCurrency(selectedEntry.totalCredit)}</td>
                  </tr>
                </tfoot>
              </table>
            </div>
            <div className="modal-footer" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <div>
                {selectedEntry.status === 'DRAFT' && (
                  <button
                    className="btn btn-outline"
                    onClick={() => {
                      const cur = selectedEntry;
                      setSelectedEntry(null);
                      handleValidateDraft(cur);
                    }}
                  >
                    ⚖️ {t('accounting.journal.validate', 'Validate')}
                  </button>
                )}
              </div>
              <div style={{ display: 'flex', gap: '0.5rem' }}>
                {selectedEntry.status === 'DRAFT' && (
                  <button
                    className="btn btn-primary"
                    onClick={async () => {
                      const curId = selectedEntry.id;
                      setSelectedEntry(null);
                      await onPostEntry(curId);
                    }}
                  >
                    ✅ {t('accounting.journal.post', 'Post Entry')}
                  </button>
                )}
                {selectedEntry.status === 'POSTED' && !selectedEntry.reversedByEntryId && (
                  <button
                    className="btn btn-danger"
                    onClick={() => {
                      const cur = selectedEntry;
                      setSelectedEntry(null);
                      setReversalTarget(cur);
                      setReversalReason('');
                    }}
                  >
                    ↩️ {t('accounting.journal.reverse', 'Reverse Entry')}
                  </button>
                )}
                <button className="btn btn-outline" onClick={() => setSelectedEntry(null)}>
                  {t('close', 'Close')}
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Create / Edit Journal Entry Modal */}
      {isEditorOpen && (
        <div className="modal-backdrop">
          <div className="modal-card modal-lg">
            <div className="modal-header">
              <h3>
                {editingDraftId
                  ? t('accounting.journal.editDraftTitle', 'Edit Draft Journal Entry')
                  : t('accounting.journal.newEntryTitle', 'Create Double-Entry Journal')}
              </h3>
              <button className="btn-close" onClick={() => setIsEditorOpen(false)}>
                ✕
              </button>
            </div>
            <div>
              <div className="modal-body">
                {formErrorMsg && <div className="alert alert-danger">{formErrorMsg}</div>}

                <div className="form-group-row">
                  <div className="form-group">
                    <label>{t('accounting.table.date', 'Entry Date')} *</label>
                    <input
                      type="date"
                      className="form-control"
                      value={entryDate}
                      onChange={(e) => setEntryDate(e.target.value)}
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
                      placeholder="e.g. INV-1002, CHQ-5541"
                    />
                  </div>
                </div>

                <div className="form-group">
                  <label>{t('accounting.table.description', 'Narration / Description')} *</label>
                  <input
                    type="text"
                    className="form-control"
                    value={description}
                    onChange={(e) => setDescription(e.target.value)}
                    placeholder="e.g. Purchase of inventory from vendor via bank transfer"
                    required
                  />
                </div>

                {/* Lines Section */}
                <div className="lines-section mt-4">
                  <div className="section-sub-header" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem' }}>
                    <h4>{t('accounting.journal.linesTitle', 'Journal Lines (Double-Entry Equilibrium)')}</h4>
                    <button type="button" className="btn btn-sm btn-outline" onClick={addLine}>
                      + {t('accounting.journal.addLine', 'Add Line')}
                    </button>
                  </div>

                  <table className="data-table line-editor-table">
                    <thead>
                      <tr>
                        <th style={{ width: '28%' }}>{t('accounting.coa.name', 'Account')} *</th>
                        <th style={{ width: '18%' }}>{t('costCentre.label', 'Cost Centre')}</th>
                        <th style={{ width: '18%' }}>{t('accounting.table.description', 'Line Memo')}</th>
                        <th style={{ width: '16%' }} className="text-right">
                          {t('accounting.table.debit', 'Debit')}
                        </th>
                        <th style={{ width: '16%' }} className="text-right">
                          {t('accounting.table.credit', 'Credit')}
                        </th>
                        <th style={{ width: '4%' }}></th>
                      </tr>
                    </thead>
                    <tbody>
                      {lines.map((line, idx) => (
                        <tr key={idx}>
                          <td>
                            <select
                              className="form-control"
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
                            <select
                              className="form-control"
                              aria-label={t('costCentre.label', 'Cost Centre')}
                              value={line.costCentreId}
                              onChange={(e) => handleLineChange(idx, 'costCentreId', e.target.value)}
                            >
                              <option value="">{t('costCentre.none', '— None —')}</option>
                              {costCentres.map((cc) => (
                                <option key={cc.id} value={cc.id}>
                                  {cc.code} - {cc.name}
                                </option>
                              ))}
                            </select>
                          </td>
                          <td>
                            <input
                              type="text"
                              className="form-control"
                              value={line.description}
                              onChange={(e) => handleLineChange(idx, 'description', e.target.value)}
                              placeholder="Memo (optional)"
                            />
                          </td>
                          <td>
                            <input
                              type="number"
                              step="0.01"
                              min="0"
                              className="form-control text-right"
                              value={line.debitAmount}
                              onChange={(e) => handleLineChange(idx, 'debitAmount', e.target.value)}
                              placeholder="0.00"
                            />
                          </td>
                          <td>
                            <input
                              type="number"
                              step="0.01"
                              min="0"
                              className="form-control text-right"
                              value={line.creditAmount}
                              onChange={(e) => handleLineChange(idx, 'creditAmount', e.target.value)}
                              placeholder="0.00"
                            />
                          </td>
                          <td className="text-center">
                            <button
                              type="button"
                              className="btn-action text-danger"
                              onClick={() => removeLine(idx)}
                              disabled={lines.length <= 2}
                              title="Remove Line"
                            >
                              ✕
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>

                  {/* Dynamic Balancing Footer */}
                  <div
                    className="dynamic-balance-card mt-3"
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                      padding: '1rem 1.25rem',
                      background: isBalanced ? '#f0fdf4' : '#fff7ed',
                      border: isBalanced ? '1px solid #bbf7d0' : '1px solid #ffedd5',
                      borderRadius: '8px',
                    }}
                  >
                    <div className="balance-metrics" style={{ display: 'flex', gap: '2rem' }}>
                      <div>
                        <span className="text-muted" style={{ fontSize: '0.85rem' }}>{t('accounting.table.debit', 'Total Debit')}: </span>
                        <strong className="font-mono">{formatCurrency(totalDebit)}</strong>
                      </div>
                      <div>
                        <span className="text-muted" style={{ fontSize: '0.85rem' }}>{t('accounting.table.credit', 'Total Credit')}: </span>
                        <strong className="font-mono">{formatCurrency(totalCredit)}</strong>
                      </div>
                      <div>
                        <span className="text-muted" style={{ fontSize: '0.85rem' }}>{t('difference', 'Difference')}: </span>
                        <strong className={`font-mono ${isBalanced ? 'text-success' : 'text-danger'}`}>
                          {formatCurrency(difference)}
                        </strong>
                      </div>
                    </div>
                    <div>
                      {isBalanced ? (
                        <span className="badge badge-posted font-bold" style={{ background: '#16a34a', color: '#fff', padding: '0.4rem 0.8rem', borderRadius: '4px' }}>
                          ✓ {t('accounting.journal.balanced', 'Balanced (Equilibrium Verified)')}
                        </span>
                      ) : (
                        <span className="badge font-bold" style={{ background: '#ea580c', color: '#fff', padding: '0.4rem 0.8rem', borderRadius: '4px' }}>
                          ⚠ {t('accounting.journal.unbalanced', 'Out of Balance')}
                        </span>
                      )}
                    </div>
                  </div>
                </div>
              </div>

              <div className="modal-footer" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <button
                  type="button"
                  className="btn btn-outline"
                  onClick={handleValidateForm}
                  disabled={isValidating}
                >
                  ⚖️ {isValidating ? t('loading', 'Validating…') : t('accounting.journal.validate', 'Validate Draft')}
                </button>
                <div style={{ display: 'flex', gap: '0.75rem' }}>
                  <button
                    type="button"
                    className="btn btn-outline"
                    onClick={() => setIsEditorOpen(false)}
                  >
                    {t('cancel', 'Cancel')}
                  </button>
                  <button
                    type="button"
                    className="btn btn-secondary"
                    onClick={() => handleSaveEntry(false)}
                    disabled={submitting}
                    style={{ background: '#f1f5f9', color: '#334155', border: '1px solid #cbd5e1' }}
                  >
                    💾 {t('accounting.journal.saveDraft', 'Save as Draft')}
                  </button>
                  <button
                    type="button"
                    className="btn btn-primary"
                    onClick={() => handleSaveEntry(true)}
                    disabled={submitting || !isBalanced}
                    title={!isBalanced ? 'Debits and Credits must balance to post' : ''}
                  >
                    {submitting ? t('loading', 'Posting…') : `✅ ${t('accounting.journal.recordAndPost', 'Post Entry')}`}
                  </button>
                </div>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Validation Result Modal */}
      {validationResult && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <div className="modal-header">
              <h3>
                {t('accounting.journal.validationReport', 'Validation Report')} — {validationResult.entryNumber}
              </h3>
              <button className="btn-close" onClick={() => setValidationResult(null)}>
                ✕
              </button>
            </div>
            <div className="modal-body">
              <div
                style={{
                  padding: '1rem',
                  borderRadius: '6px',
                  marginBottom: '1rem',
                  background: validationResult.result.valid ? '#f0fdf4' : '#fef2f2',
                  border: validationResult.result.valid ? '1px solid #bbf7d0' : '1px solid #fecaca',
                }}
              >
                <strong>
                  {validationResult.result.valid
                    ? `✓ ${t('accounting.journal.validStatus', 'Entry satisfies all double-entry and organization accounting rules!')}`
                    : `✕ ${t('accounting.journal.invalidStatus', 'Double-entry validation failed. Please address the errors below.')}`}
                </strong>
              </div>

              <div className="balance-metrics" style={{ display: 'flex', gap: '1.5rem', marginBottom: '1rem', padding: '0.75rem', background: '#f8fafc', borderRadius: '6px' }}>
                <div>{t('accounting.table.debit', 'Debit')}: <strong className="font-mono">{formatCurrency(validationResult.result.totalDebit)}</strong></div>
                <div>{t('accounting.table.credit', 'Credit')}: <strong className="font-mono">{formatCurrency(validationResult.result.totalCredit)}</strong></div>
                <div>{t('difference', 'Diff')}: <strong className={`font-mono ${validationResult.result.balanced ? 'text-success' : 'text-danger'}`}>{formatCurrency(validationResult.result.difference)}</strong></div>
              </div>

              {validationResult.result.errors && validationResult.result.errors.length > 0 && (
                <div style={{ marginTop: '0.75rem' }}>
                  <h5 style={{ color: '#dc2626', marginBottom: '0.5rem' }}>{t('errors', 'Errors')}:</h5>
                  <ul style={{ paddingLeft: '1.25rem', color: '#b91c1c' }}>
                    {validationResult.result.errors.map((err, i) => (
                      <li key={i}>{err}</li>
                    ))}
                  </ul>
                </div>
              )}

              {validationResult.result.warnings && validationResult.result.warnings.length > 0 && (
                <div style={{ marginTop: '0.75rem' }}>
                  <h5 style={{ color: '#d97706', marginBottom: '0.5rem' }}>{t('warnings', 'Warnings')}:</h5>
                  <ul style={{ paddingLeft: '1.25rem', color: '#b45309' }}>
                    {validationResult.result.warnings.map((w, i) => (
                      <li key={i}>{w}</li>
                    ))}
                  </ul>
                </div>
              )}
            </div>
            <div className="modal-footer">
              <button className="btn btn-primary" onClick={() => setValidationResult(null)}>
                {t('ok', 'OK')}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Reversal Confirmation Modal */}
      {reversalTarget && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <div className="modal-header">
              <h3>
                {t('accounting.journal.reverseTitle', 'Reverse Entry')} — {reversalTarget.entryNumber}
              </h3>
              <button className="btn-close" onClick={() => setReversalTarget(null)}>
                ✕
              </button>
            </div>
            <div className="modal-body">
              <p style={{ lineHeight: '1.6' }}>
                {t(
                  'accounting.journal.reverseConfirm',
                  'In accordance with double-entry accounting integrity, posted entries cannot be physically deleted. This action will create an atomic mirrored reversal entry with swapped debits and credits, nullifying the balance impact and marking the original entry as REVERSED.'
                )}
              </p>
              <div className="form-group mt-3">
                <label>{t('accounting.journal.reversalReason', 'Reason for Reversal')} *</label>
                <input
                  type="text"
                  className="form-control"
                  value={reversalReason}
                  onChange={(e) => setReversalReason(e.target.value)}
                  placeholder="e.g. Data entry error, Wrong account credited, Client cancellation"
                  required
                />
              </div>
            </div>
            <div className="modal-footer">
              <button className="btn btn-outline" onClick={() => setReversalTarget(null)}>
                {t('cancel', 'Cancel')}
              </button>
              <button
                className="btn btn-danger"
                onClick={handleConfirmReversal}
                disabled={submitting || !reversalReason.trim()}
              >
                {submitting ? t('loading', 'Reversing…') : t('confirm', 'Confirm Reversal')}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Delete Draft Confirmation Modal */}
      {deleteTarget && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <div className="modal-header">
              <h3>{t('deleteDraft', 'Delete Draft Entry')} — {deleteTarget.entryNumber}</h3>
              <button className="btn-close" onClick={() => setDeleteTarget(null)}>
                ✕
              </button>
            </div>
            <div className="modal-body">
              <p>
                {t(
                  'accounting.journal.deleteDraftConfirm',
                  'Are you sure you want to delete this draft journal entry? This action cannot be undone.'
                )}
              </p>
            </div>
            <div className="modal-footer">
              <button className="btn btn-outline" onClick={() => setDeleteTarget(null)}>
                {t('cancel', 'Cancel')}
              </button>
              <button
                className="btn btn-danger"
                onClick={handleConfirmDeleteDraft}
                disabled={submitting}
              >
                {submitting ? t('loading', 'Deleting…') : t('delete', 'Delete')}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
