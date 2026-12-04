import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import AccountSettings from './AccountSettings';
import { AuthProvider } from '../context/AuthContext';
import i18n from '../i18n';

describe('AccountSettings Component', () => {
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    sessionStorage.setItem('authToken', 'test.jwt.token');
    sessionStorage.setItem(
      'authUser',
      JSON.stringify({ id: 'user-1', fullName: 'Atharva Patrikar', email: 'atharva@test.com' })
    );
    i18n.changeLanguage('mr');
    vi.restoreAllMocks();
  });

  const renderWithAuth = (ui: React.ReactElement) => {
    return render(<AuthProvider>{ui}</AuthProvider>);
  };

  it('renders account settings with profile and password sections in Marathi', () => {
    renderWithAuth(<AccountSettings />);

    expect(screen.getByRole('heading', { level: 2, name: 'खाते सेटिंग्ज' })).toBeInTheDocument();
    expect(screen.getByDisplayValue('atharva@test.com')).toBeDisabled();
    expect(screen.getByDisplayValue('Atharva Patrikar')).toBeInTheDocument();
    expect(screen.getByLabelText('सध्याचा पासवर्ड')).toBeInTheDocument();
    expect(screen.getByLabelText('नवीन पासवर्ड')).toBeInTheDocument();
  });

  it('submits profile name update and displays success message', async () => {
    const mockUpdatedUser = {
      id: 'user-1',
      fullName: 'Atharva P.',
      email: 'atharva@test.com',
      active: true,
    };

    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: true,
      json: async () => mockUpdatedUser,
    } as Response);

    renderWithAuth(<AccountSettings />);

    const nameInput = screen.getByLabelText('पूर्ण नाव');
    fireEvent.change(nameInput, { target: { value: 'Atharva P.' } });

    const submitBtn = screen.getByRole('button', { name: 'प्रोफाईल अद्यतनित करा' });
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(screen.getByText('प्रोफाईल यशस्वीरित्या अद्यतनित केले!')).toBeInTheDocument();
    });
  });

  it('validates password minimum length when changing password', async () => {
    renderWithAuth(<AccountSettings />);

    fireEvent.change(screen.getByLabelText('सध्याचा पासवर्ड'), { target: { value: 'OldPassword123' } });
    fireEvent.change(screen.getByLabelText('नवीन पासवर्ड'), { target: { value: '123' } });
    fireEvent.change(screen.getByLabelText('Confirm New Password'), { target: { value: '123' } });

    const submitBtn = screen.getByRole('button', { name: 'पासवर्ड अद्यतनित करा' });
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('पासवर्ड किमान ६ वर्णांचा असावा');
    });
  });

  it('submits password change and shows success', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: true,
      status: 204,
      json: async () => null,
    } as Response);

    renderWithAuth(<AccountSettings />);

    fireEvent.change(screen.getByLabelText('सध्याचा पासवर्ड'), { target: { value: 'OldPassword123' } });
    fireEvent.change(screen.getByLabelText('नवीन पासवर्ड'), { target: { value: 'NewPassword123' } });
    fireEvent.change(screen.getByLabelText('Confirm New Password'), { target: { value: 'NewPassword123' } });

    const submitBtn = screen.getByRole('button', { name: 'पासवर्ड अद्यतनित करा' });
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(screen.getByText('पासवर्ड यशस्वीरित्या बदलला!')).toBeInTheDocument();
    });
  });
});

