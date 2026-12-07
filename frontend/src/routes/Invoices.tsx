import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { useApi } from '../hooks/useApi';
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

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  const [showForm, setShowForm] = useState(false);
  const [editingDoc, setEditingDoc] = useState<GstDocumentResponse | null>(null);
  const [selectedDoc, setSelectedDoc] = useState<GstDocumentResponse | null>(null);

  const fetchDocuments = useCallback(async () => {
    if (!activeOrgId) return;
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
      setDocuments(Array.isArray(res?.content) ? res.content : []);
      setTotalPages(res?.totalPages ?? 0);
      setTotalElements(res?.totalElements ?? 0);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load GST documents');
    } finally {
      setLoading(false);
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
  }, [activeOrgId, request]);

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
      <div className="content-card">
        <h2>{t('gstDocs.title', 'GST Invoices & Documents')}</h2>
        <p className="content-subtitle">
          {t('gst.selectOrgFirst', 'Please select or create an organization first to configure GST settings.')}
        </p>
      </div>
    );
  }

  return (
    <div className="accounting-container">
      <div className="content-card" style={{ marginBottom: '20px' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px' }}>
          <div>
            <h2 style={{ marginBottom: '6px' }}>{t('gstDocs.title', 'GST Invoices & Documents')}</h2>
            <p className="content-subtitle" style={{ marginBottom: 0 }}>
              {t('gstDocs.subtitle', 'Create, calculate, approve, and post GST sales invoices, purchase bills, and credit/debit notes.')}
            </p>
          </div>
          {canManage && (
            <button
              type="button"
              className="btn-primary"
              onClick={() => {
                setEditingDoc(null);
                setSelectedDoc(null);
                setShowForm(true);
              }}
            >
              {t('gstDocs.newBtn', '+ New GST Document')}
            </button>
          )}
        </div>

        <div className="accounting-tabs" style={{ marginTop: '16px' }} role="tablist">
          <button
            type="button"
            className={`tab-btn ${typeFilter === '' ? 'active' : ''}`}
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
              className={`tab-btn ${typeFilter === dt ? 'active' : ''}`}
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
        <div className="message error" role="alert">
          {error}
        </div>
      )}
      {success && (
        <div className="message success" role="status">
          {success}
        </div>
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
            <div className="table-responsive">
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
                    return (
                      <tr key={doc.id}>
                        <td><strong>{doc.documentNumber}</strong></td>
                        <td>{doc.documentDate}</td>
                        <td>{doc.partyName}</td>
                        <td>{t(`gstDocs.types.${doc.documentType}`, doc.documentType)}</td>
                        <td>₹{Number(doc.taxableTotal).toFixed(2)}</td>
                        <td>₹{gstTotal.toFixed(2)}</td>
                        <td><strong>₹{Number(doc.grandTotal).toFixed(2)}</strong></td>
                        <td>
                          <span className={`badge ${doc.status === 'POSTED' ? 'badge-posted' : doc.status === 'REVERSED' || doc.status === 'CANCELLED' ? 'badge-reversed' : ''}`}>
                            {doc.status}
                          </span>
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

            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '16px' }}>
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
