import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { EnterpriseAdminPanel } from './EnterpriseAdminPanel';

const mockRequest = vi.fn();
const mockT = (key: string) => key;

vi.mock('react-i18next', () => ({
  useTranslation: () => ({ t: mockT, i18n: { language: 'en' } }),
}));

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({
    activeOrgId: 'org-1',
    user: { id: 'user-owner', email: 'owner@test.com' },
  }),
}));

vi.mock('../hooks/useApi', () => ({
  useApi: () => ({
    request: mockRequest,
  }),
}));

describe('EnterpriseAdminPanel', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('shows OWNER-only transfer initiation and allows initiating transfer', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    mockRequest.mockImplementation((method: string, url: string) => {
      if (url.includes('/members')) {
        return Promise.resolve([
          { id: 'm1', userId: 'user-owner', role: 'OWNER', customRoleId: null, createdAt: '' },
          { id: 'm2', userId: 'user-admin', role: 'ADMIN', customRoleId: null, createdAt: '' },
        ]);
      }
      if (url.includes('/ownership-transfers') && method === 'GET') {
        return Promise.resolve([]);
      }
      if (url.includes('/ownership-transfers') && method === 'POST') {
        return Promise.resolve({ id: 'tr-1', status: 'PENDING' });
      }
      return Promise.resolve([]);
    });

    render(<EnterpriseAdminPanel />);
    fireEvent.click(screen.getByRole('button', { name: 'enterpriseAdmin.tabs.ownership' }));

    await waitFor(() => {
      expect(screen.getByLabelText('enterpriseAdmin.ownership.targetLabel')).toBeInTheDocument();
    });

    fireEvent.change(screen.getByLabelText('enterpriseAdmin.ownership.targetLabel'), { target: { value: 'user-admin' } });
    fireEvent.click(screen.getByRole('button', { name: 'enterpriseAdmin.ownership.initiate' }));

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/enterprise/org/ownership-transfers?organizationId=org-1',
        { targetUserId: 'user-admin', previousOwnerNewRole: 'ADMIN' }
      );
    });
  });

  it('hides transfer initiation for non-owner and supports custom role creation', async () => {
    mockRequest.mockImplementation((method: string, url: string) => {
      if (url.includes('/members')) {
        return Promise.resolve([
          { id: 'm1', userId: 'other-owner', role: 'OWNER', customRoleId: null, createdAt: '' },
          { id: 'm2', userId: 'user-owner', role: 'MEMBER', customRoleId: null, createdAt: '' },
        ]);
      }
      if (url.includes('/ownership-transfers')) return Promise.resolve([]);
      if (url.includes('/roles') && method === 'GET') return Promise.resolve([]);
      if (url.includes('/permissions')) {
        return Promise.resolve({
          supportedPermissions: ['ORG_MANAGE_ROLES', 'REPORTS_EXPORT'],
          myPermissions: ['ORG_MANAGE_ROLES', 'REPORTS_EXPORT'],
        });
      }
      if (url.includes('/roles') && method === 'POST') {
        return Promise.resolve({ id: 'r1', roleCode: 'AUDITOR', roleName: 'Auditor', active: true });
      }
      return Promise.resolve([]);
    });

    render(<EnterpriseAdminPanel />);
    fireEvent.click(screen.getByRole('button', { name: 'enterpriseAdmin.tabs.ownership' }));
    await waitFor(() => {
      expect(screen.getByText('enterpriseAdmin.ownership.ownerOnly')).toBeInTheDocument();
    });
    expect(screen.queryByRole('button', { name: 'enterpriseAdmin.ownership.initiate' })).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'enterpriseAdmin.tabs.roles' }));
    await waitFor(() => {
      expect(screen.getByLabelText('enterpriseAdmin.roles.codeLabel')).toBeInTheDocument();
    });
    fireEvent.change(screen.getByLabelText('enterpriseAdmin.roles.codeLabel'), { target: { value: 'AUDITOR' } });
    fireEvent.change(screen.getByLabelText('enterpriseAdmin.roles.nameLabel'), { target: { value: 'Auditor' } });
    fireEvent.click(screen.getByLabelText('REPORTS_EXPORT'));
    fireEvent.click(screen.getByRole('button', { name: 'enterpriseAdmin.roles.createBtn' }));

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/enterprise/org/roles?organizationId=org-1',
        { roleCode: 'AUDITOR', roleName: 'Auditor', description: '', permissions: ['REPORTS_EXPORT'] }
      );
    });
  });
});
