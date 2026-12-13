import React from 'react';
import { Routes, Route, Navigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import Sidebar from './components/Sidebar';
import OrganizationSettings from './routes/OrganizationSettings';
import AccountSettings from './routes/AccountSettings';
import Accounting from './routes/Accounting';
import Invoices from './routes/Invoices';
import { Inventory } from './routes/Inventory';
import TaxCompliance from './routes/TaxCompliance';
import Payroll from './routes/Payroll';
import Login from './routes/Login';
import Register from './routes/Register';
import { ProtectedRoute } from './components/ProtectedRoute';
import { useAuth } from './context/AuthContext';

interface ComingSoonProps {
  moduleName: string;
}

const ComingSoon: React.FC<ComingSoonProps> = ({ moduleName }) => {
  const { t } = useTranslation();
  return (
    <div className="content-card">
      <span className="badge-coming-soon">{t('status.comingSoon', 'Coming Soon')}</span>
      <h2>{moduleName}</h2>
      <p className="content-subtitle">
        {t('status.underDevelopment', 'This module is scheduled for development in subsequent milestones.')}
      </p>
    </div>
  );
};

const App: React.FC = () => {
  const { i18n, t } = useTranslation();
  const { user, isAuthenticated, logout, userOrganizations, activeOrgId, setActiveOrgId } = useAuth();

  const handleLanguageChange = (e: React.ChangeEvent<HTMLSelectElement>) => {
    const nextLang = e.target.value;
    i18n.changeLanguage(nextLang);
    try {
      localStorage.setItem('preferredLanguage', nextLang);
    } catch {
      // Ignore storage access errors
    }
  };

  return (
    <div className="app-container">
      {isAuthenticated && <Sidebar />}
      <div className="main-wrapper">
        <header className="top-bar">
          <div className="top-bar-title">{t('platform.title', 'Virtual CA & Business Platform')}</div>
          <div className="top-bar-actions">
            {isAuthenticated && userOrganizations && userOrganizations.length > 0 && (
              <div className="org-switcher-wrapper">
                <select
                  className="org-selector"
                  value={activeOrgId || ''}
                  onChange={(e) => setActiveOrgId(e.target.value)}
                  aria-label={t('organization.switcher')}
                >
                  {userOrganizations.map((o) => (
                    <option key={o.id} value={o.id}>
                      🏢 {o.businessName} {o.currentRole ? `(${o.currentRole})` : ''}
                    </option>
                  ))}
                </select>
              </div>
            )}
            {isAuthenticated && user && (
              <span className="user-badge">{user.fullName || user.email}</span>
            )}
            {isAuthenticated && (
              <button onClick={logout} className="btn-logout" aria-label="Logout">
                {t('auth.logout')}
              </button>
            )}
            <select
              className="lang-selector"
              value={i18n.language}
              onChange={handleLanguageChange}
              aria-label="Interface Language"
            >
              <option value="en">English</option>
              <option value="hi">हिन्दी (Hindi)</option>
              <option value="mr">मराठी (Marathi)</option>
            </select>
          </div>
        </header>
        <main className="main-content">
          <Routes>
            {/* Public Auth Routes */}
            <Route
              path="/login"
              element={isAuthenticated ? <Navigate to="/dashboard" replace /> : <Login />}
            />
            <Route
              path="/register"
              element={isAuthenticated ? <Navigate to="/dashboard" replace /> : <Register />}
            />

            {/* Protected Routes */}
            <Route
              path="/"
              element={
                <ProtectedRoute>
                  <Navigate to="/dashboard" replace />
                </ProtectedRoute>
              }
            />
            <Route
              path="/dashboard"
              element={
                <ProtectedRoute>
                  <ComingSoon moduleName="Dashboard" />
                </ProtectedRoute>
              }
            />
            <Route
              path="/business-setup"
              element={
                <ProtectedRoute>
                  <OrganizationSettings />
                </ProtectedRoute>
              }
            />
            <Route
              path="/accounting"
              element={
                <ProtectedRoute>
                  <Accounting />
                </ProtectedRoute>
              }
            />
            <Route
              path="/invoices"
              element={
                <ProtectedRoute>
                  <Invoices />
                </ProtectedRoute>
              }
            />
            <Route
              path="/expenses"
              element={
                <ProtectedRoute>
                  <ComingSoon moduleName="Expenses" />
                </ProtectedRoute>
              }
            />
            <Route
              path="/inventory"
              element={
                <ProtectedRoute>
                  <Inventory />
                </ProtectedRoute>
              }
            />
            <Route
              path="/tax-compliance"
              element={
                <ProtectedRoute>
                  <TaxCompliance />
                </ProtectedRoute>
              }
            />
            <Route
              path="/payroll"
              element={
                <ProtectedRoute>
                  <Payroll />
                </ProtectedRoute>
              }
            />
            <Route
              path="/reports"
              element={
                <ProtectedRoute>
                  <ComingSoon moduleName="Reports" />
                </ProtectedRoute>
              }
            />
            <Route
              path="/ai-assistant"
              element={
                <ProtectedRoute>
                  <ComingSoon moduleName="AI Assistant" />
                </ProtectedRoute>
              }
            />
            <Route
              path="/settings"
              element={
                <ProtectedRoute>
                  <AccountSettings />
                </ProtectedRoute>
              }
            />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </main>
      </div>
    </div>
  );
};

export default App;
