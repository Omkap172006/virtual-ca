import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import OrganizationForm from './OrganizationForm';
import { AuthProvider } from '../context/AuthContext';
import i18n from '../i18n';

describe('OrganizationForm', () => {
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    sessionStorage.setItem('authToken', 'mock-token');
    sessionStorage.setItem('authUser', JSON.stringify({ id: '1', fullName: 'Tester', email: 'test@virtualca.com' }));
    i18n.changeLanguage('mr');
    vi.restoreAllMocks();
  });

  const renderWithAuth = (ui: React.ReactElement) => {
    return render(<AuthProvider>{ui}</AuthProvider>);
  };

  it('renders with Marathi defaults and initial field values', () => {
    renderWithAuth(<OrganizationForm />);

    expect(screen.getByRole('heading', { level: 2 })).toHaveTextContent('संघटना सेटिंग्ज');
    expect(screen.getByLabelText('व्यवसायाचे नाव')).toHaveValue('');
    expect(screen.getByLabelText('व्यवसाय वर्ग')).toHaveValue('Retail & E-commerce');
    expect(screen.getByLabelText('देश')).toHaveValue('India');
    expect(screen.getByLabelText('इंटरफेस भाषा')).toHaveValue('mr');
    expect(screen.getByLabelText('चलन')).toHaveValue('INR');
  });

  it('displays validation error if business name is empty upon submission', async () => {
    renderWithAuth(<OrganizationForm />);

    const submitBtn = screen.getByRole('button', { name: /जतन करा/i });
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('व्यवसायाचे नाव रिकामे असू शकत नाही');
    });
  });

  it('submits valid organization and displays success message', async () => {
    const mockCreated = {
      id: '123e4567-e89b-12d3-a456-426614174000',
      businessName: 'शिवनेरी ट्रेडर्स',
      businessCategory: 'Retail & E-commerce',
      country: 'India',
      interfaceLanguage: 'mr',
      currency: 'INR',
    };

    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: true,
      json: async () => mockCreated,
    } as Response);

    renderWithAuth(<OrganizationForm />);

    const nameInput = screen.getByLabelText('व्यवसायाचे नाव');
    fireEvent.change(nameInput, { target: { value: 'शिवनेरी ट्रेडर्स' } });

    const submitBtn = screen.getByRole('button', { name: /जतन करा/i });
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(screen.getByText('संघटना सेटिंग्ज डेटाबेसमध्ये यशस्वीरित्या जतन केल्या!')).toBeInTheDocument();
    });

    expect(localStorage.getItem('orgId')).toBe(mockCreated.id);
  });

  it('loads and populates existing organization data from API', async () => {
    const orgId = '123e4567-e89b-12d3-a456-426614174000';
    localStorage.setItem('orgId', orgId);

    const mockOrg = {
      id: orgId,
      businessName: 'सह्याद्री एंटरप्रायझेस',
      businessCategory: 'Professional Services & Consulting',
      country: 'India',
      interfaceLanguage: 'hi',
      currency: 'INR',
    };

    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: true,
      json: async () => mockOrg,
    } as Response);

    renderWithAuth(<OrganizationForm />);

    await waitFor(() => {
      expect(screen.getByDisplayValue('सह्याद्री एंटरप्रायझेस')).toBeInTheDocument();
    });

    expect(screen.getByLabelText('व्यवसाय श्रेणी')).toHaveValue('Professional Services & Consulting');
  });
});
