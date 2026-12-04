import React, { useEffect, useState, useCallback } from 'react';
import { useTranslation } from 'react-i18next';
import { useApi } from '../hooks/useApi';
import { useAuth } from '../context/AuthContext';

export interface OrgData {
  id?: string;
  businessName: string;
  businessCategory: string;
  country: string;
  interfaceLanguage: string;
  currency: string;
  isActive?: boolean;
  businessAddress?: string;
  contactEmail?: string;
  contactNumber?: string;
  taxId?: string;
  currentRole?: string;
}

export interface MemberData {
  id: string;
  userId: string;
  fullName: string;
  email: string;
  role: string;
  joinedAt: string;
}

export interface AuditLogData {
  id: string;
  organizationId: string;
  actorUserId?: string;
  actorEmail: string;
  eventType: string;
  description: string;
  createdAt: string;
}

export const defaultOrg: OrgData = {
  businessName: '',
  businessCategory: 'Retail & E-commerce',
  country: 'India',
  interfaceLanguage: 'mr',
  currency: 'INR',
  isActive: true,
  businessAddress: '',
  contactEmail: '',
  contactNumber: '',
  taxId: '',
};

const OrganizationForm: React.FC = () => {
  const { t, i18n } = useTranslation();
  const { request } = useApi();
  const { activeOrgId, setActiveOrgId, fetchUserOrganizations, user } = useAuth();

  const [activeTab, setActiveTab] = useState<'profile' | 'members' | 'audit'>('profile');
  const [org, setOrg] = useState<OrgData>(defaultOrg);
  const [loading, setLoading] = useState<boolean>(false);
  const [saving, setSaving] = useState<boolean>(false);
  const [feedback, setFeedback] = useState<{ type: 'success' | 'error'; text: string } | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  // Members state
  const [members, setMembers] = useState<MemberData[]>([]);
  const [membersLoading, setMembersLoading] = useState<boolean>(false);
  const [newMemberEmail, setNewMemberEmail] = useState('');
  const [newMemberRole, setNewMemberRole] = useState('MEMBER');
  const [transferTargetUserId, setTransferTargetUserId] = useState('');

  // Audit log state
  const [auditLogs, setAuditLogs] = useState<AuditLogData[]>([]);
  const [auditLoading, setAuditLoading] = useState<boolean>(false);

  const isOwner = org.currentRole === 'OWNER';
  const isAdminOrOwner = org.currentRole === 'OWNER' || org.currentRole === 'ADMIN';

  // Load organization details
  const loadOrg = useCallback(async (orgId: string) => {
    setLoading(true);
    try {
      const data: OrgData = await request('GET', `/api/organizations/${orgId}`);
      setOrg(data);
      if (data.interfaceLanguage && data.interfaceLanguage !== i18n.language) {
        i18n.changeLanguage(data.interfaceLanguage);
      }
    } catch (err: unknown) {
      const errorMsg = err instanceof Error ? err.message : t('error');
      setFeedback({ type: 'error', text: errorMsg });
    } finally {
      setLoading(false);
    }
  }, [request, t, i18n]);

  useEffect(() => {
    const targetId = activeOrgId || localStorage.getItem('orgId');
    if (targetId) {
      loadOrg(targetId);
    } else {
      setOrg(defaultOrg);
    }
  }, [activeOrgId, loadOrg]);

  // Load members
  const loadMembers = useCallback(async (orgId: string) => {
    setMembersLoading(true);
    try {
      const data: MemberData[] = await request('GET', `/api/organizations/${orgId}/members`);
      setMembers(data);
    } catch (err: unknown) {
      const errorMsg = err instanceof Error ? err.message : t('error');
      setFeedback({ type: 'error', text: errorMsg });
    } finally {
      setMembersLoading(false);
    }
  }, [request, t]);

  // Load audit logs
  const loadAuditLogs = useCallback(async (orgId: string) => {
    setAuditLoading(true);
    try {
      const data: AuditLogData[] = await request('GET', `/api/organizations/${orgId}/audit-logs`);
      setAuditLogs(data);
    } catch (err: unknown) {
      const errorMsg = err instanceof Error ? err.message : t('error');
      setFeedback({ type: 'error', text: errorMsg });
    } finally {
      setAuditLoading(false);
    }
  }, [request, t]);

  // Switch tabs
  const handleTabChange = (tab: 'profile' | 'members' | 'audit') => {
    setActiveTab(tab);
    setFeedback(null);
    if (org.id) {
      if (tab === 'members') loadMembers(org.id);
      if (tab === 'audit') loadAuditLogs(org.id);
    }
  };

  const validate = (): boolean => {
    const errors: Record<string, string> = {};
    if (!org.businessName.trim()) {
      errors.businessName = t('validation.businessNameRequired');
    }
    if (!org.businessCategory.trim()) {
      errors.businessCategory = t('validation.required');
    }
    if (!org.country.trim()) {
      errors.country = t('validation.required');
    }
    if (!['en', 'hi', 'mr'].includes(org.interfaceLanguage)) {
      errors.interfaceLanguage = t('validation.language');
    }
    if (!org.currency.trim()) {
      errors.currency = t('validation.required');
    }

    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  };

  const handleChange = (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement>) => {
    const { name, value } = e.target;
    setOrg((prev) => ({ ...prev, [name]: value }));
    if (fieldErrors[name]) {
      setFieldErrors((prev) => {
        const next = { ...prev };
        delete next[name];
        return next;
      });
    }

    if (name === 'interfaceLanguage') {
      i18n.changeLanguage(value);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);

    if (!validate()) {
      return;
    }

    setSaving(true);
    try {
      let response: OrgData;
      if (org.id) {
        response = await request('PUT', `/api/organizations/${org.id}`, org);
      } else {
        response = await request('POST', '/api/organizations', org);
        if (response.id) {
          setActiveOrgId(response.id);
          await fetchUserOrganizations();
        }
      }
      setOrg(response);
      setFeedback({ type: 'success', text: t('success') });
      await fetchUserOrganizations();
    } catch (err: unknown) {
      const errorMsg = err instanceof Error ? err.message : t('error');
      setFeedback({ type: 'error', text: errorMsg });
    } finally {
      setSaving(false);
    }
  };

  // Deactivate / Soft Delete
  const handleDeactivate = async () => {
    if (!org.id) return;
    if (!window.confirm(t('organization.deactivateConfirm'))) return;

    setSaving(true);
    try {
      await request('DELETE', `/api/organizations/${org.id}`);
      setOrg(prev => ({ ...prev, isActive: false }));
      setFeedback({ type: 'success', text: 'Organization deactivated successfully.' });
      await fetchUserOrganizations();
    } catch (err: unknown) {
      const errorMsg = err instanceof Error ? err.message : t('error');
      setFeedback({ type: 'error', text: errorMsg });
    } finally {
      setSaving(false);
    }
  };

  // Restore Organization
  const handleRestore = async () => {
    if (!org.id) return;
    setSaving(true);
    try {
      const restored: OrgData = await request('POST', `/api/organizations/${org.id}/restore`);
      setOrg(restored);
      setFeedback({ type: 'success', text: 'Organization restored successfully.' });
      await fetchUserOrganizations();
    } catch (err: unknown) {
      const errorMsg = err instanceof Error ? err.message : t('error');
      setFeedback({ type: 'error', text: errorMsg });
    } finally {
      setSaving(false);
    }
  };

  // Add Member
  const handleAddMember = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!org.id || !newMemberEmail.trim()) return;

    try {
      await request('POST', `/api/organizations/${org.id}/members`, {
        email: newMemberEmail.trim(),
        role: newMemberRole,
      });
      setNewMemberEmail('');
      setFeedback({ type: 'success', text: 'Member added successfully.' });
      loadMembers(org.id);
    } catch (err: unknown) {
      const errorMsg = err instanceof Error ? err.message : t('error');
      setFeedback({ type: 'error', text: errorMsg });
    }
  };

  // Change Role
  const handleRoleChange = async (memberId: string, newRole: string) => {
    if (!org.id) return;
    try {
      await request('PUT', `/api/organizations/${org.id}/members/${memberId}`, { role: newRole });
      setFeedback({ type: 'success', text: 'Role updated successfully.' });
      loadMembers(org.id);
    } catch (err: unknown) {
      const errorMsg = err instanceof Error ? err.message : t('error');
      setFeedback({ type: 'error', text: errorMsg });
    }
  };

  // Remove Member
  const handleRemoveMember = async (memberId: string) => {
    if (!org.id) return;
    if (!window.confirm('Are you sure you want to remove this member?')) return;

    try {
      await request('DELETE', `/api/organizations/${org.id}/members/${memberId}`);
      setFeedback({ type: 'success', text: 'Member removed successfully.' });
      loadMembers(org.id);
    } catch (err: unknown) {
      const errorMsg = err instanceof Error ? err.message : t('error');
      setFeedback({ type: 'error', text: errorMsg });
    }
  };

  // Transfer Ownership
  const handleTransferOwnership = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!org.id || !transferTargetUserId) return;
    if (!window.confirm(t('members.transferConfirm'))) return;

    try {
      await request('POST', `/api/organizations/${org.id}/transfer-ownership`, {
        newOwnerUserId: transferTargetUserId,
      });
      setFeedback({ type: 'success', text: 'Ownership transferred successfully.' });
      loadMembers(org.id);
      loadOrg(org.id);
      await fetchUserOrganizations();
    } catch (err: unknown) {
      const errorMsg = err instanceof Error ? err.message : t('error');
      setFeedback({ type: 'error', text: errorMsg });
    }
  };

  const handleStartNewOrg = () => {
    setOrg(defaultOrg);
    localStorage.removeItem('orgId');
    setActiveTab('profile');
    setFeedback(null);
  };

  return (
    <div className="content-card full-width-card">
      <div className="org-header-row">
        <div>
          <h2>{org.id ? org.businessName : t('organization.title')}</h2>
          <p className="content-subtitle">{t('organization.subtitle')}</p>
        </div>
        <button type="button" onClick={handleStartNewOrg} className="btn-secondary">
          {t('organization.createNew')}
        </button>
      </div>

      {org.id && (
        <div className="tabs-nav" role="tablist">
          <button
            role="tab"
            aria-selected={activeTab === 'profile'}
            className={`tab-btn ${activeTab === 'profile' ? 'active' : ''}`}
            onClick={() => handleTabChange('profile')}
          >
            {t('organization.tabs.profile')}
          </button>
          <button
            role="tab"
            aria-selected={activeTab === 'members'}
            className={`tab-btn ${activeTab === 'members' ? 'active' : ''}`}
            onClick={() => handleTabChange('members')}
          >
            {t('organization.tabs.members')}
          </button>
          {isAdminOrOwner && (
            <button
              role="tab"
              aria-selected={activeTab === 'audit'}
              className={`tab-btn ${activeTab === 'audit' ? 'active' : ''}`}
              onClick={() => handleTabChange('audit')}
            >
              {t('organization.tabs.audit')}
            </button>
          )}
        </div>
      )}

      {loading && <div className="loading-indicator" role="status">{t('loading')}</div>}

      {feedback && (
        <div className={`message ${feedback.type}`} role="alert">
          {feedback.text}
        </div>
      )}

      {/* Tab 1: Organization Profile Form */}
      {activeTab === 'profile' && (
        <form onSubmit={handleSubmit} className="org-form" noValidate>
          <div className="form-grid">
            <div className="form-group">
              <label htmlFor="businessName">{t('form.businessName')}</label>
              <input
                id="businessName"
                type="text"
                name="businessName"
                value={org.businessName}
                onChange={handleChange}
                placeholder={t('form.businessName')}
                aria-required="true"
                aria-invalid={!!fieldErrors.businessName}
              />
              {fieldErrors.businessName && (
                <span className="field-error" role="alert">{fieldErrors.businessName}</span>
              )}
            </div>

            <div className="form-group">
              <label htmlFor="businessCategory">{t('form.businessCategory')}</label>
              <select
                id="businessCategory"
                name="businessCategory"
                value={org.businessCategory}
                onChange={handleChange}
              >
                <option value="Retail & E-commerce">{t('category.retailEcommerce')}</option>
                <option value="Professional Services & Consulting">{t('category.services')}</option>
                <option value="Manufacturing & Production">{t('category.manufacturing')}</option>
                <option value="Wholesale & Distribution">{t('category.wholesale')}</option>
              </select>
            </div>

            <div className="form-group">
              <label htmlFor="country">{t('form.country')}</label>
              <select
                id="country"
                name="country"
                value={org.country}
                onChange={handleChange}
              >
                <option value="India">India (भारत)</option>
                <option value="United States">United States</option>
                <option value="United Kingdom">United Kingdom</option>
                <option value="Singapore">Singapore</option>
                <option value="United Arab Emirates">United Arab Emirates</option>
              </select>
            </div>

            <div className="form-group">
              <label htmlFor="interfaceLanguage">{t('form.language')}</label>
              <select
                id="interfaceLanguage"
                name="interfaceLanguage"
                value={org.interfaceLanguage}
                onChange={handleChange}
              >
                <option value="mr">मराठी (Marathi)</option>
                <option value="hi">हिन्दी (Hindi)</option>
                <option value="en">English</option>
              </select>
            </div>

            <div className="form-group">
              <label htmlFor="currency">{t('form.currency')}</label>
              <select
                id="currency"
                name="currency"
                value={org.currency}
                onChange={handleChange}
              >
                <option value="INR">INR (₹) - Indian Rupee</option>
                <option value="USD">USD ($) - US Dollar</option>
                <option value="EUR">EUR (€) - Euro</option>
                <option value="GBP">GBP (£) - British Pound</option>
                <option value="AED">AED (د.إ) - UAE Dirham</option>
              </select>
            </div>

            <div className="form-group">
              <label htmlFor="taxId">{t('form.taxId')}</label>
              <input
                id="taxId"
                type="text"
                name="taxId"
                value={org.taxId || ''}
                onChange={handleChange}
                placeholder="27AAAAA0000A1Z5"
              />
            </div>

            <div className="form-group">
              <label htmlFor="contactEmail">{t('form.contactEmail')}</label>
              <input
                id="contactEmail"
                type="email"
                name="contactEmail"
                value={org.contactEmail || ''}
                onChange={handleChange}
                placeholder="contact@business.com"
              />
            </div>

            <div className="form-group">
              <label htmlFor="contactNumber">{t('form.contactNumber')}</label>
              <input
                id="contactNumber"
                type="tel"
                name="contactNumber"
                value={org.contactNumber || ''}
                onChange={handleChange}
                placeholder="+91 98765 43210"
              />
            </div>

            <div className="form-group full-width">
              <label htmlFor="businessAddress">{t('form.businessAddress')}</label>
              <input
                id="businessAddress"
                type="text"
                name="businessAddress"
                value={org.businessAddress || ''}
                onChange={handleChange}
                placeholder="Shop No. 4, MG Road, Pune, Maharashtra"
              />
            </div>
          </div>

          <div className="form-actions-row">
            <button type="submit" className="btn-primary" disabled={saving || loading}>
              {saving ? t('form.saving') : t('form.save')}
            </button>

            {org.id && isOwner && org.isActive !== false && (
              <button
                type="button"
                onClick={handleDeactivate}
                className="btn-danger"
                disabled={saving}
              >
                {t('organization.deactivate')}
              </button>
            )}

            {org.id && isOwner && org.isActive === false && (
              <button
                type="button"
                onClick={handleRestore}
                className="btn-success"
                disabled={saving}
              >
                {t('organization.restore')}
              </button>
            )}
          </div>
        </form>
      )}

      {/* Tab 2: Members & Roles */}
      {activeTab === 'members' && (
        <div className="members-section">
          <h3>{t('members.title')}</h3>
          <p className="content-subtitle">{t('members.subtitle')}</p>

          {isAdminOrOwner && (
            <form onSubmit={handleAddMember} className="add-member-form">
              <div className="form-row">
                <input
                  type="email"
                  value={newMemberEmail}
                  onChange={(e) => setNewMemberEmail(e.target.value)}
                  placeholder={t('members.email')}
                  required
                />
                <select
                  value={newMemberRole}
                  onChange={(e) => setNewMemberRole(e.target.value)}
                >
                  <option value="MEMBER">{t('members.roleMember')}</option>
                  <option value="ADMIN">{t('members.roleAdmin')}</option>
                  <option value="OWNER">{t('members.roleOwner')}</option>
                </select>
                <button type="submit" className="btn-primary">
                  {t('members.addBtn')}
                </button>
              </div>
            </form>
          )}

          {membersLoading ? (
            <div className="loading-indicator">{t('loading')}</div>
          ) : (
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('auth.fullName')}</th>
                  <th>{t('members.email')}</th>
                  <th>{t('members.role')}</th>
                  {isOwner && <th>{t('members.actions')}</th>}
                </tr>
              </thead>
              <tbody>
                {members.map((m) => (
                  <tr key={m.id}>
                    <td>{m.fullName}</td>
                    <td>{m.email}</td>
                    <td>
                      {isOwner && m.userId !== user?.id ? (
                        <select
                          value={m.role}
                          onChange={(e) => handleRoleChange(m.id, e.target.value)}
                          className="table-select"
                        >
                          <option value="MEMBER">{t('members.roleMember')}</option>
                          <option value="ADMIN">{t('members.roleAdmin')}</option>
                          <option value="OWNER">{t('members.roleOwner')}</option>
                        </select>
                      ) : (
                        <span className={`badge-role badge-${m.role.toLowerCase()}`}>
                          {m.role}
                        </span>
                      )}
                    </td>
                    {isOwner && (
                      <td>
                        {m.userId !== user?.id && (
                          <button
                            type="button"
                            onClick={() => handleRemoveMember(m.id)}
                            className="btn-danger-sm"
                          >
                            {t('members.remove')}
                          </button>
                        )}
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          )}

          {isOwner && members.length > 1 && (
            <div className="transfer-ownership-card">
              <h4>{t('members.transferOwnership')}</h4>
              <p className="hint-text">{t('members.transferConfirm')}</p>
              <form onSubmit={handleTransferOwnership} className="form-row">
                <select
                  value={transferTargetUserId}
                  onChange={(e) => setTransferTargetUserId(e.target.value)}
                  required
                >
                  <option value="">Select New Owner</option>
                  {members
                    .filter((m) => m.userId !== user?.id)
                    .map((m) => (
                      <option key={m.userId} value={m.userId}>
                        {m.fullName} ({m.email})
                      </option>
                    ))}
                </select>
                <button type="submit" className="btn-danger" disabled={!transferTargetUserId}>
                  {t('members.transferOwnership')}
                </button>
              </form>
            </div>
          )}
        </div>
      )}

      {/* Tab 3: Audit Logs */}
      {activeTab === 'audit' && (
        <div className="audit-section">
          <h3>{t('audit.title')}</h3>
          <p className="content-subtitle">{t('audit.subtitle')}</p>

          {auditLoading ? (
            <div className="loading-indicator">{t('loading')}</div>
          ) : auditLogs.length === 0 ? (
            <p className="no-data">{t('audit.noLogs')}</p>
          ) : (
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('audit.timestamp')}</th>
                  <th>{t('audit.actor')}</th>
                  <th>{t('audit.event')}</th>
                  <th>{t('audit.description')}</th>
                </tr>
              </thead>
              <tbody>
                {auditLogs.map((log) => (
                  <tr key={log.id}>
                    <td>{log.createdAt ? new Date(log.createdAt).toLocaleString() : '-'}</td>
                    <td>{log.actorEmail}</td>
                    <td>
                      <span className="badge-event">{log.eventType}</span>
                    </td>
                    <td>{log.description}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}
    </div>
  );
};

export default OrganizationForm;
