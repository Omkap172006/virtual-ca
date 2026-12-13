import { useCallback } from 'react';
import { useApi } from './useApi';
import {
  GstComplianceConfigResponse,
  GstDocumentStatus,
  GstDocumentType,
  GstEInvoiceAttemptResponse,
  GstEInvoiceCancelRequest,
  GstEInvoiceGenerateRequest,
  GstEInvoiceResponse,
  PaginatedGstDocuments,
} from '../types/gst';

export const useEInvoiceApi = () => {
  const { request } = useApi();

  const listComplianceConfigs = useCallback(
    async (orgId: string): Promise<GstComplianceConfigResponse[]> => {
      const res = await request('GET', `/api/gst/compliance/config?organizationId=${orgId}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const listEligibleSalesDocuments = useCallback(
    async (
      orgId: string,
      params: {
        type?: '' | GstDocumentType;
        status?: '' | GstDocumentStatus;
        startDate?: string;
        endDate?: string;
        search?: string;
        page?: number;
        size?: number;
      }
    ): Promise<PaginatedGstDocuments> => {
      const query = new URLSearchParams({
        organizationId: orgId,
        status: params.status || 'POSTED',
        page: String(params.page ?? 0),
        size: String(params.size ?? 25),
      });
      if (params.type) query.set('type', params.type);
      if (params.startDate) query.set('startDate', params.startDate);
      if (params.endDate) query.set('endDate', params.endDate);
      if (params.search && params.search.trim()) query.set('search', params.search.trim());
      return request('GET', `/api/gst/documents?${query.toString()}`);
    },
    [request]
  );

  const getEInvoice = useCallback(
    async (orgId: string, documentId: string): Promise<GstEInvoiceResponse | null> => {
      try {
        return await request('GET', `/api/gst/e-invoice/${documentId}?organizationId=${orgId}`);
      } catch (err: unknown) {
        const msg = err instanceof Error ? err.message.toLowerCase() : '';
        if (msg.includes('not found')) {
          return null;
        }
        throw err;
      }
    },
    [request]
  );

  const getEInvoiceHistory = useCallback(
    async (orgId: string, documentId: string): Promise<GstEInvoiceAttemptResponse[]> => {
      const res = await request(
        'GET',
        `/api/gst/e-invoice/${documentId}/history?organizationId=${orgId}`
      );
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const generateIrn = useCallback(
    async (
      orgId: string,
      documentId: string,
      payload?: GstEInvoiceGenerateRequest
    ): Promise<GstEInvoiceResponse> => {
      return request(
        'POST',
        `/api/gst/e-invoice/${documentId}/generate?organizationId=${orgId}`,
        payload || {}
      );
    },
    [request]
  );

  const checkIrnStatus = useCallback(
    async (orgId: string, documentId: string): Promise<GstEInvoiceResponse> => {
      return request(
        'POST',
        `/api/gst/e-invoice/${documentId}/status-check?organizationId=${orgId}`
      );
    },
    [request]
  );

  const cancelIrn = useCallback(
    async (
      orgId: string,
      documentId: string,
      payload: GstEInvoiceCancelRequest
    ): Promise<GstEInvoiceResponse> => {
      return request(
        'POST',
        `/api/gst/e-invoice/${documentId}/cancel?organizationId=${orgId}`,
        payload
      );
    },
    [request]
  );

  return {
    listComplianceConfigs,
    listEligibleSalesDocuments,
    getEInvoice,
    getEInvoiceHistory,
    generateIrn,
    checkIrnStatus,
    cancelIrn,
  };
};
