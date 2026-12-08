import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useApi } from '../../hooks/useApi';
import { Customer, Supplier } from '../../types/accounting';
import {
  ArApAllocationResponse,
  ArApAvailableSourceDto,
  ArApOpenTargetDto,
  ArApPartySettlementSummaryDto,
  ArApPartyType,
  PaginatedResponse,
} from '../../types/arap';

interface ArApSettlementViewProps {
  organizationId: string;
  currencySymbol: string;
  canManage: boolean;
  customers: Customer[];
  suppliers: Supplier[];
}

const todayIso = () => new Date().toISOString().slice(0, 10);

const formatInr = (val: number | undefined | null, symbol = '₹') => {
  const num = typeof val === 'number' && !Number.isNaN(val) ? val : 0;
  return `${symbol}${num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
};

export const ArApSettlementView: React.FC<ArApSettlementViewProps> = ({
  organizationId,
  currencySymbol,
  canManage,
  customers,
  suppliers,
}) => {
  const { t } = useTranslation();
  const { request } = useApi();

  const [partyType, setPartyType] = useState<ArApPartyType>('CUSTOMER');
  const [partyId, setPartyId] = useState<string>('');
  const [allocPage, setAllocPage] = useState<number>(0);

  const [loading, setLoading] = useState<boolean>(false);
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const [summary, setSummary] = useState<ArApPartySettlementSummaryDto | null>(null);
  const [sources, setSources] = useState<ArApAvailableSourceDto[]>([]);
  const [targets, setTargets] = useState<ArApOpenTargetDto[]>([]);
  const [allocations, setAllocations] = useState<PaginatedResponse<ArApAllocationResponse> | null>(null);

  const [selectedSourceId, setSelectedSourceId] = useState<string>('');
  const [selectedTargetId, setSelectedTargetId] = useState<string>('');
  const [allocAmount, setAllocAmount] = useState<string>('');
  const [allocDate, setAllocDate] = useState<string>(todayIso());

  const [reversingAlloc, setReversingAlloc] = useState<ArApAllocationResponse | null>(null);
  const [reverseReason, setReverseReason] = useState<string>('');
  const [reverseDate, setReverseDate] = useState<string>(todayIso());

  const partyOptions = partyType === 'CUSTOMER' ? customers : suppliers;

  useEffect(() => {
    if (partyOptions.length > 0 && !partyOptions.some((p) => p.id === partyId)) {
      setPartyId(partyOptions[0].id);
      setAllocPage(0);
    } else if (partyOptions.length === 0) {
      setPartyId('');
    }
  }, [partyType, partyOptions, partyId]);

  const loadPartySettlementData = useCallback(async () => {
    if (!organizationId || !partyId) {
      setSummary(null);
      setSources([]);
      setTargets([]);
      setAllocations(null);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const baseParams = `organizationId=${organizationId}&partyType=${partyType}&partyId=${partyId}`;
      const [sumRes, srcRes, tgtRes, histRes] = await Promise.all([
        request('GET', `/api/accounting/ar-ap/party-summary?${baseParams}`),
        request('GET', `/api/accounting/ar-ap/available-sources?${baseParams}`),
        request('GET', `/api/accounting/ar-ap/open-targets?${baseParams}`),
        request('GET', `/api/accounting/ar-ap/allocations?${baseParams}&page=${allocPage}&size=10`),
      ]);
      setSummary(sumRes);
      setSources(srcRes || []);
      setTargets(tgtRes || []);
      setAllocations(histRes);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.arAp.settlement.loadError', 'Failed to load settlement workbench.'));
    } finally {
      setLoading(false);
    }
  }, [organizationId, partyType, partyId, allocPage, request, t]);

  useEffect(() => {
    loadPartySettlementData();
  }, [loadPartySettlementData]);

  const selectedSource = sources.find((s) => s.sourceId === selectedSourceId) || null;
  const selectedTarget = targets.find((tg) => tg.documentId === selectedTargetId) || null;

  useEffect(() => {
    if (selectedSource && selectedTarget) {
      const suggested = Math.min(selectedSource.availableAmount, selectedTarget.outstandingAmount);
      setAllocAmount(suggested > 0 ? String(suggested) : '');
    }
  }, [selectedSourceId, selectedTargetId, selectedSource, selectedTarget]);

  const handleCreateAllocation = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!canManage || !selectedSource || !selectedTarget) return;
    const amt = Number(allocAmount);
    if (!Number.isFinite(amt) || amt <= 0) {
      setError(t('accounting.arAp.settlement.invalidAmount', 'Enter a positive allocation amount.'));
      return;
    }
    if (amt > selectedSource.availableAmount) {
      setError(t('accounting.arAp.settlement.exceedsSource', 'Allocation amount exceeds available source balance.'));
      return;
    }
    if (amt > selectedTarget.outstandingAmount) {
      setError(t('accounting.arAp.settlement.exceedsTarget', 'Allocation amount exceeds target outstanding balance.'));
      return;
    }

    setSubmitting(true);
    setError(null);
    setSuccessMsg(null);
    try {
      const created: ArApAllocationResponse = await request(
        'POST',
        `/api/accounting/ar-ap/allocations?organizationId=${organizationId}`,
        {
          partyType,
          partyId,
          sourceType: selectedSource.sourceType,
          sourceId: selectedSource.sourceId,
          targetDocumentId: selectedTarget.documentId,
          allocatedAmount: amt,
          allocationDate: allocDate,
        }
      );
      setSuccessMsg(
        t('accounting.arAp.settlement.allocSuccess', 'Allocation recorded') +
          `: ${formatInr(created.allocatedAmount, currencySymbol)} (${selectedSource.documentOrVoucherNumber} → ${selectedTarget.documentNumber})`
      );
      setSelectedSourceId('');
      setSelectedTargetId('');
      setAllocAmount('');
      await loadPartySettlementData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.arAp.settlement.allocError', 'Allocation failed.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleConfirmReversal = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!canManage || !reversingAlloc) return;
    if (!reverseReason.trim()) {
      setError(t('accounting.arAp.settlement.reasonRequired', 'Reversal reason is required.'));
      return;
    }
    setSubmitting(true);
    setError(null);
    setSuccessMsg(null);
    try {
      await request(
        'POST',
        `/api/accounting/ar-ap/allocations/${reversingAlloc.id}/reverse?organizationId=${organizationId}`,
        { reason: reverseReason.trim(), reversalDate: reverseDate }
      );
      setSuccessMsg(t('accounting.arAp.settlement.reverseSuccess', 'Allocation reversed and balances restored.'));
      setReversingAlloc(null);
      setReverseReason('');
      await loadPartySettlementData();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('accounting.arAp.settlement.reverseError', 'Reversal failed.'));
    } finally {
      setSubmitting(false);
    }
  };

  const todayStr = todayIso();

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '1.25rem' }}>
      <div style={{ display: 'flex', flexWrap: 'wrap', justifyContent: 'space-between', alignItems: 'center', gap: '1rem' }}>
        <div>
          <h2 style={{ margin: 0, fontSize: '1.35rem', color: '#111827' }}>
            {t('accounting.arAp.settlement.title', 'AR/AP Settlement & Advance Management')}
          </h2>
          <p style={{ margin: '0.25rem 0 0', fontSize: '0.875rem', color: '#6B7280' }}>
            {t('accounting.arAp.settlement.subtitle', 'Allocate customer receipts, supplier payments, and Credit Notes against open invoices and bills.')}
          </p>
        </div>

        <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
          <button
            type="button"
            onClick={() => { setPartyType('CUSTOMER'); setSelectedSourceId(''); setSelectedTargetId(''); }}
            style={{
              padding: '0.45rem 0.9rem',
              borderRadius: '8px',
              border: '1px solid #FF6600',
              background: partyType === 'CUSTOMER' ? '#FF6600' : '#FFFFFF',
              color: partyType === 'CUSTOMER' ? '#FFFFFF' : '#FF6600',
              fontWeight: 600,
              cursor: 'pointer',
            }}
          >
            {t('accounting.arAp.settlement.customerMode', 'Customers (AR)')}
          </button>
          <button
            type="button"
            onClick={() => { setPartyType('SUPPLIER'); setSelectedSourceId(''); setSelectedTargetId(''); }}
            style={{
              padding: '0.45rem 0.9rem',
              borderRadius: '8px',
              border: '1px solid #FF6600',
              background: partyType === 'SUPPLIER' ? '#FF6600' : '#FFFFFF',
              color: partyType === 'SUPPLIER' ? '#FFFFFF' : '#FF6600',
              fontWeight: 600,
              cursor: 'pointer',
            }}
          >
            {t('accounting.arAp.settlement.supplierMode', 'Suppliers (AP)')}
          </button>

          <select
            aria-label={t('accounting.arAp.settlement.selectParty', 'Select Party')}
            value={partyId}
            onChange={(e) => { setPartyId(e.target.value); setAllocPage(0); setSelectedSourceId(''); setSelectedTargetId(''); }}
            style={{ padding: '0.45rem 0.7rem', borderRadius: '6px', border: '1px solid #D1D5DB', minWidth: '210px' }}
          >
            {partyOptions.length === 0 && (
              <option value="">{t('accounting.arAp.settlement.noParties', 'No parties available')}</option>
            )}
            {partyOptions.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name}
              </option>
            ))}
          </select>
        </div>
      </div>

      {!canManage && (
        <div style={{ padding: '0.7rem 1rem', borderRadius: '8px', background: '#FFFBEB', border: '1px solid #FDE68A', color: '#92400E', fontSize: '0.85rem' }}>
          {t('accounting.arAp.settlement.readOnlyNotice', 'Read-only mode: Only OWNER or ADMIN users can create or reverse AR/AP allocations.')}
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

      {loading && (
        <div style={{ padding: '1rem', textAlign: 'center', color: '#6B7280' }}>
          {t('accounting.arAp.loading', 'Loading AR/AP data...')}
        </div>
      )}

      {!loading && summary && (
        <>
          {/* Summary KPIs */}
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(175px, 1fr))', gap: '0.85rem' }}>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderTop: '3px solid #FF6600', borderRadius: '10px', padding: '0.85rem' }}>
              <div style={{ fontSize: '0.75rem', color: '#6B7280', fontWeight: 600 }}>{t('accounting.arAp.settlement.openTargetsTotal', 'Open Targets')}</div>
              <div style={{ fontSize: '1.25rem', fontWeight: 700, marginTop: '0.2rem' }}>{formatInr(summary.totalOpenTargetOutstanding, currencySymbol)}</div>
            </div>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '0.85rem' }}>
              <div style={{ fontSize: '0.75rem', color: '#6B7280', fontWeight: 600 }}>{t('accounting.arAp.settlement.unallocatedAdvances', 'Unallocated Advances')}</div>
              <div style={{ fontSize: '1.25rem', fontWeight: 700, color: '#059669', marginTop: '0.2rem' }}>{formatInr(summary.totalUnallocatedAdvances, currencySymbol)}</div>
            </div>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '0.85rem' }}>
              <div style={{ fontSize: '0.75rem', color: '#6B7280', fontWeight: 600 }}>{t('accounting.arAp.settlement.availableCn', 'Available Credit Notes')}</div>
              <div style={{ fontSize: '1.25rem', fontWeight: 700, color: '#C2410C', marginTop: '0.2rem' }}>{formatInr(summary.totalAvailableCreditNotes, currencySymbol)}</div>
            </div>
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '0.85rem' }}>
              <div style={{ fontSize: '0.75rem', color: '#6B7280', fontWeight: 600 }}>{t('accounting.arAp.settlement.netOpen', 'Net Open Balance')}</div>
              <div style={{ fontSize: '1.25rem', fontWeight: 700, marginTop: '0.2rem' }}>{formatInr(summary.netOpenBalance, currencySymbol)}</div>
            </div>
          </div>

          {/* Available Sources & Open Targets */}
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(340px, 1fr))', gap: '1rem' }}>
            {/* Sources */}
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1rem', overflowX: 'auto' }}>
              <h3 style={{ margin: '0 0 0.65rem', fontSize: '0.98rem' }}>
                {t('accounting.arAp.settlement.availableSourcesTitle', 'Available Sources (Advances & Credit Notes)')}
              </h3>
              {sources.length === 0 ? (
                <div style={{ color: '#6B7280', fontSize: '0.85rem' }}>{t('accounting.arAp.settlement.noSources', 'No unallocated receipts, payments, or Credit Notes.')}</div>
              ) : (
                <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.82rem' }}>
                  <thead>
                    <tr style={{ borderBottom: '2px solid #E5E7EB', textAlign: 'left' }}>
                      <th style={{ padding: '0.4rem' }}>{t('accounting.arAp.settlement.refCol', 'Reference')}</th>
                      <th style={{ padding: '0.4rem', textAlign: 'right' }}>{t('accounting.arAp.cols.original', 'Original')}</th>
                      <th style={{ padding: '0.4rem', textAlign: 'right' }}>{t('accounting.arAp.cols.allocated', 'Allocated')}</th>
                      <th style={{ padding: '0.4rem', textAlign: 'right' }}>{t('accounting.arAp.settlement.availableCol', 'Available')}</th>
                      {canManage && <th style={{ padding: '0.4rem' }}>{t('accounting.arAp.settlement.selectCol', 'Select')}</th>}
                    </tr>
                  </thead>
                  <tbody>
                    {sources.map((s) => (
                      <tr key={s.sourceId} style={{ borderBottom: '1px solid #F3F4F6', background: selectedSourceId === s.sourceId ? '#FFF7ED' : undefined }}>
                        <td style={{ padding: '0.4rem' }}>
                          <div style={{ fontWeight: 600 }}>{s.documentOrVoucherNumber}</div>
                          <div style={{ fontSize: '0.73rem', color: '#6B7280' }}>{s.sourceType} • {s.sourceDate}</div>
                        </td>
                        <td style={{ padding: '0.4rem', textAlign: 'right' }}>{formatInr(s.totalAmount, currencySymbol)}</td>
                        <td style={{ padding: '0.4rem', textAlign: 'right' }}>{formatInr(s.allocatedAmount, currencySymbol)}</td>
                        <td style={{ padding: '0.4rem', textAlign: 'right', fontWeight: 600, color: '#059669' }}>{formatInr(s.availableAmount, currencySymbol)}</td>
                        {canManage && (
                          <td style={{ padding: '0.4rem' }}>
                            <button
                              type="button"
                              onClick={() => setSelectedSourceId(s.sourceId)}
                              style={{ padding: '0.25rem 0.55rem', borderRadius: '6px', border: '1px solid #FF6600', background: selectedSourceId === s.sourceId ? '#FF6600' : '#FFFFFF', color: selectedSourceId === s.sourceId ? '#FFFFFF' : '#FF6600', cursor: 'pointer', fontSize: '0.75rem' }}
                            >
                              {t('accounting.arAp.settlement.useSource', 'Use')}
                            </button>
                          </td>
                        )}
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </div>

            {/* Targets */}
            <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1rem', overflowX: 'auto' }}>
              <h3 style={{ margin: '0 0 0.65rem', fontSize: '0.98rem' }}>
                {t('accounting.arAp.settlement.openTargetsTitle', 'Open Targets (Invoices / Bills / Debit Notes)')}
              </h3>
              {targets.length === 0 ? (
                <div style={{ color: '#6B7280', fontSize: '0.85rem' }}>{t('accounting.arAp.settlement.noTargets', 'No open target documents.')}</div>
              ) : (
                <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.82rem' }}>
                  <thead>
                    <tr style={{ borderBottom: '2px solid #E5E7EB', textAlign: 'left' }}>
                      <th style={{ padding: '0.4rem' }}>{t('accounting.arAp.cols.docNumber', 'Document #')}</th>
                      <th style={{ padding: '0.4rem', textAlign: 'right' }}>{t('accounting.arAp.cols.original', 'Original')}</th>
                      <th style={{ padding: '0.4rem', textAlign: 'right' }}>{t('accounting.arAp.cols.outstanding', 'Outstanding')}</th>
                      <th style={{ padding: '0.4rem' }}>{t('accounting.arAp.cols.dueDate', 'Due Date')}</th>
                      {canManage && <th style={{ padding: '0.4rem' }}>{t('accounting.arAp.settlement.selectCol', 'Select')}</th>}
                    </tr>
                  </thead>
                  <tbody>
                    {targets.map((tg) => {
                      const effDue = tg.dueDate || tg.documentDate;
                      const isOverdue = effDue < todayStr;
                      return (
                        <tr key={tg.documentId} style={{ borderBottom: '1px solid #F3F4F6', background: selectedTargetId === tg.documentId ? '#FFF7ED' : undefined }}>
                          <td style={{ padding: '0.4rem' }}>
                            <div style={{ fontWeight: 600 }}>{tg.documentNumber}</div>
                            <div style={{ fontSize: '0.73rem', color: '#6B7280' }}>{tg.documentType}{tg.reverseCharge ? ' • RCM' : ''}</div>
                          </td>
                          <td style={{ padding: '0.4rem', textAlign: 'right' }}>{formatInr(tg.authoritativePartyAmount, currencySymbol)}</td>
                          <td style={{ padding: '0.4rem', textAlign: 'right', fontWeight: 600 }}>{formatInr(tg.outstandingAmount, currencySymbol)}</td>
                          <td style={{ padding: '0.4rem', color: isOverdue ? '#DC2626' : '#374151' }}>
                            {effDue} {isOverdue ? `(${t('accounting.arAp.status.overdue', 'Overdue')})` : ''}
                          </td>
                          {canManage && (
                            <td style={{ padding: '0.4rem' }}>
                              <button
                                type="button"
                                onClick={() => setSelectedTargetId(tg.documentId)}
                                style={{ padding: '0.25rem 0.55rem', borderRadius: '6px', border: '1px solid #FF6600', background: selectedTargetId === tg.documentId ? '#FF6600' : '#FFFFFF', color: selectedTargetId === tg.documentId ? '#FFFFFF' : '#FF6600', cursor: 'pointer', fontSize: '0.75rem' }}
                              >
                                {t('accounting.arAp.settlement.settleTarget', 'Settle')}
                              </button>
                            </td>
                          )}
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              )}
            </div>
          </div>

          {/* Manual Allocation Form (OWNER / ADMIN only) */}
          {canManage && (
            <form
              onSubmit={handleCreateAllocation}
              style={{ background: '#FFF7ED', border: '1px solid #FED7AA', borderRadius: '10px', padding: '1rem', display: 'flex', flexWrap: 'wrap', gap: '0.85rem', alignItems: 'flex-end' }}
            >
              <div style={{ flex: '1 1 200px' }}>
                <div style={{ fontSize: '0.75rem', fontWeight: 600, color: '#9A3412' }}>{t('accounting.arAp.settlement.selectedSource', 'Selected Source')}</div>
                <div style={{ fontSize: '0.88rem', fontWeight: 600 }}>
                  {selectedSource ? `${selectedSource.documentOrVoucherNumber} (${formatInr(selectedSource.availableAmount, currencySymbol)})` : t('accounting.arAp.settlement.noneSelected', 'Select a source above')}
                </div>
              </div>
              <div style={{ flex: '1 1 200px' }}>
                <div style={{ fontSize: '0.75rem', fontWeight: 600, color: '#9A3412' }}>{t('accounting.arAp.settlement.selectedTarget', 'Selected Target')}</div>
                <div style={{ fontSize: '0.88rem', fontWeight: 600 }}>
                  {selectedTarget ? `${selectedTarget.documentNumber} (${formatInr(selectedTarget.outstandingAmount, currencySymbol)})` : t('accounting.arAp.settlement.noneSelectedTarget', 'Select a target above')}
                </div>
              </div>
              <div style={{ display: 'flex', flexDirection: 'column', gap: '0.2rem' }}>
                <label htmlFor="alloc-amount-input" style={{ fontSize: '0.75rem', fontWeight: 600 }}>
                  {t('accounting.arAp.settlement.amountLabel', 'Allocation Amount')}
                </label>
                <input
                  id="alloc-amount-input"
                  type="number"
                  step="0.0001"
                  min="0.0001"
                  value={allocAmount}
                  onChange={(e) => setAllocAmount(e.target.value)}
                  style={{ padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #D1D5DB', width: '150px' }}
                />
              </div>
              <div style={{ display: 'flex', flexDirection: 'column', gap: '0.2rem' }}>
                <label htmlFor="alloc-date-input" style={{ fontSize: '0.75rem', fontWeight: 600 }}>
                  {t('accounting.arAp.settlement.dateLabel', 'Allocation Date')}
                </label>
                <input
                  id="alloc-date-input"
                  type="date"
                  value={allocDate}
                  onChange={(e) => setAllocDate(e.target.value || todayIso())}
                  style={{ padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}
                />
              </div>
              <button
                type="submit"
                disabled={submitting || !selectedSource || !selectedTarget}
                style={{ padding: '0.5rem 1.1rem', borderRadius: '8px', border: 'none', background: '#FF6600', color: '#FFFFFF', fontWeight: 600, cursor: 'pointer' }}
              >
                {t('accounting.arAp.settlement.confirmAlloc', 'Confirm Allocation')}
              </button>
            </form>
          )}

          {/* Allocation History & Reversal */}
          <div style={{ background: '#FFFFFF', border: '1px solid #E5E7EB', borderRadius: '10px', padding: '1rem', overflowX: 'auto' }}>
            <h3 style={{ margin: '0 0 0.65rem', fontSize: '0.98rem' }}>
              {t('accounting.arAp.detail.history', 'Settlement Allocation History')}
            </h3>
            {!allocations || allocations.content.length === 0 ? (
              <div style={{ color: '#6B7280', fontSize: '0.85rem' }}>{t('accounting.arAp.detail.noHistory', 'No allocation history recorded.')}</div>
            ) : (
              <>
                <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.82rem' }}>
                  <thead>
                    <tr style={{ borderBottom: '2px solid #E5E7EB', textAlign: 'left' }}>
                      <th style={{ padding: '0.45rem' }}>{t('accounting.arAp.detail.date', 'Date')}</th>
                      <th style={{ padding: '0.45rem' }}>{t('accounting.arAp.detail.source', 'Source')}</th>
                      <th style={{ padding: '0.45rem', textAlign: 'right' }}>{t('accounting.arAp.detail.amount', 'Amount')}</th>
                      <th style={{ padding: '0.45rem' }}>{t('accounting.arAp.detail.status', 'Status')}</th>
                      <th style={{ padding: '0.45rem' }}>{t('accounting.arAp.settlement.reasonCol', 'Reversal Reason')}</th>
                      {canManage && <th style={{ padding: '0.45rem' }}>{t('accounting.arAp.cols.actions', 'Action')}</th>}
                    </tr>
                  </thead>
                  <tbody>
                    {allocations.content.map((a) => (
                      <tr key={a.id} style={{ borderBottom: '1px solid #F3F4F6' }}>
                        <td style={{ padding: '0.45rem' }}>{a.allocationDate}</td>
                        <td style={{ padding: '0.45rem' }}>{a.sourceType}</td>
                        <td style={{ padding: '0.45rem', textAlign: 'right', fontWeight: 600 }}>{formatInr(a.allocatedAmount, currencySymbol)}</td>
                        <td style={{ padding: '0.45rem' }}>
                          <span style={{
                            padding: '0.12rem 0.45rem',
                            borderRadius: '999px',
                            fontSize: '0.73rem',
                            fontWeight: 600,
                            background: a.status === 'ACTIVE' ? '#ECFDF5' : '#F3F4F6',
                            color: a.status === 'ACTIVE' ? '#065F46' : '#4B5563',
                          }}>
                            {a.status}
                          </span>
                        </td>
                        <td style={{ padding: '0.45rem', color: '#6B7280' }}>{a.reversalReason || '—'}</td>
                        {canManage && (
                          <td style={{ padding: '0.45rem' }}>
                            {a.status === 'ACTIVE' && (
                              <button
                                type="button"
                                onClick={() => { setReversingAlloc(a); setReverseReason(''); setReverseDate(todayIso()); }}
                                style={{ padding: '0.25rem 0.55rem', borderRadius: '6px', border: '1px solid #DC2626', background: '#FFFFFF', color: '#DC2626', cursor: 'pointer', fontSize: '0.75rem' }}
                              >
                                {t('accounting.arAp.settlement.reverseBtn', 'Reverse')}
                              </button>
                            )}
                          </td>
                        )}
                      </tr>
                    ))}
                  </tbody>
                </table>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '0.75rem', fontSize: '0.8rem', color: '#6B7280' }}>
                  <span>{t('accounting.arAp.pagination.showing', 'Page')} {allocations.page + 1} / {Math.max(1, allocations.totalPages)}</span>
                  <div style={{ display: 'flex', gap: '0.4rem' }}>
                    <button type="button" disabled={allocations.page <= 0} onClick={() => setAllocPage((v) => Math.max(0, v - 1))}>
                      {t('accounting.arAp.pagination.prev', 'Previous')}
                    </button>
                    <button type="button" disabled={allocations.last} onClick={() => setAllocPage((v) => v + 1)}>
                      {t('accounting.arAp.pagination.next', 'Next')}
                    </button>
                  </div>
                </div>
              </>
            )}
          </div>
        </>
      )}

      {/* Reversal Confirmation Modal */}
      {reversingAlloc && (
        <div
          role="dialog"
          aria-modal="true"
          style={{ position: 'fixed', inset: 0, background: 'rgba(17, 24, 39, 0.45)', display: 'flex', alignItems: 'center', justifyContent: 'center', padding: '1rem', zIndex: 60 }}
        >
          <form
            onSubmit={handleConfirmReversal}
            style={{ background: '#FFFFFF', borderRadius: '12px', maxWidth: '460px', width: '100%', padding: '1.25rem', display: 'flex', flexDirection: 'column', gap: '0.85rem' }}
          >
            <h3 style={{ margin: 0 }}>{t('accounting.arAp.settlement.reverseTitle', 'Confirm Allocation Reversal')}</h3>
            <p style={{ margin: 0, fontSize: '0.85rem', color: '#4B5563' }}>
              {t('accounting.arAp.settlement.reversePrompt', 'Reversing this allocation restores the source available balance and target outstanding balance.')} ({formatInr(reversingAlloc.allocatedAmount, currencySymbol)})
            </p>
            <div>
              <label htmlFor="reverse-reason-input" style={{ fontSize: '0.78rem', fontWeight: 600 }}>
                {t('accounting.arAp.settlement.reasonCol', 'Reversal Reason')} *
              </label>
              <input
                id="reverse-reason-input"
                type="text"
                required
                value={reverseReason}
                onChange={(e) => setReverseReason(e.target.value)}
                style={{ width: '100%', padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #D1D5DB', marginTop: '0.2rem' }}
              />
            </div>
            <div>
              <label htmlFor="reverse-date-input" style={{ fontSize: '0.78rem', fontWeight: 600 }}>
                {t('accounting.arAp.settlement.reverseDateLabel', 'Reversal Date')}
              </label>
              <input
                id="reverse-date-input"
                type="date"
                value={reverseDate}
                onChange={(e) => setReverseDate(e.target.value || todayIso())}
                style={{ width: '100%', padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #D1D5DB', marginTop: '0.2rem' }}
              />
            </div>
            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}>
              <button type="button" onClick={() => setReversingAlloc(null)} style={{ padding: '0.45rem 0.85rem', borderRadius: '6px', border: '1px solid #D1D5DB' }}>
                {t('accounting.arAp.actions.close', 'Cancel')}
              </button>
              <button type="submit" disabled={submitting} style={{ padding: '0.45rem 0.95rem', borderRadius: '6px', border: 'none', background: '#DC2626', color: '#FFFFFF', fontWeight: 600, cursor: 'pointer' }}>
                {t('accounting.arAp.settlement.confirmReverse', 'Reverse Allocation')}
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
};
