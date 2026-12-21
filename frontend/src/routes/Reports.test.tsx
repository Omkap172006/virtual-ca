import { render, screen, fireEvent } from '@testing-library/react';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { MemoryRouter } from 'react-router-dom';
import Reports from './Reports';
import i18n from '../i18n';

vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({
    activeOrgId: 'org-1',
    userOrganizations: [{ id: 'org-1', businessName: 'Acme Corp', currentRole: 'OWNER', isActive: true }],
  }),
}));

describe('UI-5 Unified Reports Hub', () => {
  beforeEach(() => {
    i18n.changeLanguage('en');
  });

  it('renders accurate report count, categories, search filtering, and empty state', () => {
    render(
      <MemoryRouter>
        <Reports />
      </MemoryRouter>
    );

    expect(screen.getByRole('heading', { name: 'Reports Hub' })).toBeInTheDocument();
    expect(screen.getByText(/10 available reports/)).toBeInTheDocument();
    expect(screen.getByText('Financial Statements')).toBeInTheDocument();
    expect(screen.getByText('Payroll & TDS Reports')).toBeInTheDocument();

    // Filter by category
    fireEvent.click(screen.getByRole('tab', { name: /Inventory \(1\)/ }));
    expect(screen.getByText('Inventory & Valuation Reports')).toBeInTheDocument();
    expect(screen.queryByText('Financial Statements')).not.toBeInTheDocument();

    // Clear filter and search
    fireEvent.click(screen.getByRole('button', { name: 'Clear' }));
    const search = screen.getByRole('searchbox');
    fireEvent.change(search, { target: { value: 'comparative' } });
    expect(screen.getByText('Comparative Statements & Variance')).toBeInTheDocument();

    // Empty search result
    fireEvent.change(search, { target: { value: 'nonexistent-xyz' } });
    expect(screen.getByText('No matching reports')).toBeInTheDocument();
  });

  it('renders Hindi and Marathi translations cleanly', async () => {
    await i18n.changeLanguage('hi');
    const { unmount } = render(
      <MemoryRouter>
        <Reports />
      </MemoryRouter>
    );
    expect(screen.getByRole('heading', { name: 'रिपोर्ट केंद्र' })).toBeInTheDocument();
    unmount();

    await i18n.changeLanguage('mr');
    render(
      <MemoryRouter>
        <Reports />
      </MemoryRouter>
    );
    expect(screen.getByRole('heading', { name: 'अहवाल केंद्र' })).toBeInTheDocument();
  });
});
