import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useApi } from '../../hooks/useApi';
import { CostCentre, CostCentreTreeNode } from '../../types/accounting';

interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

const renderTreeNodes = (
  nodes: CostCentreTreeNode[],
  depth: number,
  activeLabel: string,
  inactiveLabel: string
): React.ReactNode =>
  nodes.map((node) => (
    <React.Fragment key={node.id}>
      <tr>
        <td style={{ paddingLeft: `${16 + depth * 24}px` }}>
          {depth > 0 && <span className="text-muted mr-2">└─</span>}
          <strong>{node.code}</strong>
        </td>
        <td>{node.name}</td>
        <td className="text-muted">{node.description || '—'}</td>
        <td>
          <span className={`badge ${node.active ? 'badge-posted' : 'badge-reversed'}`}>
            {node.active ? activeLabel : inactiveLabel}
          </span>
        </td>
      </tr>
      {node.children && node.children.length > 0 && renderTreeNodes(node.children, depth + 1, activeLabel, inactiveLabel)}
    </React.Fragment>
  ));

interface CostCentresViewProps {
  canManage?: boolean;
}

export const CostCentresView: React.FC<CostCentresViewProps> = ({ canManage = false }) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const { request } = useApi();

  const [viewMode, setViewMode] = useState<'list' | 'tree'>('list');
  const [items, setItems] = useState<CostCentre[]>([]);
  const [allOptions, setAllOptions] = useState<CostCentre[]>([]);
  const [treeNodes, setTreeNodes] = useState<CostCentreTreeNode[]>([]);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<'all' | 'active' | 'inactive'>('all');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  // Modal state
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [editingItem, setEditingItem] = useState<CostCentre | null>(null);
  const [code, setCode] = useState('');
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [parentId, setParentId] = useState('');
  const [saving, setSaving] = useState(false);

  // Confirm toggle state
  const [toggleTarget, setToggleTarget] = useState<CostCentre | null>(null);

  const loadData = useCallback(async () => {
    if (!activeOrgId) return;
    setLoading(true);
    setErrorMsg('');
    try {
      const params = new URLSearchParams({
        organizationId: activeOrgId,
        page: String(page),
        size: '20',
      });
      if (search.trim()) params.set('search', search.trim());
      if (statusFilter === 'active') params.set('active', 'true');
      if (statusFilter === 'inactive') params.set('active', 'false');

      const [listRes, treeRes, optionsRes] = await Promise.all([
        request('GET', `/api/accounting/cost-centres?${params.toString()}`) as Promise<PageResponse<CostCentre>>,
        request('GET', `/api/accounting/cost-centres/tree?organizationId=${activeOrgId}&activeOnly=${statusFilter === 'active'}`) as Promise<CostCentreTreeNode[]>,
        request('GET', `/api/accounting/cost-centres?organizationId=${activeOrgId}&active=true&page=0&size=100`) as Promise<PageResponse<CostCentre>>,
      ]);

      setItems(listRes?.content || []);
      setTotalPages(listRes?.totalPages || 0);
      setTreeNodes(Array.isArray(treeRes) ? treeRes : []);
      setAllOptions(optionsRes?.content || []);
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to load cost centres');
    } finally {
      setLoading(false);
    }
  }, [activeOrgId, page, search, statusFilter, request]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const openCreateModal = () => {
    setEditingItem(null);
    setCode('');
    setName('');
    setDescription('');
    setParentId('');
    setErrorMsg('');
    setIsModalOpen(true);
  };

  const openEditModal = (cc: CostCentre) => {
    setEditingItem(cc);
    setCode(cc.code);
    setName(cc.name);
    setDescription(cc.description || '');
    setParentId(cc.parentId || '');
    setErrorMsg('');
    setIsModalOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeOrgId) return;
    if (!code.trim() || !name.trim()) {
      setErrorMsg(t('costCentre.validationRequired', 'Code and name are required.'));
      return;
    }
    setSaving(true);
    setErrorMsg('');
    setSuccessMsg('');
    try {
      const payload = {
        code: code.trim(),
        name: name.trim(),
        description: description.trim() || null,
        parentId: parentId || null,
      };
      if (editingItem) {
        await request('PUT', `/api/accounting/cost-centres/${editingItem.id}?organizationId=${activeOrgId}`, payload);
        setSuccessMsg(t('costCentre.updated', 'Cost centre updated successfully.'));
      } else {
        await request('POST', `/api/accounting/cost-centres?organizationId=${activeOrgId}`, payload);
        setSuccessMsg(t('costCentre.created', 'Cost centre created successfully.'));
      }
      setIsModalOpen(false);
      await loadData();
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to save cost centre');
    } finally {
      setSaving(false);
    }
  };

  const handleConfirmToggle = async () => {
    if (!activeOrgId || !toggleTarget) return;
    setSaving(true);
    setErrorMsg('');
    setSuccessMsg('');
    try {
      const action = toggleTarget.active ? 'deactivate' : 'activate';
      await request('POST', `/api/accounting/cost-centres/${toggleTarget.id}/${action}?organizationId=${activeOrgId}`);
      setSuccessMsg(
        toggleTarget.active
          ? t('costCentre.deactivated', 'Cost centre deactivated.')
          : t('costCentre.activated', 'Cost centre activated.')
      );
      setToggleTarget(null);
      await loadData();
    } catch (err: unknown) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to update cost centre status');
      setToggleTarget(null);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="cost-centres-view">
      <div className="view-header">
        <div>
          <h2>{t('costCentre.title', 'Cost Centres')}</h2>
          <p className="subtitle">
            {t('costCentre.subtitle', 'Manage organizational cost centres and analytical hierarchies.')}
          </p>
        </div>
        <div className="header-actions" style={{ display: 'flex', gap: '8px', flexWrap: 'wrap' }}>
          <button
            type="button"
            className={`btn btn-sm ${viewMode === 'list' ? 'btn-primary' : 'btn-outline'}`}
            style={viewMode === 'list' ? { backgroundColor: '#FF6600', borderColor: '#FF6600' } : undefined}
            onClick={() => setViewMode('list')}
          >
            {t('costCentre.listView', 'List View')}
          </button>
          <button
            type="button"
            className={`btn btn-sm ${viewMode === 'tree' ? 'btn-primary' : 'btn-outline'}`}
            style={viewMode === 'tree' ? { backgroundColor: '#FF6600', borderColor: '#FF6600' } : undefined}
            onClick={() => setViewMode('tree')}
          >
            {t('costCentre.treeView', 'Hierarchy View')}
          </button>
          {canManage && (
            <button
              type="button"
              className="btn btn-primary"
              style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
              onClick={openCreateModal}
            >
              + {t('costCentre.new', 'New Cost Centre')}
            </button>
          )}
        </div>
      </div>

      {errorMsg && <div className="alert alert-danger mb-3" role="alert">{errorMsg}</div>}
      {successMsg && <div className="alert alert-success mb-3" role="status">{successMsg}</div>}

      <div className="section-card mb-3" style={{ display: 'flex', gap: '12px', flexWrap: 'wrap', alignItems: 'center' }}>
        <input
          type="text"
          className="form-control"
          style={{ maxWidth: '300px' }}
          placeholder={t('costCentre.searchPlaceholder', 'Search by code or name…')}
          value={search}
          onChange={(e) => {
            setSearch(e.target.value);
            setPage(0);
          }}
        />
        <select
          className="form-control"
          style={{ maxWidth: '180px' }}
          aria-label={t('status', 'Status')}
          value={statusFilter}
          onChange={(e) => {
            setStatusFilter(e.target.value as 'all' | 'active' | 'inactive');
            setPage(0);
          }}
        >
          <option value="all">{t('all', 'All')}</option>
          <option value="active">{t('active', 'Active')}</option>
          <option value="inactive">{t('inactive', 'Inactive')}</option>
        </select>
      </div>

      <div className="section-card">
        {loading ? (
          <div className="loading-spinner">{t('loading', 'Loading cost centres…')}</div>
        ) : viewMode === 'list' ? (
          items.length === 0 ? (
            <div className="empty-state">
              <p>{t('costCentre.empty', 'No cost centres found.')}</p>
            </div>
          ) : (
            <>
              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>{t('costCentre.code', 'Code')}</th>
                      <th>{t('costCentre.name', 'Name')}</th>
                      <th>{t('costCentre.parent', 'Parent')}</th>
                      <th>{t('costCentre.description', 'Description')}</th>
                      <th>{t('status', 'Status')}</th>
                      {canManage && <th className="text-right">{t('actions', 'Actions')}</th>}
                    </tr>
                  </thead>
                  <tbody>
                    {items.map((cc) => (
                      <tr key={cc.id}>
                        <td className="font-bold">{cc.code}</td>
                        <td>{cc.name}</td>
                        <td>{cc.parentCode ? `${cc.parentCode} - ${cc.parentName}` : '—'}</td>
                        <td className="text-muted">{cc.description || '—'}</td>
                        <td>
                          <span className={`badge ${cc.active ? 'badge-posted' : 'badge-reversed'}`}>
                            {cc.active ? t('active', 'Active') : t('inactive', 'Inactive')}
                          </span>
                        </td>
                        {canManage && (
                          <td className="text-right table-actions">
                            <button
                              type="button"
                              className="btn btn-xs btn-outline mr-2"
                              onClick={() => openEditModal(cc)}
                            >
                              {t('edit', 'Edit')}
                            </button>
                            <button
                              type="button"
                              className={`btn btn-xs btn-outline ${cc.active ? 'text-danger' : ''}`}
                              onClick={() => setToggleTarget(cc)}
                            >
                              {cc.active ? t('deactivate', 'Deactivate') : t('activate', 'Activate')}
                            </button>
                          </td>
                        )}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              {totalPages > 1 && (
                <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '8px', marginTop: '12px' }}>
                  <button
                    type="button"
                    className="btn btn-xs btn-outline"
                    disabled={page === 0}
                    onClick={() => setPage((p) => Math.max(p - 1, 0))}
                  >
                    {t('previous', 'Previous')}
                  </button>
                  <span className="text-sm text-muted">
                    {page + 1} / {totalPages}
                  </span>
                  <button
                    type="button"
                    className="btn btn-xs btn-outline"
                    disabled={page + 1 >= totalPages}
                    onClick={() => setPage((p) => p + 1)}
                  >
                    {t('next', 'Next')}
                  </button>
                </div>
              )}
            </>
          )
        ) : treeNodes.length === 0 ? (
          <div className="empty-state">
            <p>{t('costCentre.empty', 'No cost centres found.')}</p>
          </div>
        ) : (
          <div className="table-responsive">
            <table className="data-table">
              <thead>
                <tr>
                  <th>{t('costCentre.code', 'Code')}</th>
                  <th>{t('costCentre.name', 'Name')}</th>
                  <th>{t('costCentre.description', 'Description')}</th>
                  <th>{t('status', 'Status')}</th>
                </tr>
              </thead>
              <tbody>{renderTreeNodes(treeNodes, 0, t('active', 'Active'), t('inactive', 'Inactive'))}</tbody>
            </table>
          </div>
        )}
      </div>

      {/* Create/Edit Modal */}
      {isModalOpen && (
        <div className="modal-backdrop" onClick={() => !saving && setIsModalOpen(false)}>
          <div className="modal-content" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <h3>
                {editingItem
                  ? t('costCentre.editTitle', 'Edit Cost Centre')
                  : t('costCentre.createTitle', 'Create Cost Centre')}
              </h3>
              <button className="btn-close" onClick={() => !saving && setIsModalOpen(false)}>
                ✕
              </button>
            </div>
            <form onSubmit={handleSave}>
              <div className="modal-body">
                {errorMsg && <div className="alert alert-danger mb-3" role="alert">{errorMsg}</div>}
                <div className="form-group">
                  <label htmlFor="cc-code">{t('costCentre.code', 'Code')} *</label>
                  <input
                    id="cc-code"
                    type="text"
                    className="form-control"
                    maxLength={50}
                    value={code}
                    onChange={(e) => setCode(e.target.value)}
                    placeholder="e.g. ENG-01"
                    required
                  />
                </div>
                <div className="form-group">
                  <label htmlFor="cc-name">{t('costCentre.name', 'Name')} *</label>
                  <input
                    id="cc-name"
                    type="text"
                    className="form-control"
                    maxLength={150}
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    placeholder="e.g. Engineering Operations"
                    required
                  />
                </div>
                <div className="form-group">
                  <label htmlFor="cc-parent">{t('costCentre.parent', 'Parent Cost Centre')}</label>
                  <select
                    id="cc-parent"
                    className="form-control"
                    value={parentId}
                    onChange={(e) => setParentId(e.target.value)}
                  >
                    <option value="">{t('costCentre.rootLevel', '— Root Level —')}</option>
                    {allOptions
                      .filter((opt) => opt.id !== editingItem?.id)
                      .map((opt) => (
                        <option key={opt.id} value={opt.id}>
                          {opt.code} - {opt.name}
                        </option>
                      ))}
                  </select>
                </div>
                <div className="form-group">
                  <label htmlFor="cc-desc">{t('costCentre.description', 'Description')}</label>
                  <textarea
                    id="cc-desc"
                    className="form-control"
                    rows={2}
                    maxLength={500}
                    value={description}
                    onChange={(e) => setDescription(e.target.value)}
                  />
                </div>
              </div>
              <div className="modal-footer">
                <button
                  type="button"
                  className="btn btn-outline"
                  disabled={saving}
                  onClick={() => setIsModalOpen(false)}
                >
                  {t('cancel', 'Cancel')}
                </button>
                <button
                  type="submit"
                  className="btn btn-primary"
                  style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
                  disabled={saving}
                >
                  {saving ? t('form.saving', 'Saving…') : t('save', 'Save')}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Activate / Deactivate Confirmation Modal */}
      {toggleTarget && (
        <div className="modal-backdrop" onClick={() => !saving && setToggleTarget(null)}>
          <div className="modal-content" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <h3>
                {toggleTarget.active
                  ? t('costCentre.confirmDeactivateTitle', 'Deactivate Cost Centre')
                  : t('costCentre.confirmActivateTitle', 'Activate Cost Centre')}
              </h3>
              <button className="btn-close" onClick={() => !saving && setToggleTarget(null)}>
                ✕
              </button>
            </div>
            <div className="modal-body">
              <p>
                {toggleTarget.active
                  ? t(
                      'costCentre.confirmDeactivateDesc',
                      'Deactivate "{{code}} - {{name}}"? Historical references will be preserved, and it will not be selectable for future postings.',
                      { code: toggleTarget.code, name: toggleTarget.name }
                    )
                  : t(
                      'costCentre.confirmActivateDesc',
                      'Reactivate "{{code}} - {{name}}"?',
                      { code: toggleTarget.code, name: toggleTarget.name }
                    )}
              </p>
            </div>
            <div className="modal-footer">
              <button
                type="button"
                className="btn btn-outline"
                disabled={saving}
                onClick={() => setToggleTarget(null)}
              >
                {t('cancel', 'Cancel')}
              </button>
              <button
                type="button"
                className="btn btn-primary"
                style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
                disabled={saving}
                onClick={handleConfirmToggle}
              >
                {toggleTarget.active ? t('deactivate', 'Deactivate') : t('activate', 'Activate')}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
