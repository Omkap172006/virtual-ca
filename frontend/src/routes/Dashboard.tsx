import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { useApi } from '../hooks/useApi';
import { formatINR } from '../utils/formatters';
import { Alert, Badge, Button, Card, EmptyState, LoadingSkeleton, PageHeader } from '../components/ui';

interface AccountingDashboardSummary {
  totalIncome: number;
  totalExpenses: number;
  netProfitOrLoss: number;
  cashAndBankBalance: number;
  accountsReceivable: number;
  accountsPayable: number;
  trialBalanceBalanced: boolean;
  postedEntriesCount: number;
  draftEntriesCount: number;
  postedVouchersCount: number;
  draftVouchersCount: number;
  financialYearName?: string | null;
  periodName?: string | null;
}

interface ArApAgingSummary {
  totalOutstanding: number;
  totalOverdue: number;
  currentAmount: number;
  days1To30Amount: number;
  days31To60Amount: number;
  days61To90Amount: number;
  daysOver90Amount: number;
  openDocumentCount: number;
  overdueDocumentCount: number;
}

interface ApprovalItem {
  id: string;
  moduleCode: string;
  entityRef?: string;
  currentStepOrder: number;
  status: string;
}

interface WidgetState<T> {
  data: T | null;
  loading: boolean;
  error: boolean;
}

const initialWidget = <T,>(): WidgetState<T> => ({ data: null, loading: true, error: false });

