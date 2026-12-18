import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useHrApi } from '../../hooks/useHrApi';
import {
  LeaveApplicationResponse,
  LeaveBalanceResponse,
  LeaveSession,
  LeaveTypeResponse,
} from '../../types/hr';

interface MyLeaveSectionProps {
  onError: (msg: string | null) => void;
  onSuccess: (msg: string | null) => void;
}

export const MyLeaveSection: React.FC<MyLeaveSectionProps> = ({ onError, onSuccess }) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const hrApi = useHrApi();

  const [types, setTypes] = useState<LeaveTypeResponse[]>([]);
  const [balances, setBalances] = useState<LeaveBalanceResponse[]>([]);
  const [apps, setApps] = useState<LeaveApplicationResponse[]>([]);
  const [leaveTypeId, setLeaveTypeId] = useState('');
  const [startDate, setStartDate] = useState(new Date().toISOString().slice(0, 10));
  const [endDate, setEndDate] = useState(new Date().toISOString().slice(0, 10));
  const [startSession, setStartSession] = useState<LeaveSession>('FULL');
  const [endSession, setEndSession] = useState<LeaveSession>('FULL');
  const [reason, setReason] = useState('');
  const [saving, setSaving] = useState(false);

  const loadMyLeave = useCallback(async () => {
    if (!activeOrgId) return;
    try {
      const year = new Date().getFullYear();
      const [tList, bList, aList] = await Promise.all([
        hrApi.listMyLeaveTypes(activeOrgId),
        hrApi.listMyLeaveBalances(activeOrgId, year),
        hrApi.listMyLeaveApplications(activeOrgId),
      ]);
      setTypes(tList);
      setBalances(bList);
      setApps(aList);
    } catch {
      // Silently ignore when employee has no leave data yet
    }
  }, [activeOrgId, hrApi]);

  useEffect(() => {
    loadMyLeave();
  }, [loadMyLeave]);

  const handleSaveDraft = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setSaving(true); onError(null); onSuccess(null);
    try {
      await hrApi.createMyLeaveApplication(activeOrgId, {
        leaveTypeId, startDate, endDate, startSession, endSession, reason: reason || undefined,
      });
      setReason('');
      onSuccess(t('leave.messages.appCreated', 'Draft leave application created.'));
      await loadMyLeave();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('leave.errors.saveFailed', 'Operation failed'));
    } finally {
      setSaving(false);
    }
  };

  const handleSubmit = async (appId: string) => {
    if (!activeOrgId) return;
    setSaving(true); onError(null); onSuccess(null);
    try {
      await hrApi.submitMyLeaveApplication(activeOrgId, appId);
      onSuccess(t('leave.messages.appSubmitted', 'Leave application submitted.'));
      await loadMyLeave();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('leave.errors.saveFailed', 'Operation failed'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="content-card" style={{ marginTop: '16px' }}>
      <h3 style={{ marginTop: 0 }}>{t('leave.selfService.title', 'My Leave')}</h3>

      {balances.length > 0 && (
        <table className="data-table" style={{ marginBottom: '12px' }}>
          <thead><tr><th>Leave Type</th><th>Opening</th><th>Accrued</th><th>Used</th><th>Pending</th><th>Available</th></tr></thead>
          <tbody>
            {balances.map((b) => (
              <tr key={b.id}>
                <td>{b.leaveTypeCode} · {b.leaveTypeName}</td>
                <td>{b.openingBalance}</td>
                <td>{b.accruedDays}</td>
                <td>{b.usedDays}</td>
                <td>{b.pendingDays}</td>
                <td><strong>{b.availableDays}</strong></td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      <form onSubmit={handleSaveDraft} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(140px, 1fr))', gap: '8px', marginBottom: '12px', alignItems: 'end' }}>
        <select aria-label="My Leave Type" value={leaveTypeId} onChange={(e) => setLeaveTypeId(e.target.value)} required>
          <option value="">{t('leave.types.name', 'Leave Type...')}</option>
          {types.map((lt) => <option key={lt.id} value={lt.id}>{lt.code} - {lt.name}</option>)}
        </select>
        <input type="date" aria-label="My Leave Start Date" value={startDate} onChange={(e) => setStartDate(e.target.value)} required />
        <input type="date" aria-label="My Leave End Date" value={endDate} onChange={(e) => setEndDate(e.target.value)} required />
        <select aria-label="My Leave Start Session" value={startSession} onChange={(e) => setStartSession(e.target.value as LeaveSession)}>
          <option value="FULL">FULL</option>
          <option value="FIRST_HALF">FIRST_HALF</option>
          <option value="SECOND_HALF">SECOND_HALF</option>
        </select>
        <select aria-label="My Leave End Session" value={endSession} onChange={(e) => setEndSession(e.target.value as LeaveSession)}>
          <option value="FULL">FULL</option>
          <option value="FIRST_HALF">FIRST_HALF</option>
          <option value="SECOND_HALF">SECOND_HALF</option>
        </select>
        <input type="text" placeholder="Reason" value={reason} onChange={(e) => setReason(e.target.value)} />
        <button type="submit" className="btn-primary btn-sm" disabled={saving}>{t('leave.applications.createDraft', 'Save Draft')}</button>
      </form>

      {apps.length > 0 && (
        <table className="data-table">
          <thead><tr><th>App #</th><th>Type</th><th>Dates</th><th>Days</th><th>Status</th><th>Actions</th></tr></thead>
          <tbody>
            {apps.map((a) => (
              <tr key={a.id}>
                <td>{a.applicationNumber}</td>
                <td>{a.leaveTypeCode}</td>
                <td>{a.startDate} → {a.endDate}</td>
                <td><strong>{a.totalDays}</strong></td>
                <td>{a.status}</td>
                <td>
                  {a.status === 'DRAFT' && (
                    <button type="button" className="btn-primary btn-sm" disabled={saving} onClick={() => handleSubmit(a.id)}>
                      {t('submit', 'Submit')}
                    </button>
                  )}
                  {(a.status === 'DRAFT' || a.status === 'SUBMITTED') && (
                    <button
                      type="button"
                      className="btn-secondary btn-sm"
                      disabled={saving}
                      onClick={async () => {
                        if (!activeOrgId) return;
                        setSaving(true); onError(null); onSuccess(null);
                        try {
                          await hrApi.cancelMyLeaveApplication(activeOrgId, a.id, 'Withdrawn by employee');
                          onSuccess(t('leave.messages.appCancelled', 'Leave application cancelled.'));
                          await loadMyLeave();
                        } catch (err: unknown) {
                          onError(err instanceof Error ? err.message : t('leave.errors.saveFailed', 'Operation failed'));
                        } finally { setSaving(false); }
                      }}
                    >
                      {t('cancel', 'Cancel')}
                    </button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  );
};

export default MyLeaveSection;
