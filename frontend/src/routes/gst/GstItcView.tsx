import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useApi } from '../../hooks/useApi';
import { GstReturnPeriodGenerator } from './GstReturnPeriodGenerator';
import {
  GstItcAdjustment,
  GstItcAdjustmentRequest,
  GstItcEntry,
  GstItcEntryType,
  GstItcMatchUpdateRequest,
  GstItcRegisterResponse,
  GstItcStatutoryStatus,
  Gstr2bMatchStatus,
  GstReturnPeriod,
  PaginatedGstItcAdjustments,
} from '../../types/gst';

const STATUTORY_STATUSES: GstItcStatutoryStatus[] = [
  'PENDING_REVIEW',
  'ELIGIBLE',
  'INELIGIBLE',
  'REVERSED',
  'RECLAIMED',
];

const MATCH_STATUSES: Gstr2bMatchStatus[] = [
  'UNMATCHED',
  'MATCHED',
  'MISMATCH',
  'MANUAL_OVERRIDE',
];

const ADJUSTMENT_TYPES: GstItcEntryType[] = [
  'REVERSAL_RULE_37',
  'REVERSAL_RULE_42_43',
  'REVERSAL_SEC_17_5',
  'RECLAIM',
  'MANUAL_ADJUSTMENT',
];

const sumTax = (c: number, s: number, i: number, cs: number): number =>
  Number(c || 0) + Number(s || 0) + Number(i || 0) + Number(cs || 0);

