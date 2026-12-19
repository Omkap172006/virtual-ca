import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useApi } from '../../hooks/useApi';
import { FinancialYear } from '../../types/accounting';

interface ChecklistItem {
  id: string;
  checkCode: string;
  title: string;
  description: string;
  category: string;
  severity: 'BLOCKER' | 'WARNING' | 'INFO';
  status: 'PASS' | 'FAIL' | 'WARNING' | 'ACKNOWLEDGED';
  affectedRecordCount: number;
  evaluationDetails: string;
  evaluatedAt: string;
  acknowledgementReason?: string | null;
}

interface ChecklistResponse {
  id: string;
  accountingPeriodId: string;
  periodName: string;
  status: 'GENERATED' | 'IN_PROGRESS' | 'READY' | 'BLOCKED';
  blockerFailCount: number;
  unacknowledgedWarningCount: number;
  acknowledgedWarningCount: number;
  passCount: number;
  infoCount: number;
  lastEvaluatedAt: string;
  items: ChecklistItem[];
}

interface PeriodCloseChecklistPanelProps {
  financialYears: FinancialYear[];
}

const badgeStyle = (status: ChecklistItem['status']): React.CSSProperties => {
  switch (status) {
    case 'PASS':
      return { backgroundColor: '#dcfce7', color: '#166534' };
    case 'FAIL':
      return { backgroundColor: '#fee2e2', color: '#991b1b' };
    case 'WARNING':
      return { backgroundColor: '#fef3c7', color: '#92400e' };
    case 'ACKNOWLEDGED':
      return { backgroundColor: '#ffedd5', color: '#9a3412' };
  }
};

