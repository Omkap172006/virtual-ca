import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useEInvoiceApi } from '../../hooks/useEInvoiceApi';
import { useEwayBillApi } from '../../hooks/useEwayBillApi';
import {
  GstComplianceConfigResponse,
  GstDocumentResponse,
  GstDocumentType,
  GstEInvoiceResponse,
  GstEwayBillAttemptResponse,
  GstEwayBillResponse,
  GstEwayBillStatus,
  GstEwayBillTransactionType,
  GstEwayBillTransportMode,
  GstEwayBillVehicleType,
} from '../../types/gst';

const DOC_TYPES: GstDocumentType[] = [
  'SALES_INVOICE',
  'SALES_DEBIT_NOTE',
  'SALES_CREDIT_NOTE',
  'PURCHASE_BILL',
  'PURCHASE_DEBIT_NOTE',
  'PURCHASE_CREDIT_NOTE',
];

const EWB_STATUSES: GstEwayBillStatus[] = [
  'NOT_GENERATED',
  'PENDING',
  'GENERATED',
  'ACTIVE',
  'EXPIRED',
  'FAILED',
  'UNKNOWN',
  'UPDATE_PENDING',
  'EXTENSION_PENDING',
  'CANCEL_PENDING',
  'CANCELLED',
];

const TRANSPORT_MODES: GstEwayBillTransportMode[] = ['ROAD', 'RAIL', 'AIR', 'SHIP'];
const TRANSACTION_TYPES: GstEwayBillTransactionType[] = [
  'REGULAR',
  'BILL_TO_SHIP_TO',
  'BILL_FROM_DISPATCH_FROM',
  'COMBINATION',
];

const PIN_REGEX = /^[1-9][0-9]{5}$/;
const VEHICLE_REGEX = /^[A-Z]{2}[0-9]{1,2}[A-Z]{1,3}[0-9]{1,4}$/;

const statusBadgeStyle = (status: GstEwayBillStatus): React.CSSProperties => {
  switch (status) {
    case 'ACTIVE':
      return { backgroundColor: '#dcfce7', color: '#166534' };
    case 'GENERATED':
      return { backgroundColor: '#fef9c3', color: '#854d0e' };
    case 'FAILED':
      return { backgroundColor: '#fee2e2', color: '#991b1b' };
    case 'UNKNOWN':
    case 'EXPIRED':
      return { backgroundColor: '#fef3c7', color: '#92400e' };
    case 'PENDING':
    case 'UPDATE_PENDING':
    case 'EXTENSION_PENDING':
    case 'CANCEL_PENDING':
      return { backgroundColor: '#ffedd5', color: '#9a3412' };
    case 'CANCELLED':
      return { backgroundColor: '#f1f5f9', color: '#475569' };
    default:
      return { backgroundColor: '#f8fafc', color: '#334155' };
  }
};

type ActiveModalMode = null | 'GENERATE' | 'GENERATE_BY_IRN' | 'VEHICLE' | 'TRANSPORTER' | 'EXTEND' | 'CANCEL';

