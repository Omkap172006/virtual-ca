import React from 'react';
import OrganizationForm from '../components/OrganizationForm';
import { EnterpriseAdminPanel } from '../components/EnterpriseAdminPanel';

const OrganizationSettings: React.FC = () => {
  return (
    <>
      <OrganizationForm />
      <EnterpriseAdminPanel />
    </>
  );
};

export default OrganizationSettings;

