import React, { Suspense, lazy, useState } from 'react';
import { Routes, Route, Navigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import Sidebar from './components/Sidebar';
import { Header } from './components/Header';
import { LoadingSkeleton } from './components/ui';
import Login from './routes/Login';
import Register from './routes/Register';
import { ProtectedRoute } from './components/ProtectedRoute';
import { useAuth } from './context/AuthContext';

const Dashboard = lazy(() => import('./routes/Dashboard'));
const OrganizationSettings = lazy(() => import('./routes/OrganizationSettings'));
const AccountSettings = lazy(() => import('./routes/AccountSettings'));
const Accounting = lazy(() => import('./routes/Accounting'));
const Invoices = lazy(() => import('./routes/Invoices'));
const Expenses = lazy(() => import('./routes/Expenses'));
const Inventory = lazy(() =>
  import('./routes/Inventory').then((m) => ({ default: m.Inventory }))
);
const TaxCompliance = lazy(() => import('./routes/TaxCompliance'));
const Payroll = lazy(() => import('./routes/Payroll'));
const Reports = lazy(() => import('./routes/Reports'));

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
  const { t } = useTranslation();
  const { isAuthenticated, activeOrgId } = useAuth();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const routeFallback = (
    <div className="vca-card">
      <LoadingSkeleton variant="table" rows={6} label={t('shell.loadingPage')} />
    </div>
  );

  return (
    <div className="app-container">
      {isAuthenticated && (
        <Sidebar mobileOpen={mobileMenuOpen} onCloseMobile={() => setMobileMenuOpen(false)} />
      )}
      <div className="vca-main-wrapper">
        <Header onOpenMobileMenu={isAuthenticated ? () => setMobileMenuOpen(true) : undefined} />
        <main className="vca-main-content" key={isAuthenticated ? activeOrgId || 'no-org' : 'anon'}>
          <Suspense fallback={routeFallback}>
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
                    <Dashboard />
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
                    <Expenses />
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
                    <Reports />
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
          </Suspense>
        </main>
      </div>
    </div>
  );
};

export default App;
