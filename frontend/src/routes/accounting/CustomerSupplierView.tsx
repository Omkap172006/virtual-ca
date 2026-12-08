import React, { useState, useEffect, useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import { Customer, Supplier, ChartOfAccount, PartyLedgerResponse } from '../../types/accounting';
import { ExportButtons, ExportFormat } from '../../components/ExportButtons';

interface CustomerSupplierViewProps {
  customers: Customer[];
  suppliers: Supplier[];
  accounts: ChartOfAccount[];
  loading: boolean;
  currencySymbol: string;
  onCreateCustomer: (req: Record<string, unknown>) => Promise<void>;
  onUpdateCustomer: (id: string, req: Record<string, unknown>) => Promise<void>;
  onToggleCustomerActive: (id: string, active: boolean) => Promise<void>;
  onCreateSupplier: (req: Record<string, unknown>) => Promise<void>;
  onUpdateSupplier: (id: string, req: Record<string, unknown>) => Promise<void>;
  onToggleSupplierActive: (id: string, active: boolean) => Promise<void>;
  onFetchCustomerLedger: (id: string, start?: string, end?: string) => Promise<PartyLedgerResponse>;
  onFetchSupplierLedger: (id: string, start?: string, end?: string) => Promise<PartyLedgerResponse>;
  onExportCsv: (dataset: 'customers' | 'suppliers') => Promise<void>;
  onExport?: (dataset: string, format: ExportFormat, params?: Record<string, string | boolean | undefined>) => Promise<void>;
}

export const CustomerSupplierView: React.FC<CustomerSupplierViewProps> = ({
  customers,
  suppliers,
  accounts,
  loading,
  currencySymbol,
  onCreateCustomer,
  onUpdateCustomer,
  onToggleCustomerActive,
  onCreateSupplier,
  onUpdateSupplier,
  onToggleSupplierActive,
  onFetchCustomerLedger,
  onFetchSupplierLedger,
  onExportCsv,
  onExport,
}) => {
  const { t } = useTranslation();
  const [activeTab, setActiveTab] = useState<'CUSTOMERS' | 'SUPPLIERS'>('CUSTOMERS');

  // Search & Filter state
  const [searchQuery, setSearchQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'ACTIVE' | 'INACTIVE'>('ALL');
  const [currentPage, setCurrentPage] = useState(1);
  const pageSize = 10;

  // Create / Edit Modal state
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [editingPartyId, setEditingPartyId] = useState<string | null>(null);

  // Form state
  const [code, setCode] = useState('');
  const [name, setName] = useState('');
  const [companyName, setCompanyName] = useState('');
  const [contactPerson, setContactPerson] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [country, setCountry] = useState('India');
  const [state, setState] = useState('');
  const [gstin, setGstin] = useState('');
  const [pan, setPan] = useState('');
  const [currency, setCurrency] = useState('INR');
  const [creditLimit, setCreditLimit] = useState<number | string>('');
  const [openingBalance, setOpeningBalance] = useState<number | string>('');
  const [paymentTerms, setPaymentTerms] = useState('Net 30');
  const [isMsme, setIsMsme] = useState(false);
  const [msmeUdyamNumber, setMsmeUdyamNumber] = useState('');
  const [billingAddress, setBillingAddress] = useState('');
  const [shippingAddress, setShippingAddress] = useState('');
  const [linkedAccountId, setLinkedAccountId] = useState('');

  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');

  // Ledger / Details Drawer state
  const [selectedParty, setSelectedParty] = useState<{ id: string; name: string; code: string; type: 'CUSTOMER' | 'SUPPLIER'; data: Customer | Supplier } | null>(null);
  const [ledgerLoading, setLedgerLoading] = useState(false);
  const [ledgerData, setLedgerData] = useState<PartyLedgerResponse | null>(null);
  const [ledgerStartDate, setLedgerStartDate] = useState('');
  const [ledgerEndDate, setLedgerEndDate] = useState('');

  const getPartyName = (item: Customer | Supplier) =>
    item.name || ('customerName' in item ? item.customerName : undefined) || ('supplierName' in item ? item.supplierName : undefined) || '';

  const formatCurrency = (val: number | undefined | null) => {
    const num = val || 0;
    return `${currencySymbol} ${num.toLocaleString('en-IN', {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })}`;
  };

  // Filtered & Paginated lists
  const currentList = activeTab === 'CUSTOMERS' ? customers : suppliers;

  const filteredList = useMemo(() => {
    return currentList.filter((item) => {
      const q = searchQuery.toLowerCase().trim();
      const partyCode = (activeTab === 'CUSTOMERS' ? (item as Customer).customerCode : (item as Supplier).supplierCode) || '';
      const partyName = getPartyName(item);
      const matchSearch =
        !q ||
        partyName.toLowerCase().includes(q) ||
        (item.companyName && item.companyName.toLowerCase().includes(q)) ||
        partyCode.toLowerCase().includes(q) ||
        (item.contactPerson && item.contactPerson.toLowerCase().includes(q)) ||
        (item.email && item.email.toLowerCase().includes(q)) ||
        (item.phone && item.phone.toLowerCase().includes(q)) ||
        (item.gstin && item.gstin.toLowerCase().includes(q)) ||
        (item.pan && item.pan.toLowerCase().includes(q));

      const matchStatus =
        statusFilter === 'ALL' ||
        (statusFilter === 'ACTIVE' && item.isActive) ||
        (statusFilter === 'INACTIVE' && !item.isActive);

      return matchSearch && matchStatus;
    });
  }, [currentList, searchQuery, statusFilter, activeTab]);

  const totalPages = Math.ceil(filteredList.length / pageSize) || 1;
  const paginatedItems = useMemo(() => {
    const startIdx = (currentPage - 1) * pageSize;
    return filteredList.slice(startIdx, startIdx + pageSize);
  }, [filteredList, currentPage, pageSize]);

  // Reset page when tab or filters change
  useEffect(() => {
    setCurrentPage(1);
  }, [activeTab, searchQuery, statusFilter]);

  // Open Create Modal
  const openCreateModal = () => {
    setEditingPartyId(null);
    setCode('');
    setName('');
    setCompanyName('');
    setContactPerson('');
    setEmail('');
    setPhone('');
    setCountry('India');
    setState('');
    setGstin('');
    setPan('');
    setCurrency('INR');
    setCreditLimit('');
    setOpeningBalance('');
    setPaymentTerms('Net 30');
    setIsMsme(false);
    setMsmeUdyamNumber('');
    setBillingAddress('');
    setShippingAddress('');
    setLinkedAccountId('');
    setErrorMsg('');
    setIsModalOpen(true);
  };

  // Open Edit Modal
  const openEditModal = (party: Customer | Supplier) => {
    setEditingPartyId(party.id);
    setCode(activeTab === 'CUSTOMERS' ? (party as Customer).customerCode : (party as Supplier).supplierCode);
    setName(getPartyName(party));
    setCompanyName(party.companyName || '');
    setContactPerson(party.contactPerson || '');
    setEmail(party.email || '');
    setPhone(party.phone || '');
    setCountry(party.country || 'India');
    setState(party.state || '');
    setGstin(party.gstin || party.taxId || party.taxNumber || '');
    setPan(party.pan || '');
    setCurrency(party.currency || 'INR');
    setCreditLimit((party as Customer).creditLimit != null ? (party as Customer).creditLimit! : '');
    setOpeningBalance(party.openingBalance != null ? party.openingBalance : '');
    setPaymentTerms(party.paymentTerms || 'Net 30');
    setIsMsme(Boolean((party as Supplier).isMsme));
    setMsmeUdyamNumber((party as Supplier).msmeUdyamNumber || '');
    setBillingAddress(party.billingAddress || party.address || '');
    setShippingAddress((party as Customer).shippingAddress || '');
    setLinkedAccountId(
      activeTab === 'CUSTOMERS'
        ? (party as Customer).receivableAccountId || (party as Customer).arAccountId || ''
        : (party as Supplier).payableAccountId || (party as Supplier).apAccountId || ''
    );
    setErrorMsg('');
    setIsModalOpen(true);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) {
      setErrorMsg(t('validation.required', 'Name is required.'));
      return;
    }

    setSubmitting(true);
    setErrorMsg('');
    try {
      const payload: Record<string, unknown> = {
        name: name.trim(),
        companyName: companyName.trim() || undefined,
        customerCode: activeTab === 'CUSTOMERS' && code.trim() ? code.trim() : undefined,
        supplierCode: activeTab === 'SUPPLIERS' && code.trim() ? code.trim() : undefined,
        contactPerson: contactPerson.trim() || undefined,
        email: email.trim() || undefined,
        phone: phone.trim() || undefined,
        country: country.trim() || 'India',
        state: state.trim() || undefined,
        gstin: gstin.trim() || undefined,
        pan: pan.trim() || undefined,
        currency: currency.trim() || 'INR',
        openingBalance: openingBalance !== '' ? Number(openingBalance) : 0,
        paymentTerms: paymentTerms.trim() || undefined,
        billingAddress: billingAddress.trim() || undefined,
        address: billingAddress.trim() || undefined,
      };

      if (activeTab === 'CUSTOMERS') {
        payload.shippingAddress = shippingAddress.trim() || undefined;
        payload.creditLimit = creditLimit !== '' ? Number(creditLimit) : 0;
        payload.receivableAccountId = linkedAccountId || undefined;

        if (editingPartyId) {
          await onUpdateCustomer(editingPartyId, payload);
        } else {
          await onCreateCustomer(payload);
        }
      } else {
        payload.payableAccountId = linkedAccountId || undefined;
        payload.isMsme = isMsme;
        payload.msmeUdyamNumber = isMsme && msmeUdyamNumber.trim() ? msmeUdyamNumber.trim().toUpperCase() : null;

        if (editingPartyId) {
          await onUpdateSupplier(editingPartyId, payload);
        } else {
          await onCreateSupplier(payload);
        }
      }
      setIsModalOpen(false);
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Operation failed');
    } finally {
      setSubmitting(false);
    }
  };

  const handleToggleActive = async (party: Customer | Supplier) => {
    const actionName = party.isActive ? 'deactivate' : 'activate';
    if (window.confirm(`Are you sure you want to ${actionName} ${getPartyName(party)}?`)) {
      try {
        if (activeTab === 'CUSTOMERS') {
          await onToggleCustomerActive(party.id, !party.isActive);
        } else {
          await onToggleSupplierActive(party.id, !party.isActive);
        }
      } catch (err: unknown) {
        alert(err instanceof Error ? err.message : 'Failed to update status');
      }
    }
  };

  // Load Ledger
  const loadPartyLedger = async (party: Customer | Supplier, type: 'CUSTOMER' | 'SUPPLIER', start?: string, end?: string) => {
    setSelectedParty({
      id: party.id,
      name: getPartyName(party),
      code: type === 'CUSTOMER' ? (party as Customer).customerCode : (party as Supplier).supplierCode,
      type,
      data: party,
    });
    setLedgerLoading(true);
    try {
      let data: PartyLedgerResponse;
      if (type === 'CUSTOMER') {
        data = await onFetchCustomerLedger(party.id, start, end);
      } else {
        data = await onFetchSupplierLedger(party.id, start, end);
      }
      setLedgerData(data);
    } catch (err: unknown) {
      console.error('Failed to load party ledger:', err);
      alert(err instanceof Error ? err.message : 'Failed to load ledger');
    } finally {
      setLedgerLoading(false);
    }
  };

  const handleExportLedgerCsv = () => {
    if (!ledgerData) return;
    const txList = ledgerData.transactions || ledgerData.entries || [];
    const headers = 'Date,Entry Number,Voucher Number,Voucher Type,Reference,Description,Debit,Credit,Running Balance\n';
    const rows = txList
      .map((e) =>
        [
          e.entryDate || e.date || '',
          `"${e.entryNumber || ''}"`,
          `"${e.voucherNumber || ''}"`,
          `"${e.voucherType || ''}"`,
          `"${e.referenceNumber || ''}"`,
          `"${(e.description || '').replace(/"/g, '""')}"`,
          e.debitAmount != null ? e.debitAmount.toFixed(2) : '0.00',
          e.creditAmount != null ? e.creditAmount.toFixed(2) : '0.00',
          e.runningBalance != null ? e.runningBalance.toFixed(2) : '0.00',
        ].join(',')
      )
      .join('\n');

    const csvContent = headers + rows;
    const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.setAttribute('download', `${ledgerData.partyCode}_ledger.csv`);
    document.body.appendChild(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="customer-supplier-view">
      {/* Header */}
      <div className="view-header">
        <div>
          <h2>{t('accounting.parties.title', 'Customers & Suppliers')}</h2>
          <p className="subtitle">
            {t(
              'accounting.parties.subtitle',
              'Manage master directory records for receivables (debtors) and payables (creditors).'
            )}
          </p>
        </div>
        <div style={{ display: 'flex', gap: '0.75rem', alignItems: 'center', flexWrap: 'wrap' }}>
          <ExportButtons
            onExport={(fmt) => {
              const dataset = activeTab === 'CUSTOMERS' ? 'customers' : 'suppliers';
              if (onExport) {
                return onExport(dataset, fmt, {
                  search: searchQuery.trim() || undefined,
                  isActive: statusFilter === 'ALL' ? undefined : statusFilter === 'ACTIVE',
                });
              }
              return onExportCsv(dataset);
            }}
          />
          <button className="btn btn-primary" onClick={openCreateModal}>
            +{' '}
            {activeTab === 'CUSTOMERS'
              ? t('accounting.parties.addCustomer', 'Add Customer')
              : t('accounting.parties.addSupplier', 'Add Supplier')}
          </button>
        </div>
      </div>

      {/* Tabs & Search Filter Bar */}
      <div className="filter-bar" style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '1rem', alignItems: 'center' }}>
        <div className="type-pills">
          <button
            className={`pill-btn ${activeTab === 'CUSTOMERS' ? 'active' : ''}`}
            onClick={() => setActiveTab('CUSTOMERS')}
          >
            👥 {t('accounting.parties.customers', 'Customers (Accounts Receivable)')} ({customers.length})
          </button>
          <button
            className={`pill-btn ${activeTab === 'SUPPLIERS' ? 'active' : ''}`}
            onClick={() => setActiveTab('SUPPLIERS')}
          >
            🏢 {t('accounting.parties.suppliers', 'Suppliers (Accounts Payable)')} ({suppliers.length})
          </button>
        </div>

        <div style={{ display: 'flex', gap: '0.75rem', alignItems: 'center', flexWrap: 'wrap' }}>
          <div className="search-box">
            <input
              type="text"
              className="form-control"
              placeholder={t('accounting.parties.searchPlaceholder', 'Search code, name, phone, GSTIN...')}
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              style={{ minWidth: '240px' }}
            />
          </div>
          <select
            className="form-control"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value as 'ALL' | 'ACTIVE' | 'INACTIVE')}
            style={{ width: '130px' }}
          >
            <option value="ALL">All Status</option>
            <option value="ACTIVE">Active Only</option>
            <option value="INACTIVE">Inactive Only</option>
          </select>
        </div>
      </div>

      {/* Main Table */}
      {loading ? (
        <div className="loading-spinner">{t('loading', 'Loading party records…')}</div>
      ) : (
        <div className="table-responsive">
          <table className="data-table">
            <thead>
              <tr>
                <th>Code</th>
                <th>Name / Entity</th>
                <th>Contact Details</th>
                <th>Country / State</th>
                <th>Tax ID (GSTIN / PAN)</th>
                {activeTab === 'CUSTOMERS' && <th>Credit Limit</th>}
                <th className="text-right">Outstanding Balance</th>
                <th>Status</th>
                <th className="text-right">Actions</th>
              </tr>
            </thead>
            <tbody>
              {paginatedItems.length > 0 ? (
                paginatedItems.map((item) => {
                  const partyCode = activeTab === 'CUSTOMERS' ? (item as Customer).customerCode : (item as Supplier).supplierCode;
                  const partyName = getPartyName(item);
                  const balance = item.outstandingBalance != null ? item.outstandingBalance : 0;
                  const limit = (item as Customer).creditLimit || 0;

                  return (
                    <tr key={item.id} style={{ opacity: item.isActive ? 1 : 0.65 }}>
                      <td className="font-mono font-bold" style={{ color: '#FF6600' }}>
                        {partyCode || '—'}
                      </td>
                      <td>
                        <div className="font-bold">{partyName}</div>
                        {item.companyName && (
                          <div style={{ fontSize: '0.8rem', color: '#475569' }}>
                            {item.companyName}
                          </div>
                        )}
                        {item.paymentTerms && (
                          <div style={{ fontSize: '0.75rem', color: '#888' }}>
                            Terms: {item.paymentTerms}
                          </div>
                        )}
                        {activeTab === 'SUPPLIERS' && (
                          <div style={{ fontSize: '0.75rem', marginTop: '0.15rem' }}>
                            {(item as Supplier).isMsme ? (
                              <span style={{ padding: '0.1rem 0.45rem', borderRadius: '999px', background: '#FFF7ED', color: '#C2410C', fontWeight: 600 }}>
                                {t('accounting.parties.msmeBadge', 'MSME')}
                                {(item as Supplier).msmeUdyamNumber ? ` • ${(item as Supplier).msmeUdyamNumber}` : ''}
                              </span>
                            ) : (
                              <span style={{ color: '#9CA3AF' }}>
                                {t('accounting.parties.nonMsmeBadge', 'Non-MSME')}
                              </span>
                            )}
                          </div>
                        )}
                      </td>
                      <td>
                        <div>{item.contactPerson || '—'}</div>
                        <div style={{ fontSize: '0.8rem', color: '#666' }}>
                          {item.email} {item.phone ? `• ${item.phone}` : ''}
                        </div>
                      </td>
                      <td>
                        <div>{item.country || 'India'}</div>
                        {item.state && <div style={{ fontSize: '0.8rem', color: '#666' }}>{item.state}</div>}
                      </td>
                      <td className="font-mono" style={{ fontSize: '0.85rem' }}>
                        {item.gstin && <div>GSTIN: {item.gstin}</div>}
                        {item.pan && <div>PAN: {item.pan}</div>}
                        {!item.gstin && !item.pan && (item.taxId || item.taxNumber || '—')}
                      </td>
                      {activeTab === 'CUSTOMERS' && (
                        <td className="font-mono">
                          {limit > 0 ? formatCurrency(limit) : 'No Limit'}
                        </td>
                      )}
                      <td className={`text-right font-mono font-bold ${balance > 0 ? 'text-danger' : 'text-success'}`}>
                        {formatCurrency(balance)}
                      </td>
                      <td>
                        <span className={`badge ${item.isActive ? 'badge-posted' : 'badge-reversed'}`}>
                          {item.isActive ? 'Active' : 'Inactive'}
                        </span>
                      </td>
                      <td className="text-right">
                        <div style={{ display: 'flex', gap: '0.4rem', justifyContent: 'flex-end' }}>
                          <button
                            className="btn btn-sm btn-outline"
                            title="View Ledger Statement"
                            onClick={() => loadPartyLedger(item, activeTab === 'CUSTOMERS' ? 'CUSTOMER' : 'SUPPLIER')}
                          >
                            👁️ Ledger
                          </button>
                          <button
                            className="btn btn-sm btn-outline"
                            title="Edit Record"
                            onClick={() => openEditModal(item)}
                          >
                            ✏️
                          </button>
                          <button
                            className={`btn btn-sm ${item.isActive ? 'btn-outline-danger' : 'btn-outline-success'}`}
                            title={item.isActive ? 'Deactivate' : 'Activate'}
                            onClick={() => handleToggleActive(item)}
                          >
                            {item.isActive ? 'Deactivate' : 'Activate'}
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })
              ) : (
                <tr>
                  <td colSpan={activeTab === 'CUSTOMERS' ? 9 : 8} className="text-center py-4 text-muted">
                    {activeTab === 'CUSTOMERS'
                      ? t('accounting.parties.noCustomers', 'No customers found.')
                      : t('accounting.parties.noSuppliers', 'No suppliers found.')}
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      )}

      {/* Pagination Controls */}
      {filteredList.length > pageSize && (
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '1rem', padding: '0.5rem 0' }}>
          <div style={{ fontSize: '0.85rem', color: '#666' }}>
            Showing {(currentPage - 1) * pageSize + 1} to {Math.min(currentPage * pageSize, filteredList.length)} of {filteredList.length} records
          </div>
          <div style={{ display: 'flex', gap: '0.5rem' }}>
            <button
              className="btn btn-sm btn-outline"
              disabled={currentPage <= 1}
              onClick={() => setCurrentPage((p) => Math.max(1, p - 1))}
            >
              Previous
            </button>
            <span style={{ display: 'flex', alignItems: 'center', padding: '0 0.5rem', fontSize: '0.9rem' }}>
              Page {currentPage} of {totalPages}
            </span>
            <button
              className="btn btn-sm btn-outline"
              disabled={currentPage >= totalPages}
              onClick={() => setCurrentPage((p) => Math.min(totalPages, p + 1))}
            >
              Next
            </button>
          </div>
        </div>
      )}

      {/* Create / Edit Modal */}
      {isModalOpen && (
        <div className="modal-backdrop">
          <div className="modal-card" style={{ maxWidth: '640px' }}>
            <div className="modal-header">
              <h3>
                {editingPartyId
                  ? activeTab === 'CUSTOMERS'
                    ? 'Edit Customer'
                    : 'Edit Supplier'
                  : activeTab === 'CUSTOMERS'
                  ? t('accounting.parties.newCustomer', 'Add New Customer')
                  : t('accounting.parties.newSupplier', 'Add New Supplier')}
              </h3>
              <button className="btn-close" onClick={() => setIsModalOpen(false)}>
                ✕
              </button>
            </div>
            <form onSubmit={handleSubmit}>
              <div className="modal-body">
                {errorMsg && <div className="alert alert-danger">{errorMsg}</div>}

                <div className="form-group-row">
                  <div className="form-group" style={{ flex: '2' }}>
                    <label>
                      {activeTab === 'CUSTOMERS'
                        ? t('accounting.parties.customerName', 'Customer / Business Name')
                        : t('accounting.parties.supplierName', 'Supplier / Business Name')}{' '}
                      *
                    </label>
                    <input
                      type="text"
                      className="form-control"
                      value={name}
                      onChange={(e) => setName(e.target.value)}
                      placeholder="e.g. Reliance Retail / Vertex Logistics"
                      required
                    />
                  </div>
                  <div className="form-group" style={{ flex: '1' }}>
                    <label>Code (Optional)</label>
                    <input
                      type="text"
                      className="form-control"
                      value={code}
                      onChange={(e) => setCode(e.target.value)}
                      placeholder={activeTab === 'CUSTOMERS' ? 'CUST-XXXX' : 'SUPP-XXXX'}
                    />
                    <small style={{ color: '#888', fontSize: '0.75rem' }}>Auto-generated if left blank</small>
                  </div>
                </div>

                <div className="form-group-row">
                  <div className="form-group">
                    <label>{t('accounting.parties.companyName', 'Company Name (Optional)')}</label>
                    <input
                      type="text"
                      className="form-control"
                      value={companyName}
                      onChange={(e) => setCompanyName(e.target.value)}
                      placeholder="e.g. Acme Private Limited"
                    />
                  </div>
                  <div className="form-group">
                    <label>{t('accounting.parties.openingBalance', 'Opening Balance')} ({currency})</label>
                    <input
                      type="number"
                      step="0.01"
                      min="0"
                      className="form-control font-mono"
                      value={openingBalance}
                      onChange={(e) => setOpeningBalance(e.target.value)}
                      placeholder="0.00"
                    />
                  </div>
                </div>

                <div className="form-group-row">
                  <div className="form-group">
                    <label>{t('accounting.parties.contactPerson', 'Contact Person')}</label>
                    <input
                      type="text"
                      className="form-control"
                      value={contactPerson}
                      onChange={(e) => setContactPerson(e.target.value)}
                      placeholder="e.g. John Doe"
                    />
                  </div>
                  <div className="form-group">
                    <label>{t('form.contactNumber', 'Phone Number')}</label>
                    <input
                      type="text"
                      className="form-control"
                      value={phone}
                      onChange={(e) => setPhone(e.target.value)}
                      placeholder="+91 9876543210"
                    />
                  </div>
                </div>

                <div className="form-group-row">
                  <div className="form-group">
                    <label>{t('auth.email', 'Email Address')}</label>
                    <input
                      type="email"
                      className="form-control"
                      value={email}
                      onChange={(e) => setEmail(e.target.value)}
                      placeholder="billing@example.com"
                    />
                  </div>
                    <div className="form-group">
                      <label>{t('form.country', 'Country')}</label>
                      <input
                        type="text"
                        className="form-control"
                        value={country}
                        onChange={(e) => setCountry(e.target.value)}
                      />
                    </div>
                  </div>
                  <div className="form-group-row">
                    <div className="form-group">
                      <label>State</label>
                      <input
                        type="text"
                        className="form-control"
                        value={state}
                        onChange={(e) => setState(e.target.value)}
                        placeholder="e.g. Maharashtra"
                      />
                    </div>
                  </div>

                <div className="form-group-row">
                  <div className="form-group">
                    <label>GSTIN (Optional)</label>
                    <input
                      type="text"
                      className="form-control font-mono"
                      value={gstin}
                      onChange={(e) => setGstin(e.target.value.toUpperCase())}
                      placeholder="27AAAAA0000A1Z5"
                      maxLength={15}
                    />
                  </div>
                  <div className="form-group">
                    <label>PAN (Optional)</label>
                    <input
                      type="text"
                      className="form-control font-mono"
                      value={pan}
                      onChange={(e) => setPan(e.target.value.toUpperCase())}
                      placeholder="AAAAA0000A"
                      maxLength={10}
                    />
                  </div>
                </div>

                <div className="form-group-row">
                  {activeTab === 'CUSTOMERS' && (
                    <div className="form-group">
                      <label>Credit Limit ({currency})</label>
                      <input
                        type="number"
                        step="0.01"
                        min="0"
                        className="form-control font-mono"
                        value={creditLimit}
                        onChange={(e) => setCreditLimit(e.target.value)}
                        placeholder="0.00"
                      />
                    </div>
                  )}
                  <div className="form-group">
                    <label>Payment Terms</label>
                    <select
                      className="form-control"
                      value={paymentTerms}
                      onChange={(e) => setPaymentTerms(e.target.value)}
                    >
                      <option value="Immediate">Immediate / Due on Receipt</option>
                      <option value="Net 15">Net 15 Days</option>
                      <option value="Net 30">Net 30 Days</option>
                      <option value="Net 45">Net 45 Days</option>
                      <option value="Net 60">Net 60 Days</option>
                      <option value="Custom">Custom Terms</option>
                    </select>
                  </div>
                </div>

                {activeTab === 'SUPPLIERS' && (
                  <div className="form-row-2" style={{ marginBottom: '0.75rem', padding: '0.65rem', background: '#FFF7ED', borderRadius: '8px', border: '1px solid #FED7AA' }}>
                    <div className="form-group" style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', marginBottom: 0 }}>
                      <input
                        id="supplier-is-msme"
                        type="checkbox"
                        checked={isMsme}
                        onChange={(e) => setIsMsme(e.target.checked)}
                      />
                      <label htmlFor="supplier-is-msme" style={{ marginBottom: 0, cursor: 'pointer' }}>
                        {t('accounting.parties.isMsmeLabel', 'Registered MSME Supplier (Informational)')}
                      </label>
                    </div>
                    <div className="form-group" style={{ marginBottom: 0 }}>
                      <label htmlFor="supplier-udyam">{t('accounting.parties.udyamLabel', 'Udyam Registration Number')}</label>
                      <input
                        id="supplier-udyam"
                        type="text"
                        className="form-control font-mono"
                        disabled={!isMsme}
                        value={msmeUdyamNumber}
                        onChange={(e) => setMsmeUdyamNumber(e.target.value)}
                        placeholder="UDYAM-MH-01-0001234"
                      />
                    </div>
                  </div>
                )}

                <div className="form-group">
                  <label>{t('accounting.parties.linkedAccount', 'Linked Ledger Account')}</label>
                  <select
                    className="form-control"
                    value={linkedAccountId}
                    onChange={(e) => setLinkedAccountId(e.target.value)}
                  >
                    <option value="">{t('none', '— Default System Account (1050 Accounts Receivable / 2010 Accounts Payable) —')}</option>
                    {accounts
                      .filter((a) =>
                        activeTab === 'CUSTOMERS'
                          ? a.accountType === 'ASSET'
                          : a.accountType === 'LIABILITY'
                      )
                      .map((a) => (
                        <option key={a.id} value={a.id}>
                          {a.accountCode} - {a.accountName} ({a.accountType})
                        </option>
                      ))}
                  </select>
                </div>

                <div className="form-group">
                  <label>{t('form.businessAddress', 'Billing Address')}</label>
                  <textarea
                    rows={2}
                    className="form-control"
                    value={billingAddress}
                    onChange={(e) => setBillingAddress(e.target.value)}
                  />
                </div>

                {activeTab === 'CUSTOMERS' && (
                  <div className="form-group">
                    <label>Shipping Address (Optional)</label>
                    <textarea
                      rows={2}
                      className="form-control"
                      value={shippingAddress}
                      onChange={(e) => setShippingAddress(e.target.value)}
                      placeholder="Leave blank if same as billing address"
                    />
                  </div>
                )}
              </div>

              <div className="modal-footer">
                <button
                  type="button"
                  className="btn btn-outline"
                  onClick={() => setIsModalOpen(false)}
                >
                  {t('cancel', 'Cancel')}
                </button>
                <button type="submit" className="btn btn-primary" disabled={submitting}>
                  {submitting ? t('form.saving', 'Saving…') : t('save', 'Save Party')}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Party Details & Ledger Modal */}
      {selectedParty && (
        <div className="modal-backdrop">
          <div className="modal-card" style={{ maxWidth: '850px', width: '90%' }}>
            <div className="modal-header">
              <div>
                <h3 style={{ margin: 0 }}>
                  <span style={{ color: '#FF6600', marginRight: '0.5rem' }}>{selectedParty.code}</span>
                  {selectedParty.name}
                </h3>
                <span style={{ fontSize: '0.85rem', color: '#666' }}>
                  {selectedParty.type === 'CUSTOMER' ? 'Customer Account Statement' : 'Supplier Account Statement'} •{' '}
                  Linked Account: {ledgerData?.linkedAccountCode ? `${ledgerData.linkedAccountCode} ${ledgerData.linkedAccountName}` : 'Standard Control Account'}
                </span>
              </div>
              <button className="btn-close" onClick={() => { setSelectedParty(null); setLedgerData(null); }}>
                ✕
              </button>
            </div>

            <div className="modal-body" style={{ maxHeight: '70vh', overflowY: 'auto' }}>
              {/* Financial KPI Summary Cards */}
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))', gap: '1rem', marginBottom: '1.25rem' }}>
                <div style={{ padding: '0.75rem', background: '#FFF7ED', border: '1px solid #FFEDD5', borderRadius: '6px' }}>
                  <div style={{ fontSize: '0.75rem', color: '#C2410C', fontWeight: 600 }}>OUTSTANDING BALANCE</div>
                  <div style={{ fontSize: '1.35rem', fontWeight: 700, color: '#EA580C', fontFamily: 'monospace' }}>
                    {formatCurrency(ledgerData?.closingBalance || selectedParty.data.outstandingBalance)}
                  </div>
                  <div style={{ fontSize: '0.7rem', color: '#9A3412' }}>Calculated from posted double-entry records</div>
                </div>

                {selectedParty.type === 'CUSTOMER' && (
                  <div style={{ padding: '0.75rem', background: '#F8FAFC', border: '1px solid #E2E8F0', borderRadius: '6px' }}>
                    <div style={{ fontSize: '0.75rem', color: '#64748B', fontWeight: 600 }}>CREDIT LIMIT</div>
                    <div style={{ fontSize: '1.35rem', fontWeight: 700, color: '#334155', fontFamily: 'monospace' }}>
                      {ledgerData?.creditLimit ? formatCurrency(ledgerData.creditLimit) : 'No Limit'}
                    </div>
                    <div style={{ fontSize: '0.7rem', color: '#64748B' }}>Terms: {selectedParty.data.paymentTerms || 'Net 30'}</div>
                  </div>
                )}

                <div style={{ padding: '0.75rem', background: '#F8FAFC', border: '1px solid #E2E8F0', borderRadius: '6px' }}>
                  <div style={{ fontSize: '0.75rem', color: '#64748B', fontWeight: 600 }}>TOTAL DEBITS</div>
                  <div style={{ fontSize: '1.35rem', fontWeight: 700, color: '#0F172A', fontFamily: 'monospace' }}>
                    {formatCurrency(ledgerData?.totalDebit)}
                  </div>
                  <div style={{ fontSize: '0.7rem', color: '#64748B' }}>Opening: {formatCurrency(ledgerData?.openingBalance)}</div>
                </div>

                <div style={{ padding: '0.75rem', background: '#F8FAFC', border: '1px solid #E2E8F0', borderRadius: '6px' }}>
                  <div style={{ fontSize: '0.75rem', color: '#64748B', fontWeight: 600 }}>TOTAL CREDITS</div>
                  <div style={{ fontSize: '1.35rem', fontWeight: 700, color: '#0F172A', fontFamily: 'monospace' }}>
                    {formatCurrency(ledgerData?.totalCredit)}
                  </div>
                  <div style={{ fontSize: '0.7rem', color: '#64748B' }}>Settlements / Payments</div>
                </div>
              </div>

              {/* Date Filter & Export Bar */}
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem', flexWrap: 'wrap', gap: '0.5rem' }}>
                <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center' }}>
                  <label style={{ fontSize: '0.85rem' }}>From:</label>
                  <input
                    type="date"
                    className="form-control"
                    style={{ width: '140px', padding: '0.25rem 0.5rem' }}
                    value={ledgerStartDate}
                    onChange={(e) => setLedgerStartDate(e.target.value)}
                  />
                  <label style={{ fontSize: '0.85rem' }}>To:</label>
                  <input
                    type="date"
                    className="form-control"
                    style={{ width: '140px', padding: '0.25rem 0.5rem' }}
                    value={ledgerEndDate}
                    onChange={(e) => setLedgerEndDate(e.target.value)}
                  />
                  <button
                    className="btn btn-sm btn-primary"
                    onClick={() => loadPartyLedger(selectedParty.data, selectedParty.type, ledgerStartDate, ledgerEndDate)}
                  >
                    Apply Filter
                  </button>
                </div>
                <button
                  className="btn btn-sm btn-outline"
                  onClick={handleExportLedgerCsv}
                  disabled={!ledgerData || ((ledgerData.transactions || ledgerData.entries || []).length === 0)}
                >
                  📥 Export Statement CSV
                </button>
              </div>

              {/* Statement Entries Table */}
              {ledgerLoading ? (
                <div className="loading-spinner">Loading account transactions…</div>
              ) : (
                <div className="table-responsive">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Date</th>
                        <th>Entry #</th>
                        <th>Voucher # / Type</th>
                        <th>Reference</th>
                        <th>Description</th>
                        <th className="text-right">Debit</th>
                        <th className="text-right">Credit</th>
                        <th className="text-right">Running Balance</th>
                      </tr>
                    </thead>
                    <tbody>
                      {(() => {
                        const txItems = ledgerData ? (ledgerData.transactions || ledgerData.entries || []) : [];
                        return txItems.length > 0 ? (
                          txItems.map((entry, idx) => (
                            <tr key={idx}>
                              <td>{entry.entryDate || entry.date}</td>
                              <td className="font-mono">{entry.entryNumber}</td>
                              <td>
                                {entry.voucherNumber ? (
                                  <span>
                                    <span className="font-mono">{entry.voucherNumber}</span>
                                    {entry.voucherType && (
                                      <span style={{ fontSize: '0.75rem', color: '#666', marginLeft: '0.3rem' }}>
                                        ({entry.voucherType})
                                      </span>
                                    )}
                                  </span>
                                ) : (
                                  '—'
                                )}
                              </td>
                              <td>{entry.referenceNumber || '—'}</td>
                              <td>{entry.description || '—'}</td>
                              <td className="text-right font-mono">{formatCurrency(entry.debitAmount)}</td>
                              <td className="text-right font-mono">{formatCurrency(entry.creditAmount)}</td>
                              <td className="text-right font-mono font-bold">{formatCurrency(entry.runningBalance)}</td>
                            </tr>
                          ))
                        ) : (
                          <tr>
                            <td colSpan={8} className="text-center py-4 text-muted">
                              No posted transactions found for this party.
                            </td>
                          </tr>
                        );
                      })()}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            <div className="modal-footer">
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => { setSelectedParty(null); setLedgerData(null); }}
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
