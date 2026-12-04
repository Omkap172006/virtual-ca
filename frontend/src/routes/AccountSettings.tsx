import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { useApi } from '../hooks/useApi';

const AccountSettings: React.FC = () => {
  const { t } = useTranslation();
  const { user } = useAuth();
  const { request } = useApi();

  const [fullName, setFullName] = useState(user?.fullName || '');
  const [profileSaving, setProfileSaving] = useState(false);
  const [profileFeedback, setProfileFeedback] = useState<{ type: 'success' | 'error'; text: string } | null>(null);

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [passwordSaving, setPasswordSaving] = useState(false);
  const [passwordFeedback, setPasswordFeedback] = useState<{ type: 'success' | 'error'; text: string } | null>(null);

  const [newEmail, setNewEmail] = useState('');
  const [emailCurrentPassword, setEmailCurrentPassword] = useState('');
  const [emailSaving, setEmailSaving] = useState(false);
  const [emailFeedback, setEmailFeedback] = useState<{ type: 'success' | 'error'; text: string } | null>(null);

  const handleUpdateProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!fullName.trim()) return;

    setProfileSaving(true);
    setProfileFeedback(null);
    try {
      const updated = await request('PUT', '/api/users/me', { fullName: fullName.trim() });
      sessionStorage.setItem('authUser', JSON.stringify(updated));
      setProfileFeedback({ type: 'success', text: t('account.profileSuccess') });
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : t('error');
      setProfileFeedback({ type: 'error', text: msg });
    } finally {
      setProfileSaving(false);
    }
  };

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    setPasswordFeedback(null);

    if (newPassword.length < 6) {
      setPasswordFeedback({ type: 'error', text: t('validation.passwordMin') });
      return;
    }
    if (newPassword !== confirmPassword) {
      setPasswordFeedback({ type: 'error', text: 'New passwords do not match' });
      return;
    }

    setPasswordSaving(true);
    try {
      await request('PUT', '/api/users/me/password', {
        currentPassword,
        newPassword,
      });
      setPasswordFeedback({ type: 'success', text: t('account.passwordSuccess') });
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : t('error');
      setPasswordFeedback({ type: 'error', text: msg });
    } finally {
      setPasswordSaving(false);
    }
  };

  const handleChangeEmail = async (e: React.FormEvent) => {
    e.preventDefault();
    setEmailFeedback(null);

    if (!newEmail.trim() || !emailCurrentPassword) return;

    setEmailSaving(true);
    try {
      const updated = await request('PUT', '/api/users/me/email', {
        newEmail: newEmail.trim(),
        currentPassword: emailCurrentPassword,
      });
      sessionStorage.setItem('authUser', JSON.stringify(updated));
      setEmailFeedback({ type: 'success', text: 'Email changed successfully!' });
      setNewEmail('');
      setEmailCurrentPassword('');
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : t('error');
      setEmailFeedback({ type: 'error', text: msg });
    } finally {
      setEmailSaving(false);
    }
  };

  return (
    <div className="account-settings-container">
      <div className="content-card full-width-card">
        <h2>{t('account.title')}</h2>
        <p className="content-subtitle">{t('account.subtitle')}</p>

        <div className="account-grid">
          {/* Section 1: Profile Information */}
          <div className="account-section">
            <h3>{t('account.profileSection')}</h3>
            {profileFeedback && (
              <div className={`message ${profileFeedback.type}`} role="alert">
                {profileFeedback.text}
              </div>
            )}
            <form onSubmit={handleUpdateProfile} className="org-form">
              <div className="form-group">
                <label htmlFor="userEmail">{t('auth.email')}</label>
                <input id="userEmail" type="email" value={user?.email || ''} disabled readOnly />
              </div>
              <div className="form-group">
                <label htmlFor="fullName">{t('auth.fullName')}</label>
                <input
                  id="fullName"
                  type="text"
                  value={fullName}
                  onChange={(e) => setFullName(e.target.value)}
                  required
                />
              </div>
              <button type="submit" className="btn-primary" disabled={profileSaving}>
                {profileSaving ? t('form.saving') : t('account.updateProfile')}
              </button>
            </form>
          </div>

          {/* Section 2: Change Password */}
          <div className="account-section">
            <h3>{t('account.passwordSection')}</h3>
            {passwordFeedback && (
              <div className={`message ${passwordFeedback.type}`} role="alert">
                {passwordFeedback.text}
              </div>
            )}
            <form onSubmit={handleChangePassword} className="org-form">
              <div className="form-group">
                <label htmlFor="currentPassword">{t('account.currentPassword')}</label>
                <input
                  id="currentPassword"
                  type="password"
                  value={currentPassword}
                  onChange={(e) => setCurrentPassword(e.target.value)}
                  required
                />
              </div>
              <div className="form-group">
                <label htmlFor="newPassword">{t('account.newPassword')}</label>
                <input
                  id="newPassword"
                  type="password"
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  required
                />
              </div>
              <div className="form-group">
                <label htmlFor="confirmPassword">Confirm New Password</label>
                <input
                  id="confirmPassword"
                  type="password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  required
                />
              </div>
              <button type="submit" className="btn-primary" disabled={passwordSaving}>
                {passwordSaving ? t('form.saving') : t('account.updatePassword')}
              </button>
            </form>
          </div>

          {/* Section 3: Change Email */}
          <div className="account-section">
            <h3>Update Email Address</h3>
            {emailFeedback && (
              <div className={`message ${emailFeedback.type}`} role="alert">
                {emailFeedback.text}
              </div>
            )}
            <form onSubmit={handleChangeEmail} className="org-form">
              <div className="form-group">
                <label htmlFor="newEmail">New Email Address</label>
                <input
                  id="newEmail"
                  type="email"
                  value={newEmail}
                  onChange={(e) => setNewEmail(e.target.value)}
                  placeholder="newemail@domain.com"
                  required
                />
              </div>
              <div className="form-group">
                <label htmlFor="emailCurrentPassword">Current Password (to confirm)</label>
                <input
                  id="emailCurrentPassword"
                  type="password"
                  value={emailCurrentPassword}
                  onChange={(e) => setEmailCurrentPassword(e.target.value)}
                  required
                />
              </div>
              <button type="submit" className="btn-secondary" disabled={emailSaving}>
                {emailSaving ? t('form.saving') : 'Update Email'}
              </button>
            </form>
          </div>
        </div>
      </div>
    </div>
  );
};

export default AccountSettings;