export const GstEwayBillView: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId, userOrganizations } = useAuth();
  const { listComplianceConfigs, getEInvoice } = useEInvoiceApi();
  const {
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
  } = useEwayBillApi();

  const currentOrg = userOrganizations.find((o) => o.id === activeOrgId);
  const canManage =
    !currentOrg?.currentRole ||
    currentOrg.currentRole.toUpperCase() === 'OWNER' ||
    currentOrg.currentRole.toUpperCase() === 'ADMIN';

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const [documents, setDocuments] = useState<GstDocumentResponse[]>([]);
  const [ewbByDocId, setEwbByDocId] = useState<Record<string, GstEwayBillResponse | null>>({});
  const [einvByDocId, setEinvByDocId] = useState<Record<string, GstEInvoiceResponse | null>>({});
  const [configs, setConfigs] = useState<GstComplianceConfigResponse[]>([]);
  const [selectedConfigId, setSelectedConfigId] = useState('');

  const [page, setPage] = useState(0);
  const [size] = useState(20);
  const [totalPages, setTotalPages] = useState(0);

  const [typeFilter, setTypeFilter] = useState<'' | GstDocumentType>('');
  const [statusFilter, setStatusFilter] = useState<'' | GstEwayBillStatus>('');
  const [search, setSearch] = useState('');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');

  const [busyDocId, setBusyDocId] = useState<string | null>(null);
  const [selectedDoc, setSelectedDoc] = useState<GstDocumentResponse | null>(null);
  const [selectedHistory, setSelectedHistory] = useState<GstEwayBillAttemptResponse[]>([]);
  const [historyLoading, setHistoryLoading] = useState(false);

  const [modalMode, setModalMode] = useState<ActiveModalMode>(null);
  const [targetDoc, setTargetDoc] = useState<GstDocumentResponse | null>(null);

  // Generation form state
  const [transactionType, setTransactionType] = useState<GstEwayBillTransactionType>('REGULAR');
  const [distanceKm, setDistanceKm] = useState('100');
  const [transMode, setTransMode] = useState<'' | GstEwayBillTransportMode>('ROAD');
  const [vehicleNo, setVehicleNo] = useState('');
  const [vehicleType, setVehicleType] = useState<GstEwayBillVehicleType>('REGULAR');
  const [transporterId, setTransporterId] = useState('');
  const [transporterName, setTransporterName] = useState('');
  const [transDocNo, setTransDocNo] = useState('');
  const [transDocDate, setTransDocDate] = useState('');
  const [fromPincode, setFromPincode] = useState('');
  const [toPincode, setToPincode] = useState('');

  // Update / Extend / Cancel state
  const [reasonCode, setReasonCode] = useState('1');
  const [reasonRemark, setReasonRemark] = useState('');
  const [remainingDistanceKm, setRemainingDistanceKm] = useState('100');

  const loadData = useCallback(async () => {
    if (!activeOrgId) return;
    setLoading(true);
    setError(null);
    try {
      const [docsPage, cfgList] = await Promise.all([
        listEligibleDocuments(activeOrgId, {
          type: typeFilter,
          status: 'POSTED',
          startDate,
          endDate,
          search,
          page,
          size,
        }),
        listComplianceConfigs(activeOrgId).catch(() => []),
      ]);

      const eligibleDocs = (docsPage.content || []).filter(
        (d) => !d.reversalOfDocumentId && !d.reversedByDocumentId
      );
      setDocuments(eligibleDocs);
      setTotalPages(docsPage.totalPages || 0);
      setConfigs(cfgList);
      const activeMock = cfgList.find((c) => c.active && c.environment === 'MOCK' && c.ewayBillEnabled);
      if (!selectedConfigId && activeMock) {
        setSelectedConfigId(activeMock.id);
      }

      const [ewbEntries, einvEntries] = await Promise.all([
        Promise.all(
          eligibleDocs.map(async (d) => {
            try {
              return [d.id, await getEwayBill(activeOrgId, d.id)] as const;
            } catch {
              return [d.id, null] as const;
            }
          })
        ),
        Promise.all(
          eligibleDocs.map(async (d) => {
            try {
              return [d.id, await getEInvoice(activeOrgId, d.id)] as const;
            } catch {
              return [d.id, null] as const;
            }
          })
        ),
      ]);

      const ewbMap: Record<string, GstEwayBillResponse | null> = {};
      for (const [id, val] of ewbEntries) ewbMap[id] = val;
      setEwbByDocId(ewbMap);

      const einvMap: Record<string, GstEInvoiceResponse | null> = {};
      for (const [id, val] of einvEntries) einvMap[id] = val;
      setEinvByDocId(einvMap);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('ewaybill.errors.loadFailed', 'Failed to load E-Way Bill records'));
    } finally {
      setLoading(false);
    }
  }, [
    activeOrgId,
    endDate,
    getEInvoice,
    getEwayBill,
    listComplianceConfigs,
    listEligibleDocuments,
    page,
    search,
    selectedConfigId,
    size,
    startDate,
    t,
    typeFilter,
  ]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const filteredDocuments = useMemo(() => {
    const q = search.trim().toLowerCase();
    return documents.filter((doc) => {
      const ewb = ewbByDocId[doc.id];
      const st: GstEwayBillStatus = ewb?.status || 'NOT_GENERATED';
      if (statusFilter && st !== statusFilter) return false;
      if (q) {
        const hay = `${doc.documentNumber} ${doc.partyName} ${doc.partyGstin || ''} ${ewb?.ewbNo || ''}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }, [documents, ewbByDocId, search, statusFilter]);

  const summary = useMemo(() => {
    let partAGenerated = 0;
    let active = 0;
    let pending = 0;
    let failed = 0;
    let unknown = 0;
    let expired = 0;
    let cancelled = 0;
    for (const doc of documents) {
      const st = ewbByDocId[doc.id]?.status || 'NOT_GENERATED';
      if (st === 'GENERATED') partAGenerated++;
      else if (st === 'ACTIVE') active++;
      else if (st === 'PENDING' || st === 'UPDATE_PENDING' || st === 'EXTENSION_PENDING' || st === 'CANCEL_PENDING') pending++;
      else if (st === 'FAILED') failed++;
      else if (st === 'UNKNOWN') unknown++;
      else if (st === 'EXPIRED') expired++;
      else if (st === 'CANCELLED') cancelled++;
    }
    return {
      totalGenerated: partAGenerated + active,
      partAGenerated,
      active,
      pending,
      failed,
      unknown,
      expired,
      cancelled,
    };
  }, [documents, ewbByDocId]);

  const openDetails = async (doc: GstDocumentResponse) => {
    if (!activeOrgId) return;
    setSelectedDoc(doc);
    setHistoryLoading(true);
    try {
      const hist = await getEwayBillHistory(activeOrgId, doc.id);
      setSelectedHistory(hist);
    } catch {
      setSelectedHistory([]);
    } finally {
      setHistoryLoading(false);
    }
  };

  const openModal = (mode: ActiveModalMode, doc: GstDocumentResponse) => {
    const existing = ewbByDocId[doc.id];
    setTargetDoc(doc);
    setModalMode(mode);
    setError(null);
    setTransactionType('REGULAR');
    setDistanceKm('100');
    setTransMode(existing?.transMode || 'ROAD');
    setVehicleNo(existing?.vehicleNo || '');
    setVehicleType(existing?.vehicleType || 'REGULAR');
    setTransporterId(existing?.transporterId || '');
    setTransporterName(existing?.transporterName || '');
    setTransDocNo(existing?.transDocNo || '');
    setTransDocDate(existing?.transDocDate || '');
    setFromPincode(doc.dispatchFromPincode || '');
    setToPincode(doc.shipToPincode || '');
    setReasonCode('1');
    setReasonRemark('');
    setRemainingDistanceKm('100');
  };

  const closeModal = () => {
    setModalMode(null);
    setTargetDoc(null);
  };

  const validateGenerationForm = (): string | null => {
    const dist = Number(distanceKm);
    if (!Number.isFinite(dist) || dist < 0) {
      return t('ewaybill.validation.distance', 'Distance in km must be a non-negative number');
    }
    if (fromPincode.trim() && !PIN_REGEX.test(fromPincode.trim())) {
      return t('ewaybill.validation.fromPin', 'From PIN code must be a valid 6-digit Indian PIN');
    }
    if (toPincode.trim() && !PIN_REGEX.test(toPincode.trim())) {
      return t('ewaybill.validation.toPin', 'To PIN code must be a valid 6-digit Indian PIN');
    }
    const hasTransId = transporterId.trim().length > 0;
    if (!transMode) {
      if (!hasTransId) {
        return t('ewaybill.validation.modeOrTransporter', 'Select a transport mode or provide a Transporter ID');
      }
      return null;
    }
    if (transMode === 'ROAD') {
      const cleanVeh = vehicleNo.trim().replace(/[\s-]+/g, '').toUpperCase();
      if (cleanVeh) {
        if (!VEHICLE_REGEX.test(cleanVeh)) {
          return t('ewaybill.validation.vehicleNo', 'Enter a valid Indian vehicle registration number (e.g. MH12AB1234)');
        }
      } else if (!(hasTransId && transDocNo.trim())) {
        return t('ewaybill.validation.roadFields', 'For ROAD transport, vehicle number (or Transporter ID + Transport Doc #) is required');
      }
    } else {
      if (!transDocNo.trim() || !transDocDate) {
        return t('ewaybill.validation.nonRoadFields', 'For RAIL/AIR/SHIP transport, Transport Doc # and Date are required');
      }
    }
    return null;
  };

  const handleSubmitModal = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId || !targetDoc || !canManage || busyDocId) return;

    setError(null);
    setSuccessMsg(null);

    if (modalMode === 'GENERATE' || modalMode === 'GENERATE_BY_IRN') {
      const validationErr = validateGenerationForm();
      if (validationErr) {
        setError(validationErr);
        return;
      }
      const confirmed = window.confirm(
        t('ewaybill.confirm.generate', 'Generate E-Way Bill for {{docNumber}}?', {
          docNumber: targetDoc.documentNumber,
        })
      );
      if (!confirmed) return;

      setBusyDocId(targetDoc.id);
      try {
        const payload = {
          complianceConfigId: selectedConfigId || undefined,
          transactionType,
          distanceKm: Number(distanceKm),
          transMode: transMode || undefined,
          vehicleNo: vehicleNo.trim() || undefined,
          vehicleType,
          transporterId: transporterId.trim() || undefined,
          transporterName: transporterName.trim() || undefined,
          transDocNo: transDocNo.trim() || undefined,
          transDocDate: transDocDate || undefined,
          fromPincode: fromPincode.trim() || undefined,
          toPincode: toPincode.trim() || undefined,
        };
        const res =
          modalMode === 'GENERATE_BY_IRN'
            ? await generateByIrn(activeOrgId, targetDoc.id, payload)
            : await generateStandalone(activeOrgId, targetDoc.id, payload);
        setEwbByDocId((prev) => ({ ...prev, [targetDoc.id]: res }));
        if (res.status === 'ACTIVE' || res.status === 'GENERATED') {
          setSuccessMsg(
            t('ewaybill.messages.generated', 'E-Way Bill generated: {{ewbNo}}', { ewbNo: res.ewbNo || '' })
          );
        } else if (res.status === 'UNKNOWN') {
          setError(t('ewaybill.messages.unknownWarn', 'Outcome is UNKNOWN due to provider timeout. Reconcile status before retrying.'));
        } else {
          setError(res.lastErrorMessage || t('ewaybill.errors.generateFailed', 'Failed to generate E-Way Bill'));
        }
        if (selectedDoc?.id === targetDoc.id) {
          setSelectedHistory(await getEwayBillHistory(activeOrgId, targetDoc.id));
        }
        closeModal();
      } catch (err: unknown) {
        setError(err instanceof Error ? err.message : t('ewaybill.errors.generateFailed', 'Failed to generate E-Way Bill'));
      } finally {
        setBusyDocId(null);
      }
      return;
    }

    if (modalMode === 'VEHICLE') {
      if (!transMode) {
        setError(t('ewaybill.validation.modeRequired', 'Transport mode is required'));
        return;
      }
      if (!reasonRemark.trim()) {
        setError(t('ewaybill.validation.remarkRequired', 'Reason remark is required'));
        return;
      }
      if (!window.confirm(t('ewaybill.confirm.updateVehicle', 'Update Part-B vehicle details for {{docNumber}}?', { docNumber: targetDoc.documentNumber }))) {
        return;
      }
      setBusyDocId(targetDoc.id);
      try {
        const res = await updateVehicle(activeOrgId, targetDoc.id, {
          transMode,
          vehicleNo: vehicleNo.trim() || undefined,
          vehicleType,
          transDocNo: transDocNo.trim() || undefined,
          transDocDate: transDocDate || undefined,
          reasonCode,
          reasonRemark: reasonRemark.trim(),
        });
        setEwbByDocId((prev) => ({ ...prev, [targetDoc.id]: res }));
        setSuccessMsg(t('ewaybill.messages.vehicleUpdated', 'Vehicle updated for {{docNumber}}', { docNumber: targetDoc.documentNumber }));
        if (selectedDoc?.id === targetDoc.id) {
          setSelectedHistory(await getEwayBillHistory(activeOrgId, targetDoc.id));
        }
        closeModal();
      } catch (err: unknown) {
        setError(err instanceof Error ? err.message : t('ewaybill.errors.updateFailed', 'Failed to update E-Way Bill'));
      } finally {
        setBusyDocId(null);
      }
      return;
    }

    if (modalMode === 'TRANSPORTER') {
      if (!transporterId.trim()) {
        setError(t('ewaybill.validation.transporterRequired', 'Transporter ID is required'));
        return;
      }
      if (!window.confirm(t('ewaybill.confirm.updateTransporter', 'Update transporter for {{docNumber}}?', { docNumber: targetDoc.documentNumber }))) {
        return;
      }
      setBusyDocId(targetDoc.id);
      try {
        const res = await updateTransporter(activeOrgId, targetDoc.id, {
          transporterId: transporterId.trim(),
          transporterName: transporterName.trim() || undefined,
        });
        setEwbByDocId((prev) => ({ ...prev, [targetDoc.id]: res }));
        setSuccessMsg(t('ewaybill.messages.transporterUpdated', 'Transporter updated for {{docNumber}}', { docNumber: targetDoc.documentNumber }));
        if (selectedDoc?.id === targetDoc.id) {
          setSelectedHistory(await getEwayBillHistory(activeOrgId, targetDoc.id));
        }
        closeModal();
      } catch (err: unknown) {
        setError(err instanceof Error ? err.message : t('ewaybill.errors.updateFailed', 'Failed to update E-Way Bill'));
      } finally {
        setBusyDocId(null);
      }
      return;
    }

    if (modalMode === 'EXTEND') {
      const remDist = Number(remainingDistanceKm);
      if (!Number.isFinite(remDist) || remDist <= 0) {
        setError(t('ewaybill.validation.remainingDist', 'Remaining distance must be greater than 0 km'));
        return;
      }
      if (!reasonRemark.trim()) {
        setError(t('ewaybill.validation.remarkRequired', 'Reason remark is required'));
        return;
      }
      if (!window.confirm(t('ewaybill.confirm.extend', 'Extend E-Way Bill validity for {{docNumber}}?', { docNumber: targetDoc.documentNumber }))) {
        return;
      }
      setBusyDocId(targetDoc.id);
      try {
        const res = await extendValidity(activeOrgId, targetDoc.id, {
          remainingDistanceKm: remDist,
          transMode: transMode || undefined,
          vehicleNo: vehicleNo.trim() || undefined,
          reasonCode,
          reasonRemark: reasonRemark.trim(),
        });
        setEwbByDocId((prev) => ({ ...prev, [targetDoc.id]: res }));
        setSuccessMsg(t('ewaybill.messages.extended', 'E-Way Bill validity extended for {{docNumber}}', { docNumber: targetDoc.documentNumber }));
        if (selectedDoc?.id === targetDoc.id) {
          setSelectedHistory(await getEwayBillHistory(activeOrgId, targetDoc.id));
        }
        closeModal();
      } catch (err: unknown) {
        setError(err instanceof Error ? err.message : t('ewaybill.errors.extendFailed', 'Failed to extend E-Way Bill'));
      } finally {
        setBusyDocId(null);
      }
      return;
    }

    if (modalMode === 'CANCEL') {
      if (!reasonRemark.trim()) {
        setError(t('ewaybill.validation.remarkRequired', 'Reason remark is required'));
        return;
      }
      if (!window.confirm(t('ewaybill.confirm.cancel', 'Cancel E-Way Bill for {{docNumber}}?', { docNumber: targetDoc.documentNumber }))) {
        return;
      }
      setBusyDocId(targetDoc.id);
      try {
        const res = await cancelEwayBill(activeOrgId, targetDoc.id, {
          cancelReasonCode: reasonCode,
          cancelRemark: reasonRemark.trim(),
        });
        setEwbByDocId((prev) => ({ ...prev, [targetDoc.id]: res }));
        setSuccessMsg(t('ewaybill.messages.cancelled', 'E-Way Bill cancelled for {{docNumber}}', { docNumber: targetDoc.documentNumber }));
        if (selectedDoc?.id === targetDoc.id) {
          setSelectedHistory(await getEwayBillHistory(activeOrgId, targetDoc.id));
        }
        closeModal();
      } catch (err: unknown) {
        setError(err instanceof Error ? err.message : t('ewaybill.errors.cancelFailed', 'Failed to cancel E-Way Bill'));
      } finally {
        setBusyDocId(null);
      }
    }
  };

  const handleStatusCheck = async (doc: GstDocumentResponse) => {
    if (!activeOrgId || !canManage || busyDocId) return;
    setBusyDocId(doc.id);
    setError(null);
    setSuccessMsg(null);
    try {
      const res = await checkStatus(activeOrgId, doc.id);
      setEwbByDocId((prev) => ({ ...prev, [doc.id]: res }));
      setSuccessMsg(t('ewaybill.messages.reconciled', 'E-Way Bill status checked: {{status}}', { status: res.status }));
      if (selectedDoc?.id === doc.id) {
        setSelectedHistory(await getEwayBillHistory(activeOrgId, doc.id));
      }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : t('ewaybill.errors.statusFailed', 'Failed to check E-Way Bill status'));
    } finally {
      setBusyDocId(null);
    }
  };

  return (
    <div>
      <div className="content-card" style={{ marginBottom: '16px', borderTop: '3px solid #FF6600' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px' }}>
          <div>
            <h2 style={{ margin: 0 }}>{t('ewaybill.title', 'GST E-Way Bill Management')}</h2>
            <p style={{ margin: '4px 0 0', color: '#64748b' }}>
              {t('ewaybill.subtitle', 'Generate standalone or IRN-linked E-Way Bills, update Part B, extend validity, and reconcile status.')}
            </p>
          </div>
          {configs.length > 0 && (
            <div>
              <label htmlFor="ewb-config-select" style={{ marginRight: '8px', fontWeight: 600 }}>
                {t('einvoice.providerConfig', 'Registration / Provider')}:
              </label>
              <select
                id="ewb-config-select"
                value={selectedConfigId}
                onChange={(e) => setSelectedConfigId(e.target.value)}
              >
                {configs.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.gstin} ({c.environment} - {c.providerCode})
                  </option>
                ))}
              </select>
            </div>
          )}
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(125px, 1fr))', gap: '10px', marginTop: '16px' }}>
          <div style={{ padding: '10px', background: '#fff7ed', borderRadius: '8px', border: '1px solid #fed7aa' }}>
            <div style={{ fontSize: '0.8em', color: '#9a3412' }}>{t('ewaybill.cards.totalGenerated', 'Total Generated')}</div>
            <div style={{ fontSize: '1.3em', fontWeight: 700, color: '#FF6600' }}>{summary.totalGenerated}</div>
          </div>
          <div style={{ padding: '10px', background: '#fefce8', borderRadius: '8px', border: '1px solid #fef08a' }}>
            <div style={{ fontSize: '0.8em', color: '#854d0e' }}>{t('ewaybill.cards.partA', 'Part A Generated')}</div>
            <div style={{ fontSize: '1.3em', fontWeight: 700, color: '#a16207' }}>{summary.partAGenerated}</div>
          </div>
          <div style={{ padding: '10px', background: '#f0fdf4', borderRadius: '8px', border: '1px solid #bbf7d0' }}>
            <div style={{ fontSize: '0.8em', color: '#166534' }}>{t('ewaybill.cards.active', 'Active')}</div>
            <div style={{ fontSize: '1.3em', fontWeight: 700, color: '#15803d' }}>{summary.active}</div>
          </div>
          <div style={{ padding: '10px', background: '#fff7ed', borderRadius: '8px', border: '1px solid #fed7aa' }}>
            <div style={{ fontSize: '0.8em', color: '#9a3412' }}>{t('ewaybill.cards.pending', 'Pending')}</div>
            <div style={{ fontSize: '1.3em', fontWeight: 700, color: '#c2410c' }}>{summary.pending}</div>
          </div>
          <div style={{ padding: '10px', background: '#fef2f2', borderRadius: '8px', border: '1px solid #fecaca' }}>
            <div style={{ fontSize: '0.8em', color: '#991b1b' }}>{t('ewaybill.cards.failed', 'Failed')}</div>
            <div style={{ fontSize: '1.3em', fontWeight: 700, color: '#b91c1c' }}>{summary.failed}</div>
          </div>
          <div style={{ padding: '10px', background: '#fffbeb', borderRadius: '8px', border: '1px solid #fde68a' }}>
            <div style={{ fontSize: '0.8em', color: '#92400e' }}>{t('ewaybill.cards.unknown', 'Unknown')}</div>
            <div style={{ fontSize: '1.3em', fontWeight: 700, color: '#b45309' }}>{summary.unknown}</div>
          </div>
          <div style={{ padding: '10px', background: '#fffbeb', borderRadius: '8px', border: '1px solid #fde68a' }}>
            <div style={{ fontSize: '0.8em', color: '#92400e' }}>{t('ewaybill.cards.expired', 'Expired')}</div>
            <div style={{ fontSize: '1.3em', fontWeight: 700, color: '#b45309' }}>{summary.expired}</div>
          </div>
          <div style={{ padding: '10px', background: '#f8fafc', borderRadius: '8px', border: '1px solid #e2e8f0' }}>
            <div style={{ fontSize: '0.8em', color: '#475569' }}>{t('ewaybill.cards.cancelled', 'Cancelled')}</div>
            <div style={{ fontSize: '1.3em', fontWeight: 700, color: '#334155' }}>{summary.cancelled}</div>
          </div>
        </div>
      </div>

      {!loading && !configs.some((c) => c.active && c.environment === 'MOCK' && c.ewayBillEnabled) && (
        <div className="message" role="status" style={{ backgroundColor: '#fffbeb', color: '#92400e', border: '1px solid #fde68a', marginBottom: '12px' }}>
          {t('complianceSettings.warnings.ewbMissing', 'No active MOCK E-Way Bill compliance configuration found. Configure it under Compliance Settings.')}
        </div>
      )}

      {error && <div className="message error" role="alert">{error}</div>}
      {successMsg && <div className="message success" role="status">{successMsg}</div>}

      <div className="content-card" style={{ marginBottom: '16px' }}>
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: '10px', alignItems: 'center' }}>
          <input
            type="text"
            value={search}
            onChange={(e) => { setSearch(e.target.value); setPage(0); }}
            placeholder={t('ewaybill.filters.searchPlaceholder', 'Search doc #, EWB #, party, GSTIN...')}
            aria-label={t('ewaybill.filters.searchPlaceholder', 'Search doc #, EWB #, party, GSTIN...')}
            style={{ minWidth: '220px', flex: '1 1 220px' }}
          />
          <select value={typeFilter} onChange={(e) => { setTypeFilter(e.target.value as '' | GstDocumentType); setPage(0); }} aria-label={t('ewaybill.filters.docType', 'Document Type')}>
            <option value="">{t('ewaybill.filters.allTypes', 'All Document Types')}</option>
            {DOC_TYPES.map((dt) => (
              <option key={dt} value={dt}>{t(`gstDocs.types.${dt}`, dt)}</option>
            ))}
          </select>
          <select value={statusFilter} onChange={(e) => { setStatusFilter(e.target.value as '' | GstEwayBillStatus); setPage(0); }} aria-label={t('ewaybill.filters.status', 'EWB Status')}>
            <option value="">{t('ewaybill.filters.allStatuses', 'All EWB Statuses')}</option>
            {EWB_STATUSES.map((st) => (
              <option key={st} value={st}>{t(`ewaybill.status.${st}`, st)}</option>
            ))}
          </select>
          <input type="date" value={startDate} onChange={(e) => { setStartDate(e.target.value); setPage(0); }} aria-label={t('einvoice.filters.startDate', 'From Date')} />
          <input type="date" value={endDate} onChange={(e) => { setEndDate(e.target.value); setPage(0); }} aria-label={t('einvoice.filters.endDate', 'To Date')} />
          <button type="button" className="btn-secondary btn-sm" onClick={loadData} disabled={loading}>
            {t('einvoice.actions.refresh', 'Refresh')}
          </button>
        </div>
      </div>

      {modalMode && targetDoc && (
        <div className="content-card" style={{ marginBottom: '16px', border: '2px solid #FF6600' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px' }}>
            <h3 style={{ margin: 0 }}>
              {t(`ewaybill.modal.${modalMode}`, modalMode)} — {targetDoc.documentNumber}
            </h3>
            <button type="button" className="btn-secondary btn-sm" onClick={closeModal}>
              {t('cancel', 'Cancel')}
            </button>
          </div>
          <form onSubmit={handleSubmitModal} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: '12px' }}>
            {(modalMode === 'GENERATE' || modalMode === 'GENERATE_BY_IRN') && (
              <>
                <div>
                  <label htmlFor="ewb-tx-type">{t('ewaybill.fields.txType', 'Transaction Type')}</label>
                  <select id="ewb-tx-type" value={transactionType} onChange={(e) => setTransactionType(e.target.value as GstEwayBillTransactionType)}>
                    {TRANSACTION_TYPES.map((tt) => (
                      <option key={tt} value={tt}>{tt}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label htmlFor="ewb-distance">{t('ewaybill.fields.distanceKm', 'Distance (km)')}</label>
                  <input id="ewb-distance" type="number" min={0} value={distanceKm} onChange={(e) => setDistanceKm(e.target.value)} required />
                </div>
                <div>
                  <label htmlFor="ewb-from-pin">{t('ewaybill.fields.fromPin', 'From PIN Code (optional override)')}</label>
                  <input id="ewb-from-pin" type="text" maxLength={6} value={fromPincode} onChange={(e) => setFromPincode(e.target.value)} placeholder="400051" />
                </div>
                <div>
                  <label htmlFor="ewb-to-pin">{t('ewaybill.fields.toPin', 'To PIN Code (optional override)')}</label>
                  <input id="ewb-to-pin" type="text" maxLength={6} value={toPincode} onChange={(e) => setToPincode(e.target.value)} placeholder="560038" />
                </div>
              </>
            )}

            {(modalMode === 'GENERATE' || modalMode === 'GENERATE_BY_IRN' || modalMode === 'VEHICLE' || modalMode === 'EXTEND') && (
              <>
                <div>
                  <label htmlFor="ewb-trans-mode">{t('ewaybill.fields.transMode', 'Transport Mode')}</label>
                  <select id="ewb-trans-mode" value={transMode} onChange={(e) => setTransMode(e.target.value as '' | GstEwayBillTransportMode)}>
                    {modalMode !== 'VEHICLE' && <option value="">{t('ewaybill.fields.partAOnly', 'None (Part-A Only)')}</option>}
                    {TRANSPORT_MODES.map((m) => (
                      <option key={m} value={m}>{m}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label htmlFor="ewb-vehicle-no">{t('ewaybill.fields.vehicleNo', 'Vehicle Number')}</label>
                  <input id="ewb-vehicle-no" type="text" value={vehicleNo} onChange={(e) => setVehicleNo(e.target.value)} placeholder="MH12AB1234" />
                </div>
                {modalMode !== 'EXTEND' && (
                  <div>
                    <label htmlFor="ewb-vehicle-type">{t('ewaybill.fields.vehicleType', 'Vehicle Type')}</label>
                    <select id="ewb-vehicle-type" value={vehicleType} onChange={(e) => setVehicleType(e.target.value as GstEwayBillVehicleType)}>
                      <option value="REGULAR">REGULAR</option>
                      <option value="ODC">ODC</option>
                    </select>
                  </div>
                )}
              </>
            )}

            {(modalMode === 'GENERATE' || modalMode === 'GENERATE_BY_IRN' || modalMode === 'TRANSPORTER') && (
              <>
                <div>
                  <label htmlFor="ewb-trans-id">{t('ewaybill.fields.transporterId', 'Transporter ID / GSTIN')}</label>
                  <input id="ewb-trans-id" type="text" maxLength={15} value={transporterId} onChange={(e) => setTransporterId(e.target.value)} />
                </div>
                <div>
                  <label htmlFor="ewb-trans-name">{t('ewaybill.fields.transporterName', 'Transporter Name')}</label>
                  <input id="ewb-trans-name" type="text" value={transporterName} onChange={(e) => setTransporterName(e.target.value)} />
                </div>
              </>
            )}

            {(modalMode === 'GENERATE' || modalMode === 'GENERATE_BY_IRN' || modalMode === 'VEHICLE') && (
              <>
                <div>
                  <label htmlFor="ewb-doc-no">{t('ewaybill.fields.transDocNo', 'Transport Doc #')}</label>
                  <input id="ewb-doc-no" type="text" value={transDocNo} onChange={(e) => setTransDocNo(e.target.value)} />
                </div>
                <div>
                  <label htmlFor="ewb-doc-date">{t('ewaybill.fields.transDocDate', 'Transport Doc Date')}</label>
                  <input id="ewb-doc-date" type="date" value={transDocDate} onChange={(e) => setTransDocDate(e.target.value)} />
                </div>
              </>
            )}

            {modalMode === 'EXTEND' && (
              <div>
                <label htmlFor="ewb-rem-dist">{t('ewaybill.fields.remainingDist', 'Remaining Distance (km)')}</label>
                <input id="ewb-rem-dist" type="number" min={1} value={remainingDistanceKm} onChange={(e) => setRemainingDistanceKm(e.target.value)} required />
              </div>
            )}

            {(modalMode === 'VEHICLE' || modalMode === 'EXTEND' || modalMode === 'CANCEL') && (
              <>
                <div>
                  <label htmlFor="ewb-reason-code">{t('einvoice.cancelModal.reason', 'Reason Code')}</label>
                  <select id="ewb-reason-code" value={reasonCode} onChange={(e) => setReasonCode(e.target.value)}>
                    <option value="1">1</option>
                    <option value="2">2</option>
                    <option value="3">3</option>
                    <option value="4">4</option>
                  </select>
                </div>
                <div>
                  <label htmlFor="ewb-reason-remark">{t('ewaybill.fields.reasonRemark', 'Reason Remark')}</label>
                  <input id="ewb-reason-remark" type="text" value={reasonRemark} onChange={(e) => setReasonRemark(e.target.value)} required />
                </div>
              </>
            )}

            <div style={{ gridColumn: '1 / -1', display: 'flex', gap: '8px', marginTop: '4px' }}>
              <button type="submit" className="btn-primary" disabled={busyDocId === targetDoc.id}>
                {t('ewaybill.actions.submit', 'Submit')}
              </button>
              <button type="button" className="btn-secondary" onClick={closeModal}>
                {t('cancel', 'Cancel')}
              </button>
            </div>
          </form>
        </div>
      )}

      {selectedDoc && (
        <div className="content-card" style={{ marginBottom: '16px', border: '2px solid #FF6600' }}>
          {(() => {
            const ewb = ewbByDocId[selectedDoc.id] || null;
            const st: GstEwayBillStatus = ewb?.status || 'NOT_GENERATED';
            return (
              <>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '8px' }}>
                  <div>
                    <h3 style={{ margin: 0 }}>{selectedDoc.documentNumber} — {t('ewaybill.details.heading', 'E-Way Bill Details')}</h3>
                    <div style={{ display: 'flex', gap: '8px', marginTop: '6px' }}>
                      <span className="badge" style={statusBadgeStyle(st)}>{t(`ewaybill.status.${st}`, st)}</span>
                      {ewb?.simulated && (
                        <span className="badge" style={{ backgroundColor: '#fff7ed', color: '#c2410c' }}>
                          {t('einvoice.simulatedBadge', 'MOCK (Simulated)')}
                        </span>
                      )}
                    </div>
                  </div>
                  <button type="button" className="btn-secondary btn-sm" onClick={() => setSelectedDoc(null)}>
                    {t('einvoice.actions.close', 'Close')}
                  </button>
                </div>

                {st === 'UNKNOWN' && (
                  <div className="message error" role="alert" style={{ marginTop: '12px' }}>
                    {t('ewaybill.messages.unknownGuard', 'Provider outcome is UNKNOWN. Reconcile status via Check Status before any mutation.')}
                  </div>
                )}

                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(210px, 1fr))', gap: '10px', marginTop: '12px', fontSize: '0.92em' }}>
                  <div><strong>{t('ewaybill.details.ewbNo', 'EWB #')}:</strong> <code>{ewb?.ewbNo || '—'}</code></div>
                  <div><strong>{t('ewaybill.details.route', 'PIN Route')}:</strong> {ewb ? `${ewb.fromPincode} → ${ewb.toPincode} (${ewb.distanceKm} km)` : '—'}</div>
                  <div><strong>{t('ewaybill.details.mode', 'Mode / Vehicle')}:</strong> {ewb ? `${ewb.transMode || 'Part-A'} ${ewb.vehicleNo ? `/ ${ewb.vehicleNo}` : ''}` : '—'}</div>
                  <div><strong>{t('ewaybill.details.transporter', 'Transporter')}:</strong> {ewb?.transporterId || '—'}</div>
                  <div><strong>{t('ewaybill.details.validUntil', 'Valid Until')}:</strong> {ewb?.validUntil || '—'}</div>
                  <div><strong>{t('ewaybill.details.estimatedValidUntil', 'Estimated Valid Until')}:</strong> {ewb?.estimatedValidUntil || '—'}</div>
                  <div><strong>{t('ewaybill.details.extensions', 'Extensions')}:</strong> {ewb?.extensionCount ?? 0}</div>
                  <div><strong>{t('einvoice.details.attempts', 'Attempts')}:</strong> {ewb?.attemptCount ?? 0}</div>
                </div>

                {ewb?.lastErrorMessage && (
                  <div className="message error" style={{ marginTop: '12px' }}>
                    <strong>{ewb.lastErrorCode || 'ERROR'}:</strong> {ewb.lastErrorMessage}
                  </div>
                )}

                <h4 style={{ marginTop: '16px', marginBottom: '8px' }}>{t('ewaybill.history.title', 'E-Way Bill Operation History')}</h4>
                {historyLoading ? (
                  <p>{t('einvoice.history.loading', 'Loading history...')}</p>
                ) : selectedHistory.length === 0 ? (
                  <p style={{ color: '#64748b' }}>{t('ewaybill.history.empty', 'No E-Way Bill attempts recorded yet.')}</p>
                ) : (
                  <div className="table-responsive">
                    <table className="data-table">
                      <thead>
                        <tr>
                          <th>{t('einvoice.history.operation', 'Operation')}</th>
                          <th>{t('einvoice.history.outcome', 'Outcome')}</th>
                          <th>{t('ewaybill.history.ewbNo', 'EWB #')}</th>
                          <th>{t('ewaybill.history.changes', 'Vehicle / Transporter / Validity')}</th>
                          <th>{t('einvoice.history.error', 'Error / Message')}</th>
                          <th>{t('einvoice.history.actor', 'Actor')}</th>
                          <th>{t('einvoice.history.timestamp', 'Timestamp')}</th>
                        </tr>
                      </thead>
                      <tbody>
                        {selectedHistory.map((att) => (
                          <tr key={att.id}>
                            <td>{att.operationType}</td>
                            <td>{att.outcome} {att.simulated ? `(${t('einvoice.mockTag', 'Mock')})` : ''}</td>
                            <td><code>{att.ewbNo || '—'}</code></td>
                            <td>
                              {att.newVehicleNo ? `${att.previousVehicleNo || '—'} → ${att.newVehicleNo}` : ''}
                              {att.newTransporterId ? ` ${att.previousTransporterId || '—'} → ${att.newTransporterId}` : ''}
                              {att.newValidUntil ? ` → ${att.newValidUntil}` : ''}
                              {!att.newVehicleNo && !att.newTransporterId && !att.newValidUntil ? '—' : ''}
                            </td>
                            <td>{att.errorCode ? `${att.errorCode}: ${att.errorMessage || ''}` : (att.errorMessage || '—')}</td>
                            <td>{att.actorEmail || '—'}</td>
                            <td>{att.createdAt || '—'}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </>
            );
          })()}
        </div>
      )}

      <div className="content-card">
        {loading ? (
          <p>{t('ewaybill.loading', 'Loading E-Way Bill eligible documents...')}</p>
        ) : filteredDocuments.length === 0 ? (
          <p style={{ color: '#64748b' }}>{t('ewaybill.empty', 'No posted GST documents match your filters.')}</p>
        ) : (
          <div className="table-responsive">
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('einvoice.table.docNumber', 'Document #')}</th>
                  <th>{t('einvoice.table.type', 'Type')}</th>
                  <th>{t('einvoice.table.date', 'Date')}</th>
                  <th>{t('einvoice.table.party', 'Party & GSTIN')}</th>
                  <th>{t('ewaybill.table.status', 'EWB Status')}</th>
                  <th>{t('ewaybill.table.ewbNo', 'EWB # / Vehicle')}</th>
                  <th>{t('einvoice.table.actions', 'Actions')}</th>
                </tr>
              </thead>
              <tbody>
                {filteredDocuments.map((doc) => {
                  const ewb = ewbByDocId[doc.id] || null;
                  const einv = einvByDocId[doc.id] || null;
                  const st: GstEwayBillStatus = ewb?.status || 'NOT_GENERATED';
                  const isBusy = busyDocId === doc.id;
                  const canGenerate = canManage && (st === 'NOT_GENERATED' || st === 'FAILED');
                  const canGenerateByIrn = canGenerate && einv?.status === 'GENERATED' && Boolean(einv.irn);
                  const canUpdate = canManage && (st === 'GENERATED' || st === 'ACTIVE');
                  const canExtend = canManage && (st === 'GENERATED' || st === 'ACTIVE' || st === 'EXPIRED');
                  const canCancel = canManage && (st === 'GENERATED' || st === 'ACTIVE');
                  const canReconcile = canManage && st !== 'NOT_GENERATED' && st !== 'PENDING' && st !== 'UPDATE_PENDING' && st !== 'EXTENSION_PENDING' && st !== 'CANCEL_PENDING';

                  return (
                    <tr key={doc.id}>
                      <td><strong>{doc.documentNumber}</strong></td>
                      <td>{t(`gstDocs.types.${doc.documentType}`, doc.documentType)}</td>
                      <td>{doc.documentDate}</td>
                      <td>
                        <div>{doc.partyName}</div>
                        <small style={{ color: '#64748b' }}>{doc.partyGstin || '—'}</small>
                      </td>
                      <td><span className="badge" style={statusBadgeStyle(st)}>{t(`ewaybill.status.${st}`, st)}</span></td>
                      <td>
                        {ewb?.ewbNo ? (
                          <div>
                            <code style={{ fontSize: '0.82em' }}>{ewb.ewbNo}</code>
                            {ewb.vehicleNo && <div><small>{ewb.vehicleNo}</small></div>}
                          </div>
                        ) : '—'}
                      </td>
                      <td>
                        <div style={{ display: 'flex', flexWrap: 'wrap', gap: '6px' }}>
                          <button type="button" className="btn-secondary btn-sm" onClick={() => openDetails(doc)}>
                            {t('einvoice.actions.viewDetails', 'Details')}
                          </button>
                          {canGenerate && (
                            <button type="button" className="btn-primary btn-sm" disabled={isBusy} onClick={() => openModal('GENERATE', doc)}>
                              {t('ewaybill.actions.generate', 'Generate EWB')}
                            </button>
                          )}
                          {canGenerateByIrn && (
                            <button type="button" className="btn-secondary btn-sm" disabled={isBusy} onClick={() => openModal('GENERATE_BY_IRN', doc)}>
                              {t('ewaybill.actions.generateByIrn', 'Generate by IRN')}
                            </button>
                          )}
                          {canReconcile && (
                            <button type="button" className="btn-secondary btn-sm" disabled={isBusy} onClick={() => handleStatusCheck(doc)}>
                              {st === 'UNKNOWN' ? t('einvoice.actions.reconcile', 'Reconcile Status') : t('einvoice.actions.checkStatus', 'Check Status')}
                            </button>
                          )}
                          {canUpdate && (
                            <>
                              <button type="button" className="btn-secondary btn-sm" disabled={isBusy} onClick={() => openModal('VEHICLE', doc)}>
                                {t('ewaybill.actions.updateVehicle', 'Update Vehicle')}
                              </button>
                              <button type="button" className="btn-secondary btn-sm" disabled={isBusy} onClick={() => openModal('TRANSPORTER', doc)}>
                                {t('ewaybill.actions.updateTransporter', 'Update Transporter')}
                              </button>
                            </>
                          )}
                          {canExtend && (
                            <button type="button" className="btn-secondary btn-sm" disabled={isBusy} onClick={() => openModal('EXTEND', doc)}>
                              {t('ewaybill.actions.extend', 'Extend')}
                            </button>
                          )}
                          {canCancel && (
                            <button type="button" className="btn-secondary btn-sm" disabled={isBusy} onClick={() => openModal('CANCEL', doc)}>
                              {t('ewaybill.actions.cancelEwb', 'Cancel EWB')}
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}

        {totalPages > 1 && (
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '12px' }}>
            <button type="button" className="btn-secondary btn-sm" disabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>
              {t('einvoice.pagination.prev', 'Previous')}
            </button>
            <span>{t('einvoice.pagination.pageOf', 'Page {{page}} of {{total}}', { page: page + 1, total: totalPages })}</span>
            <button type="button" className="btn-secondary btn-sm" disabled={page + 1 >= totalPages} onClick={() => setPage((p) => p + 1)}>
              {t('einvoice.pagination.next', 'Next')}
            </button>
          </div>
        )}
      </div>
    </div>
  );
};

export default GstEwayBillView;