export const GstItcView: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId, userOrganizations } = useAuth();
  const { request } = useApi();

  const currentOrg = userOrganizations.find((o) => o.id === activeOrgId);
  const canManage =
    !currentOrg?.currentRole ||
    currentOrg.currentRole.toUpperCase() === 'OWNER' ||
    currentOrg.currentRole.toUpperCase() === 'ADMIN';

  const [periods, setPeriods] = useState<GstReturnPeriod[]>([]);
  const [selectedPeriodId, setSelectedPeriodId] = useState('');
  const [register, setRegister] = useState<GstItcRegisterResponse | null>(null);
  const [adjustments, setAdjustments] = useState<GstItcAdjustment[]>([]);

  const [page, setPage] = useState(0);
  const [adjPage, setAdjPage] = useState(0);
  const [adjTotalPages, setAdjTotalPages] = useState(0);

  const [search, setSearch] = useState('');
  const [eligibilityFilter, setEligibilityFilter] = useState<'' | GstItcStatutoryStatus>('');
  const [matchFilter, setMatchFilter] = useState<'' | Gstr2bMatchStatus>('');

  const [loading, setLoading] = useState(false);
  const [syncing, setSyncing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  // Review modal/panel state
  const [reviewEntry, setReviewEntry] = useState<GstItcEntry | null>(null);
  const [reviewMatch, setReviewMatch] = useState<Gstr2bMatchStatus>('UNMATCHED');
  const [reviewStat, setReviewStat] = useState<GstItcStatutoryStatus>('PENDING_REVIEW');
  const [reviewReason, setReviewReason] = useState('');
  const [reviewNotes, setReviewNotes] = useState('');
  const [savingReview, setSavingReview] = useState(false);

  // Adjustment modal/panel state
  const [showAdjForm, setShowAdjForm] = useState(false);
  const [adjEntryId, setAdjEntryId] = useState<string | null>(null);
  const [adjType, setAdjType] = useState<GstItcEntryType>('REVERSAL_RULE_37');
  const [adjCgst, setAdjCgst] = useState('0');
  const [adjSgst, setAdjSgst] = useState('0');
  const [adjIgst, setAdjIgst] = useState('0');
  const [adjCess, setAdjCess] = useState('0');
  const [adjMatch, setAdjMatch] = useState<'' | Gstr2bMatchStatus>('');
  const [adjReason, setAdjReason] = useState('');
  const [adjNotes, setAdjNotes] = useState('');
  const [savingAdj, setSavingAdj] = useState(false);

  const selectedPeriod = periods.find((p) => p.id === selectedPeriodId) || null;
  const isPeriodLocked =
    selectedPeriod?.status === 'FINALIZED' || selectedPeriod?.status === 'FILED';

  const loadPeriods = useCallback(async () => {
    if (!activeOrgId) return;
    setError(null);
    try {
      const res: GstReturnPeriod[] = await request(
        'GET',
        `/api/gst/returns/periods?organizationId=${activeOrgId}`
      );
      const list = Array.isArray(res) ? res : [];
      setPeriods(list);
      setSelectedPeriodId((prev) =>
        prev && list.some((p) => p.id === prev) ? prev : list[0]?.id || ''
      );
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load GST return periods');
    }
  }, [activeOrgId, request]);

  const loadRegisterAndAdjustments = useCallback(async () => {
    if (!activeOrgId || !selectedPeriodId) {
      setRegister(null);
      setAdjustments([]);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const [regRes, adjRes]: [GstItcRegisterResponse, PaginatedGstItcAdjustments] =
        await Promise.all([
          request(
            'GET',
            `/api/gst/itc/register?organizationId=${activeOrgId}&returnPeriodId=${selectedPeriodId}&page=${page}&size=20`
          ),
          request(
            'GET',
            `/api/gst/itc/adjustments?organizationId=${activeOrgId}&returnPeriodId=${selectedPeriodId}&page=${adjPage}&size=20`
          ),
        ]);
      setRegister(regRes || null);
      setAdjustments(Array.isArray(adjRes?.content) ? adjRes.content : []);
      setAdjTotalPages(adjRes?.totalPages ?? 0);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load ITC register');
    } finally {
      setLoading(false);
    }
  }, [activeOrgId, selectedPeriodId, page, adjPage, request]);

  useEffect(() => {
    loadPeriods();
  }, [loadPeriods]);

  useEffect(() => {
    loadRegisterAndAdjustments();
  }, [loadRegisterAndAdjustments]);

  const handleSync = async () => {
    if (!activeOrgId || !selectedPeriodId) return;
    setSyncing(true);
    setError(null);
    setSuccess(null);
    try {
      const synced: GstItcRegisterResponse = await request(
        'POST',
        `/api/gst/itc/register/sync?organizationId=${activeOrgId}&returnPeriodId=${selectedPeriodId}&page=${page}&size=20`
      );
      setRegister(synced);
      setSuccess(`Synced ITC register for ${synced.periodCode}`);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to sync ITC register');
    } finally {
      setSyncing(false);
    }
  };

  const openReview = (entry: GstItcEntry) => {
    setReviewEntry(entry);
    setReviewMatch(entry.gstr2bMatchStatus);
    setReviewStat(entry.statutoryStatus);
    setReviewReason(entry.ineligibleReason || '');
    setReviewNotes(entry.notes || '');
    setShowAdjForm(false);
  };

  const handleSubmitReview = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !reviewEntry) return;
    setSavingReview(true);
    setError(null);
    setSuccess(null);
    try {
      const payload: GstItcMatchUpdateRequest = {
        gstr2bMatchStatus: reviewMatch,
        statutoryStatus: reviewStat,
        ineligibleReason: reviewReason.trim() || undefined,
        notes: reviewNotes.trim() || undefined,
      };
      await request(
        'PATCH',
        `/api/gst/itc/entries/${reviewEntry.id}/review?organizationId=${activeOrgId}`,
        payload
      );
      setReviewEntry(null);
      setSuccess('Updated ITC review & GSTR-2B match status');
      await loadRegisterAndAdjustments();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to update ITC review');
    } finally {
      setSavingReview(false);
    }
  };

  const openAdjustment = (entry?: GstItcEntry) => {
    setReviewEntry(null);
    setAdjEntryId(entry ? entry.id : null);
    setAdjType('REVERSAL_RULE_37');
    setAdjCgst(entry ? String(entry.netCgstAmount ?? 0) : '0');
    setAdjSgst(entry ? String(entry.netSgstAmount ?? 0) : '0');
    setAdjIgst(entry ? String(entry.netIgstAmount ?? 0) : '0');
    setAdjCess(entry ? String(entry.netCessAmount ?? 0) : '0');
    setAdjMatch('');
    setAdjReason('');
    setAdjNotes('');
    setShowAdjForm(true);
  };

  const handleSubmitAdjustment = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !selectedPeriodId) return;
    if (!adjReason.trim()) {
      setError('Reason is required for ITC adjustment');
      return;
    }
    if (
      !window.confirm(
        t(
          'gstItc.confirmAdjustment',
          'ITC adjustments are immutable audit records. Confirm recording this adjustment?'
        )
      )
    ) {
      return;
    }
    setSavingAdj(true);
    setError(null);
    setSuccess(null);
    try {
      const payload: GstItcAdjustmentRequest = {
        returnPeriodId: selectedPeriodId,
        itcEntryId: adjEntryId,
        entryType: adjType,
        cgstAmount: Number(adjCgst || 0),
        sgstAmount: Number(adjSgst || 0),
        igstAmount: Number(adjIgst || 0),
        cessAmount: Number(adjCess || 0),
        gstr2bMatchStatus: adjMatch || null,
        reason: adjReason.trim(),
        notes: adjNotes.trim() || undefined,
      };
      await request('POST', `/api/gst/itc/adjustments?organizationId=${activeOrgId}`, payload);
      setShowAdjForm(false);
      setSuccess('Recorded immutable ITC adjustment');
      await loadRegisterAndAdjustments();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to record ITC adjustment');
    } finally {
      setSavingAdj(false);
    }
  };

  const filteredEntries = useMemo(() => {
    const items = register?.entries?.content || [];
    const q = search.trim().toLowerCase();
    return items.filter((entry) => {
      if (eligibilityFilter && entry.statutoryStatus !== eligibilityFilter) return false;
      if (matchFilter && entry.gstr2bMatchStatus !== matchFilter) return false;
      if (q) {
        const docNum = (entry.sourceDocumentNumber || '').toLowerCase();
        const supp = (entry.supplierName || '').toLowerCase();
        const gstin = (entry.supplierGstin || '').toLowerCase();
        if (!docNum.includes(q) && !supp.includes(q) && !gstin.includes(q)) return false;
      }
      return true;
    });
  }, [register, search, eligibilityFilter, matchFilter]);

  return (
    <div>
      <div className="content-card" style={{ marginBottom: '20px' }}>
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            flexWrap: 'wrap',
            gap: '12px',
          }}
        >
          <div>
            <h3 style={{ marginBottom: '4px' }}>
              {t('gstItc.title', 'Input Tax Credit (ITC) Register & Reconciliation')}
            </h3>
            <p className="content-subtitle" style={{ marginBottom: 0 }}>
              {t(
                'gstItc.subtitle',
                'Review statutory ITC eligibility, GSTR-2B matching, reversals, and reclaims by return period.'
              )}
            </p>
          </div>
          {canManage && selectedPeriodId && !isPeriodLocked && (
            <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
              <button
                type="button"
                className="btn-secondary"
                disabled={syncing}
                onClick={handleSync}
              >
                {t('gstItc.syncBtn', 'Sync Posted Purchases')}
              </button>
              <button
                type="button"
                className="btn-primary"
                onClick={() => openAdjustment()}
              >
                {t('gstItc.newAdjustmentBtn', '+ Record ITC Adjustment')}
              </button>
            </div>
          )}
        </div>

        <div className="form-row" style={{ marginTop: '16px' }}>
          <div className="form-group">
            <label htmlFor="itc-period-select">
              {t('gstItc.periodLabel', 'Return Period')}
            </label>
            <select
              id="itc-period-select"
              value={selectedPeriodId}
              onChange={(e) => {
                setSelectedPeriodId(e.target.value);
                setPage(0);
                setAdjPage(0);
              }}
            >
              {periods.length === 0 && <option value="">--</option>}
              {periods.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.periodCode} ({p.filingFrequency} — {p.status})
                </option>
              ))}
            </select>
            <GstReturnPeriodGenerator
              onPeriodsGenerated={(list) => {
                setPeriods(list);
                if (list.length > 0 && !selectedPeriodId) {
                  setSelectedPeriodId(list[0].id);
                }
              }}
            />
          </div>
        </div>
      </div>

      {error && (
        <div className="message error" role="alert">
          {error}
        </div>
      )}
      {success && (
        <div className="message success" role="status">
          {success}
        </div>
      )}

      {periods.length === 0 ? (
        <div className="content-card">
          <p className="empty-state">
            {t(
              'gstItc.noPeriods',
              'No GST return periods found. Generate return periods for a financial year first.'
            )}
          </p>
        </div>
      ) : (
        <>
          {register && (
            <div
              style={{
                display: 'grid',
                gridTemplateColumns: 'repeat(auto-fit, minmax(190px, 1fr))',
                gap: '12px',
                marginBottom: '20px',
              }}
            >
              <div className="content-card">
                <div style={{ fontSize: '0.85em', color: '#666' }}>
                  {t('gstItc.eligibleItc', 'Eligible ITC')}
                </div>
                <strong style={{ fontSize: '1.25em', color: '#15803d' }}>
                  ₹
                  {sumTax(
                    register.eligibleCgst,
                    register.eligibleSgst,
                    register.eligibleIgst,
                    register.eligibleCess
                  ).toFixed(2)}
                </strong>
                <div style={{ fontSize: '0.78em', color: '#666', marginTop: '4px' }}>
                  C: ₹{Number(register.eligibleCgst || 0).toFixed(2)} | S: ₹
                  {Number(register.eligibleSgst || 0).toFixed(2)} | I: ₹
                  {Number(register.eligibleIgst || 0).toFixed(2)}
                </div>
              </div>

              <div className="content-card">
                <div style={{ fontSize: '0.85em', color: '#666' }}>
                  {t('gstItc.pendingItc', 'Pending Review ITC')}
                </div>
                <strong style={{ fontSize: '1.25em', color: '#b45309' }}>
                  ₹
                  {sumTax(
                    register.pendingReviewCgst,
                    register.pendingReviewSgst,
                    register.pendingReviewIgst,
                    register.pendingReviewCess
                  ).toFixed(2)}
                </strong>
                <div style={{ fontSize: '0.78em', color: '#666', marginTop: '4px' }}>
                  C: ₹{Number(register.pendingReviewCgst || 0).toFixed(2)} | S: ₹
                  {Number(register.pendingReviewSgst || 0).toFixed(2)} | I: ₹
                  {Number(register.pendingReviewIgst || 0).toFixed(2)}
                </div>
              </div>

              <div className="content-card">
                <div style={{ fontSize: '0.85em', color: '#666' }}>
                  {t('gstItc.ineligibleItc', 'Ineligible ITC')}
                </div>
                <strong style={{ fontSize: '1.25em', color: '#b91c1c' }}>
                  ₹
                  {sumTax(
                    register.ineligibleCgst,
                    register.ineligibleSgst,
                    register.ineligibleIgst,
                    register.ineligibleCess
                  ).toFixed(2)}
                </strong>
                <div style={{ fontSize: '0.78em', color: '#666', marginTop: '4px' }}>
                  C: ₹{Number(register.ineligibleCgst || 0).toFixed(2)} | S: ₹
                  {Number(register.ineligibleSgst || 0).toFixed(2)} | I: ₹
                  {Number(register.ineligibleIgst || 0).toFixed(2)}
                </div>
              </div>

              <div className="content-card">
                <div style={{ fontSize: '0.85em', color: '#666' }}>
                  {t('gstItc.reversedReclaimed', 'Reversed / Reclaimed ITC')}
                </div>
                <strong style={{ fontSize: '1.15em' }}>
                  -₹
                  {sumTax(
                    register.totalReversedCgst,
                    register.totalReversedSgst,
                    register.totalReversedIgst,
                    register.totalReversedCess
                  ).toFixed(2)}{' '}
                  / +₹
                  {sumTax(
                    register.totalReclaimedCgst,
                    register.totalReclaimedSgst,
                    register.totalReclaimedIgst,
                    register.totalReclaimedCess
                  ).toFixed(2)}
                </strong>
              </div>

              <div className="content-card" style={{ borderLeft: '4px solid #FF6600' }}>
                <div style={{ fontSize: '0.85em', color: '#666' }}>
                  {t('gstItc.netItc', 'Net Claimable ITC')}
                </div>
                <strong style={{ fontSize: '1.25em', color: '#FF6600' }}>
                  ₹
                  {sumTax(
                    register.totalNetCgst,
                    register.totalNetSgst,
                    register.totalNetIgst,
                    register.totalNetCess
                  ).toFixed(2)}
                </strong>
                <div style={{ fontSize: '0.78em', color: '#666', marginTop: '4px' }}>
                  C: ₹{Number(register.totalNetCgst || 0).toFixed(2)} | S: ₹
                  {Number(register.totalNetSgst || 0).toFixed(2)} | I: ₹
                  {Number(register.totalNetIgst || 0).toFixed(2)} | Cess: ₹
                  {Number(register.totalNetCess || 0).toFixed(2)}
                </div>
              </div>
            </div>
          )}

          {reviewEntry && (
            <div className="content-card" style={{ marginBottom: '20px' }}>
              <h4>{t('gstItc.reviewModalTitle', 'Update ITC Statutory Review & GSTR-2B Match')}</h4>
              <form onSubmit={handleSubmitReview} className="org-form">
                <div className="form-row">
                  <div className="form-group">
                    <label htmlFor="review-match">
                      {t('gstItc.matchStatus', 'GSTR-2B Match')}
                    </label>
                    <select
                      id="review-match"
                      value={reviewMatch}
                      onChange={(e) => setReviewMatch(e.target.value as Gstr2bMatchStatus)}
                    >
                      {MATCH_STATUSES.map((m) => (
                        <option key={m} value={m}>
                          {m}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div className="form-group">
                    <label htmlFor="review-stat">
                      {t('gstItc.statutoryStatus', 'Statutory Status')}
                    </label>
                    <select
                      id="review-stat"
                      value={reviewStat}
                      onChange={(e) => setReviewStat(e.target.value as GstItcStatutoryStatus)}
                    >
                      {STATUTORY_STATUSES.map((s) => (
                        <option key={s} value={s}>
                          {s}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div className="form-group">
                    <label htmlFor="review-reason">{t('gstItc.reason', 'Reason')}</label>
                    <input
                      id="review-reason"
                      type="text"
                      value={reviewReason}
                      onChange={(e) => setReviewReason(e.target.value)}
                    />
                  </div>
                  <div className="form-group">
                    <label htmlFor="review-notes">{t('gstItc.notes', 'Notes')}</label>
                    <input
                      id="review-notes"
                      type="text"
                      value={reviewNotes}
                      onChange={(e) => setReviewNotes(e.target.value)}
                    />
                  </div>
                </div>
                <div style={{ display: 'flex', gap: '8px' }}>
                  <button type="submit" className="btn-primary" disabled={savingReview}>
                    {t('gstItc.saveReview', 'Save Review')}
                  </button>
                  <button
                    type="button"
                    className="btn-secondary"
                    onClick={() => setReviewEntry(null)}
                  >
                    {t('gst.common.cancel', 'Cancel')}
                  </button>
                </div>
              </form>
            </div>
          )}

          {showAdjForm && (
            <div className="content-card" style={{ marginBottom: '20px' }}>
              <h4>{t('gstItc.adjustmentModalTitle', 'Record Immutable ITC Adjustment')}</h4>
              <form onSubmit={handleSubmitAdjustment} className="org-form">
                <div className="form-row">
                  <div className="form-group">
                    <label htmlFor="adj-type">
                      {t('gstItc.adjustmentType', 'Adjustment Type')}
                    </label>
                    <select
                      id="adj-type"
                      value={adjType}
                      onChange={(e) => setAdjType(e.target.value as GstItcEntryType)}
                    >
                      {ADJUSTMENT_TYPES.map((tp) => (
                        <option key={tp} value={tp}>
                          {tp}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div className="form-group">
                    <label htmlFor="adj-cgst">CGST</label>
                    <input
                      id="adj-cgst"
                      type="number"
                      step="0.01"
                      min="0"
                      value={adjCgst}
                      onChange={(e) => setAdjCgst(e.target.value)}
                    />
                  </div>
                  <div className="form-group">
                    <label htmlFor="adj-sgst">SGST</label>
                    <input
                      id="adj-sgst"
                      type="number"
                      step="0.01"
                      min="0"
                      value={adjSgst}
                      onChange={(e) => setAdjSgst(e.target.value)}
                    />
                  </div>
                  <div className="form-group">
                    <label htmlFor="adj-igst">IGST</label>
                    <input
                      id="adj-igst"
                      type="number"
                      step="0.01"
                      min="0"
                      value={adjIgst}
                      onChange={(e) => setAdjIgst(e.target.value)}
                    />
                  </div>
                  <div className="form-group">
                    <label htmlFor="adj-cess">Cess</label>
                    <input
                      id="adj-cess"
                      type="number"
                      step="0.01"
                      min="0"
                      value={adjCess}
                      onChange={(e) => setAdjCess(e.target.value)}
                    />
                  </div>
                </div>
                <div className="form-row">
                  <div className="form-group">
                    <label htmlFor="adj-match">
                      {t('gstItc.matchStatus', 'GSTR-2B Match')}
                    </label>
                    <select
                      id="adj-match"
                      value={adjMatch}
                      onChange={(e) =>
                        setAdjMatch(e.target.value as '' | Gstr2bMatchStatus)
                      }
                    >
                      <option value="">--</option>
                      {MATCH_STATUSES.map((m) => (
                        <option key={m} value={m}>
                          {m}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div className="form-group" style={{ flex: 2 }}>
                    <label htmlFor="adj-reason">{t('gstItc.reason', 'Reason')} *</label>
                    <input
                      id="adj-reason"
                      type="text"
                      value={adjReason}
                      onChange={(e) => setAdjReason(e.target.value)}
                      required
                    />
                  </div>
                  <div className="form-group" style={{ flex: 2 }}>
                    <label htmlFor="adj-notes">{t('gstItc.notes', 'Notes')}</label>
                    <input
                      id="adj-notes"
                      type="text"
                      value={adjNotes}
                      onChange={(e) => setAdjNotes(e.target.value)}
                    />
                  </div>
                </div>
                <div style={{ display: 'flex', gap: '8px' }}>
                  <button type="submit" className="btn-primary" disabled={savingAdj}>
                    {t('gstItc.submitAdjustment', 'Confirm & Record Adjustment')}
                  </button>
                  <button
                    type="button"
                    className="btn-secondary"
                    onClick={() => setShowAdjForm(false)}
                  >
                    {t('gst.common.cancel', 'Cancel')}
                  </button>
                </div>
              </form>
            </div>
          )}

          <div className="content-card" style={{ marginBottom: '20px' }}>
            <div className="form-row" style={{ marginBottom: '16px' }}>
              <div className="form-group" style={{ flex: 2 }}>
                <input
                  type="search"
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                  placeholder={t(
                    'gstItc.searchPlaceholder',
                    'Search document # or supplier...'
                  )}
                  aria-label={t(
                    'gstItc.searchPlaceholder',
                    'Search document # or supplier...'
                  )}
                />
              </div>
              <div className="form-group">
                <select
                  value={eligibilityFilter}
                  onChange={(e) =>
                    setEligibilityFilter(e.target.value as '' | GstItcStatutoryStatus)
                  }
                  aria-label={t('gstItc.statutoryStatus', 'Statutory Status')}
                >
                  <option value="">
                    {t('gstItc.allEligibility', 'All Statutory Statuses')}
                  </option>
                  {STATUTORY_STATUSES.map((s) => (
                    <option key={s} value={s}>
                      {s}
                    </option>
                  ))}
                </select>
              </div>
              <div className="form-group">
                <select
                  value={matchFilter}
                  onChange={(e) =>
                    setMatchFilter(e.target.value as '' | Gstr2bMatchStatus)
                  }
                  aria-label={t('gstItc.matchStatus', 'GSTR-2B Match')}
                >
                  <option value="">
                    {t('gstItc.allMatchStatuses', 'All GSTR-2B Statuses')}
                  </option>
                  {MATCH_STATUSES.map((m) => (
                    <option key={m} value={m}>
                      {m}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            {loading ? (
              <p>{t('gstItc.loading', 'Loading ITC register...')}</p>
            ) : filteredEntries.length === 0 ? (
              <p className="empty-state">
                {t('gstItc.empty', 'No ITC entries found for this period.')}
              </p>
            ) : (
              <>
                <div className="table-responsive">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>{t('gstItc.docNumber', 'Document #')}</th>
                        <th>{t('gstItc.docDate', 'Date')}</th>
                        <th>{t('gstItc.supplier', 'Supplier')}</th>
                        <th>{t('gstItc.gstin', 'GSTIN')}</th>
                        <th>{t('gstItc.taxableValue', 'Taxable Value')}</th>
                        <th>CGST</th>
                        <th>SGST</th>
                        <th>IGST</th>
                        <th>Cess</th>
                        <th>{t('gstItc.accountingEligible', 'Acct. Eligible')}</th>
                        <th>{t('gstItc.statutoryStatus', 'Statutory Status')}</th>
                        <th>{t('gstItc.matchStatus', 'GSTR-2B Match')}</th>
                        <th>{t('gstItc.periodLabel', 'Return Period')}</th>
                        {canManage && !isPeriodLocked && (
                          <th>{t('gst.common.actions', 'Actions')}</th>
                        )}
                      </tr>
                    </thead>
                    <tbody>
                      {filteredEntries.map((entry) => (
                        <tr key={entry.id}>
                          <td>
                            <strong>{entry.sourceDocumentNumber || entry.sourceDocumentId}</strong>
                          </td>
                          <td>{entry.sourceDocumentDate || '--'}</td>
                          <td>{entry.supplierName || '--'}</td>
                          <td>{entry.supplierGstin || '--'}</td>
                          <td>₹{Number(entry.taxableValue || 0).toFixed(2)}</td>
                          <td>₹{Number(entry.netCgstAmount || 0).toFixed(2)}</td>
                          <td>₹{Number(entry.netSgstAmount || 0).toFixed(2)}</td>
                          <td>₹{Number(entry.netIgstAmount || 0).toFixed(2)}</td>
                          <td>₹{Number(entry.netCessAmount || 0).toFixed(2)}</td>
                          <td>{entry.accountingItcEligible ? 'Yes' : 'No'}</td>
                          <td>
                            <span className="badge">{entry.statutoryStatus}</span>
                          </td>
                          <td>
                            <span className="badge">{entry.gstr2bMatchStatus}</span>
                          </td>
                          <td>{register?.periodCode}</td>
                          {canManage && !isPeriodLocked && (
                            <td style={{ display: 'flex', gap: '6px' }}>
                              <button
                                type="button"
                                className="btn-secondary btn-sm"
                                onClick={() => openReview(entry)}
                              >
                                {t('gstItc.reviewBtn', 'Review')}
                              </button>
                              <button
                                type="button"
                                className="btn-secondary btn-sm"
                                onClick={() => openAdjustment(entry)}
                              >
                                {t('gstItc.adjustBtn', 'Adjust')}
                              </button>
                            </td>
                          )}
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                <div
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    marginTop: '12px',
                  }}
                >
                  <span style={{ fontSize: '0.9em', color: '#666' }}>
                    {register?.entries?.totalElements ?? 0} total
                  </span>
                  <div style={{ display: 'flex', gap: '8px' }}>
                    <button
                      type="button"
                      className="btn-secondary btn-sm"
                      disabled={page <= 0}
                      onClick={() => setPage((p) => Math.max(0, p - 1))}
                    >
                      {t('gstDocs.prevPage', 'Previous')}
                    </button>
                    <button
                      type="button"
                      className="btn-secondary btn-sm"
                      disabled={page + 1 >= (register?.entries?.totalPages ?? 0)}
                      onClick={() => setPage((p) => p + 1)}
                    >
                      {t('gstDocs.nextPage', 'Next')}
                    </button>
                  </div>
                </div>
              </>
            )}
          </div>

          <div className="content-card">
            <h4>{t('gstItc.historyTitle', 'Immutable ITC Adjustment History')}</h4>
            {adjustments.length === 0 ? (
              <p className="empty-state">
                {t('gstItc.noAdjustments', 'No ITC adjustments recorded for this period.')}
              </p>
            ) : (
              <>
                <div className="table-responsive">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>{t('gstItc.adjustmentType', 'Adjustment Type')}</th>
                        <th>CGST</th>
                        <th>SGST</th>
                        <th>IGST</th>
                        <th>Cess</th>
                        <th>{t('gstItc.matchStatus', 'GSTR-2B Match')}</th>
                        <th>{t('gstItc.reason', 'Reason')}</th>
                        <th>{t('gstItc.notes', 'Notes')}</th>
                      </tr>
                    </thead>
                    <tbody>
                      {adjustments.map((adj) => (
                        <tr key={adj.id}>
                          <td>
                            <strong>{adj.entryType}</strong>
                          </td>
                          <td>₹{Number(adj.cgstAmount || 0).toFixed(2)}</td>
                          <td>₹{Number(adj.sgstAmount || 0).toFixed(2)}</td>
                          <td>₹{Number(adj.igstAmount || 0).toFixed(2)}</td>
                          <td>₹{Number(adj.cessAmount || 0).toFixed(2)}</td>
                          <td>{adj.gstr2bMatchStatus || '--'}</td>
                          <td>{adj.reason}</td>
                          <td>{adj.notes || '--'}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
                {adjTotalPages > 1 && (
                  <div style={{ display: 'flex', gap: '8px', marginTop: '12px' }}>
                    <button
                      type="button"
                      className="btn-secondary btn-sm"
                      disabled={adjPage <= 0}
                      onClick={() => setAdjPage((p) => Math.max(0, p - 1))}
                    >
                      {t('gstDocs.prevPage', 'Previous')}
                    </button>
                    <button
                      type="button"
                      className="btn-secondary btn-sm"
                      disabled={adjPage + 1 >= adjTotalPages}
                      onClick={() => setAdjPage((p) => p + 1)}
                    >
                      {t('gstDocs.nextPage', 'Next')}
                    </button>
                  </div>
                )}
              </>
            )}
          </div>
        </>
      )}
    </div>
  );
};
