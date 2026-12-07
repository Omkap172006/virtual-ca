import React from 'react';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { renderHook, act } from '@testing-library/react';
import { AuthProvider } from '../context/AuthContext';
import { useApi } from './useApi';

const wrapper: React.FC<{ children: React.ReactNode }> = ({ children }) => (
  <AuthProvider>{children}</AuthProvider>
);

describe('useApi', () => {
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    vi.restoreAllMocks();
  });

  it('handles 204 No Content without throwing JSON parse error', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue(new Response(null, { status: 204 }));

    const { result } = renderHook(() => useApi(), { wrapper });

    let data: unknown;
    await act(async () => {
      data = await result.current.request('DELETE', '/api/organizations/123');
    });

    expect(data).toBeNull();
  });

  it('throws backend JSON error message on non-2xx responses', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ message: 'Voucher already posted' }), {
        status: 400,
        headers: { 'Content-Type': 'application/json' },
      })
    );

    const { result } = renderHook(() => useApi(), { wrapper });

    await act(async () => {
      await expect(result.current.request('POST', '/api/accounting/vouchers', {})).rejects.toThrow(
        'Voucher already posted'
      );
    });
  });

  it('throws clear error instead of Unexpected end of JSON input when HTML is returned', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue(
      new Response('<html><body>Index</body></html>', {
        status: 200,
        headers: { 'Content-Type': 'text/html' },
      })
    );

    const { result } = renderHook(() => useApi(), { wrapper });

    await act(async () => {
      await expect(result.current.request('GET', '/api/organizations')).rejects.toThrow(
        'Expected JSON response from server but received text/html (HTTP 200)'
      );
    });
  });
});
