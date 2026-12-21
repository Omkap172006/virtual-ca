import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { useApi } from '../hooks/useApi';
import {
  Alert,
  Badge,
  BadgeVariant,
  Button,
  Card,
  ConfirmDialog,
  EmptyState,
  LoadingSkeleton,
  Modal,
} from './ui';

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

const roleBadgeVariant = (role: string): BadgeVariant => {
  const upper = role.toUpperCase();
  if (upper === 'OWNER') return 'primary';
  if (upper === 'ADMIN') return 'info';
  return 'neutral';
};

const statusBadgeVariant = (status: string): BadgeVariant => {
  const upper = status.toUpperCase();
  if (upper === 'APPROVED' || upper === 'ACCEPTED' || upper === 'ACTIVE') return 'success';
  if (upper === 'PENDING') return 'warning';
  if (upper === 'REJECTED' || upper === 'REVOKED' || upper === 'EXPIRED') return 'error';
  return 'neutral';
};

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
  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  // Accessible dialog state (replaces window.confirm / window.prompt)
  const [revokeTarget, setRevokeTarget] = useState<InvitationRow | null>(null);
  const [confirmTransferOpen, setConfirmTransferOpen] = useState(false);
  const [reasonModal, setReasonModal] = useState<{
    kind: 'transferReject' | 'approvalReject';
    targetId?: string;
    title: string;
  } | null>(null);
  const [reasonInput, setReasonInput] = useState('');
  const [reasonError, setReasonError] = useState('');

  const loadSeqRef = useRef(0);

  // Immediately clear all org-scoped state on organization switch to prevent stale cross-tenant data
  useEffect(() => {
    loadSeqRef.current += 1;
    setMembers([]);
    setInvitations([]);
    setTransfers([]);
    setRoles([]);
    setMyPermissions([]);
    setApprovals([]);
    setTransferTargetId('');
    setTransferToken('');
    setInviteEmail('');
    setRoleCode('');
    setRoleName('');
    setRoleDesc('');
    setSelectedPerms([]);
    setRevokeTarget(null);
    setConfirmTransferOpen(false);
    setReasonModal(null);
    setReasonInput('');
    setReasonError('');
    setErrorMsg('');
    setSuccessMsg('');
    setLoading(false);
  }, [activeOrgId]);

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
    const seq = ++loadSeqRef.current;
    setLoading(true);
    setErrorMsg('');
    try {
      if (activeTab === 'members') {
        const res = ((await request('GET', `/api/enterprise/org/members?organizationId=${activeOrgId}`)) as MemberRow[]) || [];
        if (seq !== loadSeqRef.current) return;
        setMembers(res);
      } else if (activeTab === 'invitations') {
        const res = ((await request('GET', `/api/enterprise/org/invitations?organizationId=${activeOrgId}`)) as InvitationRow[]) || [];
        if (seq !== loadSeqRef.current) return;
        setInvitations(res);
      } else if (activeTab === 'ownership') {
        const [memRes, trRes] = await Promise.all([
          request('GET', `/api/enterprise/org/members?organizationId=${activeOrgId}`),
          request('GET', `/api/enterprise/org/ownership-transfers?organizationId=${activeOrgId}`),
        ]);
        if (seq !== loadSeqRef.current) return;
        setMembers((memRes as MemberRow[]) || []);
        setTransfers((trRes as TransferRow[]) || []);
      } else if (activeTab === 'roles') {
        const [roleRes, permRes] = await Promise.all([
          request('GET', `/api/enterprise/org/roles?organizationId=${activeOrgId}`),
          request('GET', `/api/enterprise/org/permissions?organizationId=${activeOrgId}`),
        ]);
        if (seq !== loadSeqRef.current) return;
        setRoles((roleRes as RoleRow[]) || []);
        const p = permRes as PermissionsResponse | null;
        setMyPermissions(p?.myPermissions || []);
      } else {
        const res = ((await request('GET', `/api/enterprise/org/approvals?organizationId=${activeOrgId}`)) as ApprovalRow[]) || [];
        if (seq !== loadSeqRef.current) return;
        setApprovals(res);
      }
    } catch (err: unknown) {
      if (seq !== loadSeqRef.current) return;
      setErrorMsg(err instanceof Error ? err.message : t('enterpriseAdmin.errorLoad'));
    } finally {
      if (seq === loadSeqRef.current) {
        setLoading(false);
      }
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [activeOrgId, request]);

  useEffect(() => {
    loadTab(tab);
  }, [tab, loadTab]);

  const handleInvite = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !inviteEmail.trim() || submitting) return;
    setSubmitting(true);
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
    } finally {
      setSubmitting(false);
    }
  };

  const handleConfirmRevoke = async () => {
    if (!activeOrgId || !revokeTarget || submitting) return;
    setSubmitting(true);
    setErrorMsg('');
    try {
      await request('POST', `/api/enterprise/org/invitations/${revokeTarget.id}/revoke?organizationId=${activeOrgId}`);
      setRevokeTarget(null);
      await loadTab('invitations');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : t('enterpriseAdmin.invitations.revokeFailed'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleResend = async (id: string) => {
    if (!activeOrgId || submitting) return;
    setSubmitting(true);
    setErrorMsg('');
    try {
      await request('POST', `/api/enterprise/org/invitations/${id}/resend?organizationId=${activeOrgId}`);
      await loadTab('invitations');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : t('enterpriseAdmin.invitations.failed'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleRequestTransfer = (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !transferTargetId || submitting) return;
    setConfirmTransferOpen(true);
  };

  const handleConfirmTransfer = async () => {
    if (!activeOrgId || !transferTargetId || submitting) return;
    setSubmitting(true);
    setErrorMsg('');
    setSuccessMsg('');
    try {
      await request('POST', `/api/enterprise/org/ownership-transfers?organizationId=${activeOrgId}`, {
        targetUserId: transferTargetId,
        previousOwnerNewRole,
      });
      setConfirmTransferOpen(false);
      setTransferTargetId('');
      setSuccessMsg(t('enterpriseAdmin.ownership.initiated'));
      await loadTab('ownership');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : t('enterpriseAdmin.ownership.failed'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleTransferDecision = async (action: 'accept' | 'reject', reason?: string) => {
    if (!activeOrgId || !transferToken.trim() || submitting) return;
    setSubmitting(true);
    setErrorMsg('');
    setSuccessMsg('');
    try {
      await request('POST', `/api/enterprise/org/ownership-transfers/${action}?organizationId=${activeOrgId}`, {
        token: transferToken.trim(),
        ...(action === 'reject' && reason ? { reason } : {}),
      });
      setTransferToken('');
      setReasonModal(null);
      setReasonInput('');
      setReasonError('');
      setSuccessMsg(t(action === 'accept' ? 'enterpriseAdmin.ownership.accepted' : 'enterpriseAdmin.ownership.rejected'));
      await loadTab('ownership');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : t('enterpriseAdmin.ownership.failed'));
    } finally {
      setSubmitting(false);
    }
  };

  const togglePermission = (code: string) => {
    setSelectedPerms((prev) => (prev.includes(code) ? prev.filter((p) => p !== code) : [...prev, code]));
  };

  const handleCreateRole = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !roleCode.trim() || !roleName.trim() || submitting) return;
    setSubmitting(true);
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
    } finally {
      setSubmitting(false);
    }
  };

  const handleApprove = async (id: string) => {
    if (!activeOrgId || submitting) return;
    setSubmitting(true);
    setErrorMsg('');
    try {
      await request('POST', `/api/enterprise/org/approvals/${id}/decide?organizationId=${activeOrgId}`, {
        decision: 'APPROVED',
        reason: 'Approved',
      });
      await loadTab('approvals');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : t('enterpriseAdmin.approvals.failed'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleSubmitReasonModal = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!reasonModal || !activeOrgId || submitting) return;
    const trimmed = reasonInput.trim();
    if (!trimmed) {
      setReasonError(t('enterpriseAdmin.reasonRequired', 'A reason is required.'));
      return;
    }
    setReasonError('');
    if (reasonModal.kind === 'transferReject') {
      await handleTransferDecision('reject', trimmed);
      return;
    }
    if (!reasonModal.targetId) return;
    setSubmitting(true);
    setErrorMsg('');
    try {
      await request('POST', `/api/enterprise/org/approvals/${reasonModal.targetId}/decide?organizationId=${activeOrgId}`, {
        decision: 'REJECTED',
        reason: trimmed,
      });
      setReasonModal(null);
      setReasonInput('');
      await loadTab('approvals');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : t('enterpriseAdmin.approvals.failed'));
    } finally {
      setSubmitting(false);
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
    <div className="vca-op-module">
      <div className="vca-op-tabs-card">
        <div className="vca-op-tabs">
          {tabs.map(([key, label]) => (
            <button
              key={key}
              type="button"
              aria-pressed={tab === key}
              className={`vca-op-tab-btn ${tab === key ? 'active' : ''}`}
              onClick={() => {
                setTab(key);
                setErrorMsg('');
                setSuccessMsg('');
              }}
            >
              {label}
            </button>
          ))}
        </div>
      </div>

      {errorMsg && (
        <Alert variant="error">
          <div className="vca-op-alert-row">
            <span>{errorMsg}</span>
            <Button variant="secondary" size="sm" onClick={() => loadTab(tab)}>
              {t('enterpriseAdmin.retry', 'Retry')}
            </Button>
          </div>
        </Alert>
      )}
      {successMsg && (
        <Alert variant="success" onDismiss={() => setSuccessMsg('')}>
          {successMsg}
        </Alert>
      )}

      <Card>
        {loading && <LoadingSkeleton rows={4} />}

        {!loading && tab === 'members' && (
          members.length === 0 ? (
            <EmptyState title={t('enterpriseAdmin.emptyMembers')} />
          ) : (
            <div className="vca-op-table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>{t('enterpriseAdmin.members.userCol')}</th>
                    <th>{t('enterpriseAdmin.members.roleCol')}</th>
                    <th>{t('enterpriseAdmin.members.customRoleCol')}</th>
                  </tr>
                </thead>
                <tbody>
                  {members.map((m) => (
                    <tr key={m.id}>
                      <td><code style={{ fontSize: '0.82rem' }}>{m.userId}</code></td>
                      <td><Badge variant={roleBadgeVariant(m.role)}>{m.role}</Badge></td>
                      <td>{m.customRoleId ? <code style={{ fontSize: '0.82rem' }}>{m.customRoleId}</code> : '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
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
              <Button type="submit" variant="primary" loading={submitting}>
                {t('enterpriseAdmin.invitations.send')}
              </Button>
            </form>
            {invitations.length === 0 ? (
              <EmptyState title={t('enterpriseAdmin.emptyInvitations')} />
            ) : (
              <div className="vca-op-table-wrap">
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
                    {invitations.map((inv) => (
                      <tr key={inv.id}>
                        <td>{inv.email}</td>
                        <td><Badge variant={roleBadgeVariant(inv.role)}>{inv.role}</Badge></td>
                        <td><Badge variant={statusBadgeVariant(inv.status)}>{inv.status}</Badge></td>
                        <td>
                          {inv.status === 'PENDING' && (
                            <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                              <Button variant="outline" size="sm" disabled={submitting} onClick={() => handleResend(inv.id)}>
                                {t('enterpriseAdmin.invitations.resend')}
                              </Button>
                              <Button variant="outline" size="sm" disabled={submitting} onClick={() => setRevokeTarget(inv)}>
                                {t('enterpriseAdmin.invitations.revoke')}
                              </Button>
                            </div>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </>
        )}

        {!loading && tab === 'ownership' && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
            <div>
              <h3 style={{ margin: 0 }}>{t('enterpriseAdmin.ownership.title')}</h3>
              <p className="subtitle" style={{ marginTop: '4px' }}>{t('enterpriseAdmin.ownership.description')}</p>
            </div>

            {isCurrentOwner ? (
              <form onSubmit={handleRequestTransfer} style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', alignItems: 'flex-end' }}>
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
                <Button type="submit" variant="primary" disabled={submitting || !transferTargetId}>
                  {t('enterpriseAdmin.ownership.initiate')}
                </Button>
              </form>
            ) : (
              <Alert variant="info">{t('enterpriseAdmin.ownership.ownerOnly')}</Alert>
            )}

            <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
              <input
                type="text"
                className="form-control"
                placeholder={t('enterpriseAdmin.ownership.tokenPlaceholder')}
                value={transferToken}
                onChange={(e) => setTransferToken(e.target.value)}
                style={{ maxWidth: '340px' }}
              />
              <Button variant="primary" disabled={submitting || !transferToken.trim()} onClick={() => handleTransferDecision('accept')}>
                {t('enterpriseAdmin.ownership.accept')}
              </Button>
              <Button
                variant="outline"
                disabled={submitting || !transferToken.trim()}
                onClick={() => {
                  setReasonInput('');
                  setReasonError('');
                  setReasonModal({
                    kind: 'transferReject',
                    title: t('enterpriseAdmin.ownership.rejectTitle', 'Reject Ownership Transfer'),
                  });
                }}
              >
                {t('enterpriseAdmin.ownership.reject')}
              </Button>
            </div>

            <div>
              <h4 style={{ marginBottom: '8px' }}>{t('enterpriseAdmin.ownership.historyTitle')}</h4>
              {transfers.length === 0 ? (
                <EmptyState title={t('enterpriseAdmin.emptyTransfers')} />
              ) : (
                <div className="vca-op-table-wrap">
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
                      {transfers.map((tr) => (
                        <tr key={tr.id}>
                          <td><code style={{ fontSize: '0.82rem' }}>{tr.fromOwnerUserId}</code></td>
                          <td><code style={{ fontSize: '0.82rem' }}>{tr.toOwnerUserId}</code></td>
                          <td><Badge variant={roleBadgeVariant(tr.previousOwnerNewRole)}>{tr.previousOwnerNewRole}</Badge></td>
                          <td><Badge variant={statusBadgeVariant(tr.status)}>{tr.status}</Badge></td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </div>
        )}

        {!loading && tab === 'roles' && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
            <p className="subtitle" style={{ margin: 0 }}>{t('enterpriseAdmin.roles.note')}</p>
            {myPermissions.includes('ORG_MANAGE_ROLES') && (
              <form onSubmit={handleCreateRole} style={{ padding: '14px', border: '1px solid var(--vca-border)', borderRadius: 'var(--vca-radius-md)' }}>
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
                <Button type="submit" variant="primary" size="sm" loading={submitting}>
                  {t('enterpriseAdmin.roles.createBtn')}
                </Button>
              </form>
            )}
            {roles.length === 0 ? (
              <EmptyState title={t('enterpriseAdmin.emptyRoles')} />
            ) : (
              <div className="vca-op-table-wrap">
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
                    {roles.map((r) => (
                      <tr key={r.id}>
                        <td><strong>{r.roleCode}</strong></td>
                        <td>{r.roleName}</td>
                        <td>
                          {r.permissions.length === 0 ? '—' : (
                            <div style={{ display: 'flex', gap: '4px', flexWrap: 'wrap' }}>
                              {r.permissions.map((p) => <Badge key={p} variant="neutral">{p}</Badge>)}
                            </div>
                          )}
                        </td>
                        <td>
                          <Badge variant={r.active ? 'success' : 'neutral'}>
                            {r.active ? t('enterpriseAdmin.roles.active') : t('enterpriseAdmin.roles.inactive')}
                          </Badge>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        )}

        {!loading && tab === 'approvals' && (
          approvals.length === 0 ? (
            <EmptyState title={t('enterpriseAdmin.emptyApprovals')} />
          ) : (
            <div className="vca-op-table-wrap">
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
                  {approvals.map((a) => (
                    <tr key={a.id}>
                      <td>{a.moduleCode}</td>
                      <td>{a.entityRef || a.id}</td>
                      <td className="vca-op-num">{a.currentStepOrder}</td>
                      <td><Badge variant={statusBadgeVariant(a.status)}>{a.status}</Badge></td>
                      <td>
                        {a.status === 'PENDING' && (
                          <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                            <Button variant="primary" size="sm" disabled={submitting} onClick={() => handleApprove(a.id)}>
                              {t('enterpriseAdmin.approvals.approve')}
                            </Button>
                            <Button
                              variant="outline"
                              size="sm"
                              disabled={submitting}
                              onClick={() => {
                                setReasonInput('');
                                setReasonError('');
                                setReasonModal({
                                  kind: 'approvalReject',
                                  targetId: a.id,
                                  title: t('enterpriseAdmin.approvals.rejectTitle', 'Reject Approval Request'),
                                });
                              }}
                            >
                              {t('enterpriseAdmin.approvals.reject')}
                            </Button>
                          </div>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}
      </Card>

      <ConfirmDialog
        open={revokeTarget !== null}
        title={t('enterpriseAdmin.invitations.revokeTitle', 'Revoke Invitation')}
        description={t('enterpriseAdmin.invitations.revokeConfirm', { email: revokeTarget?.email || '' })}
        confirmLabel={t('enterpriseAdmin.confirm', 'Confirm')}
        cancelLabel={t('enterpriseAdmin.cancel', 'Cancel')}
        variant="danger"
        loading={submitting}
        onConfirm={handleConfirmRevoke}
        onCancel={() => setRevokeTarget(null)}
      />

      <ConfirmDialog
        open={confirmTransferOpen}
        title={t('enterpriseAdmin.ownership.confirmTitle', 'Confirm Ownership Transfer')}
        description={t('enterpriseAdmin.ownership.confirmInitiate')}
        confirmLabel={t('enterpriseAdmin.confirm', 'Confirm')}
        cancelLabel={t('enterpriseAdmin.cancel', 'Cancel')}
        variant="danger"
        loading={submitting}
        onConfirm={handleConfirmTransfer}
        onCancel={() => setConfirmTransferOpen(false)}
      />

      <Modal
        open={reasonModal !== null}
        title={reasonModal?.title || ''}
        closeLabel={t('enterpriseAdmin.cancel', 'Cancel')}
        onClose={() => {
          setReasonModal(null);
          setReasonInput('');
          setReasonError('');
        }}
        footer={
          <>
            <Button
              variant="outline"
              disabled={submitting}
              onClick={() => {
                setReasonModal(null);
                setReasonInput('');
                setReasonError('');
              }}
            >
              {t('enterpriseAdmin.cancel', 'Cancel')}
            </Button>
            <Button type="submit" form="vca-reason-form" variant="danger" loading={submitting}>
              {t('enterpriseAdmin.confirm', 'Confirm')}
            </Button>
          </>
        }
      >
        <form id="vca-reason-form" onSubmit={handleSubmitReasonModal}>
          <div className="form-group" style={{ marginBottom: 0 }}>
            <label htmlFor="vca-reason-input">{t('enterpriseAdmin.reasonLabel', 'Reason')}</label>
            <textarea
              id="vca-reason-input"
              className="form-control"
              rows={3}
              value={reasonInput}
              onChange={(e) => {
                setReasonInput(e.target.value);
                if (reasonError) setReasonError('');
              }}
              placeholder={t('enterpriseAdmin.reasonPlaceholder', 'Enter a clear reason…')}
              required
            />
            {reasonError && (
              <p role="alert" style={{ color: 'var(--vca-error-text)', fontSize: '0.85rem', margin: '6px 0 0' }}>
                {reasonError}
              </p>
            )}
          </div>
        </form>
      </Modal>
    </div>
  );
};
