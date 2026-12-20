import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { useApi } from '../hooks/useApi';

type AdminTab = 'members' | 'invitations' | 'ownership' | 'roles' | 'approvals';

interface MemberRow {
  id: string;
  userId: string;
  role: string;
  customRoleId: string | null;
  createdAt: string;
}

interface InvitationRow {
  id: string;
  email: string;
  role: string;
  status: string;
  expiresAt: string;
}

interface TransferRow {
  id: string;
  fromOwnerUserId: string;
  toOwnerUserId: string;
  previousOwnerNewRole: string;
  status: string;
  expiresAt: string;
  decidedAt?: string | null;
  decisionReason?: string | null;
}

interface RoleRow {
  id: string;
  roleCode: string;
  roleName: string;
  description?: string;
  active: boolean;
  permissions: string[];
}

interface PermissionsResponse {
  supportedPermissions: string[];
  myPermissions: string[];
}

interface ApprovalRow {
  id: string;
  moduleCode: string;
  entityRef: string;
  amount: number | null;
  currentStepOrder: number;
  status: string;
}

export const EnterpriseAdminPanel: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId, user } = useAuth();
  const { request } = useApi();

  const [tab, setTab] = useState<AdminTab>('members');
  const [members, setMembers] = useState<MemberRow[]>([]);
  const [invitations, setInvitations] = useState<InvitationRow[]>([]);
  const [transfers, setTransfers] = useState<TransferRow[]>([]);
  const [roles, setRoles] = useState<RoleRow[]>([]);
  const [myPermissions, setMyPermissions] = useState<string[]>([]);
  const [approvals, setApprovals] = useState<ApprovalRow[]>([]);

  const [inviteEmail, setInviteEmail] = useState('');
  const [inviteRole, setInviteRole] = useState<'MEMBER' | 'ADMIN'>('MEMBER');

  const [transferTargetId, setTransferTargetId] = useState('');
  const [previousOwnerNewRole, setPreviousOwnerNewRole] = useState<'ADMIN' | 'MEMBER'>('ADMIN');
  const [transferToken, setTransferToken] = useState('');

  const [roleCode, setRoleCode] = useState('');
  const [roleName, setRoleName] = useState('');
  const [roleDesc, setRoleDesc] = useState('');
  const [selectedPerms, setSelectedPerms] = useState<string[]>([]);

  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  const isCurrentOwner = useMemo(
    () => members.some((m) => m.userId === user?.id && m.role.toUpperCase() === 'OWNER'),
    [members, user?.id]
  );

  const eligibleTransferTargets = useMemo(
    () => members.filter((m) => m.userId !== user?.id && m.role.toUpperCase() !== 'OWNER'),
    [members, user?.id]
  );

  const loadTab = useCallback(async (activeTab: AdminTab) => {
    if (!activeOrgId) return;
    setLoading(true);
    setErrorMsg('');
    try {
      if (activeTab === 'members') {
        setMembers(((await request('GET', `/api/enterprise/org/members?organizationId=${activeOrgId}`)) as MemberRow[]) || []);
      } else if (activeTab === 'invitations') {
        setInvitations(((await request('GET', `/api/enterprise/org/invitations?organizationId=${activeOrgId}`)) as InvitationRow[]) || []);
      } else if (activeTab === 'ownership') {
        const [memRes, trRes] = await Promise.all([
          request('GET', `/api/enterprise/org/members?organizationId=${activeOrgId}`),
          request('GET', `/api/enterprise/org/ownership-transfers?organizationId=${activeOrgId}`),
        ]);
        setMembers((memRes as MemberRow[]) || []);
        setTransfers((trRes as TransferRow[]) || []);
      } else if (activeTab === 'roles') {
        const [roleRes, permRes] = await Promise.all([
          request('GET', `/api/enterprise/org/roles?organizationId=${activeOrgId}`),
          request('GET', `/api/enterprise/org/permissions?organizationId=${activeOrgId}`),
        ]);
        setRoles((roleRes as RoleRow[]) || []);
        const p = permRes as PermissionsResponse | null;
        setMyPermissions(p?.myPermissions || []);
      } else {
        setApprovals(((await request('GET', `/api/enterprise/org/approvals?organizationId=${activeOrgId}`)) as ApprovalRow[]) || []);
      }
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : t('enterpriseAdmin.errorLoad'));
    } finally {
      setLoading(false);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [activeOrgId, request]);

  useEffect(() => {
    loadTab(tab);
  }, [tab, loadTab]);

  const handleInvite = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !inviteEmail.trim()) return;
    setErrorMsg('');
    setSuccessMsg('');
    try {
      await request('POST', `/api/enterprise/org/invitations?organizationId=${activeOrgId}`, {
        email: inviteEmail.trim(),
        role: inviteRole,
      });
      setInviteEmail('');
      setSuccessMsg(t('enterpriseAdmin.invitations.created'));
      await loadTab('invitations');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : t('enterpriseAdmin.invitations.failed'));
    }
  };

  const handleRevoke = async (id: string) => {
    if (!activeOrgId) return;
    try {
      await request('POST', `/api/enterprise/org/invitations/${id}/revoke?organizationId=${activeOrgId}`);
      await loadTab('invitations');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : t('enterpriseAdmin.invitations.revokeFailed'));
    }
  };

  const handleResend = async (id: string) => {
    if (!activeOrgId) return;
    try {
      await request('POST', `/api/enterprise/org/invitations/${id}/resend?organizationId=${activeOrgId}`);
      await loadTab('invitations');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : t('enterpriseAdmin.invitations.failed'));
    }
  };

  const handleInitiateTransfer = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !transferTargetId) return;
    if (!window.confirm(t('enterpriseAdmin.ownership.confirmInitiate'))) return;
    setErrorMsg('');
    setSuccessMsg('');
    try {
      await request('POST', `/api/enterprise/org/ownership-transfers?organizationId=${activeOrgId}`, {
        targetUserId: transferTargetId,
        previousOwnerNewRole,
      });
      setTransferTargetId('');
      setSuccessMsg(t('enterpriseAdmin.ownership.initiated'));
      await loadTab('ownership');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : t('enterpriseAdmin.ownership.failed'));
    }
  };

  const handleTransferDecision = async (action: 'accept' | 'reject') => {
    if (!activeOrgId || !transferToken.trim()) return;
    const reason = action === 'reject' ? window.prompt(t('enterpriseAdmin.ownership.rejectPrompt')) || '' : '';
    if (action === 'reject' && !reason.trim()) return;
    setErrorMsg('');
    setSuccessMsg('');
    try {
      await request('POST', `/api/enterprise/org/ownership-transfers/${action}?organizationId=${activeOrgId}`, {
        token: transferToken.trim(),
        ...(action === 'reject' ? { reason } : {}),
      });
      setTransferToken('');
      setSuccessMsg(t(action === 'accept' ? 'enterpriseAdmin.ownership.accepted' : 'enterpriseAdmin.ownership.rejected'));
      await loadTab('ownership');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : t('enterpriseAdmin.ownership.failed'));
    }
  };

  const togglePermission = (code: string) => {
    setSelectedPerms((prev) => (prev.includes(code) ? prev.filter((p) => p !== code) : [...prev, code]));
  };

  const handleCreateRole = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !roleCode.trim() || !roleName.trim()) return;
    setErrorMsg('');
    setSuccessMsg('');
    try {
      await request('POST', `/api/enterprise/org/roles?organizationId=${activeOrgId}`, {
        roleCode: roleCode.trim(),
        roleName: roleName.trim(),
        description: roleDesc.trim(),
        permissions: selectedPerms,
      });
      setRoleCode('');
      setRoleName('');
      setRoleDesc('');
      setSelectedPerms([]);
      setSuccessMsg(t('enterpriseAdmin.roles.created'));
      await loadTab('roles');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : t('enterpriseAdmin.roles.failed'));
    }
  };

  const handleDecide = async (id: string, decision: 'APPROVED' | 'REJECTED') => {
    if (!activeOrgId) return;
    const reason = decision === 'REJECTED' ? window.prompt(t('enterpriseAdmin.approvals.rejectPrompt')) || '' : 'Approved';
    if (decision === 'REJECTED' && !reason.trim()) return;
    try {
      await request('POST', `/api/enterprise/org/approvals/${id}/decide?organizationId=${activeOrgId}`, {
        decision,
        reason,
      });
      await loadTab('approvals');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : t('enterpriseAdmin.approvals.failed'));
    }
  };

  const tabs: [AdminTab, string][] = [
    ['members', t('enterpriseAdmin.tabs.members')],
    ['invitations', t('enterpriseAdmin.tabs.invitations')],
    ['ownership', t('enterpriseAdmin.tabs.ownership')],
    ['roles', t('enterpriseAdmin.tabs.roles')],
    ['approvals', t('enterpriseAdmin.tabs.approvals')],
  ];

  return (
    <div className="section-card" style={{ marginTop: '24px' }}>
      <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '16px' }}>
        {tabs.map(([key, label]) => (
          <button
            key={key}
            type="button"
            className={`btn btn-sm ${tab === key ? 'btn-primary' : 'btn-outline'}`}
            style={tab === key ? { backgroundColor: '#FF6600', borderColor: '#FF6600' } : undefined}
            onClick={() => setTab(key)}
          >
            {label}
          </button>
        ))}
      </div>

      {errorMsg && <div className="alert alert-danger mb-2" role="alert">{errorMsg}</div>}
      {successMsg && <div className="alert alert-success mb-2">{successMsg}</div>}
      {loading && <p>{t('enterpriseAdmin.loading')}</p>}

      {!loading && tab === 'members' && (
        <table className="data-table">
          <thead>
            <tr>
              <th>{t('enterpriseAdmin.members.userCol')}</th>
              <th>{t('enterpriseAdmin.members.roleCol')}</th>
              <th>{t('enterpriseAdmin.members.customRoleCol')}</th>
            </tr>
          </thead>
          <tbody>
            {members.length === 0 ? (
              <tr><td colSpan={3}>{t('enterpriseAdmin.emptyMembers')}</td></tr>
            ) : members.map((m) => (
              <tr key={m.id}>
                <td>{m.userId}</td>
                <td><span className="badge badge-posted">{m.role}</span></td>
                <td>{m.customRoleId || '—'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      {!loading && tab === 'invitations' && (
        <>
          <form onSubmit={handleInvite} style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '16px' }}>
            <input
              type="email"
              className="form-control"
              placeholder={t('enterpriseAdmin.invitations.emailPlaceholder')}
              value={inviteEmail}
              onChange={(e) => setInviteEmail(e.target.value)}
              required
              style={{ maxWidth: '280px' }}
            />
            <select
              className="form-control"
              value={inviteRole}
              onChange={(e) => setInviteRole(e.target.value as 'MEMBER' | 'ADMIN')}
              style={{ maxWidth: '140px' }}
            >
              <option value="MEMBER">MEMBER</option>
              <option value="ADMIN">ADMIN</option>
            </select>
            <button type="submit" className="btn btn-primary" style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}>
              {t('enterpriseAdmin.invitations.send')}
            </button>
          </form>
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('enterpriseAdmin.invitations.emailCol')}</th>
                <th>{t('enterpriseAdmin.members.roleCol')}</th>
                <th>{t('enterpriseAdmin.invitations.statusCol')}</th>
                <th>{t('enterpriseAdmin.invitations.actionCol')}</th>
              </tr>
            </thead>
            <tbody>
              {invitations.length === 0 ? (
                <tr><td colSpan={4}>{t('enterpriseAdmin.emptyInvitations')}</td></tr>
              ) : invitations.map((inv) => (
                <tr key={inv.id}>
                  <td>{inv.email}</td>
                  <td>{inv.role}</td>
                  <td><span className="badge badge-draft">{inv.status}</span></td>
                  <td>
                    {inv.status === 'PENDING' && (
                      <div style={{ display: 'flex', gap: '6px' }}>
                        <button type="button" className="btn btn-sm btn-outline" onClick={() => handleResend(inv.id)}>
                          {t('enterpriseAdmin.invitations.resend')}
                        </button>
                        <button type="button" className="btn btn-sm btn-outline" onClick={() => handleRevoke(inv.id)}>
                          {t('enterpriseAdmin.invitations.revoke')}
                        </button>
                      </div>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}

      {!loading && tab === 'ownership' && (
        <div>
          <h3>{t('enterpriseAdmin.ownership.title')}</h3>
          <p className="subtitle">{t('enterpriseAdmin.ownership.description')}</p>

          {isCurrentOwner ? (
            <form onSubmit={handleInitiateTransfer} style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', alignItems: 'flex-end', marginBottom: '16px' }}>
              <div className="form-group" style={{ marginBottom: 0 }}>
                <label htmlFor="transfer-target">{t('enterpriseAdmin.ownership.targetLabel')}</label>
                <select
                  id="transfer-target"
                  className="form-control"
                  value={transferTargetId}
                  onChange={(e) => setTransferTargetId(e.target.value)}
                  required
                >
                  <option value="">{t('enterpriseAdmin.ownership.selectMember')}</option>
                  {eligibleTransferTargets.map((m) => (
                    <option key={m.userId} value={m.userId}>{m.userId} ({m.role})</option>
                  ))}
                </select>
              </div>
              <div className="form-group" style={{ marginBottom: 0 }}>
                <label htmlFor="transfer-prev-role">{t('enterpriseAdmin.ownership.prevRoleLabel')}</label>
                <select
                  id="transfer-prev-role"
                  className="form-control"
                  value={previousOwnerNewRole}
                  onChange={(e) => setPreviousOwnerNewRole(e.target.value as 'ADMIN' | 'MEMBER')}
                >
                  <option value="ADMIN">ADMIN</option>
                  <option value="MEMBER">MEMBER</option>
                </select>
              </div>
              <button type="submit" className="btn btn-primary" style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}>
                {t('enterpriseAdmin.ownership.initiate')}
              </button>
            </form>
          ) : (
            <div className="alert alert-info mb-3">{t('enterpriseAdmin.ownership.ownerOnly')}</div>
          )}

          <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '16px' }}>
            <input
              type="text"
              className="form-control"
              placeholder={t('enterpriseAdmin.ownership.tokenPlaceholder')}
              value={transferToken}
              onChange={(e) => setTransferToken(e.target.value)}
              style={{ maxWidth: '340px' }}
            />
            <button type="button" className="btn btn-primary" style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }} onClick={() => handleTransferDecision('accept')}>
              {t('enterpriseAdmin.ownership.accept')}
            </button>
            <button type="button" className="btn btn-outline" onClick={() => handleTransferDecision('reject')}>
              {t('enterpriseAdmin.ownership.reject')}
            </button>
          </div>

          <h4>{t('enterpriseAdmin.ownership.historyTitle')}</h4>
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('enterpriseAdmin.ownership.fromCol')}</th>
                <th>{t('enterpriseAdmin.ownership.toCol')}</th>
                <th>{t('enterpriseAdmin.ownership.prevRoleCol')}</th>
                <th>{t('enterpriseAdmin.invitations.statusCol')}</th>
              </tr>
            </thead>
            <tbody>
              {transfers.length === 0 ? (
                <tr><td colSpan={4}>{t('enterpriseAdmin.emptyTransfers')}</td></tr>
              ) : transfers.map((tr) => (
                <tr key={tr.id}>
                  <td>{tr.fromOwnerUserId}</td>
                  <td>{tr.toOwnerUserId}</td>
                  <td>{tr.previousOwnerNewRole}</td>
                  <td><span className="badge badge-draft">{tr.status}</span></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {!loading && tab === 'roles' && (
        <div>
          <p className="subtitle">{t('enterpriseAdmin.roles.note')}</p>
          {myPermissions.includes('ORG_MANAGE_ROLES') && (
            <form onSubmit={handleCreateRole} className="mb-3" style={{ padding: '12px', border: '1px solid #e2e8f0', borderRadius: '6px' }}>
              <h4 style={{ marginTop: 0 }}>{t('enterpriseAdmin.roles.createTitle')}</h4>
              <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '10px' }}>
                <input
                  type="text"
                  className="form-control"
                  placeholder={t('enterpriseAdmin.roles.codeLabel')}
                  aria-label={t('enterpriseAdmin.roles.codeLabel')}
                  value={roleCode}
                  onChange={(e) => setRoleCode(e.target.value)}
                  required
                  style={{ maxWidth: '180px' }}
                />
                <input
                  type="text"
                  className="form-control"
                  placeholder={t('enterpriseAdmin.roles.nameLabel')}
                  aria-label={t('enterpriseAdmin.roles.nameLabel')}
                  value={roleName}
                  onChange={(e) => setRoleName(e.target.value)}
                  required
                  style={{ maxWidth: '220px' }}
                />
                <input
                  type="text"
                  className="form-control"
                  placeholder={t('enterpriseAdmin.roles.descLabel')}
                  aria-label={t('enterpriseAdmin.roles.descLabel')}
                  value={roleDesc}
                  onChange={(e) => setRoleDesc(e.target.value)}
                  style={{ maxWidth: '260px' }}
                />
              </div>
              <div style={{ marginBottom: '10px' }}>
                <div style={{ fontWeight: 600, marginBottom: '6px' }}>{t('enterpriseAdmin.roles.permsLabel')}</div>
                <div style={{ display: 'flex', gap: '12px', flexWrap: 'wrap' }}>
                  {myPermissions.map((code) => (
                    <label key={code} style={{ display: 'flex', gap: '4px', alignItems: 'center', fontSize: '0.88em' }}>
                      <input
                        type="checkbox"
                        checked={selectedPerms.includes(code)}
                        onChange={() => togglePermission(code)}
                      />
                      {code}
                    </label>
                  ))}
                </div>
              </div>
              <button type="submit" className="btn btn-primary btn-sm" style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}>
                {t('enterpriseAdmin.roles.createBtn')}
              </button>
            </form>
          )}
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('enterpriseAdmin.roles.codeCol')}</th>
                <th>{t('enterpriseAdmin.roles.nameCol')}</th>
                <th>{t('enterpriseAdmin.roles.permsCol')}</th>
                <th>{t('enterpriseAdmin.roles.statusCol')}</th>
              </tr>
            </thead>
            <tbody>
              {roles.length === 0 ? (
                <tr><td colSpan={4}>{t('enterpriseAdmin.emptyRoles')}</td></tr>
              ) : roles.map((r) => (
                <tr key={r.id}>
                  <td><strong>{r.roleCode}</strong></td>
                  <td>{r.roleName}</td>
                  <td>{r.permissions.join(', ') || '—'}</td>
                  <td>{r.active ? t('enterpriseAdmin.roles.active') : t('enterpriseAdmin.roles.inactive')}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {!loading && tab === 'approvals' && (
        <table className="data-table">
          <thead>
            <tr>
              <th>{t('enterpriseAdmin.approvals.moduleCol')}</th>
              <th>{t('enterpriseAdmin.approvals.refCol')}</th>
              <th>{t('enterpriseAdmin.approvals.stepCol')}</th>
              <th>{t('enterpriseAdmin.approvals.statusCol')}</th>
              <th>{t('enterpriseAdmin.approvals.actionsCol')}</th>
            </tr>
          </thead>
          <tbody>
            {approvals.length === 0 ? (
              <tr><td colSpan={5}>{t('enterpriseAdmin.emptyApprovals')}</td></tr>
            ) : approvals.map((a) => (
              <tr key={a.id}>
                <td>{a.moduleCode}</td>
                <td>{a.entityRef || a.id}</td>
                <td>{a.currentStepOrder}</td>
                <td><span className="badge badge-draft">{a.status}</span></td>
                <td>
                  {a.status === 'PENDING' && (
                    <div style={{ display: 'flex', gap: '6px' }}>
                      <button
                        type="button"
                        className="btn btn-sm btn-primary"
                        style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
                        onClick={() => handleDecide(a.id, 'APPROVED')}
                      >
                        {t('enterpriseAdmin.approvals.approve')}
                      </button>
                      <button type="button" className="btn btn-sm btn-outline" onClick={() => handleDecide(a.id, 'REJECTED')}>
                        {t('enterpriseAdmin.approvals.reject')}
                      </button>
                    </div>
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
