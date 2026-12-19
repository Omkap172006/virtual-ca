import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { CostCentresView } from './CostCentresView';

const mockRequest = vi.fn();
let mockRole = 'OWNER';

vi.mock('../../hooks/useApi', () => ({
  useApi: () => ({ request: mockRequest }),
}));

vi.mock('../../context/AuthContext', () => ({
  useAuth: () => ({
    activeOrgId: 'org-1',
    userOrganizations: [{ organizationId: 'org-1', role: mockRole }],
  }),
}));

vi.mock('react-i18next', () => ({
  useTranslation: () => ({
    t: (_key: string, fallback?: string) => fallback || _key,
  }),
}));

describe('CostCentresView', () => {
  beforeEach(() => {
    mockRequest.mockReset();
    mockRole = 'OWNER';
  });

  const mockListAndTree = () => {
    mockRequest.mockImplementation((method: string, url: string) => {
      if (method === 'GET' && url.includes('/cost-centres/tree')) {
        return Promise.resolve([
          {
            id: 'cc-1',
            code: 'HQ',
            name: 'Headquarters',
            description: 'Main',
            parentId: null,
            active: true,
            children: [
              { id: 'cc-2', code: 'ENG', name: 'Engineering', parentId: 'cc-1', active: true, children: [] },
            ],
          },
        ]);
      }
      if (method === 'GET' && url.includes('/cost-centres')) {
        return Promise.resolve({
          content: [
            { id: 'cc-1', organizationId: 'org-1', code: 'HQ', name: 'Headquarters', active: true },
            { id: 'cc-2', organizationId: 'org-1', code: 'ENG', name: 'Engineering', parentId: 'cc-1', parentCode: 'HQ', parentName: 'Headquarters', active: true },
          ],
          totalElements: 2,
          totalPages: 1,
          number: 0,
          size: 20,
        });
      }
      return Promise.resolve({ id: 'cc-3', code: 'MKT', name: 'Marketing', active: true });
    });
  };

  it('lists cost centres, switches to hierarchy view, and creates a new cost centre', async () => {
    mockListAndTree();
    render(<CostCentresView canManage={true} />);

    await waitFor(() => {
      expect(screen.getByText('Headquarters')).toBeTruthy();
      expect(screen.getByText('Engineering')).toBeTruthy();
    });

    // Switch to Hierarchy View
    fireEvent.click(screen.getByRole('button', { name: 'Hierarchy View' }));
    await waitFor(() => {
      expect(screen.getByText('└─')).toBeTruthy();
    });

    // Create new cost centre
    fireEvent.click(screen.getByRole('button', { name: /\+ New Cost Centre/i }));
    fireEvent.change(screen.getByLabelText(/Code/i), { target: { value: 'MKT' } });
    fireEvent.change(screen.getByLabelText(/Name/i), { target: { value: 'Marketing' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));

    await waitFor(() => {
      expect(mockRequest).toHaveBeenCalledWith(
        'POST',
        '/api/accounting/cost-centres?organizationId=org-1',
        expect.objectContaining({ code: 'MKT', name: 'Marketing' })
      );
    });
  });

  it('hides mutation controls for MEMBER role', async () => {
    mockRole = 'MEMBER';
    mockListAndTree();
    render(<CostCentresView canManage={false} />);

    await waitFor(() => {
      expect(screen.getByText('Headquarters')).toBeTruthy();
    });

    expect(screen.queryByRole('button', { name: /\+ New Cost Centre/i })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Edit' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Deactivate' })).toBeNull();
  });

  it('shows error state when API fails', async () => {
    mockRequest.mockRejectedValue(new Error('Network failure'));
    render(<CostCentresView />);

    await waitFor(() => {
      expect(screen.getByRole('alert').textContent).toContain('Network failure');
    });
  });
});
