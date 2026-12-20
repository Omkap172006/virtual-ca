import React, { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { useApi } from '../hooks/useApi';

type AdminTab = 'members' | 'invitations' | 'roles' | 'approvals';

interface MemberRow { id: string; userId: string; role: string; customRoleId: string | null; createdAt: string; }
interface InvitationRow { id: string; email: string; role: string; status: string; expiresAt: string; }
interface RoleRow { id: string; roleCode: string; roleName: string; description?: string; active: boolean; permissions: string[]; }
interface ApprovalRow { id: string; moduleCode: string; entityRef: string; amount: number | null; currentStepOrder: number; status: string; }

export const EnterpriseAdminPanel: React.FC = () => {
  const { activeOrgId } = useAuth();
  const { request } = useApi();

  const [tab, setTab] = useState<AdminTab>('members');
  const [members, setMembers] = useState<MemberRow[]>([]);
  const [invitations, setInvitations] = useState<InvitationRow[]>([]);
  const [roles, setRoles] = useState<RoleRow[]>([]);
  const [approvals, setApprovals] = useState<ApprovalRow[]>([]);
  const [inviteEmail, setInviteEmail] = useState('');
  const [inviteRole, setInviteRole] = useState<'MEMBER' | 'ADMIN'>('MEMBER');
  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  const loadTab = useCallback(async (activeTab: AdminTab) => {
    if (!activeOrgId) return;
    setLoading(true);
    setErrorMsg('');
    try {
      if (activeTab === 'members') {
        setMembers(((await request('GET', `/api/enterprise/org/members?organizationId=${activeOrgId}`)) as MemberRow[]) || []);
      } else if (activeTab === 'invitations') {
        setInvitations(((await request('GET', `/api/enterprise/org/invitations?organizationId=${activeOrgId}`)) as InvitationRow[]) || []);
      } else if (activeTab === 'roles') {
        setRoles(((await request('GET', `/api/enterprise/org/roles?organizationId=${activeOrgId}`)) as RoleRow[]) || []);
      } else {
        setApprovals(((await request('GET', `/api/enterprise/org/approvals?organizationId=${activeOrgId}`)) as ApprovalRow[]) || []);
      }
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Unable to load administration data');
    } finally {
      setLoading(false);
    }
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
      setSuccessMsg('Invitation created successfully');
      await loadTab('invitations');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to create invitation');
    }
  };

  const handleRevoke = async (id: string) => {
    if (!activeOrgId) return;
    try {
      await request('POST', `/api/enterprise/org/invitations/${id}/revoke?organizationId=${activeOrgId}`);
      await loadTab('invitations');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to revoke invitation');
    }
  };

  const handleDecide = async (id: string, decision: 'APPROVED' | 'REJECTED') => {
    if (!activeOrgId) return;
    const reason = decision === 'REJECTED' ? window.prompt('Reason for rejection:') || '' : 'Approved';
    if (decision === 'REJECTED' && !reason.trim()) return;
    try {
      await request('POST', `/api/enterprise/org/approvals/${id}/decide?organizationId=${activeOrgId}`, {
        decision,
        reason,
      });
      await loadTab('approvals');
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to submit decision');
    }
  };

  return (
    <div className="section-card" style={{ marginTop: '24px' }}>
      <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '16px' }}>
        {([
          ['members', 'Members'],
          ['invitations', 'Invitations'],
          ['roles', 'Roles & Permissions'],
          ['approvals', 'Approvals'],
        ] as [AdminTab, string][]).map(([key, label]) => (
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
      {loading && <p>Loading…</p>}

      {!loading && tab === 'members' && (
        <table className="data-table">
          <thead>
            <tr><th>User ID</th><th>Role</th><th>Custom Role</th></tr>
          </thead>
          <tbody>
            {members.length === 0 ? (
              <tr><td colSpan={3}>No members found.</td></tr>
            ) : members.map((m) => (
              <tr key={m.id}><td>{m.userId}</td><td><span className="badge badge-posted">{m.role}</span></td><td>{m.customRoleId || '—'}</td></tr>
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
              placeholder="colleague@company.com"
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
              Send Invite
            </button>
          </form>
          <table className="data-table">
            <thead>
              <tr><th>Email</th><th>Role</th><th>Status</th><th>Action</th></tr>
            </thead>
            <tbody>
              {invitations.length === 0 ? (
                <tr><td colSpan={4}>No invitations yet.</td></tr>
              ) : invitations.map((inv) => (
                <tr key={inv.id}>
                  <td>{inv.email}</td>
                  <td>{inv.role}</td>
                  <td><span className="badge badge-draft">{inv.status}</span></td>
                  <td>
                    {inv.status === 'PENDING' && (
                      <button type="button" className="btn btn-sm btn-outline" onClick={() => handleRevoke(inv.id)}>
                        Revoke
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}

      {!loading && tab === 'roles' && (
        <table className="data-table">
          <thead>
            <tr><th>Code</th><th>Name</th><th>Permissions</th><th>Status</th></tr>
          </thead>
          <tbody>
            {roles.length === 0 ? (
              <tr><td colSpan={4}>No custom roles configured. Built-in OWNER, ADMIN, and MEMBER roles are active.</td></tr>
            ) : roles.map((r) => (
              <tr key={r.id}>
                <td><strong>{r.roleCode}</strong></td>
                <td>{r.roleName}</td>
                <td>{r.permissions.join(', ') || '—'}</td>
                <td>{r.active ? 'Active' : 'Inactive'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      {!loading && tab === 'approvals' && (
        <table className="data-table">
          <thead>
            <tr><th>Module</th><th>Reference</th><th>Step</th><th>Status</th><th>Actions</th></tr>
          </thead>
          <tbody>
            {approvals.length === 0 ? (
              <tr><td colSpan={5}>No approval workflows pending.</td></tr>
            ) : approvals.map((a) => (
              <tr key={a.id}>
                <td>{a.moduleCode}</td>
                <td>{a.entityRef || a.id}</td>
                <td>{a.currentStepOrder}</td>
                <td><span className="badge badge-draft">{a.status}</span></td>
                <td>
                  {a.status === 'PENDING' && (
                    <div style={{ display: 'flex', gap: '6px' }}>
                      <button type="button" className="btn btn-sm btn-primary" style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }} onClick={() => handleDecide(a.id, 'APPROVED')}>
                        Approve
                      </button>
                      <button type="button" className="btn btn-sm btn-outline" onClick={() => handleDecide(a.id, 'REJECTED')}>
                        Reject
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
