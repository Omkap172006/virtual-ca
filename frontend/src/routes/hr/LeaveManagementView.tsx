import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useHrApi } from '../../hooks/useHrApi';
import {
  EmployeeResponse,
  LeaveAccrualFrequency,
  LeaveApplicationResponse,
  LeaveApplicationStatus,
  LeaveBalanceResponse,
  LeavePolicyResponse,
  LeaveSession,
  LeaveTypeResponse,
} from '../../types/hr';
import LeaveStage15CPanels from './LeaveStage15CPanels';

interface LeaveManagementViewProps {
  employees: EmployeeResponse[];
  onError: (msg: string | null) => void;
  onSuccess: (msg: string | null) => void;
}

export const LeaveManagementView: React.FC<LeaveManagementViewProps> = ({ employees, onError, onSuccess }) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const hrApi = useHrApi();

  const [subTab, setSubTab] = useState<'types' | 'policies' | 'balances' | 'applications' | 'approvals' | 'holidays' | 'reports'>('types');
  const [saving, setSaving] = useState(false);

  const [types, setTypes] = useState<LeaveTypeResponse[]>([]);
  const [policies, setPolicies] = useState<LeavePolicyResponse[]>([]);
  const [balances, setBalances] = useState<LeaveBalanceResponse[]>([]);
  const [applications, setApplications] = useState<LeaveApplicationResponse[]>([]);
  const [leaveYear, setLeaveYear] = useState<number>(new Date().getFullYear());

  // Leave Type Form
  const [ltCode, setLtCode] = useState('');
  const [ltName, setLtName] = useState('');
  const [ltPaid, setLtPaid] = useState(true);
  const [ltHalfDay, setLtHalfDay] = useState(true);
  const [ltAllowNeg, setLtAllowNeg] = useState(false);
  const [ltCarryFwd, setLtCarryFwd] = useState(false);
  const [ltMaxCf, setLtMaxCf] = useState('');

  // Leave Policy Form
  const [polTypeId, setPolTypeId] = useState('');
  const [polName, setPolName] = useState('');
  const [polFrom, setPolFrom] = useState(new Date().toISOString().slice(0, 10));
  const [polDays, setPolDays] = useState('12');
  const [polFreq, setPolFreq] = useState<LeaveAccrualFrequency>('ANNUAL');
  const [polMaxConsec, setPolMaxConsec] = useState('');

  // Opening Balance / Adjustment Form
  const [balEmpId, setBalEmpId] = useState('');
  const [balTypeId, setBalTypeId] = useState('');
  const [balDays, setBalDays] = useState('');
  const [balRemarks, setBalRemarks] = useState('');

  // Admin Application Form
  const [appEmpId, setAppEmpId] = useState('');
  const [appTypeId, setAppTypeId] = useState('');
  const [appStart, setAppStart] = useState(new Date().toISOString().slice(0, 10));
  const [appEnd, setAppEnd] = useState(new Date().toISOString().slice(0, 10));
  const [appStartSession, setAppStartSession] = useState<LeaveSession>('FULL');
  const [appEndSession, setAppEndSession] = useState<LeaveSession>('FULL');
  const [appReason, setAppReason] = useState('');
  const [filterStatus, setFilterStatus] = useState<'' | LeaveApplicationStatus>('');

  const loadAll = useCallback(async () => {
    if (!activeOrgId) return;
    try {
      const [tList, pList, bList, aRes] = await Promise.all([
        hrApi.listLeaveTypes(activeOrgId),
        hrApi.listLeavePolicies(activeOrgId),
        hrApi.listOrgLeaveBalances(activeOrgId, leaveYear),
        hrApi.searchLeaveApplications(activeOrgId, { status: filterStatus || undefined, page: 0, size: 50 }),
      ]);
      setTypes(tList);
      setPolicies(pList);
      setBalances(bList);
      setApplications(aRes.content || []);
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('leave.errors.loadFailed', 'Failed to load leave data'));
    }
  }, [activeOrgId, filterStatus, hrApi, leaveYear, onError, t]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const handleCreateType = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setSaving(true); onError(null); onSuccess(null);
    try {
      await hrApi.createLeaveType(activeOrgId, {
        code: ltCode,
        name: ltName,
        paid: ltPaid,
        allowHalfDay: ltHalfDay,
        requiresApproval: true,
        carryForwardAllowed: ltCarryFwd,
        maxCarryForwardDays: ltCarryFwd && ltMaxCf ? Number(ltMaxCf) : null,
        encashable: false,
        allowNegativeBalance: ltAllowNeg,
        active: true,
      });
      setLtCode(''); setLtName(''); setLtMaxCf('');
      onSuccess(t('leave.messages.typeCreated', 'Leave type created.'));
      await loadAll();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('leave.errors.saveFailed', 'Operation failed'));
    } finally {
      setSaving(false);
    }
  };

  const handleCreatePolicy = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setSaving(true); onError(null); onSuccess(null);
    try {
      await hrApi.createLeavePolicy(activeOrgId, {
        leaveTypeId: polTypeId,
        policyName: polName,
        effectiveFrom: polFrom,
        annualEntitlementDays: Number(polDays),
        accrualFrequency: polFreq,
        maxConsecutiveDays: polMaxConsec ? Number(polMaxConsec) : null,
        carryForwardAllowed: false,
        active: true,
      });
      setPolName(''); setPolMaxConsec('');
      onSuccess(t('leave.messages.policyCreated', 'Leave policy created.'));
      await loadAll();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('leave.errors.saveFailed', 'Operation failed'));
    } finally {
      setSaving(false);
    }
  };

  const handleRecordOpening = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setSaving(true); onError(null); onSuccess(null);
    try {
      await hrApi.recordLeaveOpeningBalance(activeOrgId, {
        employeeId: balEmpId,
        leaveTypeId: balTypeId,
        leaveYear,
        days: Number(balDays),
        remarks: balRemarks || undefined,
      });
      setBalDays(''); setBalRemarks('');
      onSuccess(t('leave.messages.openingRecorded', 'Opening leave balance recorded.'));
      await loadAll();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('leave.errors.saveFailed', 'Operation failed'));
    } finally {
      setSaving(false);
    }
  };

  const handleAdjustBalance = async () => {
    if (!activeOrgId) return;
    if (!balEmpId || !balTypeId || !balDays || !balRemarks.trim()) {
      onError(t('leave.errors.adjustFieldsRequired', 'Employee, leave type, days, and remarks are required for adjustment.'));
      return;
    }
    setSaving(true); onError(null); onSuccess(null);
    try {
      await hrApi.adjustLeaveBalance(activeOrgId, {
        employeeId: balEmpId,
        leaveTypeId: balTypeId,
        leaveYear,
        days: Number(balDays),
        remarks: balRemarks.trim(),
      });
      setBalDays(''); setBalRemarks('');
      onSuccess(t('leave.messages.balanceAdjusted', 'Leave balance adjusted.'));
      await loadAll();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('leave.errors.saveFailed', 'Operation failed'));
    } finally {
      setSaving(false);
    }
  };

  const handleCreateApp = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    setSaving(true); onError(null); onSuccess(null);
    try {
      await hrApi.createLeaveApplication(activeOrgId, {
        employeeId: appEmpId,
        leaveTypeId: appTypeId,
        startDate: appStart,
        endDate: appEnd,
        startSession: appStartSession,
        endSession: appEndSession,
        reason: appReason || undefined,
      });
      setAppReason('');
      onSuccess(t('leave.messages.appCreated', 'Draft leave application created.'));
      await loadAll();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('leave.errors.saveFailed', 'Operation failed'));
    } finally {
      setSaving(false);
    }
  };

  const handleSubmitApp = async (appId: string) => {
    if (!activeOrgId) return;
    setSaving(true); onError(null); onSuccess(null);
    try {
      await hrApi.submitLeaveApplication(activeOrgId, appId);
      onSuccess(t('leave.messages.appSubmitted', 'Leave application submitted.'));
      await loadAll();
    } catch (err: unknown) {
      onError(err instanceof Error ? err.message : t('leave.errors.saveFailed', 'Operation failed'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
      <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
        {([
          { key: 'types', label: t('leave.tabs.types', 'Leave Types') },
          { key: 'policies', label: t('leave.tabs.policies', 'Leave Policies') },
          { key: 'balances', label: t('leave.tabs.balances', 'Leave Balances') },
          { key: 'applications', label: t('leave.tabs.applications', 'Leave Applications') },
          { key: 'approvals', label: t('leave.tabs.approvals', 'Approval Queue') },
          { key: 'holidays', label: t('leave.tabs.holidays', 'Holiday Calendars') },
          { key: 'reports', label: t('leave.tabs.reports', 'Reports & Exports') },
        ] as const).map((tab) => (
          <button
            key={tab.key}
            type="button"
            onClick={() => setSubTab(tab.key)}
            style={{
              padding: '8px 14px',
              borderRadius: '6px',
              border: subTab === tab.key ? '1px solid #FF6600' : '1px solid #cbd5e1',
              backgroundColor: subTab === tab.key ? '#FF6600' : '#ffffff',
              color: subTab === tab.key ? '#ffffff' : '#1e293b',
              fontWeight: 600,
              cursor: 'pointer',
            }}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {subTab === 'types' && (
        <div className="content-card">
          <h2 style={{ marginTop: 0 }}>{t('leave.types.title', 'Leave Type Configuration')}</h2>
          <form onSubmit={handleCreateType} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))', gap: '10px', marginBottom: '14px', alignItems: 'end' }}>
            <div>
              <label htmlFor="lt-code">{t('leave.types.code', 'Code')}</label>
              <input id="lt-code" value={ltCode} onChange={(e) => setLtCode(e.target.value)} required placeholder="CL" />
            </div>
            <div>
              <label htmlFor="lt-name">{t('leave.types.name', 'Name')}</label>
              <input id="lt-name" value={ltName} onChange={(e) => setLtName(e.target.value)} required placeholder="Casual Leave" />
            </div>
            <label><input type="checkbox" checked={ltPaid} onChange={(e) => setLtPaid(e.target.checked)} /> {t('leave.types.paid', 'Paid')}</label>
            <label><input type="checkbox" checked={ltHalfDay} onChange={(e) => setLtHalfDay(e.target.checked)} /> {t('leave.types.halfDay', 'Allow Half-Day')}</label>
            <label><input type="checkbox" checked={ltCarryFwd} onChange={(e) => setLtCarryFwd(e.target.checked)} /> {t('leave.types.carryForward', 'Carry Forward')}</label>
            {ltCarryFwd && (
              <div>
                <label htmlFor="lt-maxcf">{t('leave.types.maxCf', 'Max CF Days')}</label>
                <input id="lt-maxcf" type="number" step="0.5" min="0" value={ltMaxCf} onChange={(e) => setLtMaxCf(e.target.value)} />
              </div>
            )}
            <label><input type="checkbox" checked={ltAllowNeg} onChange={(e) => setLtAllowNeg(e.target.checked)} /> {t('leave.types.allowNegative', 'Allow Negative')}</label>
            <button type="submit" className="btn-primary" disabled={saving}>{t('leave.types.create', 'Create Leave Type')}</button>
          </form>

          {types.length === 0 ? (
            <p style={{ color: '#64748b' }}>{t('leave.types.empty', 'No leave types configured yet.')}</p>
          ) : (
            <table className="data-table">
              <thead><tr><th>Code</th><th>Name</th><th>Paid</th><th>Half-Day</th><th>Negative Allowed</th><th>Status</th><th>Actions</th></tr></thead>
              <tbody>
                {types.map((lt) => (
                  <tr key={lt.id}>
                    <td>{lt.code}</td>
                    <td>{lt.name}</td>
                    <td>{lt.paid ? 'Yes' : 'No'}</td>
                    <td>{lt.allowHalfDay ? 'Yes' : 'No'}</td>
                    <td>{lt.allowNegativeBalance ? 'Yes' : 'No'}</td>
                    <td>{lt.active ? 'ACTIVE' : 'INACTIVE'}</td>
                    <td>
                      <button
                        type="button"
                        className="btn-secondary btn-sm"
                        disabled={saving}
                        onClick={async () => {
                          if (!activeOrgId) return;
                          await hrApi.setLeaveTypeActive(activeOrgId, lt.id, !lt.active);
                          await loadAll();
                        }}
                      >
                        {lt.active ? 'Deactivate' : 'Activate'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {subTab === 'policies' && (
        <div className="content-card">
          <h2 style={{ marginTop: 0 }}>{t('leave.policies.title', 'Effective-Dated Leave Policies')}</h2>
          <form onSubmit={handleCreatePolicy} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))', gap: '10px', marginBottom: '14px', alignItems: 'end' }}>
            <div>
              <label htmlFor="pol-type">{t('leave.types.name', 'Leave Type')}</label>
              <select id="pol-type" value={polTypeId} onChange={(e) => setPolTypeId(e.target.value)} required>
                <option value="">{t('select', 'Select...')}</option>
                {types.filter((lt) => lt.active).map((lt) => <option key={lt.id} value={lt.id}>{lt.code} - {lt.name}</option>)}
              </select>
            </div>
            <div>
              <label htmlFor="pol-name">{t('leave.policies.name', 'Policy Name')}</label>
              <input id="pol-name" value={polName} onChange={(e) => setPolName(e.target.value)} required />
            </div>
            <div>
              <label htmlFor="pol-from">{t('leave.policies.effectiveFrom', 'Effective From')}</label>
              <input id="pol-from" type="date" value={polFrom} onChange={(e) => setPolFrom(e.target.value)} required />
            </div>
            <div>
              <label htmlFor="pol-days">{t('leave.policies.entitlement', 'Annual Days')}</label>
              <input id="pol-days" type="number" step="0.5" min="0" value={polDays} onChange={(e) => setPolDays(e.target.value)} required />
            </div>
            <div>
              <label htmlFor="pol-freq">{t('leave.policies.frequency', 'Accrual')}</label>
              <select id="pol-freq" value={polFreq} onChange={(e) => setPolFreq(e.target.value as LeaveAccrualFrequency)}>
                <option value="ANNUAL">ANNUAL</option>
                <option value="MONTHLY">MONTHLY</option>
                <option value="QUARTERLY">QUARTERLY</option>
                <option value="NONE">NONE</option>
              </select>
            </div>
            <div>
              <label htmlFor="pol-max">{t('leave.policies.maxConsec', 'Max Consecutive')}</label>
              <input id="pol-max" type="number" step="0.5" min="0.5" value={polMaxConsec} onChange={(e) => setPolMaxConsec(e.target.value)} />
            </div>
            <button type="submit" className="btn-primary" disabled={saving}>{t('leave.policies.create', 'Create Policy')}</button>
          </form>

          {policies.length === 0 ? (
            <p style={{ color: '#64748b' }}>{t('leave.policies.empty', 'No leave policies configured yet.')}</p>
          ) : (
            <table className="data-table">
              <thead><tr><th>Policy</th><th>Leave Type</th><th>Effective</th><th>Entitlement</th><th>Accrual</th><th>Max Consec.</th></tr></thead>
              <tbody>
                {policies.map((p) => (
                  <tr key={p.id}>
                    <td>{p.policyName}</td>
                    <td>{p.leaveTypeCode}</td>
                    <td>{p.effectiveFrom}{p.effectiveTo ? ` → ${p.effectiveTo}` : ''}</td>
                    <td>{p.annualEntitlementDays}</td>
                    <td>{p.accrualFrequency}</td>
                    <td>{p.maxConsecutiveDays ?? '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {subTab === 'balances' && (
        <div className="content-card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px' }}>
            <h2 style={{ margin: 0 }}>{t('leave.balances.title', 'Employee Leave Balances')}</h2>
            <input type="number" aria-label="Leave Year" value={leaveYear} onChange={(e) => setLeaveYear(Number(e.target.value))} style={{ width: '100px' }} />
          </div>
          <form onSubmit={handleRecordOpening} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: '10px', marginBottom: '14px', alignItems: 'end' }}>
            <select aria-label="Balance Employee" value={balEmpId} onChange={(e) => setBalEmpId(e.target.value)} required>
              <option value="">{t('selectEmployee', 'Select Employee...')}</option>
              {employees.map((e) => <option key={e.id} value={e.id}>{e.employeeCode} - {e.fullName}</option>)}
            </select>
            <select aria-label="Balance Leave Type" value={balTypeId} onChange={(e) => setBalTypeId(e.target.value)} required>
              <option value="">{t('leave.types.name', 'Leave Type...')}</option>
              {types.map((lt) => <option key={lt.id} value={lt.id}>{lt.code} - {lt.name}</option>)}
            </select>
            <input type="number" step="0.5" placeholder="Days" aria-label="Balance Days" value={balDays} onChange={(e) => setBalDays(e.target.value)} required />
            <input type="text" placeholder="Remarks" aria-label="Balance Remarks" value={balRemarks} onChange={(e) => setBalRemarks(e.target.value)} />
            <button type="submit" className="btn-primary btn-sm" disabled={saving}>{t('leave.balances.recordOpening', 'Record Opening')}</button>
            <button type="button" className="btn-secondary btn-sm" disabled={saving} onClick={handleAdjustBalance}>{t('leave.balances.adjust', 'Adjust Balance')}</button>
          </form>

          {balances.length === 0 ? (
            <p style={{ color: '#64748b' }}>{t('leave.balances.empty', 'No leave balances recorded for this year.')}</p>
          ) : (
            <table className="data-table">
              <thead><tr><th>Employee</th><th>Type</th><th>Opening</th><th>Accrued</th><th>Used</th><th>Pending</th><th>Available</th></tr></thead>
              <tbody>
                {balances.map((b) => (
                  <tr key={b.id}>
                    <td>{b.employeeCode} · {b.employeeName}</td>
                    <td>{b.leaveTypeCode}</td>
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
        </div>
      )}

      {subTab === 'applications' && (
        <div className="content-card">
          <h2 style={{ marginTop: 0 }}>{t('leave.applications.title', 'Organization Leave Applications')}</h2>
          <form onSubmit={handleCreateApp} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: '10px', marginBottom: '14px', alignItems: 'end' }}>
            <select aria-label="App Employee" value={appEmpId} onChange={(e) => setAppEmpId(e.target.value)} required>
              <option value="">{t('selectEmployee', 'Select Employee...')}</option>
              {employees.map((e) => <option key={e.id} value={e.id}>{e.employeeCode} - {e.fullName}</option>)}
            </select>
            <select aria-label="App Leave Type" value={appTypeId} onChange={(e) => setAppTypeId(e.target.value)} required>
              <option value="">{t('leave.types.name', 'Leave Type...')}</option>
              {types.filter((lt) => lt.active).map((lt) => <option key={lt.id} value={lt.id}>{lt.code} - {lt.name}</option>)}
            </select>
            <input type="date" aria-label="App Start Date" value={appStart} onChange={(e) => setAppStart(e.target.value)} required />
            <input type="date" aria-label="App End Date" value={appEnd} onChange={(e) => setAppEnd(e.target.value)} required />
            <select aria-label="App Start Session" value={appStartSession} onChange={(e) => setAppStartSession(e.target.value as LeaveSession)}>
              <option value="FULL">FULL</option>
              <option value="FIRST_HALF">FIRST_HALF</option>
              <option value="SECOND_HALF">SECOND_HALF</option>
            </select>
            <select aria-label="App End Session" value={appEndSession} onChange={(e) => setAppEndSession(e.target.value as LeaveSession)}>
              <option value="FULL">FULL</option>
              <option value="FIRST_HALF">FIRST_HALF</option>
              <option value="SECOND_HALF">SECOND_HALF</option>
            </select>
            <input type="text" placeholder="Reason" value={appReason} onChange={(e) => setAppReason(e.target.value)} />
            <button type="submit" className="btn-primary btn-sm" disabled={saving}>{t('leave.applications.createDraft', 'Save Draft')}</button>
          </form>

          <div style={{ marginBottom: '10px' }}>
            <select aria-label="Filter App Status" value={filterStatus} onChange={(e) => setFilterStatus(e.target.value as '' | LeaveApplicationStatus)}>
              <option value="">{t('allStatuses', 'All Statuses')}</option>
              <option value="DRAFT">DRAFT</option>
              <option value="SUBMITTED">SUBMITTED</option>
              <option value="APPROVED">APPROVED</option>
              <option value="REJECTED">REJECTED</option>
              <option value="CANCELLED">CANCELLED</option>
            </select>
          </div>

          {applications.length === 0 ? (
            <p style={{ color: '#64748b' }}>{t('leave.applications.empty', 'No leave applications found.')}</p>
          ) : (
            <table className="data-table">
              <thead><tr><th>App #</th><th>Employee</th><th>Type</th><th>Dates</th><th>Days</th><th>Status</th><th>Actions</th></tr></thead>
              <tbody>
                {applications.map((a) => (
                  <tr key={a.id}>
                    <td>{a.applicationNumber}</td>
                    <td>{a.employeeCode} · {a.employeeName}</td>
                    <td>{a.leaveTypeCode}</td>
                    <td>{a.startDate} → {a.endDate}</td>
                    <td><strong>{a.totalDays}</strong></td>
                    <td>{a.status}</td>
                    <td>
                      {a.status === 'DRAFT' && (
                        <button type="button" className="btn-primary btn-sm" disabled={saving} onClick={() => handleSubmitApp(a.id)}>
                          {t('submit', 'Submit')}
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      {(subTab === 'approvals' || subTab === 'holidays' || subTab === 'reports') && (
        <LeaveStage15CPanels mode={subTab} onError={onError} onSuccess={onSuccess} />
      )}
    </div>
  );
};

export default LeaveManagementView;
