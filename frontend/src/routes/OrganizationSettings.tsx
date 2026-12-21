import React from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { Badge, PageHeader } from '../components/ui';
import OrganizationForm from '../components/OrganizationForm';
import { EnterpriseAdminPanel } from '../components/EnterpriseAdminPanel';

const OrganizationSettings: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId, userOrganizations } = useAuth();
  const activeOrg = Array.isArray(userOrganizations)
    ? userOrganizations.find((o) => o.id === activeOrgId)
    : undefined;

  return (
    <div className="vca-op-module">
      <PageHeader
        title={t('org.workspaceTitle', 'Business Setup & Enterprise Admin')}
        description={activeOrg?.businessName || t('org.subtitle', 'Manage business profile, statutory details, members, roles, and approvals.')}
        actions={
          activeOrg?.currentRole ? <Badge variant="neutral">{activeOrg.currentRole}</Badge> : undefined
        }
      />
      <OrganizationForm />
      <EnterpriseAdminPanel />
    </div>
  );
};

export default OrganizationSettings;
