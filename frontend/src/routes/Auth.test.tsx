import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { BrowserRouter } from 'react-router-dom';
import Login from './Login';
import Register from './Register';
import { AuthProvider } from '../context/AuthContext';
import i18n from '../i18n';

describe('Authentication Flow Tests', () => {
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    i18n.changeLanguage('mr');
    vi.restoreAllMocks();
  });

  const renderWithProviders = (ui: React.ReactElement) => {
    return render(
      <BrowserRouter>
        <AuthProvider>{ui}</AuthProvider>
      </BrowserRouter>
    );
  };

  describe('Login Component', () => {
    it('renders login form with Marathi labels and inputs', () => {
      renderWithProviders(<Login />);

      expect(screen.getByRole('heading', { level: 2, name: /साइन इन करा/i })).toBeInTheDocument();
      expect(screen.getByLabelText(/ईमेल पत्ता/i)).toBeInTheDocument();
      expect(screen.getByLabelText(/पासवर्ड/i)).toBeInTheDocument();
      expect(screen.getByRole('button', { name: /साइन इन करा/i })).toBeInTheDocument();
      expect(screen.getByRole('link', { name: /खाते नाही का\? नवीन तयार करा/i })).toBeInTheDocument();
    });

    it('shows validation errors when submitting empty form', async () => {
      renderWithProviders(<Login />);

      const submitBtn = screen.getByRole('button', { name: /साइन इन करा/i });
      fireEvent.click(submitBtn);

      await waitFor(() => {
        expect(screen.getByText('ईमेल आवश्यक आहे')).toBeInTheDocument();
        expect(screen.getByText('पासवर्ड आवश्यक आहे')).toBeInTheDocument();
      });
    });

    it('submits login and stores token on success', async () => {
      const mockAuthResponse = {
        token: 'test.jwt.token',
        user: { id: 'u1', fullName: 'Atharva', email: 'user@test.com' },
        organizationIds: ['org-1'],
      };

      globalThis.fetch = vi.fn().mockResolvedValue({
        ok: true,
        json: async () => mockAuthResponse,
      } as Response);

      renderWithProviders(<Login />);

      fireEvent.change(screen.getByLabelText(/ईमेल पत्ता/i), { target: { value: 'user@test.com' } });
      fireEvent.change(screen.getByLabelText(/पासवर्ड/i), { target: { value: 'password123' } });

      const submitBtn = screen.getByRole('button', { name: /साइन इन करा/i });
      fireEvent.click(submitBtn);

      await waitFor(() => {
        expect(sessionStorage.getItem('authToken')).toBe('test.jwt.token');
        expect(sessionStorage.getItem('authUser')).toContain('user@test.com');
      });
    });

    it('displays error message when login fails with invalid credentials', async () => {
      globalThis.fetch = vi.fn().mockResolvedValue({
        ok: false,
        json: async () => ({ message: 'Invalid email or password' }),
      } as Response);

      renderWithProviders(<Login />);

      fireEvent.change(screen.getByLabelText(/ईमेल पत्ता/i), { target: { value: 'user@test.com' } });
      fireEvent.change(screen.getByLabelText(/पासवर्ड/i), { target: { value: 'wrongpassword' } });

      const submitBtn = screen.getByRole('button', { name: /साइन इन करा/i });
      fireEvent.click(submitBtn);

      await waitFor(() => {
        expect(screen.getByRole('alert')).toHaveTextContent('Invalid email or password');
      });
    });
  });

  describe('Register Component', () => {
    it('renders register form with full name, email and password', () => {
      renderWithProviders(<Register />);

      expect(screen.getByRole('heading', { level: 2, name: /नवीन खाते तयार करा/i })).toBeInTheDocument();
      expect(screen.getByLabelText(/पूर्ण नाव/i)).toBeInTheDocument();
      expect(screen.getByLabelText(/ईमेल पत्ता/i)).toBeInTheDocument();
      expect(screen.getByLabelText(/पासवर्ड/i)).toBeInTheDocument();
      expect(screen.getByRole('button', { name: /नोंदणी करा/i })).toBeInTheDocument();
    });

    it('shows validation errors for invalid register fields', async () => {
      renderWithProviders(<Register />);

      const submitBtn = screen.getByRole('button', { name: /नोंदणी करा/i });
      fireEvent.click(submitBtn);

      await waitFor(() => {
        expect(screen.getByText('पूर्ण नाव आवश्यक आहे')).toBeInTheDocument();
        expect(screen.getByText('ईमेल आवश्यक आहे')).toBeInTheDocument();
        expect(screen.getByText('पासवर्ड आवश्यक आहे')).toBeInTheDocument();
      });
    });

    it('submits registration successfully', async () => {
      const mockAuthResponse = {
        token: 'new.user.token',
        user: { id: 'u2', fullName: 'Pooja', email: 'pooja@test.com' },
        organizationIds: [],
      };

      globalThis.fetch = vi.fn().mockResolvedValue({
        ok: true,
        json: async () => mockAuthResponse,
      } as Response);

      renderWithProviders(<Register />);

      fireEvent.change(screen.getByLabelText(/पूर्ण नाव/i), { target: { value: 'Pooja' } });
      fireEvent.change(screen.getByLabelText(/ईमेल पत्ता/i), { target: { value: 'pooja@test.com' } });
      fireEvent.change(screen.getByLabelText(/पासवर्ड/i), { target: { value: 'password123' } });

      const submitBtn = screen.getByRole('button', { name: /नोंदणी करा/i });
      fireEvent.click(submitBtn);

      await waitFor(() => {
        expect(sessionStorage.getItem('authToken')).toBe('new.user.token');
      });
    });
  });
});