export const PeriodCloseChecklistPanel: React.FC<PeriodCloseChecklistPanelProps> = ({ financialYears }) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const { request } = useApi();

  const periods = financialYears.flatMap((fy) =>
    (fy.periods || []).map((p) => ({ id: p.id, label: `${fy.yearName} — ${p.periodName}` }))
  );

  const [selectedPeriodId, setSelectedPeriodId] = useState('');
  const [checklist, setChecklist] = useState<ChecklistResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [evaluating, setEvaluating] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [ackItemId, setAckItemId] = useState<string | null>(null);
  const [ackReason, setAckReason] = useState('');

  const loadChecklist = useCallback(async (periodId: string) => {
    if (!activeOrgId || !periodId) return;
    setLoading(true);
    setError(null);
    try {
      const res = (await request(
        'GET',
        `/api/accounting/period-close/checklists/period/${periodId}?organizationId=${activeOrgId}`
      )) as ChecklistResponse;
      setChecklist(res);
    } catch {
      setChecklist(null);
    } finally {
      setLoading(false);
    }
  }, [activeOrgId, request]);

  useEffect(() => {
    if (selectedPeriodId) {
      loadChecklist(selectedPeriodId);
    }
  }, [selectedPeriodId, loadChecklist]);

  const handleEvaluate = async () => {
    if (!activeOrgId || !selectedPeriodId) return;
    setEvaluating(true);
    setError(null);
    try {
      const res = (await request(
        'POST',
        `/api/accounting/period-close/checklists/evaluate?organizationId=${activeOrgId}`,
        { accountingPeriodId: selectedPeriodId }
      )) as ChecklistResponse;
      setChecklist(res);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('periodClose.errors.evaluateFailed', 'Failed to evaluate checklist.'));
    } finally {
      setEvaluating(false);
    }
  };

  const handleAcknowledge = async (itemId: string) => {
    if (!activeOrgId || !checklist || ackReason.trim().length < 5) return;
    setError(null);
    try {
      const res = (await request(
        'POST',
        `/api/accounting/period-close/checklists/${checklist.id}/items/${itemId}/acknowledge?organizationId=${activeOrgId}`,
        { reason: ackReason.trim() }
      )) as ChecklistResponse;
      setChecklist(res);
      setAckItemId(null);
      setAckReason('');
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('periodClose.errors.ackFailed', 'Failed to acknowledge warning.'));
    }
  };

  return (
    <div className="content-card" style={{ marginTop: '20px', borderTop: '3px solid #FF6600' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '12px', alignItems: 'center' }}>
        <div>
          <h3 style={{ margin: 0 }}>{t('periodClose.title', 'Period-Close Readiness Checklist')}</h3>
          <p style={{ margin: '4px 0 0', color: '#64748b', fontSize: '0.9rem' }}>
            {t('periodClose.subtitle', 'Evaluate cross-module readiness before closing an accounting period.')}
          </p>
        </div>
        <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', alignItems: 'center' }}>
          <select
            aria-label={t('periodClose.selectPeriod', 'Select Accounting Period')}
            value={selectedPeriodId}
            onChange={(e) => setSelectedPeriodId(e.target.value)}
            style={{ minWidth: '240px' }}
          >
            <option value="">{t('periodClose.selectPeriodPlaceholder', 'Select Accounting Period…')}</option>
            {periods.map((p) => (
              <option key={p.id} value={p.id}>{p.label}</option>
            ))}
          </select>
          <button
            type="button"
            className="btn btn-primary"
            disabled={!selectedPeriodId || evaluating}
            onClick={handleEvaluate}
          >
            {evaluating
              ? t('periodClose.evaluating', 'Evaluating…')
              : t('periodClose.evaluate', 'Evaluate Readiness')}
          </button>
        </div>
      </div>

      {error && (
        <div className="message error" role="alert" style={{ marginTop: '12px' }}>{error}</div>
      )}

      {loading && (
        <p style={{ color: '#64748b', marginTop: '12px' }}>{t('loading', 'Loading…')}</p>
      )}

      {!loading && selectedPeriodId && !checklist && (
        <p style={{ color: '#64748b', marginTop: '12px' }}>
          {t('periodClose.empty', 'No checklist evaluated for this period yet. Click Evaluate Readiness to generate.')}
        </p>
      )}

      {checklist && (
        <div style={{ marginTop: '16px' }}>
          <div style={{ display: 'flex', gap: '12px', flexWrap: 'wrap', marginBottom: '12px', fontSize: '0.9rem' }}>
            <span><strong>{t('periodClose.status', 'Status')}:</strong> {checklist.status}</span>
            <span style={{ color: '#991b1b' }}><strong>{t('periodClose.blockers', 'Blockers')}:</strong> {checklist.blockerFailCount}</span>
            <span style={{ color: '#92400e' }}><strong>{t('periodClose.warnings', 'Warnings')}:</strong> {checklist.unacknowledgedWarningCount}</span>
            <span style={{ color: '#9a3412' }}><strong>{t('periodClose.acknowledged', 'Acknowledged')}:</strong> {checklist.acknowledgedWarningCount}</span>
            <span style={{ color: '#166534' }}><strong>{t('periodClose.passed', 'Passed')}:</strong> {checklist.passCount}</span>
            <span style={{ color: '#64748b' }}>
              <strong>{t('periodClose.lastEvaluated', 'Last Evaluated')}:</strong> {new Date(checklist.lastEvaluatedAt).toLocaleString()}
            </span>
          </div>

          <table className="data-table">
            <thead>
              <tr>
                <th>{t('periodClose.col.module', 'Module')}</th>
                <th>{t('periodClose.col.check', 'Check')}</th>
                <th>{t('periodClose.col.severity', 'Severity')}</th>
                <th>{t('periodClose.col.status', 'Status')}</th>
                <th>{t('periodClose.col.count', 'Affected')}</th>
                <th>{t('periodClose.col.details', 'Details / Action')}</th>
              </tr>
            </thead>
            <tbody>
              {checklist.items.map((item) => (
                <tr key={item.id}>
                  <td>{item.category}</td>
                  <td>
                    <strong>{item.title}</strong>
                    <div style={{ fontSize: '0.8rem', color: '#64748b' }}>{item.description}</div>
                  </td>
                  <td>{item.severity}</td>
                  <td>
                    <span style={{ padding: '2px 8px', borderRadius: '12px', fontSize: '0.8rem', fontWeight: 600, ...badgeStyle(item.status) }}>
                      {item.status}
                    </span>
                  </td>
                  <td>{item.affectedRecordCount}</td>
                  <td>
                    <div>{item.evaluationDetails}</div>
                    {item.acknowledgementReason && (
                      <div style={{ fontSize: '0.8rem', color: '#9a3412', marginTop: '4px' }}>
                        {t('periodClose.reason', 'Reason')}: {item.acknowledgementReason}
                      </div>
                    )}
                    {item.severity === 'WARNING' && item.status === 'WARNING' && (
                      <div style={{ marginTop: '6px' }}>
                        {ackItemId === item.id ? (
                          <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                            <input
                              type="text"
                              placeholder={t('periodClose.ackPlaceholder', 'Mandatory reason (min 5 chars)')}
                              value={ackReason}
                              onChange={(e) => setAckReason(e.target.value)}
                              minLength={5}
                            />
                            <button type="button" className="btn btn-primary btn-sm" onClick={() => handleAcknowledge(item.id)}>
                              {t('confirm', 'Confirm')}
                            </button>
                            <button type="button" className="btn btn-outline btn-sm" onClick={() => { setAckItemId(null); setAckReason(''); }}>
                              {t('cancel', 'Cancel')}
                            </button>
                          </div>
                        ) : (
                          <button type="button" className="btn btn-outline btn-sm" onClick={() => setAckItemId(item.id)}>
                            {t('periodClose.acknowledge', 'Acknowledge')}
                          </button>
                        )}
                      </div>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};

export default PeriodCloseChecklistPanel;
