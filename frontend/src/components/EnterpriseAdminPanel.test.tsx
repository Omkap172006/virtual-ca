import { render, screen, fireEvent, waitFor, act } from '@testing-library/react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { EnterpriseAdminPanel } from './EnterpriseAdminPanel';

const mockRequest = vi.fn();
const mockT = (key: string) => key;
let mockActiveOrgId = 'org-1';

vi.mock('react-i18next', () => ({
  useTranslation: () => ({ t: mockT, i18n: { language: 'en' } }),
}));

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({
    activeOrgId: mockActiveOrgId,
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
    mockActiveOrgId = 'org-1';
  });

  it('shows OWNER-only transfer initiation and confirms via accessible ConfirmDialog', async () => {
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
    const ownershipTab = screen.getByRole('button', { name: 'enterpriseAdmin.tabs.ownership' });
    fireEvent.click(ownershipTab);
    expect(ownershipTab).toHaveAttribute('aria-pressed', 'true');

    await waitFor(() => {
      expect(screen.getByLabelText('enterpriseAdmin.ownership.targetLabel')).toBeInTheDocument();
    });

    fireEvent.change(screen.getByLabelText('enterpriseAdmin.ownership.targetLabel'), { target: { value: 'user-admin' } });
    fireEvent.click(screen.getByRole('button', { name: 'enterpriseAdmin.ownership.initiate' }));

    // Confirm inside UI-2 ConfirmDialog
    const dialog = await screen.findByRole('dialog');
    expect(dialog).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'enterpriseAdmin.confirm' }));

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

  it('uses ConfirmDialog to revoke invitations and Modal with reason for approval rejection', async () => {
    mockRequest.mockImplementation((method: string, url: string) => {
      if (url.includes('/invitations') && method === 'GET') {
        return Promise.resolve([
          { id: 'inv-1', email: 'new@company.com', role: 'MEMBER', status: 'PENDING', expiresAt: '' },
        ]);
      }
      if (url.includes('/invitations/inv-1/revoke')) {
        return Promise.resolve({ id: 'inv-1', status: 'REVOKED' });
      }
      if (url.includes('/approvals') && method === 'GET') {
        return Promise.resolve([
          { id: 'ap-1', moduleCode: 'EXPENSE', entityRef: 'EXP-001', amount: 500, currentStepOrder: 1, status: 'PENDING' },
        ]);
      }
      if (url.includes('/approvals/ap-1/decide')) {
        return Promise.resolve({ id: 'ap-1', status: 'REJECTED' });
      }
      return Promise.resolve([]);
    });

    render(<EnterpriseAdminPanel />);
    fireEvent.click(screen.getByRole('button', { name: 'enterpriseAdmin.tabs.invitations' }));
    expect(await screen.findByText('new@company.com')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'enterpriseAdmin.invitations.revoke' }));
    expect(await screen.findByRole('dialog')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'enterpriseAdmin.confirm' }));

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/enterprise/org/invitations/inv-1/revoke?organizationId=org-1'
      );
    });

    fireEvent.click(screen.getByRole('button', { name: 'enterpriseAdmin.tabs.approvals' }));
    expect(await screen.findByText('EXP-001')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'enterpriseAdmin.approvals.reject' }));
    expect(await screen.findByRole('dialog')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('enterpriseAdmin.reasonLabel'), { target: { value: 'Missing receipt' } });
    fireEvent.click(screen.getByRole('button', { name: 'enterpriseAdmin.confirm' }));

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/enterprise/org/approvals/ap-1/decide?organizationId=org-1',
        { decision: 'REJECTED', reason: 'Missing receipt' }
      );
    });
  });

  it('shows Retry Alert on load failure and retries cleanly', async () => {
    let calls = 0;
    mockRequest.mockImplementation((_method: string, url: string) => {
      if (url.includes('/members')) {
        calls += 1;
        if (calls === 1) return Promise.reject(new Error('Members load failed'));
        return Promise.resolve([{ id: 'm1', userId: 'u-1', role: 'OWNER', customRoleId: null, createdAt: '' }]);
      }
      return Promise.resolve([]);
    });

    render(<EnterpriseAdminPanel />);
    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Members load failed');

    fireEvent.click(screen.getByRole('button', { name: 'enterpriseAdmin.retry' }));
    expect(await screen.findByText('u-1')).toBeInTheDocument();
  });

  it('discards delayed responses from previous organization on switch', async () => {
    let resolveOrg1!: (value: unknown) => void;
    const org1Promise = new Promise((resolve) => {
      resolveOrg1 = resolve;
    });

    mockRequest.mockImplementation((_method: string, url: string) => {
      if (url.includes('organizationId=org-1')) return org1Promise;
      if (url.includes('organizationId=org-2')) {
        return Promise.resolve([
          { id: 'm2', userId: 'org2-user', role: 'ADMIN', customRoleId: null, createdAt: '' },
        ]);
      }
      return Promise.resolve([]);
    });

    const { rerender } = render(<EnterpriseAdminPanel />);

    // Switch organization before org-1 completes
    mockActiveOrgId = 'org-2';
    rerender(<EnterpriseAdminPanel />);

    expect(await screen.findByText('org2-user')).toBeInTheDocument();

    // Now resolve stale org-1 request
    await act(async () => {
      resolveOrg1([{ id: 'm1', userId: 'org1-stale-user', role: 'OWNER', customRoleId: null, createdAt: '' }]);
    });

    expect(screen.getByText('org2-user')).toBeInTheDocument();
    expect(screen.queryByText('org1-stale-user')).not.toBeInTheDocument();
  });
});
