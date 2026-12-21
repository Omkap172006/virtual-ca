import React, { useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { useHrApi } from '../hooks/useHrApi';
import { EmployeeResponse } from '../types/hr';
import { Alert, Card, EmptyState, PageHeader } from '../components/ui';
import { ExpensesView } from './hr/ExpensesView';

const Expenses: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const hrApi = useHrApi();

  const [employees, setEmployees] = useState<EmployeeResponse[]>([]);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);
  const loadSeqRef = useRef(0);

  useEffect(() => {
    setEmployees([]);
    setErrorMsg(null);
    setSuccessMsg(null);
    if (!activeOrgId) return;
    const seq = ++loadSeqRef.current;
    hrApi
      .searchEmployees(activeOrgId, { size: 200 })
      .then((res) => {
        if (seq === loadSeqRef.current && res && Array.isArray(res.content)) {
          setEmployees(res.content);
        }
      })
      .catch(() => {
        // Non-admin or empty org falls back cleanly without breaking the page
      });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [activeOrgId]);

  if (!activeOrgId) {
    return (
      <Card>
        <EmptyState
          title={t('expenses.pageTitle')}
          description={t('organization.noActive', 'Please select or create an organization to manage expenses.')}
        />
      </Card>
    );
  }

  return (
    <div className="vca-op-module">
      <PageHeader title={t('expenses.pageTitle')} description={t('expenses.pageDesc')} />
      {errorMsg && (
        <Alert variant="error" onDismiss={() => setErrorMsg(null)}>
          {errorMsg}
        </Alert>
      )}
      {successMsg && (
        <Alert variant="success" onDismiss={() => setSuccessMsg(null)}>
          {successMsg}
        </Alert>
      )}
      <ExpensesView employees={employees} onError={setErrorMsg} onSuccess={setSuccessMsg} />
    </div>
  );
};

export default Expenses;
