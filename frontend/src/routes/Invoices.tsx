import React, { useCallback, useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { useApi } from '../hooks/useApi';
import { Alert, Badge, Button, Card, EmptyState, PageHeader } from '../components/ui';
import { ChartOfAccount, Customer, Supplier } from '../types/accounting';
import {
  GstCalculationResponse,
  GstDocumentRequest,
  GstDocumentResponse,
  GstDocumentStatus,
  GstDocumentType,
  GstHsnSacCode,
  GstReturnableLineResponse,
  GstSettings,
  GstTaxRate,
  PaginatedGstDocuments,
  PaginatedGstOriginalDocuments,
} from '../types/gst';
import {
  InventoryItem,
  InventorySettings,
  InventoryUnit,
  InventoryUnitConversion,
  InventoryWarehouse,
  PaginatedInventoryItems,
  PaginatedStockBalances,
  StockBalance,
} from '../types/inventory';
import { GstDocumentForm } from './gst/GstDocumentForm';
import { GstDocumentDetailModal } from './gst/GstDocumentDetailModal';

const DOC_TYPES: GstDocumentType[] = [
  'SALES_INVOICE',
  'PURCHASE_BILL',
  'SALES_CREDIT_NOTE',
  'PURCHASE_CREDIT_NOTE',
  'SALES_DEBIT_NOTE',
  'PURCHASE_DEBIT_NOTE',
];

const STATUSES: GstDocumentStatus[] = ['DRAFT', 'APPROVED', 'POSTED', 'CANCELLED', 'REVERSED'];

export const Invoices: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId, userOrganizations } = useAuth();
  const { request } = useApi();

  const currentOrg = userOrganizations.find((o) => o.id === activeOrgId);
  const canManage =
    !currentOrg?.currentRole ||
    currentOrg.currentRole.toUpperCase() === 'OWNER' ||
    currentOrg.currentRole.toUpperCase() === 'ADMIN';

  const [documents, setDocuments] = useState<GstDocumentResponse[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);

  const [typeFilter, setTypeFilter] = useState<'' | GstDocumentType>('');
  const [statusFilter, setStatusFilter] = useState<'' | GstDocumentStatus>('');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [search, setSearch] = useState('');

  const [customers, setCustomers] = useState<Customer[]>([]);
  const [suppliers, setSuppliers] = useState<Supplier[]>([]);
  const [accounts, setAccounts] = useState<ChartOfAccount[]>([]);
  const [taxRates, setTaxRates] = useState<GstTaxRate[]>([]);
  const [hsnCodes, setHsnCodes] = useState<GstHsnSacCode[]>([]);
  const [gstSettings, setGstSettings] = useState<GstSettings | null>(null);

  const [inventoryItems, setInventoryItems] = useState<InventoryItem[]>([]);
  const [inventoryItemsTotalPages, setInventoryItemsTotalPages] = useState(0);
  const [inventoryWarehouses, setInventoryWarehouses] = useState<InventoryWarehouse[]>([]);
  const [inventoryUnits, setInventoryUnits] = useState<InventoryUnit[]>([]);
  const [inventoryConversions, setInventoryConversions] = useState<InventoryUnitConversion[]>([]);
  const [inventorySettings, setInventorySettings] = useState<InventorySettings | null>(null);
  const [inventoryError, setInventoryError] = useState<string | null>(null);

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const fetchSeqRef = useRef(0);

  const [showForm, setShowForm] = useState(false);
  const [editingDoc, setEditingDoc] = useState<GstDocumentResponse | null>(null);
  const [selectedDoc, setSelectedDoc] = useState<GstDocumentResponse | null>(null);

  // Clear previous organization documents/masters immediately on org switch
  useEffect(() => {
    setDocuments([]);
    setTotalPages(0);
    setTotalElements(0);
    setCustomers([]);
    setSuppliers([]);
    setAccounts([]);
    setTaxRates([]);
    setHsnCodes([]);
    setGstSettings(null);
    setSelectedDoc(null);
    setEditingDoc(null);
    setShowForm(false);
    setError(null);
    setSuccess(null);
    setPage(0);
  }, [activeOrgId]);

  const fetchDocuments = useCallback(async () => {
    if (!activeOrgId) return;
    const seq = ++fetchSeqRef.current;
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({
        organizationId: activeOrgId,
        page: String(page),
        size: '20',
      });
      if (typeFilter) params.set('type', typeFilter);
      if (statusFilter) params.set('status', statusFilter);
      if (startDate) params.set('startDate', startDate);
      if (endDate) params.set('endDate', endDate);
      if (search.trim()) params.set('search', search.trim());

      const res: PaginatedGstDocuments = await request('GET', `/api/gst/documents?${params.toString()}`);
      if (seq !== fetchSeqRef.current) return;
      setDocuments(Array.isArray(res?.content) ? res.content : []);
      setTotalPages(res?.totalPages ?? 0);
      setTotalElements(res?.totalElements ?? 0);
    } catch (err: unknown) {
      if (seq !== fetchSeqRef.current) return;
      setError(err instanceof Error ? err.message : 'Failed to load GST documents');
    } finally {
      if (seq === fetchSeqRef.current) {
        setLoading(false);
      }
    }
  }, [activeOrgId, page, typeFilter, statusFilter, startDate, endDate, search, request]);

  const fetchSupportingMasters = useCallback(async () => {
    if (!activeOrgId) return;
    try {
      const [custRes, suppRes, accRes, rateRes, hsnRes, settingsRes] = await Promise.all([
        request('GET', `/api/accounting/customers?organizationId=${activeOrgId}`),
        request('GET', `/api/accounting/suppliers?organizationId=${activeOrgId}`),
        request('GET', `/api/accounting/accounts?organizationId=${activeOrgId}`),
        request('GET', `/api/gst/tax-rates?organizationId=${activeOrgId}`),
        request('GET', `/api/gst/hsn-sac?organizationId=${activeOrgId}`),
        request('GET', `/api/gst/settings?organizationId=${activeOrgId}`),
      ]);
      setCustomers(Array.isArray(custRes) ? custRes : []);
      setSuppliers(Array.isArray(suppRes) ? suppRes : []);
      setAccounts(Array.isArray(accRes) ? accRes : []);
      setTaxRates(Array.isArray(rateRes) ? rateRes : []);
      setHsnCodes(Array.isArray(hsnRes) ? hsnRes : []);
      setGstSettings(settingsRes || null);
    } catch {
      // Master fetch errors surface on document actions if needed
    }

    try {
      setInventoryError(null);
      const [itemsRes, whRes, unitRes, convRes, invSetRes] = await Promise.allSettled([
        request('GET', `/api/inventory/items?organizationId=${activeOrgId}&activeOnly=true&page=0&size=100`),
        request('GET', `/api/inventory/warehouses?organizationId=${activeOrgId}&activeOnly=true`),
        request('GET', `/api/inventory/units?organizationId=${activeOrgId}&activeOnly=true`),
        request('GET', `/api/inventory/unit-conversions?organizationId=${activeOrgId}`),
        request('GET', `/api/inventory/settings?organizationId=${activeOrgId}`),
      ]);
      if (itemsRes.status === 'fulfilled' && itemsRes.value) {
        const paged = itemsRes.value as PaginatedInventoryItems;
        setInventoryItems(Array.isArray(paged.content) ? paged.content : []);
        setInventoryItemsTotalPages(paged.totalPages ?? 0);
      } else if (itemsRes.status === 'rejected') {
        setInventoryError(itemsRes.reason instanceof Error ? itemsRes.reason.message : 'Failed to load inventory items');
      }
      if (whRes.status === 'fulfilled') setInventoryWarehouses(Array.isArray(whRes.value) ? whRes.value : []);
      if (unitRes.status === 'fulfilled') setInventoryUnits(Array.isArray(unitRes.value) ? unitRes.value : []);
      if (convRes.status === 'fulfilled') setInventoryConversions(Array.isArray(convRes.value) ? convRes.value : []);
      if (invSetRes.status === 'fulfilled') setInventorySettings(invSetRes.value || null);
    } catch {
      // Inventory master loading is non-blocking for manual invoices
    }
  }, [activeOrgId, request]);

  const searchInventoryItems = useCallback(
    async (searchTerm: string): Promise<InventoryItem[]> => {
      if (!activeOrgId) return [];
      const params = new URLSearchParams({
        organizationId: activeOrgId,
        activeOnly: 'true',
        page: '0',
        size: '50',
      });
      if (searchTerm.trim()) params.set('search', searchTerm.trim());
      const res: PaginatedInventoryItems = await request('GET', `/api/inventory/items?${params.toString()}`);
      return Array.isArray(res?.content) ? res.content : [];
    },
    [activeOrgId, request]
  );

  const fetchStockBalance = useCallback(
    async (itemId: string, warehouseId: string): Promise<StockBalance | null> => {
      if (!activeOrgId || !itemId || !warehouseId) return null;
      const params = new URLSearchParams({
        organizationId: activeOrgId,
        itemId,
        warehouseId,
        page: '0',
        size: '1',
      });
      const res: PaginatedStockBalances = await request('GET', `/api/inventory/balances?${params.toString()}`);
      return Array.isArray(res?.content) && res.content.length > 0 ? res.content[0] : null;
    },
    [activeOrgId, request]
  );

  useEffect(() => {
    fetchDocuments();
  }, [fetchDocuments]);

  useEffect(() => {
    fetchSupportingMasters();
  }, [fetchSupportingMasters]);

  const fetchEligibleOriginals = useCallback(
    async (opts: {
      documentType: GstDocumentType;
      partyId?: string;
      search?: string;
      page?: number;
      size?: number;
    }): Promise<PaginatedGstOriginalDocuments> => {
      const params = new URLSearchParams({
        organizationId: activeOrgId || '',
        documentType: opts.documentType,
        page: String(opts.page ?? 0),
        size: String(opts.size ?? 20),
      });
      if (opts.partyId) params.set('partyId', opts.partyId);
      if (opts.search?.trim()) params.set('search', opts.search.trim());
      return request('GET', `/api/gst/documents/eligible-originals?${params.toString()}`);
    },
    [activeOrgId, request]
  );

  const fetchDocumentById = useCallback(
    async (id: string): Promise<GstDocumentResponse> => {
      return request('GET', `/api/gst/documents/${id}?organizationId=${activeOrgId}`);
    },
    [activeOrgId, request]
  );

  const fetchReturnableLines = useCallback(
    async (originalDocumentId: string, excludeDocumentId?: string): Promise<GstReturnableLineResponse[]> => {
      const params = new URLSearchParams({ organizationId: String(activeOrgId || '') });
      if (excludeDocumentId) params.set('excludeDocumentId', excludeDocumentId);
      return request('GET', `/api/gst/documents/${originalDocumentId}/returnable-lines?${params.toString()}`);
    },
    [activeOrgId, request]
  );

  const handleCalculatePreview = async (payload: GstDocumentRequest): Promise<GstCalculationResponse> => {
    return request('POST', `/api/gst/documents/calculate?organizationId=${activeOrgId}`, payload);
  };

  const handleSaveDraft = async (payload: GstDocumentRequest): Promise<void> => {
    const created: GstDocumentResponse = await request(
      'POST',
      `/api/gst/documents?organizationId=${activeOrgId}`,
      payload
    );
    setShowForm(false);
    setEditingDoc(null);
    setSelectedDoc(created);
    setSuccess(`Saved draft ${created.documentNumber}`);
    await fetchDocuments();
  };

  const handleUpdateDraft = async (id: string, payload: GstDocumentRequest): Promise<void> => {
    const updated: GstDocumentResponse = await request(
      'PUT',
      `/api/gst/documents/${id}?organizationId=${activeOrgId}`,
      payload
    );
    setShowForm(false);
    setEditingDoc(null);
    setSelectedDoc(updated);
    setSuccess(`Updated draft ${updated.documentNumber}`);
    await fetchDocuments();
  };

  const handleApprove = async (id: string): Promise<void> => {
    const updated: GstDocumentResponse = await request(
      'POST',
      `/api/gst/documents/${id}/approve?organizationId=${activeOrgId}`
    );
    setSelectedDoc(updated);
    setSuccess(`Approved ${updated.documentNumber}`);
    await fetchDocuments();
  };

  const handlePost = async (id: string): Promise<void> => {
    const updated: GstDocumentResponse = await request(
      'POST',
      `/api/gst/documents/${id}/post?organizationId=${activeOrgId}`
    );
    setSelectedDoc(updated);
    setSuccess(`Posted ${updated.documentNumber} to General Ledger`);
    await fetchDocuments();
  };

  const handleCancelDoc = async (id: string): Promise<void> => {
    const updated: GstDocumentResponse = await request(
      'POST',
      `/api/gst/documents/${id}/cancel?organizationId=${activeOrgId}`
    );
    setSelectedDoc(updated);
    setSuccess(`Cancelled ${updated.documentNumber}`);
    await fetchDocuments();
  };

  const handleReverse = async (id: string, reason?: string): Promise<void> => {
    const reversed: GstDocumentResponse = await request(
      'POST',
      `/api/gst/documents/${id}/reverse?organizationId=${activeOrgId}`,
      reason ? { reason } : {}
    );
    setSelectedDoc(reversed);
    setSuccess(`Reversed via ${reversed.documentNumber}`);
    await fetchDocuments();
  };

  const handleViewDocument = async (id: string) => {
    setError(null);
    try {
      const full: GstDocumentResponse = await request(
        'GET',
        `/api/gst/documents/${id}?organizationId=${activeOrgId}`
      );
      setSelectedDoc(full);
      setShowForm(false);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load GST document details');
    }
  };

  if (!activeOrgId) {
    return (
      <Card>
        <EmptyState
          title={t('gstDocs.title', 'GST Invoices & Documents')}
          description={t('gst.selectOrgFirst', 'Please select or create an organization first to configure GST settings.')}
        />
      </Card>
    );
  }

  return (
    <div className="accounting-container vca-op-module">
      <PageHeader
        title={t('gstDocs.title', 'GST Invoices & Documents')}
        description={t('gstDocs.subtitle', 'Create, calculate, approve, and post GST sales invoices, purchase bills, and credit/debit notes.')}
        actions={
          canManage ? (
            <Button
              variant="primary"
              onClick={() => {
                setEditingDoc(null);
                setSelectedDoc(null);
                setShowForm(true);
              }}
            >
              {t('gstDocs.newBtn', '+ New GST Document')}
            </Button>
          ) : undefined
        }
      />

      <div className="vca-op-tabs-card">
        <div className="vca-op-tabs" role="tablist">
          <button
            type="button"
            className={`vca-op-tab-btn ${typeFilter === '' ? 'active' : ''}`}
            onClick={() => {
              setTypeFilter('');
              setPage(0);
            }}
          >
            {t('gstDocs.allTypes', 'All Document Types')}
          </button>
          {DOC_TYPES.map((dt) => (
            <button
              key={dt}
              type="button"
              className={`vca-op-tab-btn ${typeFilter === dt ? 'active' : ''}`}
              onClick={() => {
                setTypeFilter(dt);
                setPage(0);
              }}
            >
              {t(`gstDocs.types.${dt}`, dt)}
            </button>
          ))}
        </div>
      </div>

      {error && (
        <Alert variant="error">
          <div className="vca-op-alert-row">
            <span>{error}</span>
            <Button variant="secondary" size="sm" onClick={() => fetchDocuments()}>
              {t('accounting.workspace.retry', 'Retry')}
            </Button>
          </div>
        </Alert>
      )}
      {success && (
        <Alert variant="success" onDismiss={() => setSuccess(null)}>
          {success}
        </Alert>
      )}

      {showForm && (
        <GstDocumentForm
          initialDocument={editingDoc}
          defaultDocumentType={typeFilter || 'SALES_INVOICE'}
          customers={customers}
          suppliers={suppliers}
          accounts={accounts}
          taxRates={taxRates}
          hsnCodes={hsnCodes}
          onFetchEligibleOriginals={fetchEligibleOriginals}
          onFetchDocumentById={fetchDocumentById}
          onFetchReturnableLines={fetchReturnableLines}
          inventoryItems={inventoryItems}
          inventoryItemsTotalPages={inventoryItemsTotalPages}
          inventoryWarehouses={inventoryWarehouses}
          inventoryUnits={inventoryUnits}
          inventoryUnitConversions={inventoryConversions}
          inventorySettings={inventorySettings}
          inventoryError={inventoryError}
          onSearchInventoryItems={searchInventoryItems}
          onFetchStockBalance={fetchStockBalance}
          onRetryInventoryMasters={fetchSupportingMasters}
          orgStateCode={gstSettings?.stateCode || ''}
          onCalculatePreview={handleCalculatePreview}
          onSaveDraft={handleSaveDraft}
          onUpdateDraft={handleUpdateDraft}
          onCancelForm={() => {
            setShowForm(false);
            setEditingDoc(null);
          }}
        />
      )}

      {selectedDoc && !showForm && (
        <GstDocumentDetailModal
          document={selectedDoc}
          canManage={canManage}
          onClose={() => setSelectedDoc(null)}
          onEdit={(doc) => {
            setEditingDoc(doc);
            setShowForm(true);
            setSelectedDoc(null);
          }}
          onApprove={handleApprove}
          onPost={handlePost}
          onCancelDoc={handleCancelDoc}
          onReverse={handleReverse}
          onSelectOriginalDocument={handleViewDocument}
        />
      )}

      <div className="content-card">
        <div className="form-row" style={{ marginBottom: '16px' }}>
          <div className="form-group" style={{ flex: 2 }}>
            <input
              type="search"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
              placeholder={t('gstDocs.searchPlaceholder', 'Search document # or party name...')}
              aria-label={t('gstDocs.searchPlaceholder', 'Search document # or party name...')}
            />
          </div>
          <div className="form-group">
            <select
              value={statusFilter}
              onChange={(e) => {
                setStatusFilter(e.target.value as '' | GstDocumentStatus);
                setPage(0);
              }}
              aria-label={t('gst.common.status', 'Status')}
            >
              <option value="">{t('gstDocs.allStatuses', 'All Statuses')}</option>
              {STATUSES.map((s) => (
                <option key={s} value={s}>
                  {s}
                </option>
              ))}
            </select>
          </div>
          <div className="form-group">
            <input
              type="date"
              value={startDate}
              onChange={(e) => {
                setStartDate(e.target.value);
                setPage(0);
              }}
              aria-label={t('gstDocs.fromDate', 'From Date')}
            />
          </div>
          <div className="form-group">
            <input
              type="date"
              value={endDate}
              onChange={(e) => {
                setEndDate(e.target.value);
                setPage(0);
              }}
              aria-label={t('gstDocs.toDate', 'To Date')}
            />
          </div>
        </div>

        {loading ? (
          <p>{t('gstDocs.loading', 'Loading GST documents...')}</p>
        ) : documents.length === 0 ? (
          <p className="empty-state">{t('gstDocs.empty', 'No GST documents found.')}</p>
        ) : (
          <>
            <div className="table-responsive vca-op-table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>{t('gstDocs.docNumber', 'Document #')}</th>
                    <th>{t('gstDocs.docDate', 'Date')}</th>
                    <th>{t('gstDocs.party', 'Customer / Supplier')}</th>
                    <th>{t('gstDocs.docType', 'Document Type')}</th>
                    <th>{t('gstDocs.taxable', 'Taxable Amount')}</th>
                    <th>{t('gstDocs.gstAmount', 'GST Amount')}</th>
                    <th>{t('gstDocs.grandTotal', 'Grand Total')}</th>
                    <th>{t('gst.common.status', 'Status')}</th>
                    <th>{t('gst.common.actions', 'Actions')}</th>
                  </tr>
                </thead>
                <tbody>
                  {documents.map((doc) => {
                    const gstTotal =
                      Number(doc.cgstTotal || 0) +
                      Number(doc.sgstTotal || 0) +
                      Number(doc.igstTotal || 0) +
                      Number(doc.cessTotal || 0);
                    const badgeVariant =
                      doc.status === 'POSTED'
                        ? 'success'
                        : doc.status === 'APPROVED'
                          ? 'primary'
                          : doc.status === 'REVERSED' || doc.status === 'CANCELLED'
                            ? 'error'
                            : 'neutral';
                    return (
                      <tr key={doc.id}>
                        <td><strong>{doc.documentNumber}</strong></td>
                        <td className="vca-op-num">{doc.documentDate}</td>
                        <td>{doc.partyName}</td>
                        <td>{t(`gstDocs.types.${doc.documentType}`, doc.documentType)}</td>
                        <td className="vca-op-num">₹{Number(doc.taxableTotal).toFixed(2)}</td>
                        <td className="vca-op-num">₹{gstTotal.toFixed(2)}</td>
                        <td className="vca-op-num"><strong>₹{Number(doc.grandTotal).toFixed(2)}</strong></td>
                        <td>
                          <Badge variant={badgeVariant}>{doc.status}</Badge>
                        </td>
                        <td style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                          <button type="button" className="btn-secondary btn-sm" onClick={() => handleViewDocument(doc.id)}>
                            {t('gstDocs.view', 'View')}
                          </button>
                          {canManage && doc.status === 'DRAFT' && (
                            <button
                              type="button"
                              className="btn-secondary btn-sm"
                              onClick={() => {
                                setEditingDoc(doc);
                                setSelectedDoc(null);
                                setShowForm(true);
                              }}
                            >
                              {t('gst.common.edit', 'Edit')}
                            </button>
                          )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>

            <div className="vca-op-pagination">
              <span style={{ fontSize: '0.9em', color: '#666' }}>
                {totalElements} total
              </span>
              <div style={{ display: 'flex', gap: '8px' }}>
                <button
                  type="button"
                  className="btn-secondary btn-sm"
                  disabled={page <= 0}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                >
                  {t('gstDocs.prevPage', 'Previous')}
                </button>
                <button
                  type="button"
                  className="btn-secondary btn-sm"
                  disabled={page + 1 >= totalPages}
                  onClick={() => setPage((p) => p + 1)}
                >
                  {t('gstDocs.nextPage', 'Next')}
                </button>
              </div>
            </div>
          </>
        )}
      </div>
    </div>
  );
};

export default Invoices;
