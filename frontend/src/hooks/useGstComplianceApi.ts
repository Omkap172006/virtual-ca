import { useCallback } from 'react';
import { useApi } from './useApi';
import {
  GstComplianceConfigRequest,
  GstComplianceConfigResponse,
  GstComplianceEnvironment,
  GstComplianceTestAuthRequest,
  GstComplianceTestAuthResponse,
} from '../types/gst';

export const useGstComplianceApi = () => {
  const { request } = useApi();

  const listConfigs = useCallback(
    async (
      orgId: string,
      params?: { gstin?: string; environment?: GstComplianceEnvironment }
    ): Promise<GstComplianceConfigResponse[]> => {
      const query = new URLSearchParams({ organizationId: orgId });
      if (params?.gstin) query.set('gstin', params.gstin);
      if (params?.environment) query.set('environment', params.environment);
      const res = await request('GET', `/api/gst/compliance/config?${query.toString()}`);
      return Array.isArray(res) ? res : [];
    },
    [request]
  );

  const upsertConfig = useCallback(
    async (orgId: string, payload: GstComplianceConfigRequest): Promise<GstComplianceConfigResponse> => {
      return request('PUT', `/api/gst/compliance/config?organizationId=${orgId}`, payload);
    },
    [request]
  );

  const testAuth = useCallback(
    async (orgId: string, payload: GstComplianceTestAuthRequest): Promise<GstComplianceTestAuthResponse> => {
      return request('POST', `/api/gst/compliance/config/test-auth?organizationId=${orgId}`, payload);
    },
    [request]
  );

  return {
    listConfigs,
    upsertConfig,
    testAuth,
  };
};