export const Dashboard: React.FC = () => {
  const { t } = useTranslation();
  const { user, activeOrgId, userOrganizations } = useAuth();
  const { request } = useApi();

  const [accounting, setAccounting] = useState<WidgetState<AccountingDashboardSummary>>(initialWidget);
  const [receivables, setReceivables] = useState<WidgetState<ArApAgingSummary>>(initialWidget);
  const [payables, setPayables] = useState<WidgetState<ArApAgingSummary>>(initialWidget);
  const [approvals, setApprovals] = useState<WidgetState<ApprovalItem[]>>(initialWidget);
  const [lastRefreshed, setLastRefreshed] = useState<string>('');

  const activeOrg = userOrganizations?.find((o) => o.id === activeOrgId);

  const loadAll = useCallback(async () => {
    if (!activeOrgId) {
      setAccounting({ data: null, loading: false, error: false });
      setReceivables({ data: null, loading: false, error: false });
      setPayables({ data: null, loading: false, error: false });
      setApprovals({ data: null, loading: false, error: false });
      return;
    }

    setAccounting((s) => ({ ...s, loading: true, error: false }));
    setReceivables((s) => ({ ...s, loading: true, error: false }));
    setPayables((s) => ({ ...s, loading: true, error: false }));
    setApprovals((s) => ({ ...s, loading: true, error: false }));

    const [accRes, recRes, payRes, appRes] = await Promise.allSettled([
      request('GET', `/api/accounting/dashboard?organizationId=${activeOrgId}`),
      request('GET', `/api/accounting/ar-ap/reports/receivables/summary?organizationId=${activeOrgId}`),
      request('GET', `/api/accounting/ar-ap/reports/payables/summary?organizationId=${activeOrgId}`),
      request('GET', `/api/enterprise/org/approvals?organizationId=${activeOrgId}&status=PENDING`),
    ]);

    if (accRes.status === 'fulfilled' && accRes.value) {
      setAccounting({ data: accRes.value as AccountingDashboardSummary, loading: false, error: false });
    } else {
      setAccounting({ data: null, loading: false, error: true });
    }

    if (recRes.status === 'fulfilled' && recRes.value) {
      setReceivables({ data: recRes.value as ArApAgingSummary, loading: false, error: false });
    } else {
      setReceivables({ data: null, loading: false, error: true });
    }

    if (payRes.status === 'fulfilled' && payRes.value) {
      setPayables({ data: payRes.value as ArApAgingSummary, loading: false, error: false });
    } else {
      setPayables({ data: null, loading: false, error: true });
    }

    if (appRes.status === 'fulfilled' && Array.isArray(appRes.value)) {
      setApprovals({ data: appRes.value as ApprovalItem[], loading: false, error: false });
    } else {
      setApprovals({ data: null, loading: false, error: true });
    }

    setLastRefreshed(new Date().toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit' }));
  }, [activeOrgId, request]);

  useEffect(() => {
    let active = true;
    const run = async () => {
      if (active) await loadAll();
    };
    run();
    return () => {
      active = false;
    };
  }, [loadAll]);

  const anyLoading = accounting.loading || receivables.loading || payables.loading || approvals.loading;
  const rev = Number(accounting.data?.totalIncome ?? 0);
  const exp = Number(accounting.data?.totalExpenses ?? 0);
  const maxPerf = Math.max(rev, exp, 1);

  const subtitleParts = [
    t('dashboard.welcome', { name: user?.fullName || user?.email || '' }),
    activeOrg?.businessName,
    accounting.data?.financialYearName,
  ].filter(Boolean);

  const renderAgingCard = (title: string, state: WidgetState<ArApAgingSummary>, accent: 'finance' | 'warning', errorKey: string) => (
    <Card accent={accent} header={<strong>{title}</strong>}>
      {state.loading ? (
        <LoadingSkeleton variant="table" rows={2} />
      ) : state.error ? (
        <Alert variant="error">
          {t(errorKey)}{' '}
          <Button variant="ghost" size="sm" onClick={loadAll}>{t('dashboard.retry')}</Button>
        </Alert>
      ) : !state.data ? (
        <EmptyState title={t('dashboard.unavailable')} />
      ) : (
        <>
          <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '8px' }}>
            <div>
              <div className="vca-kpi-label">{title}</div>
              <div className="vca-kpi-value">{formatINR(state.data.totalOutstanding)}</div>
            </div>
            <div style={{ textAlign: 'right' }}>
              <div className="vca-kpi-label">{t('dashboard.arap.overdue')}</div>
              <div className="vca-kpi-value" style={{ color: Number(state.data.totalOverdue) > 0 ? 'var(--vca-error-text)' : 'var(--vca-success-text)' }}>
                {formatINR(state.data.totalOverdue)}
              </div>
            </div>
          </div>
          <div className="vca-aging-grid">
            <div className="vca-aging-bucket">
              <div className="vca-aging-bucket-label">{t('dashboard.arap.current')}</div>
              <div className="vca-aging-bucket-val">{formatINR(state.data.currentAmount)}</div>
            </div>
            <div className="vca-aging-bucket">
              <div className="vca-aging-bucket-label">{t('dashboard.arap.days1_30')}</div>
              <div className="vca-aging-bucket-val">{formatINR(state.data.days1To30Amount)}</div>
            </div>
            <div className="vca-aging-bucket">
              <div className="vca-aging-bucket-label">{t('dashboard.arap.days31_60')}</div>
              <div className="vca-aging-bucket-val">{formatINR(state.data.days31To60Amount)}</div>
            </div>
            <div className="vca-aging-bucket">
              <div className="vca-aging-bucket-label">{t('dashboard.arap.days61_90')}</div>
              <div className="vca-aging-bucket-val">{formatINR(state.data.days61To90Amount)}</div>
            </div>
            <div className="vca-aging-bucket">
              <div className="vca-aging-bucket-label">{t('dashboard.arap.over90')}</div>
              <div className="vca-aging-bucket-val">{formatINR(state.data.daysOver90Amount)}</div>
            </div>
          </div>
          <div className="vca-kpi-meta">
            <span>{t('dashboard.arap.openDocs')}: {state.data.openDocumentCount}</span>
          </div>
        </>
      )}
    </Card>
  );

  return (
    <div className="vca-dash">
      <PageHeader
        title={t('dashboard.title')}
        description={subtitleParts.join(' · ')}
        actions={
          <>
            {lastRefreshed && (
              <span style={{ fontSize: '0.78rem', color: 'var(--vca-text-muted)' }}>
                {t('dashboard.lastRefreshed', { time: lastRefreshed })}
              </span>
            )}
            <Button variant="primary" size="sm" loading={anyLoading} onClick={loadAll}>
              {t('dashboard.refresh')}
            </Button>
          </>
        }
      />

      {/* KPI Strip */}
      <section className="vca-kpi-grid" aria-label={t('dashboard.title')}>
        <Card accent="primary" interactive>
          <div className="vca-kpi-label">{t('dashboard.kpi.revenue')}</div>
          {accounting.loading ? <LoadingSkeleton rows={1} /> : (
            <div className="vca-kpi-value">{accounting.data ? formatINR(accounting.data.totalIncome) : t('dashboard.unavailable')}</div>
          )}
        </Card>

        <Card accent="warning" interactive>
          <div className="vca-kpi-label">{t('dashboard.kpi.expenses')}</div>
          {accounting.loading ? <LoadingSkeleton rows={1} /> : (
            <div className="vca-kpi-value">{accounting.data ? formatINR(accounting.data.totalExpenses) : t('dashboard.unavailable')}</div>
          )}
        </Card>

        <Card accent={Number(accounting.data?.netProfitOrLoss ?? 0) >= 0 ? 'success' : 'error'} interactive>
          <div className="vca-kpi-label">{t('dashboard.kpi.netProfit')}</div>
          {accounting.loading ? <LoadingSkeleton rows={1} /> : (
            <div className="vca-kpi-value">{accounting.data ? formatINR(accounting.data.netProfitOrLoss) : t('dashboard.unavailable')}</div>
          )}
        </Card>

        <Card accent="finance" interactive>
          <div className="vca-kpi-label">{t('dashboard.kpi.cashBank')}</div>
          {accounting.loading ? <LoadingSkeleton rows={1} /> : (
            <div className="vca-kpi-value">{accounting.data ? formatINR(accounting.data.cashAndBankBalance) : t('dashboard.unavailable')}</div>
          )}
        </Card>

        <Card accent="analytics" interactive>
          <div className="vca-kpi-label">{t('dashboard.kpi.trialBalance')}</div>
          {accounting.loading ? <LoadingSkeleton rows={1} /> : accounting.data ? (
            <div className="vca-kpi-meta" style={{ marginTop: 0 }}>
              <Badge variant={accounting.data.trialBalanceBalanced ? 'success' : 'warning'}>
                {accounting.data.trialBalanceBalanced ? t('dashboard.balanced') : t('dashboard.imbalanced')}
              </Badge>
            </div>
          ) : (
            <div className="vca-kpi-value">{t('dashboard.unavailable')}</div>
          )}
        </Card>

        <Card accent="primary" interactive>
          <div className="vca-kpi-label">{t('dashboard.kpi.pendingApprovals')}</div>
          {approvals.loading ? <LoadingSkeleton rows={1} /> : (
            <div className="vca-kpi-value">{approvals.data ? approvals.data.length : t('dashboard.unavailable')}</div>
          )}
        </Card>
      </section>

      {/* Financial Performance + Accounting Activity */}
      <section className="vca-dash-grid">
        <Card accent="analytics" header={<div><strong>{t('dashboard.perf.title')}</strong><div style={{ fontSize: '0.78rem', color: 'var(--vca-text-muted)' }}>{t('dashboard.perf.subtitle')}</div></div>}>
          {accounting.loading ? (
            <LoadingSkeleton variant="table" rows={2} />
          ) : accounting.error ? (
            <Alert variant="error">
              {t('dashboard.errorAccounting')}{' '}
              <Button variant="ghost" size="sm" onClick={loadAll}>{t('dashboard.retry')}</Button>
            </Alert>
          ) : rev === 0 && exp === 0 ? (
            <EmptyState title={t('dashboard.perf.empty')} />
          ) : (
            <div role="img" aria-label={`${t('dashboard.kpi.revenue')}: ${formatINR(rev)}, ${t('dashboard.kpi.expenses')}: ${formatINR(exp)}`}>
              <div className="vca-bar-row">
                <div className="vca-bar-header">
                  <span>{t('dashboard.kpi.revenue')}</span>
                  <strong className="tabular-nums">{formatINR(rev)}</strong>
                </div>
                <div className="vca-bar-track">
                  <div className="vca-bar-fill" style={{ width: `${Math.round((rev / maxPerf) * 100)}%`, background: 'var(--vca-success)' }} />
                </div>
              </div>
              <div className="vca-bar-row">
                <div className="vca-bar-header">
                  <span>{t('dashboard.kpi.expenses')}</span>
                  <strong className="tabular-nums">{formatINR(exp)}</strong>
                </div>
                <div className="vca-bar-track">
                  <div className="vca-bar-fill" style={{ width: `${Math.round((exp / maxPerf) * 100)}%`, background: 'var(--vca-primary)' }} />
                </div>
              </div>
            </div>
          )}
        </Card>

        <Card accent="finance" header={<strong>{t('dashboard.ledger.title')}</strong>}>
          {accounting.loading ? (
            <LoadingSkeleton variant="table" rows={2} />
          ) : accounting.error || !accounting.data ? (
            <EmptyState title={t('dashboard.unavailable')} />
          ) : (
            <div className="vca-stat-list">
              <div className="vca-stat-item">
                <div className="vca-kpi-label">{t('dashboard.ledger.postedEntries')}</div>
                <div className="vca-stat-num">{accounting.data.postedEntriesCount}</div>
              </div>
              <div className="vca-stat-item">
                <div className="vca-kpi-label">{t('dashboard.ledger.draftEntries')}</div>
                <div className="vca-stat-num">{accounting.data.draftEntriesCount}</div>
              </div>
              <div className="vca-stat-item">
                <div className="vca-kpi-label">{t('dashboard.ledger.postedVouchers')}</div>
                <div className="vca-stat-num">{accounting.data.postedVouchersCount}</div>
              </div>
              <div className="vca-stat-item">
                <div className="vca-kpi-label">{t('dashboard.ledger.draftVouchers')}</div>
                <div className="vca-stat-num">{accounting.data.draftVouchersCount}</div>
              </div>
            </div>
          )}
        </Card>
      </section>

      {/* AR & AP Aging */}
      <section className="vca-dash-grid">
        {renderAgingCard(t('dashboard.kpi.receivables'), receivables, 'finance', 'dashboard.errorReceivables')}
        {renderAgingCard(t('dashboard.kpi.payables'), payables, 'warning', 'dashboard.errorPayables')}
      </section>

      {/* Pending Approvals + Quick Links */}
      <section className="vca-dash-grid">
        <Card
          accent="primary"
          header={
            <>
              <strong>{t('dashboard.approvals.title')}</strong>
              <Link to="/business-setup" style={{ fontSize: '0.8rem', color: 'var(--vca-primary)', fontWeight: 600 }}>
                {t('dashboard.approvals.viewAll')}
              </Link>
            </>
          }
        >
          {approvals.loading ? (
            <LoadingSkeleton variant="table" rows={2} />
          ) : approvals.error ? (
            <Alert variant="error">
              {t('dashboard.errorApprovals')}{' '}
              <Button variant="ghost" size="sm" onClick={loadAll}>{t('dashboard.retry')}</Button>
            </Alert>
          ) : !approvals.data || approvals.data.length === 0 ? (
            <EmptyState title={t('dashboard.approvals.empty')} />
          ) : (
            <ul className="vca-approval-list">
              {approvals.data.slice(0, 5).map((item) => (
                <li key={item.id} className="vca-approval-item">
                  <span><strong>{item.moduleCode}</strong> · {item.entityRef || item.id.slice(0, 8)}</span>
                  <Badge variant="warning">Step {item.currentStepOrder}</Badge>
                </li>
              ))}
            </ul>
          )}
        </Card>

        <Card accent="analytics" header={<strong>{t('dashboard.quickLinks.title')}</strong>}>
          <div className="vca-quick-links">
            <Link to="/accounting" className="vca-quick-link">{t('nav.accounting')}</Link>
            <Link to="/invoices" className="vca-quick-link">{t('nav.invoices')}</Link>
            <Link to="/expenses" className="vca-quick-link">{t('nav.expenses')}</Link>
            <Link to="/inventory" className="vca-quick-link">{t('nav.inventory')}</Link>
            <Link to="/tax-compliance" className="vca-quick-link">{t('nav.taxCompliance')}</Link>
            <Link to="/payroll" className="vca-quick-link">{t('nav.payroll')}</Link>
            <Link to="/business-setup" className="vca-quick-link">{t('nav.businessSetup')}</Link>
          </div>
        </Card>
      </section>
    </div>
  );
};

export default Dashboard;
