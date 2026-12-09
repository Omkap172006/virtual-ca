import { useCallback } from 'react';
import { useAuth } from '../context/AuthContext';
import { extractErrorMessage, parseJsonResponse } from '../utils/http';

/**
 * Standardized API client that attaches the JWT Bearer token and active tenant
 * header (X-Org-Id) for protected routes, and handles authorization error status codes.
 */
export const useApi = () => {
  const apiBase = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '');
  const { token, activeOrgId, logout } = useAuth();

  const request = useCallback(
    async (method: string, url: string, body?: unknown) => {
      const isFormData = typeof FormData !== 'undefined' && body instanceof FormData;
      const headers: Record<string, string> = isFormData
        ? {}
        : { 'Content-Type': 'application/json' };

      const isPublicAuthRoute = url.startsWith('/api/auth/login') || url.startsWith('/api/auth/register');

      if (!isPublicAuthRoute) {
        const effectiveToken = token || sessionStorage.getItem('authToken');
        if (effectiveToken) {
          headers['Authorization'] = `Bearer ${effectiveToken}`;
        }
        const effectiveOrgId = activeOrgId || localStorage.getItem('orgId');
        if (effectiveOrgId) {
          headers['X-Org-Id'] = effectiveOrgId;
        }
      }

      const response = await fetch(`${apiBase}${url}`, {
        method,
        headers,
        credentials: 'include',
        body: body ? (isFormData ? (body as FormData) : JSON.stringify(body)) : undefined,
      });

      if (!response.ok) {
        if (response.status === 401 && !isPublicAuthRoute) {
          await logout();
        }
        throw new Error(await extractErrorMessage(response, 'Request failed'));
      }

      // eslint-disable-next-line @typescript-eslint/no-explicit-any
      return parseJsonResponse<any>(response, { allowEmpty: true });
    },
    [apiBase, token, activeOrgId, logout]
  );

  const downloadFile = useCallback(
    async (url: string, filename: string) => {
      const headers: Record<string, string> = {};
      const effectiveToken = token || sessionStorage.getItem('authToken');
      if (effectiveToken) {
        headers['Authorization'] = `Bearer ${effectiveToken}`;
      }
      const effectiveOrgId = activeOrgId || localStorage.getItem('orgId');
      if (effectiveOrgId) {
        headers['X-Org-Id'] = effectiveOrgId;
      }

      const response = await fetch(`${apiBase}${url}`, {
        method: 'GET',
        headers,
        credentials: 'include',
      });

      if (!response.ok) {
        if (response.status === 401) {
          await logout();
        }
        throw new Error(await extractErrorMessage(response, 'Failed to download file'));
      }

      const blob = await response.blob();
      const downloadUrl = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = downloadUrl;
      link.setAttribute('download', filename);
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(downloadUrl);
    },
    [apiBase, token, activeOrgId, logout]
  );

  return { request, downloadFile };
};
