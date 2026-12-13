import { useCallback } from 'react';
import { useApi } from './useApi';
import {
  GstDocumentStatus,
  GstDocumentType,
  GstEwayBillAttemptResponse,
  GstEwayBillCancelRequest,
  GstEwayBillExtendRequest,
  GstEwayBillGenerateRequest,
  GstEwayBillResponse,
  GstEwayBillTransporterUpdateRequest,
  GstEwayBillVehicleUpdateRequest,
  PaginatedGstDocuments,
} from '../types/gst';

export const useEwayBillApi = () => {
  const { request } = useApi();

  const listEligibleDocuments = useCallback(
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
        size: String(params.size ?? 20),
      });
      if (params.type) query.set('type', params.type);
      if (params.startDate) query.set('startDate', params.startDate);
      if (params.endDate) query.set('endDate', params.endDate);
      if (params.search && params.search.trim()) query.set('search', params.search.trim());
      return request('GET', `/api/gst/documents?${query.toString()}`);
    },
    [request]
  );

  const getEwayBill = useCallback(
    async (orgId: string, documentId: string): Promise<GstEwayBillResponse | null> => {
      try {
        return await request('GET', `/api/gst/e-way-bill/${documentId}?organizationId=${orgId}`);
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

  const getEwayBillHistory = useCallback(
    async (orgId: string, documentId: string): Promise<GstEwayBillAttemptResponse[]> => {
      const res = await request(
        'GET',
        `/api/gst/e-way-bill/${documentId}/history?organizationId=${orgId}`
      );
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const generateStandalone = useCallback(
    async (
      orgId: string,
      documentId: string,
      payload: GstEwayBillGenerateRequest
    ): Promise<GstEwayBillResponse> => {
      return request(
        'POST',
        `/api/gst/e-way-bill/${documentId}/generate?organizationId=${orgId}`,
        payload
      );
    },
    [request]
  );

  const generateByIrn = useCallback(
    async (
      orgId: string,
      documentId: string,
      payload: GstEwayBillGenerateRequest
    ): Promise<GstEwayBillResponse> => {
      return request(
        'POST',
        `/api/gst/e-way-bill/${documentId}/generate-by-irn?organizationId=${orgId}`,
        payload
      );
    },
    [request]
  );

  const checkStatus = useCallback(
    async (orgId: string, documentId: string): Promise<GstEwayBillResponse> => {
      return request(
        'POST',
        `/api/gst/e-way-bill/${documentId}/status-check?organizationId=${orgId}`
      );
    },
    [request]
  );

  const updateVehicle = useCallback(
    async (
      orgId: string,
      documentId: string,
      payload: GstEwayBillVehicleUpdateRequest
    ): Promise<GstEwayBillResponse> => {
      return request(
        'PUT',
        `/api/gst/e-way-bill/${documentId}/vehicle?organizationId=${orgId}`,
        payload
      );
    },
    [request]
  );

  const updateTransporter = useCallback(
    async (
      orgId: string,
      documentId: string,
      payload: GstEwayBillTransporterUpdateRequest
    ): Promise<GstEwayBillResponse> => {
      return request(
        'PUT',
        `/api/gst/e-way-bill/${documentId}/transporter?organizationId=${orgId}`,
        payload
      );
    },
    [request]
  );

  const extendValidity = useCallback(
    async (
      orgId: string,
      documentId: string,
      payload: GstEwayBillExtendRequest
    ): Promise<GstEwayBillResponse> => {
      return request(
        'POST',
        `/api/gst/e-way-bill/${documentId}/extend?organizationId=${orgId}`,
        payload
      );
    },
    [request]
  );

  const cancelEwayBill = useCallback(
    async (
      orgId: string,
      documentId: string,
      payload: GstEwayBillCancelRequest
    ): Promise<GstEwayBillResponse> => {
      return request(
        'POST',
        `/api/gst/e-way-bill/${documentId}/cancel?organizationId=${orgId}`,
        payload
      );
    },
    [request]
  );

  return {
    listEligibleDocuments,
    getEwayBill,
    getEwayBillHistory,
    generateStandalone,
    generateByIrn,
    checkStatus,
    updateVehicle,
    updateTransporter,
    extendValidity,
    cancelEwayBill,
  };
};
