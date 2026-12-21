import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { useHrApi } from '../hooks/useHrApi';
import { EmployeeResponse } from '../types/hr';
import { Alert, PageHeader } from '../components/ui';
import { ExpensesView } from './hr/ExpensesView';

const Expenses: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const hrApi = useHrApi();

  const [employees, setEmployees] = useState<EmployeeResponse[]>([]);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  useEffect(() => {
    if (!activeOrgId) return;
    let cancelled = false;
    hrApi
      .searchEmployees(activeOrgId, { size: 200 })
      .then((res) => {
        if (!cancelled && res && Array.isArray(res.content)) {
          setEmployees(res.content);
        }
      })
      .catch(() => {
        // Non-admin or empty org falls back cleanly without breaking the page
      });
    return () => {
      cancelled = true;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [activeOrgId]);

  return (
    <div>
      <PageHeader title={t('expenses.pageTitle')} description={t('expenses.pageDesc')} />
      {errorMsg && (
        <div style={{ marginBottom: '12px' }}>
          <Alert variant="error" onDismiss={() => setErrorMsg(null)}>
            {errorMsg}
          </Alert>
        </div>
      )}
      {successMsg && (
        <div style={{ marginBottom: '12px' }}>
          <Alert variant="success" onDismiss={() => setSuccessMsg(null)}>
            {successMsg}
          </Alert>
        </div>
      )}
      <ExpensesView employees={employees} onError={setErrorMsg} onSuccess={setSuccessMsg} />
    </div>
  );
};

export default Expenses;
