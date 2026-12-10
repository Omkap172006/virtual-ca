import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useApi } from '../../hooks/useApi';
import { ChartOfAccount, Supplier } from '../../types/accounting';
import { FixedAssetReportsView } from './FixedAssetReportsView';
import {
  CapitalizationSource,
  DepreciationMethod,
  DepreciationPostRequest,
  DepreciationPostingPreviewResponse,
  DepreciationPostingResponse,
  DepreciationScheduleGenerateRequest,
  DepreciationScheduleLineResponse,
  DepreciationScheduleSummaryResponse,
  DisposalType,
  FixedAssetCapitalizationOptionsResponse,
  FixedAssetCapitalizationResponse,
  FixedAssetCapitalizeRequest,
  FixedAssetCategoryRequest,
  FixedAssetCategoryResponse,
  FixedAssetDisposalPreviewResponse,
  FixedAssetDisposalRequest,
  FixedAssetDisposalResponse,
  FixedAssetRequest,
  FixedAssetResponse,
  FixedAssetStatus,
  PaginatedDisposalResponse,
  PaginatedFixedAssetResponse,
} from '../../types/fixedAssets';

interface FixedAssetsViewProps {
  organizationId: string;
  currencySymbol: string;
  canManage: boolean;
  accounts: ChartOfAccount[];
  suppliers: Supplier[];
}

const ASSET_STATUSES: FixedAssetStatus[] = [
  'DRAFT',
  'ACTIVE',
  'FULLY_DEPRECIATED',
  'DISPOSED',
  'WRITTEN_OFF',
];

const formatCurrency = (val: number | undefined | null, symbol = '₹') => {
  const num = typeof val === 'number' && !Number.isNaN(val) ? val : 0;
  return `${symbol}${num.toLocaleString('en-IN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })}`;
};

const getStatusBadgeStyle = (status: FixedAssetStatus): React.CSSProperties => {
  switch (status) {
    case 'ACTIVE':
      return { backgroundColor: '#dcfce7', color: '#166534' };
    case 'DRAFT':
      return { backgroundColor: '#fff7ed', color: '#c2410c', border: '1px solid #fdba74' };
    case 'FULLY_DEPRECIATED':
      return { backgroundColor: '#f3f4f6', color: '#374151' };
    case 'DISPOSED':
    case 'WRITTEN_OFF':
      return { backgroundColor: '#fee2e2', color: '#991b1b' };
    default:
      return { backgroundColor: '#f3f4f6', color: '#374151' };
  }
};

export const FixedAssetsView: React.FC<FixedAssetsViewProps> = ({
  organizationId,
  currencySymbol,
  canManage,
  accounts,
  suppliers,
}) => {
  const { t } = useTranslation();
  const { request } = useApi();

  const [subTab, setSubTab] = useState<'register' | 'categories' | 'disposals' | 'reports'>('register');
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  // Categories state
  const [categories, setCategories] = useState<FixedAssetCategoryResponse[]>([]);
  const [activeCategoriesOnly, setActiveCategoriesOnly] = useState(false);
  const [catPage, setCatPage] = useState(0);
  const catPageSize = 10;

  // Assets state
  const [assetsPage, setAssetsPage] = useState<PaginatedFixedAssetResponse>({
    content: [],
    page: 0,
    size: 10,
    totalElements: 0,
    totalPages: 0,
    last: true,
  });
  const [searchInput, setSearchInput] = useState('');
  const [filterCategoryId, setFilterCategoryId] = useState('');
  const [filterStatus, setFilterStatus] = useState<string>('');
  const [page, setPage] = useState(0);

  // Asset Detail modal
  const [detailAsset, setDetailAsset] = useState<FixedAssetResponse | null>(null);

  // Asset Create/Edit modal
  const [assetModalOpen, setAssetModalOpen] = useState(false);
  const [editingAsset, setEditingAsset] = useState<FixedAssetResponse | null>(null);
  const [assetCategoryId, setAssetCategoryId] = useState('');
  const [assetCode, setAssetCode] = useState('');
  const [assetName, setAssetName] = useState('');
  const [assetDescription, setAssetDescription] = useState('');
  const [assetSerialNumber, setAssetSerialNumber] = useState('');
  const [assetSupplierId, setAssetSupplierId] = useState('');
  const [acquisitionDate, setAcquisitionDate] = useState('');
  const [capitalizationDate, setCapitalizationDate] = useState('');
  const [assetCost, setAssetCost] = useState('');
  const [residualValue, setResidualValue] = useState('');
  const [usefulLifeMonths, setUsefulLifeMonths] = useState('');
  const [depreciationMethod, setDepreciationMethod] = useState<DepreciationMethod>('SLM');
  const [wdvAnnualRate, setWdvAnnualRate] = useState('');

  // Category Create/Edit modal
  const [catModalOpen, setCatModalOpen] = useState(false);
  const [editingCat, setEditingCat] = useState<FixedAssetCategoryResponse | null>(null);
  const [catCode, setCatCode] = useState('');
  const [catName, setCatName] = useState('');
  const [catDescription, setCatDescription] = useState('');
  const [catDefaultMethod, setCatDefaultMethod] = useState<DepreciationMethod>('SLM');
  const [catDefaultLife, setCatDefaultLife] = useState('36');
  const [catDefaultResidualPct, setCatDefaultResidualPct] = useState('5');
  const [catAssetAccountId, setCatAssetAccountId] = useState('');
  const [catAccumDeprAccountId, setCatAccumDeprAccountId] = useState('');
  const [catDeprExpenseAccountId, setCatDeprExpenseAccountId] = useState('');
  const [catDisposalAccountId, setCatDisposalAccountId] = useState('');
  const [catIsActive, setCatIsActive] = useState(true);

  // Capitalization modal state
  const [capAsset, setCapAsset] = useState<FixedAssetResponse | null>(null);
  const [capOptions, setCapOptions] = useState<FixedAssetCapitalizationOptionsResponse | null>(null);
  const [capSourceType, setCapSourceType] = useState<CapitalizationSource>('DIRECT_ACQUISITION');
  const [capFundingAccountId, setCapFundingAccountId] = useState('');
  const [capSelectedTx, setCapSelectedTx] = useState(''); // "VOUCHER:<id>" or "JE:<id>"
  const [capDate, setCapDate] = useState('');
  const [capAmount, setCapAmount] = useState('');
  const [capRefNumber, setCapRefNumber] = useState('');
  const [capDescription, setCapDescription] = useState('');
  const [capConfirmed, setCapConfirmed] = useState(false);
  const [capIdemKey, setCapIdemKey] = useState('');

  // Depreciation Schedule modal state
  const [schedAsset, setSchedAsset] = useState<FixedAssetResponse | null>(null);
  const [schedSummary, setSchedSummary] = useState<DepreciationScheduleSummaryResponse | null>(null);
  const [schedLines, setSchedLines] = useState<DepreciationScheduleLineResponse[]>([]);
  const [schedEndDate, setSchedEndDate] = useState('');
  const [schedIsPreview, setSchedIsPreview] = useState(false);

  // Depreciation Posting & Reversal state
  const [selectedScheduleIds, setSelectedScheduleIds] = useState<string[]>([]);
  const [postDate, setPostDate] = useState('');
  const [postPreview, setPostPreview] = useState<DepreciationPostingPreviewResponse | null>(null);
  const [postConfirmed, setPostConfirmed] = useState(false);
  const [postIdemKey, setPostIdemKey] = useState('');
  const [postingsHistory, setPostingsHistory] = useState<DepreciationPostingResponse[]>([]);
  const [reversingLineId, setReversingLineId] = useState<string | null>(null);
  const [reverseReason, setReverseReason] = useState('');

  // Disposal & Write-off state
  const [disposalsPage, setDisposalsPage] = useState<PaginatedDisposalResponse>({
    content: [],
    page: 0,
    size: 10,
    totalElements: 0,
    totalPages: 0,
    last: true,
  });
  const [disposalFilterType, setDisposalFilterType] = useState<string>('');
  const [disposalPageNum, setDisposalPageNum] = useState(0);
  const [disposingAsset, setDisposingAsset] = useState<FixedAssetResponse | null>(null);
  const [disposalType, setDisposalType] = useState<DisposalType>('SALE');
  const [disposalDate, setDisposalDate] = useState('');
  const [disposalProceeds, setDisposalProceeds] = useState('0');
  const [disposalProceedsAccountId, setDisposalProceedsAccountId] = useState('');
  const [disposalGainLossAccountId, setDisposalGainLossAccountId] = useState('');
  const [disposalReason, setDisposalReason] = useState('');
  const [disposalNotes, setDisposalNotes] = useState('');
  const [disposalPreview, setDisposalPreview] = useState<FixedAssetDisposalPreviewResponse | null>(null);
  const [disposalConfirmed, setDisposalConfirmed] = useState(false);
  const [disposalIdemKey, setDisposalIdemKey] = useState('');
  const [reversingDisposalId, setReversingDisposalId] = useState<string | null>(null);
  const [reverseDisposalReason, setReverseDisposalReason] = useState('');

  const assetAccounts = useMemo(
    () => accounts.filter((a) => a.isActive && a.accountType === 'ASSET'),
    [accounts]
  );
  const expenseAccounts = useMemo(
    () => accounts.filter((a) => a.isActive && a.accountType === 'EXPENSE'),
    [accounts]
  );
  const disposalAccounts = useMemo(
    () =>
      accounts.filter(
        (a) => a.isActive && (a.accountType === 'EXPENSE' || a.accountType === 'REVENUE')
      ),
    [accounts]
  );

  const formatApiError = useCallback(
    (err: unknown, fallbackKey: string) => {
      const msg = err instanceof Error ? err.message : '';
      if (msg.toLowerCase().includes('forbidden') || msg.includes('403') || msg.toLowerCase().includes('access denied')) {
        return t('accounting.fixedAssets.messages.forbiddenError');
      }
      return msg || t(fallbackKey);
    },
    [t]
  );

  const loadCategories = useCallback(async () => {
    if (!organizationId) return;
    try {
      const res = await request(
        'GET',
        `/api/accounting/fixed-assets/categories?organizationId=${organizationId}&activeOnly=${activeCategoriesOnly}`
      );
      setCategories(Array.isArray(res) ? res : []);
    } catch (err: unknown) {
      setError(formatApiError(err, 'accounting.fixedAssets.messages.loadError'));
    }
  }, [organizationId, activeCategoriesOnly, request, formatApiError]);

  const loadAssets = useCallback(async () => {
    if (!organizationId) return;
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({
        organizationId,
        page: String(page),
        size: '10',
      });
      if (filterCategoryId) params.set('categoryId', filterCategoryId);
      if (filterStatus) params.set('status', filterStatus);
      if (searchInput.trim()) params.set('search', searchInput.trim());

      const res = await request('GET', `/api/accounting/fixed-assets/assets?${params.toString()}`);
      if (res && Array.isArray(res.content)) {
        setAssetsPage(res);
      } else {
        setAssetsPage({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0, last: true });
      }
    } catch (err: unknown) {
      setError(formatApiError(err, 'accounting.fixedAssets.messages.loadError'));
    } finally {
      setLoading(false);
    }
  }, [organizationId, page, filterCategoryId, filterStatus, searchInput, request, formatApiError]);

  useEffect(() => {
    loadCategories();
  }, [loadCategories]);

  useEffect(() => {
    loadAssets();
  }, [loadAssets]);

  const loadDisposals = useCallback(async () => {
    if (!organizationId) return;
    try {
      const params = new URLSearchParams({
        organizationId,
        page: String(disposalPageNum),
        size: '10',
      });
      if (disposalFilterType) params.set('disposalType', disposalFilterType);
      const res = await request('GET', `/api/accounting/fixed-assets/disposals?${params.toString()}`);
      if (res && Array.isArray(res.content)) {
        setDisposalsPage(res);
      } else {
        setDisposalsPage({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0, last: true });
      }
    } catch (err: unknown) {
      setError(formatApiError(err, 'accounting.fixedAssets.messages.loadError'));
    }
  }, [organizationId, disposalPageNum, disposalFilterType, request, formatApiError]);

  useEffect(() => {
    if (subTab === 'disposals') {
      loadDisposals();
    }
  }, [subTab, loadDisposals]);

  const handleOpenAssetDetail = async (id: string) => {
    setError(null);
    try {
      const detail = await request(
        'GET',
        `/api/accounting/fixed-assets/assets/${id}?organizationId=${organizationId}`
      );
      setDetailAsset(detail);
    } catch (err: unknown) {
      setError(formatApiError(err, 'accounting.fixedAssets.messages.loadError'));
    }
  };

  const applyCategoryDefaultsToForm = (catId: string) => {
    const cat = categories.find((c) => c.id === catId);
    if (!cat) return;
    setDepreciationMethod(cat.defaultMethod);
    setUsefulLifeMonths(String(cat.defaultUsefulLifeMonths));
  };

  const openCreateAssetModal = () => {
    const firstActiveCat = categories.find((c) => c.active !== false && c.isActive !== false);
    setEditingAsset(null);
    setAssetCategoryId(firstActiveCat?.id || '');
    setAssetCode('');
    setAssetName('');
    setAssetDescription('');
    setAssetSerialNumber('');
    setAssetSupplierId('');
    setAcquisitionDate('');
    setCapitalizationDate('');
    setAssetCost('');
    setResidualValue('');
    setUsefulLifeMonths(firstActiveCat ? String(firstActiveCat.defaultUsefulLifeMonths) : '36');
    setDepreciationMethod(firstActiveCat ? firstActiveCat.defaultMethod : 'SLM');
    setWdvAnnualRate('');
    setError(null);
    setSuccessMsg(null);
    setAssetModalOpen(true);
  };

  const openEditAssetModal = (asset: FixedAssetResponse) => {
    if (asset.status !== 'DRAFT') return;
    setEditingAsset(asset);
    setAssetCategoryId(asset.categoryId);
    setAssetCode(asset.assetCode);
    setAssetName(asset.name);
    setAssetDescription(asset.description || '');
    setAssetSerialNumber(asset.serialNumber || '');
    setAssetSupplierId(asset.supplierId || '');
    setAcquisitionDate(asset.acquisitionDate || '');
    setCapitalizationDate(asset.capitalizationDate || '');
    setAssetCost(String(asset.cost));
    setResidualValue(String(asset.residualValue));
    setUsefulLifeMonths(String(asset.usefulLifeMonths));
    setDepreciationMethod(asset.depreciationMethod);
    setWdvAnnualRate(asset.wdvAnnualRate != null ? String(asset.wdvAnnualRate) : '');
    setError(null);
    setSuccessMsg(null);
    setAssetModalOpen(true);
  };

  const handleSaveAsset = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!canManage) return;
    setSaving(true);
    setError(null);
    setSuccessMsg(null);

    const payload: FixedAssetRequest = {
      categoryId: assetCategoryId,
      assetCode: assetCode.trim(),
      name: assetName.trim(),
      description: assetDescription.trim() || undefined,
      serialNumber: assetSerialNumber.trim() || undefined,
      supplierId: assetSupplierId || null,
      acquisitionDate,
      capitalizationDate: capitalizationDate || null,
      cost: Number(assetCost),
      residualValue: residualValue !== '' ? Number(residualValue) : null,
      usefulLifeMonths: usefulLifeMonths !== '' ? Number(usefulLifeMonths) : null,
      depreciationMethod,
      wdvAnnualRate: wdvAnnualRate !== '' ? Number(wdvAnnualRate) : null,
      version: editingAsset?.version,
    };

    try {
      if (editingAsset) {
        await request(
          'PUT',
          `/api/accounting/fixed-assets/assets/${editingAsset.id}?organizationId=${organizationId}`,
          payload
        );
        setSuccessMsg(t('accounting.fixedAssets.messages.assetUpdated'));
      } else {
        await request(
          'POST',
          `/api/accounting/fixed-assets/assets?organizationId=${organizationId}`,
          payload
        );
        setSuccessMsg(t('accounting.fixedAssets.messages.assetCreated'));
      }
      setAssetModalOpen(false);
      await loadAssets();
    } catch (err: unknown) {
      setError(formatApiError(err, 'accounting.fixedAssets.messages.saveError'));
    } finally {
      setSaving(false);
    }
  };

  const openCreateCategoryModal = () => {
    setEditingCat(null);
    setCatCode('');
    setCatName('');
    setCatDescription('');
    setCatDefaultMethod('SLM');
    setCatDefaultLife('36');
    setCatDefaultResidualPct('5');
    setCatAssetAccountId(assetAccounts[0]?.id || '');
    setCatAccumDeprAccountId(assetAccounts[1]?.id || assetAccounts[0]?.id || '');
    setCatDeprExpenseAccountId(expenseAccounts[0]?.id || '');
    setCatDisposalAccountId(disposalAccounts[0]?.id || '');
    setCatIsActive(true);
    setError(null);
    setSuccessMsg(null);
    setCatModalOpen(true);
  };

  const openEditCategoryModal = (cat: FixedAssetCategoryResponse) => {
    setEditingCat(cat);
    setCatCode(cat.code);
    setCatName(cat.name);
    setCatDescription(cat.description || '');
    setCatDefaultMethod(cat.defaultMethod);
    setCatDefaultLife(String(cat.defaultUsefulLifeMonths));
    setCatDefaultResidualPct(String(cat.defaultResidualPercent));
    setCatAssetAccountId(cat.assetAccountId);
    setCatAccumDeprAccountId(cat.accumDeprAccountId);
    setCatDeprExpenseAccountId(cat.deprExpenseAccountId);
    setCatDisposalAccountId(cat.disposalGainLossAccountId);
    setCatIsActive(cat.active !== false && cat.isActive !== false);
    setError(null);
    setSuccessMsg(null);
    setCatModalOpen(true);
  };

  const handleSaveCategory = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!canManage) return;
    setSaving(true);
    setError(null);
    setSuccessMsg(null);

    const payload: FixedAssetCategoryRequest = {
      code: catCode.trim(),
      name: catName.trim(),
      description: catDescription.trim() || undefined,
      defaultMethod: catDefaultMethod,
      defaultUsefulLifeMonths: Number(catDefaultLife),
      defaultResidualPercent: Number(catDefaultResidualPct),
      assetAccountId: catAssetAccountId,
      accumDeprAccountId: catAccumDeprAccountId,
      deprExpenseAccountId: catDeprExpenseAccountId,
      disposalGainLossAccountId: catDisposalAccountId,
      isActive: catIsActive,
      version: editingCat?.version,
    };

    try {
      if (editingCat) {
        await request(
          'PUT',
          `/api/accounting/fixed-assets/categories/${editingCat.id}?organizationId=${organizationId}`,
          payload
        );
        setSuccessMsg(t('accounting.fixedAssets.messages.categoryUpdated'));
      } else {
        await request(
          'POST',
          `/api/accounting/fixed-assets/categories?organizationId=${organizationId}`,
          payload
        );
        setSuccessMsg(t('accounting.fixedAssets.messages.categoryCreated'));
      }
      setCatModalOpen(false);
      await loadCategories();
    } catch (err: unknown) {
      setError(formatApiError(err, 'accounting.fixedAssets.messages.saveError'));
    } finally {
      setSaving(false);
    }
  };

  const openCapitalizeModal = async (asset: FixedAssetResponse) => {
    if (!canManage || asset.status !== 'DRAFT') return;
    setError(null);
    setSuccessMsg(null);
    setCapAsset(asset);
    setCapOptions(null);
    setCapSourceType('DIRECT_ACQUISITION');
    setCapFundingAccountId('');
    setCapSelectedTx('');
    setCapDate(asset.capitalizationDate || asset.acquisitionDate || new Date().toISOString().slice(0, 10));
    setCapAmount(String(asset.cost));
    setCapRefNumber(`CAP-${asset.assetCode}`);
    setCapDescription('');
    setCapConfirmed(false);
    setCapIdemKey(
      typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
        ? crypto.randomUUID()
        : `cap-${asset.id}-${Date.now()}`
    );

    try {
      const opts: FixedAssetCapitalizationOptionsResponse = await request(
        'GET',
        `/api/accounting/fixed-assets/assets/${asset.id}/capitalization-options?organizationId=${organizationId}`
      );
      setCapOptions(opts);
      if (opts?.fundingAccounts?.length) {
        setCapFundingAccountId(opts.fundingAccounts[0].id);
      }
      if (opts?.eligibleVouchers?.length) {
        setCapSelectedTx(`VOUCHER:${opts.eligibleVouchers[0].id}`);
      } else if (opts?.eligibleJournalEntries?.length) {
        setCapSelectedTx(`JE:${opts.eligibleJournalEntries[0].id}`);
      }
    } catch (err: unknown) {
      setError(formatApiError(err, 'accounting.fixedAssets.messages.loadError'));
    }
  };

  const handleConfirmCapitalize = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!canManage || !capAsset || !capConfirmed || saving) return;
    setSaving(true);
    setError(null);
    setSuccessMsg(null);

    const payload: FixedAssetCapitalizeRequest = {
      sourceType: capSourceType,
      capitalizationDate: capDate,
      capitalizationAmount: Number(capAmount),
      referenceNumber: capRefNumber.trim() || undefined,
      description: capDescription.trim() || undefined,
      idempotencyKey: capIdemKey,
    };

    if (capSourceType === 'DIRECT_ACQUISITION') {
      payload.fundingAccountId = capFundingAccountId;
    } else if (capSelectedTx.startsWith('VOUCHER:')) {
      payload.voucherId = capSelectedTx.slice('VOUCHER:'.length);
    } else if (capSelectedTx.startsWith('JE:')) {
      payload.journalEntryId = capSelectedTx.slice('JE:'.length);
    }

    try {
      const res: FixedAssetCapitalizationResponse = await request(
        'POST',
        `/api/accounting/fixed-assets/assets/${capAsset.id}/capitalize?organizationId=${organizationId}`,
        payload
      );
      const journalRef = res.journalEntryNumber || res.journalEntryId;
      setSuccessMsg(t('accounting.fixedAssets.messages.capitalized', { journalRef }));
      setCapAsset(null);
      await loadAssets();
    } catch (err: unknown) {
      setError(formatApiError(err, 'accounting.fixedAssets.messages.saveError'));
    } finally {
      setSaving(false);
    }
  };

  const openScheduleModal = async (asset: FixedAssetResponse) => {
    setError(null);
    setSuccessMsg(null);
    setSchedAsset(asset);
    setSchedSummary(null);
    setSchedLines([]);
    setSchedIsPreview(false);
    setSelectedScheduleIds([]);
    setPostDate('');
    setPostPreview(null);
    setPostConfirmed(false);
    setPostingsHistory([]);
    setReversingLineId(null);
    setReverseReason('');
    const defaultEnd = asset.capitalizationDate
      ? `${Number(asset.capitalizationDate.slice(0, 4)) + 1}-03-31`
      : new Date().toISOString().slice(0, 10);
    setSchedEndDate(defaultEnd);

    try {
      const [sum, lines, postings] = await Promise.all([
        request('GET', `/api/accounting/fixed-assets/assets/${asset.id}/schedule/summary?organizationId=${organizationId}`),
        request('GET', `/api/accounting/fixed-assets/assets/${asset.id}/schedule?organizationId=${organizationId}`),
        request('GET', `/api/accounting/fixed-assets/depreciation/postings?organizationId=${organizationId}&assetId=${asset.id}`),
      ]);
      setSchedSummary(sum || null);
      setSchedLines(Array.isArray(lines) ? lines : []);
      setPostingsHistory(Array.isArray(postings) ? postings : []);
    } catch (err: unknown) {
      setError(formatApiError(err, 'accounting.fixedAssets.messages.loadError'));
    }
  };

  const refreshScheduleData = async (assetId: string) => {
    const [sum, lines, postings] = await Promise.all([
      request('GET', `/api/accounting/fixed-assets/assets/${assetId}/schedule/summary?organizationId=${organizationId}`),
      request('GET', `/api/accounting/fixed-assets/assets/${assetId}/schedule?organizationId=${organizationId}`),
      request('GET', `/api/accounting/fixed-assets/depreciation/postings?organizationId=${organizationId}&assetId=${assetId}`),
    ]);
    setSchedSummary(sum || null);
    setSchedLines(Array.isArray(lines) ? lines : []);
    setPostingsHistory(Array.isArray(postings) ? postings : []);
  };

  const toggleScheduleLine = (id: string) => {
    setPostPreview(null);
    setPostConfirmed(false);
    setSelectedScheduleIds((prev) =>
      prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]
    );
  };

  const handlePreviewPosting = async () => {
    if (!canManage || selectedScheduleIds.length === 0 || saving) return;
    setSaving(true);
    setError(null);
    setSuccessMsg(null);
    setPostConfirmed(false);
    const payload: DepreciationPostRequest = {
      scheduleLineIds: selectedScheduleIds,
      postingDate: postDate || undefined,
    };
    try {
      const preview: DepreciationPostingPreviewResponse = await request(
        'POST',
        `/api/accounting/fixed-assets/depreciation/preview?organizationId=${organizationId}`,
        payload
      );
      setPostPreview(preview);
      setPostIdemKey(
        typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
          ? crypto.randomUUID()
          : `dep-${Date.now()}`
      );
    } catch (err: unknown) {
      setError(formatApiError(err, 'accounting.fixedAssets.messages.saveError'));
    } finally {
      setSaving(false);
    }
  };

  const handleConfirmPostDepreciation = async () => {
    if (!canManage || !schedAsset || !postPreview || !postConfirmed || saving) return;
    setSaving(true);
    setError(null);
    setSuccessMsg(null);
    const payload: DepreciationPostRequest = {
      scheduleLineIds: selectedScheduleIds,
      postingDate: postDate || postPreview.postingDate,
      idempotencyKey: postIdemKey,
    };
    try {
      await request(
        'POST',
        `/api/accounting/fixed-assets/depreciation/post?organizationId=${organizationId}`,
        payload
      );
      setSuccessMsg(t('accounting.fixedAssets.posting.postedMsg'));
      setSelectedScheduleIds([]);
      setPostPreview(null);
      setPostConfirmed(false);
      await refreshScheduleData(schedAsset.id);
      await loadAssets();
    } catch (err: unknown) {
      setError(formatApiError(err, 'accounting.fixedAssets.messages.saveError'));
    } finally {
      setSaving(false);
    }
  };

  const handleConfirmReversePosting = async () => {
    if (!canManage || !schedAsset || !reversingLineId || !reverseReason.trim() || saving) return;
    setSaving(true);
    setError(null);
    setSuccessMsg(null);
    try {
      await request(
        'POST',
        `/api/accounting/fixed-assets/depreciation/${reversingLineId}/reverse?organizationId=${organizationId}`,
        { reason: reverseReason.trim() }
      );
      setSuccessMsg(t('accounting.fixedAssets.posting.reversedMsg'));
      setReversingLineId(null);
      setReverseReason('');
      await refreshScheduleData(schedAsset.id);
      await loadAssets();
    } catch (err: unknown) {
      setError(formatApiError(err, 'accounting.fixedAssets.messages.saveError'));
    } finally {
      setSaving(false);
    }
  };

  const handleGenerateSchedule = async (previewOnly: boolean) => {
    if (!canManage || !schedAsset || !schedEndDate || saving) return;
    setSaving(true);
    setError(null);
    setSuccessMsg(null);
    const payload: DepreciationScheduleGenerateRequest = {
      endDate: schedEndDate,
      previewOnly,
    };
    try {
      const lines: DepreciationScheduleLineResponse[] = await request(
        'POST',
        `/api/accounting/fixed-assets/assets/${schedAsset.id}/schedule/generate?organizationId=${organizationId}`,
        payload
      );
      setSchedLines(Array.isArray(lines) ? lines : []);
      setSchedIsPreview(previewOnly);
      if (!previewOnly) {
        setSuccessMsg(t('accounting.fixedAssets.schedule.savedMsg'));
        const sum = await request(
          'GET',
          `/api/accounting/fixed-assets/assets/${schedAsset.id}/schedule/summary?organizationId=${organizationId}`
        );
        setSchedSummary(sum || null);
      }
    } catch (err: unknown) {
      setError(formatApiError(err, 'accounting.fixedAssets.messages.saveError'));
    } finally {
      setSaving(false);
    }
  };
  const openDisposalModal = (asset: FixedAssetResponse) => {
    if (!canManage || (asset.status !== 'ACTIVE' && asset.status !== 'FULLY_DEPRECIATED')) return;
    setError(null);
    setSuccessMsg(null);
    setDisposingAsset(asset);
    setDisposalType('SALE');
    setDisposalDate(new Date().toISOString().slice(0, 10));
    setDisposalProceeds('0');
    setDisposalProceedsAccountId(assetAccounts[0]?.id || '');
    setDisposalGainLossAccountId('');
    setDisposalReason('');
    setDisposalNotes('');
    setDisposalPreview(null);
    setDisposalConfirmed(false);
    setDisposalIdemKey(
      typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
        ? crypto.randomUUID()
        : `disp-${asset.id}-${Date.now()}`
    );
  };

  const handlePreviewDisposal = async () => {
    if (!canManage || !disposingAsset || saving) return;
    setSaving(true);
    setError(null);
    setSuccessMsg(null);
    setDisposalConfirmed(false);
    const payload: FixedAssetDisposalRequest = {
      disposalType,
      disposalDate,
      proceedsAmount: disposalType === 'SALE' ? Number(disposalProceeds || 0) : 0,
      proceedsAccountId: disposalType === 'SALE' && Number(disposalProceeds || 0) > 0 ? disposalProceedsAccountId : null,
      gainLossAccountId: disposalGainLossAccountId || null,
      reason: disposalReason.trim(),
      notes: disposalNotes.trim() || undefined,
    };
    try {
      const preview: FixedAssetDisposalPreviewResponse = await request(
        'POST',
        `/api/accounting/fixed-assets/assets/${disposingAsset.id}/disposal/preview?organizationId=${organizationId}`,
        payload
      );
      setDisposalPreview(preview);
    } catch (err: unknown) {
      setError(formatApiError(err, 'accounting.fixedAssets.messages.saveError'));
    } finally {
      setSaving(false);
    }
  };

  const handleConfirmDisposal = async () => {
    if (!canManage || !disposingAsset || !disposalPreview || !disposalConfirmed || saving) return;
    setSaving(true);
    setError(null);
    setSuccessMsg(null);
    const payload: FixedAssetDisposalRequest = {
      disposalType,
      disposalDate,
      proceedsAmount: disposalType === 'SALE' ? Number(disposalProceeds || 0) : 0,
      proceedsAccountId: disposalType === 'SALE' && Number(disposalProceeds || 0) > 0 ? disposalProceedsAccountId : null,
      gainLossAccountId: disposalGainLossAccountId || null,
      reason: disposalReason.trim(),
      notes: disposalNotes.trim() || undefined,
      idempotencyKey: disposalIdemKey,
    };
    try {
      const res: FixedAssetDisposalResponse = await request(
        'POST',
        `/api/accounting/fixed-assets/assets/${disposingAsset.id}/dispose?organizationId=${organizationId}`,
        payload
      );
      const journalRef = res.journalEntryNumber || res.journalEntryId;
      setSuccessMsg(t('accounting.fixedAssets.disposal.postedMsg', { journalRef }));
      setDisposingAsset(null);
      await loadAssets();
      if (subTab === 'disposals') await loadDisposals();
    } catch (err: unknown) {
      setError(formatApiError(err, 'accounting.fixedAssets.messages.saveError'));
    } finally {
      setSaving(false);
    }
  };

  const handleConfirmReverseDisposal = async () => {
    if (!canManage || !reversingDisposalId || !reverseDisposalReason.trim() || saving) return;
    setSaving(true);
    setError(null);
    setSuccessMsg(null);
    try {
      await request(
        'POST',
        `/api/accounting/fixed-assets/disposals/${reversingDisposalId}/reverse?organizationId=${organizationId}`,
        { reason: reverseDisposalReason.trim() }
      );
      setSuccessMsg(t('accounting.fixedAssets.disposal.reversedMsg'));
      setReversingDisposalId(null);
      setReverseDisposalReason('');
      await loadDisposals();
      await loadAssets();
    } catch (err: unknown) {
      setError(formatApiError(err, 'accounting.fixedAssets.messages.saveError'));
    } finally {
      setSaving(false);
    }
  };

  const totalCatPages = Math.max(1, Math.ceil(categories.length / catPageSize));
  const pagedCategories = categories.slice(catPage * catPageSize, (catPage + 1) * catPageSize);

  return (
    <div className="accounting-subview" style={{ display: 'flex', flexDirection: 'column', gap: '16px' }}>
      {/* Header */}
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: '12px' }}>
        <div>
          <h2 style={{ margin: 0, color: '#111827', fontSize: '1.25rem' }}>
            {t('accounting.fixedAssets.title')}
          </h2>
          <p style={{ margin: '4px 0 0', color: '#6b7280', fontSize: '0.875rem' }}>
            {t('accounting.fixedAssets.subtitle')}
          </p>
        </div>

        <div style={{ display: 'flex', gap: '8px' }}>
          {canManage && subTab === 'register' && (
            <button
              type="button"
              className="btn-primary"
              style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
              onClick={openCreateAssetModal}
            >
              {t('accounting.fixedAssets.actions.newAsset')}
            </button>
          )}
          {canManage && subTab === 'categories' && (
            <button
              type="button"
              className="btn-primary"
              style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
              onClick={openCreateCategoryModal}
            >
              {t('accounting.fixedAssets.actions.newCategory')}
            </button>
          )}
        </div>
      </div>

      {/* Read-only notice for MEMBER */}
      {!canManage && (
        <div
          role="status"
          style={{
            padding: '10px 14px',
            borderRadius: '8px',
            backgroundColor: '#fff7ed',
            border: '1px solid #fed7aa',
            color: '#9a3412',
            fontSize: '0.875rem',
          }}
        >
          {t('accounting.fixedAssets.readOnlyBanner')}
        </div>
      )}

      {/* Alerts */}
      {error && (
        <div
          role="alert"
          style={{
            padding: '10px 14px',
            borderRadius: '8px',
            backgroundColor: '#fef2f2',
            border: '1px solid #fecaca',
            color: '#991b1b',
            fontSize: '0.875rem',
          }}
        >
          {error}
        </div>
      )}

      {successMsg && (
        <div
          role="status"
          style={{
            padding: '10px 14px',
            borderRadius: '8px',
            backgroundColor: '#f0fdf4',
            border: '1px solid #bbf7d0',
            color: '#166534',
            fontSize: '0.875rem',
          }}
        >
          {successMsg}
        </div>
      )}

      {/* Sub-navigation */}
      <div style={{ display: 'flex', gap: '8px', borderBottom: '1px solid #e5e7eb', paddingBottom: '8px' }}>
        <button
          type="button"
          className={`tab-btn ${subTab === 'register' ? 'active' : ''}`}
          style={
            subTab === 'register'
              ? { backgroundColor: '#FF6600', color: '#ffffff', borderColor: '#FF6600' }
              : undefined
          }
          onClick={() => {
            setSubTab('register');
            setError(null);
            setSuccessMsg(null);
          }}
        >
          {t('accounting.fixedAssets.tabs.register')}
        </button>
        <button
          type="button"
          className={`tab-btn ${subTab === 'categories' ? 'active' : ''}`}
          style={
            subTab === 'categories'
              ? { backgroundColor: '#FF6600', color: '#ffffff', borderColor: '#FF6600' }
              : undefined
          }
          onClick={() => {
            setSubTab('categories');
            setError(null);
            setSuccessMsg(null);
          }}
        >
          {t('accounting.fixedAssets.tabs.categories')}
        </button>
        <button
          type="button"
          className={`tab-btn ${subTab === 'disposals' ? 'active' : ''}`}
          style={
            subTab === 'disposals'
              ? { backgroundColor: '#FF6600', color: '#ffffff', borderColor: '#FF6600' }
              : undefined
          }
          onClick={() => {
            setSubTab('disposals');
            setError(null);
            setSuccessMsg(null);
          }}
        >
          {t('accounting.fixedAssets.tabs.disposals')}
        </button>
        <button
          type="button"
          className={`tab-btn ${subTab === 'reports' ? 'active' : ''}`}
          style={
            subTab === 'reports'
              ? { backgroundColor: '#FF6600', color: '#ffffff', borderColor: '#FF6600' }
              : undefined
          }
          onClick={() => {
            setSubTab('reports');
            setError(null);
            setSuccessMsg(null);
          }}
        >
          {t('accounting.fixedAssets.tabs.reports')}
        </button>
      </div>

      {/* ASSET REGISTER SECTION */}
      {subTab === 'register' && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}>
          {/* Filters */}
          <div style={{ display: 'flex', gap: '10px', flexWrap: 'wrap', alignItems: 'center' }}>
            <input
              type="text"
              aria-label={t('accounting.fixedAssets.filters.searchPlaceholder')}
              placeholder={t('accounting.fixedAssets.filters.searchPlaceholder')}
              value={searchInput}
              onChange={(e) => {
                setSearchInput(e.target.value);
                setPage(0);
              }}
              style={{ flex: '1 1 240px', padding: '8px 10px', borderRadius: '6px', border: '1px solid #d1d5db' }}
            />
            <select
              aria-label={t('accounting.fixedAssets.fields.category')}
              value={filterCategoryId}
              onChange={(e) => {
                setFilterCategoryId(e.target.value);
                setPage(0);
              }}
              style={{ padding: '8px 10px', borderRadius: '6px', border: '1px solid #d1d5db' }}
            >
              <option value="">{t('accounting.fixedAssets.filters.allCategories')}</option>
              {categories.map((cat) => (
                <option key={cat.id} value={cat.id}>
                  {cat.code} — {cat.name}
                </option>
              ))}
            </select>
            <select
              aria-label={t('accounting.fixedAssets.fields.status')}
              value={filterStatus}
              onChange={(e) => {
                setFilterStatus(e.target.value);
                setPage(0);
              }}
              style={{ padding: '8px 10px', borderRadius: '6px', border: '1px solid #d1d5db' }}
            >
              <option value="">{t('accounting.fixedAssets.filters.allStatuses')}</option>
              {ASSET_STATUSES.map((s) => (
                <option key={s} value={s}>
                  {t(`accounting.fixedAssets.status.${s}`)}
                </option>
              ))}
            </select>
            {(searchInput || filterCategoryId || filterStatus) && (
              <button
                type="button"
                className="btn-secondary"
                onClick={() => {
                  setSearchInput('');
                  setFilterCategoryId('');
                  setFilterStatus('');
                  setPage(0);
                }}
              >
                {t('accounting.fixedAssets.actions.clearFilters')}
              </button>
            )}
          </div>

          {loading ? (
            <div style={{ padding: '24px', textAlign: 'center', color: '#6b7280' }}>
              {t('accounting.fixedAssets.loading')}
            </div>
          ) : assetsPage.content.length === 0 ? (
            <div
              style={{
                padding: '28px',
                textAlign: 'center',
                color: '#6b7280',
                backgroundColor: '#f9fafb',
                borderRadius: '8px',
                border: '1px solid #e5e7eb',
              }}
            >
              {t('accounting.fixedAssets.emptyAssets')}
            </div>
          ) : (
            <>
              <div style={{ overflowX: 'auto', border: '1px solid #e5e7eb', borderRadius: '8px' }}>
                <table className="data-table" style={{ width: '100%', borderCollapse: 'collapse' }}>
                  <thead>
                    <tr style={{ backgroundColor: '#f9fafb', textAlign: 'left' }}>
                      <th style={{ padding: '10px 12px' }}>{t('accounting.fixedAssets.fields.assetCode')}</th>
                      <th style={{ padding: '10px 12px' }}>{t('accounting.fixedAssets.fields.name')}</th>
                      <th style={{ padding: '10px 12px' }}>{t('accounting.fixedAssets.fields.category')}</th>
                      <th style={{ padding: '10px 12px' }}>{t('accounting.fixedAssets.fields.method')}</th>
                      <th style={{ padding: '10px 12px' }}>{t('accounting.fixedAssets.fields.usefulLifeMonths')}</th>
                      <th style={{ padding: '10px 12px', textAlign: 'right' }}>{t('accounting.fixedAssets.fields.cost')}</th>
                      <th style={{ padding: '10px 12px', textAlign: 'right' }}>{t('accounting.fixedAssets.fields.residualValue')}</th>
                      <th style={{ padding: '10px 12px' }}>{t('accounting.fixedAssets.fields.capitalizationState')}</th>
                      <th style={{ padding: '10px 12px' }}>{t('accounting.fixedAssets.fields.status')}</th>
                      <th style={{ padding: '10px 12px', textAlign: 'right' }}>{t('members.actions')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {assetsPage.content.map((asset) => {
                      const isDraft = asset.status === 'DRAFT';
                      const isCapitalized = Boolean(asset.capitalizationJournalEntryId) || !isDraft;
                      return (
                        <tr key={asset.id} style={{ borderTop: '1px solid #e5e7eb' }}>
                          <td style={{ padding: '10px 12px', fontWeight: 600 }}>{asset.assetCode}</td>
                          <td style={{ padding: '10px 12px' }}>
                            <div>{asset.name}</div>
                            {asset.serialNumber && (
                              <div style={{ fontSize: '0.75rem', color: '#6b7280' }}>{asset.serialNumber}</div>
                            )}
                          </td>
                          <td style={{ padding: '10px 12px' }}>
                            {asset.categoryCode ? `${asset.categoryCode} — ` : ''}
                            {asset.categoryName || asset.categoryId}
                          </td>
                          <td style={{ padding: '10px 12px' }}>{asset.depreciationMethod}</td>
                          <td style={{ padding: '10px 12px' }}>{asset.usefulLifeMonths}</td>
                          <td style={{ padding: '10px 12px', textAlign: 'right' }}>
                            {formatCurrency(asset.cost, currencySymbol)}
                          </td>
                          <td style={{ padding: '10px 12px', textAlign: 'right' }}>
                            {formatCurrency(asset.residualValue, currencySymbol)}
                          </td>
                          <td style={{ padding: '10px 12px', fontSize: '0.8rem' }}>
                            {isCapitalized
                              ? t('accounting.fixedAssets.capitalization.capitalized')
                              : t('accounting.fixedAssets.capitalization.notCapitalized')}
                          </td>
                          <td style={{ padding: '10px 12px' }}>
                            <span
                              style={{
                                ...getStatusBadgeStyle(asset.status),
                                padding: '3px 8px',
                                borderRadius: '9999px',
                                fontSize: '0.75rem',
                                fontWeight: 600,
                                display: 'inline-block',
                              }}
                            >
                              {t(`accounting.fixedAssets.status.${asset.status}`)}
                            </span>
                          </td>
                          <td style={{ padding: '10px 12px', textAlign: 'right', whiteSpace: 'nowrap' }}>
                            <button
                              type="button"
                              className="btn-secondary"
                              style={{ marginRight: '6px' }}
                              onClick={() => handleOpenAssetDetail(asset.id)}
                            >
                              {t('accounting.fixedAssets.actions.view')}
                            </button>
                            {!isDraft && (
                              <button
                                type="button"
                                className="btn-secondary"
                                style={{ marginRight: canManage ? '6px' : undefined }}
                                onClick={() => openScheduleModal(asset)}
                              >
                                {t('accounting.fixedAssets.actions.schedule')}
                              </button>
                            )}
                            {canManage && (
                              <>
                                <button
                                  type="button"
                                  className="btn-secondary"
                                  style={{ marginRight: isDraft ? '6px' : undefined }}
                                  disabled={!isDraft}
                                  title={!isDraft ? t('accounting.fixedAssets.draftOnlyNotice') : undefined}
                                  onClick={() => openEditAssetModal(asset)}
                                >
                                  {t('accounting.fixedAssets.actions.edit')}
                                </button>
                                {isDraft && (
                                  <button
                                    type="button"
                                    className="btn-primary"
                                    style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
                                    onClick={() => openCapitalizeModal(asset)}
                                  >
                                    {t('accounting.fixedAssets.actions.capitalize')}
                                  </button>
                                )}
                                {(asset.status === 'ACTIVE' || asset.status === 'FULLY_DEPRECIATED') && (
                                  <button
                                    type="button"
                                    className="btn-secondary"
                                    style={{ marginLeft: '6px' }}
                                    onClick={() => openDisposalModal(asset)}
                                  >
                                    {t('accounting.fixedAssets.actions.dispose')}
                                  </button>
                                )}
                              </>
                            )}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>

              {/* Pagination */}
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: '0.875rem', color: '#4b5563' }}>
                <span>
                  {t('accounting.fixedAssets.paginationSummary', {
                    page: assetsPage.page + 1,
                    totalPages: Math.max(1, assetsPage.totalPages),
                    total: assetsPage.totalElements,
                  })}
                </span>
                <div style={{ display: 'flex', gap: '8px' }}>
                  <button
                    type="button"
                    className="btn-secondary"
                    disabled={assetsPage.page <= 0}
                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                  >
                    {t('accounting.fixedAssets.actions.prevPage')}
                  </button>
                  <button
                    type="button"
                    className="btn-secondary"
                    disabled={assetsPage.last}
                    onClick={() => setPage((p) => p + 1)}
                  >
                    {t('accounting.fixedAssets.actions.nextPage')}
                  </button>
                </div>
              </div>
            </>
          )}
        </div>
      )}

      {/* CATEGORIES SECTION */}
      {subTab === 'categories' && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
            <label style={{ display: 'flex', alignItems: 'center', gap: '6px', fontSize: '0.875rem', cursor: 'pointer' }}>
              <input
                type="checkbox"
                checked={activeCategoriesOnly}
                onChange={(e) => {
                  setActiveCategoriesOnly(e.target.checked);
                  setCatPage(0);
                }}
              />
              {t('accounting.fixedAssets.filters.activeOnly')}
            </label>
          </div>

          {categories.length === 0 ? (
            <div
              style={{
                padding: '28px',
                textAlign: 'center',
                color: '#6b7280',
                backgroundColor: '#f9fafb',
                borderRadius: '8px',
                border: '1px solid #e5e7eb',
              }}
            >
              {t('accounting.fixedAssets.emptyCategories')}
            </div>
          ) : (
            <>
              <div style={{ overflowX: 'auto', border: '1px solid #e5e7eb', borderRadius: '8px' }}>
                <table className="data-table" style={{ width: '100%', borderCollapse: 'collapse' }}>
                  <thead>
                    <tr style={{ backgroundColor: '#f9fafb', textAlign: 'left' }}>
                      <th style={{ padding: '10px 12px' }}>{t('accounting.fixedAssets.fields.categoryCode')}</th>
                      <th style={{ padding: '10px 12px' }}>{t('accounting.fixedAssets.fields.categoryName')}</th>
                      <th style={{ padding: '10px 12px' }}>{t('accounting.fixedAssets.fields.defaultMethod')}</th>
                      <th style={{ padding: '10px 12px' }}>{t('accounting.fixedAssets.fields.defaultLife')}</th>
                      <th style={{ padding: '10px 12px' }}>{t('accounting.fixedAssets.fields.defaultResidualPct')}</th>
                      <th style={{ padding: '10px 12px' }}>{t('accounting.fixedAssets.fields.assetAccount')}</th>
                      <th style={{ padding: '10px 12px' }}>{t('accounting.fixedAssets.fields.status')}</th>
                      {canManage && <th style={{ padding: '10px 12px', textAlign: 'right' }}>{t('members.actions')}</th>}
                    </tr>
                  </thead>
                  <tbody>
                    {pagedCategories.map((cat) => {
                      const isCatActive = cat.active !== false && cat.isActive !== false;
                      return (
                        <tr key={cat.id} style={{ borderTop: '1px solid #e5e7eb' }}>
                          <td style={{ padding: '10px 12px', fontWeight: 600 }}>{cat.code}</td>
                          <td style={{ padding: '10px 12px' }}>{cat.name}</td>
                          <td style={{ padding: '10px 12px' }}>{cat.defaultMethod}</td>
                          <td style={{ padding: '10px 12px' }}>{cat.defaultUsefulLifeMonths}</td>
                          <td style={{ padding: '10px 12px' }}>{cat.defaultResidualPercent}%</td>
                          <td style={{ padding: '10px 12px', fontSize: '0.85rem' }}>
                            {cat.assetAccountName || cat.assetAccountId}
                          </td>
                          <td style={{ padding: '10px 12px' }}>
                            <span
                              style={{
                                padding: '3px 8px',
                                borderRadius: '9999px',
                                fontSize: '0.75rem',
                                fontWeight: 600,
                                backgroundColor: isCatActive ? '#dcfce7' : '#f3f4f6',
                                color: isCatActive ? '#166534' : '#6b7280',
                              }}
                            >
                              {isCatActive
                                ? t('accounting.fixedAssets.fields.activeStatus')
                                : t('accounting.fixedAssets.fields.inactiveStatus')}
                            </span>
                          </td>
                          {canManage && (
                            <td style={{ padding: '10px 12px', textAlign: 'right' }}>
                              <button
                                type="button"
                                className="btn-secondary"
                                onClick={() => openEditCategoryModal(cat)}
                              >
                                {t('accounting.fixedAssets.actions.edit')}
                              </button>
                            </td>
                          )}
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>

              {totalCatPages > 1 && (
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: '0.875rem', color: '#4b5563' }}>
                  <span>
                    {t('accounting.fixedAssets.paginationSummary', {
                      page: catPage + 1,
                      totalPages: totalCatPages,
                      total: categories.length,
                    })}
                  </span>
                  <div style={{ display: 'flex', gap: '8px' }}>
                    <button
                      type="button"
                      className="btn-secondary"
                      disabled={catPage <= 0}
                      onClick={() => setCatPage((p) => Math.max(0, p - 1))}
                    >
                      {t('accounting.fixedAssets.actions.prevPage')}
                    </button>
                    <button
                      type="button"
                      className="btn-secondary"
                      disabled={catPage + 1 >= totalCatPages}
                      onClick={() => setCatPage((p) => p + 1)}
                    >
                      {t('accounting.fixedAssets.actions.nextPage')}
                    </button>
                  </div>
                </div>
              )}
            </>
          )}
        </div>
      )}

      {/* ASSET DETAIL MODAL */}
      {detailAsset && (
        <div className="modal-overlay" role="dialog" aria-modal="true" aria-label={t('accounting.fixedAssets.modal.assetDetails')}>
          <div className="modal-content" style={{ maxWidth: '640px', width: '95%' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '14px' }}>
              <h3 style={{ margin: 0 }}>{t('accounting.fixedAssets.modal.assetDetails')}</h3>
              <button type="button" className="btn-secondary" onClick={() => setDetailAsset(null)}>
                {t('accounting.fixedAssets.actions.close')}
              </button>
            </div>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2, minmax(0, 1fr))', gap: '10px', fontSize: '0.9rem' }}>
              <div><strong>{t('accounting.fixedAssets.fields.assetCode')}:</strong> {detailAsset.assetCode}</div>
              <div><strong>{t('accounting.fixedAssets.fields.name')}:</strong> {detailAsset.name}</div>
              <div><strong>{t('accounting.fixedAssets.fields.category')}:</strong> {detailAsset.categoryName || detailAsset.categoryId}</div>
              <div><strong>{t('accounting.fixedAssets.fields.status')}:</strong> {t(`accounting.fixedAssets.status.${detailAsset.status}`)}</div>
              <div><strong>{t('accounting.fixedAssets.fields.serialNumber')}:</strong> {detailAsset.serialNumber || '—'}</div>
              <div><strong>{t('accounting.fixedAssets.fields.supplier')}:</strong> {detailAsset.supplierName || '—'}</div>
              <div><strong>{t('accounting.fixedAssets.fields.acquisitionDate')}:</strong> {detailAsset.acquisitionDate}</div>
              <div><strong>{t('accounting.fixedAssets.fields.capitalizationDate')}:</strong> {detailAsset.capitalizationDate || '—'}</div>
              <div><strong>{t('accounting.fixedAssets.fields.cost')}:</strong> {formatCurrency(detailAsset.cost, currencySymbol)}</div>
              <div><strong>{t('accounting.fixedAssets.fields.residualValue')}:</strong> {formatCurrency(detailAsset.residualValue, currencySymbol)}</div>
              <div><strong>{t('accounting.fixedAssets.fields.accumDepr')}:</strong> {formatCurrency(detailAsset.accumulatedDepreciation, currencySymbol)}</div>
              <div><strong>{t('accounting.fixedAssets.fields.netBookValue')}:</strong> {formatCurrency(detailAsset.netBookValue, currencySymbol)}</div>
              <div><strong>{t('accounting.fixedAssets.fields.method')}:</strong> {t(`accounting.fixedAssets.method.${detailAsset.depreciationMethod}`)}</div>
              <div><strong>{t('accounting.fixedAssets.fields.usefulLifeMonths')}:</strong> {detailAsset.usefulLifeMonths}</div>
              <div style={{ gridColumn: '1 / -1' }}>
                <strong>{t('accounting.fixedAssets.fields.capitalizationState')}:</strong>{' '}
                {detailAsset.capitalizationJournalEntryId || detailAsset.status !== 'DRAFT'
                  ? `${t('accounting.fixedAssets.capitalization.capitalized')} (${detailAsset.capitalizationJournalEntryId || ''})`
                  : t('accounting.fixedAssets.capitalization.notCapitalized')}
              </div>
              {detailAsset.description && (
                <div style={{ gridColumn: '1 / -1' }}>
                  <strong>{t('accounting.fixedAssets.fields.description')}:</strong> {detailAsset.description}
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* ASSET CREATE / EDIT MODAL */}
      {assetModalOpen && (
        <div className="modal-overlay" role="dialog" aria-modal="true" aria-label={editingAsset ? t('accounting.fixedAssets.modal.editAsset') : t('accounting.fixedAssets.modal.createAsset')}>
          <div className="modal-content" style={{ maxWidth: '640px', width: '95%' }}>
            <h3 style={{ marginTop: 0 }}>
              {editingAsset ? t('accounting.fixedAssets.modal.editAsset') : t('accounting.fixedAssets.modal.createAsset')}
            </h3>
            <form onSubmit={handleSaveAsset} style={{ display: 'grid', gridTemplateColumns: 'repeat(2, minmax(0, 1fr))', gap: '12px' }}>
              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.category')} *</span>
                <select
                  required
                  value={assetCategoryId}
                  onChange={(e) => {
                    setAssetCategoryId(e.target.value);
                    if (!editingAsset) applyCategoryDefaultsToForm(e.target.value);
                  }}
                >
                  <option value="">{t('accounting.fixedAssets.fields.selectCategory')}</option>
                  {categories
                    .filter((c) => c.active !== false && c.isActive !== false)
                    .map((cat) => (
                      <option key={cat.id} value={cat.id}>
                        {cat.code} — {cat.name}
                      </option>
                    ))}
                </select>
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.assetCode')} *</span>
                <input required type="text" value={assetCode} onChange={(e) => setAssetCode(e.target.value)} />
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px', gridColumn: '1 / -1' }}>
                <span>{t('accounting.fixedAssets.fields.name')} *</span>
                <input required type="text" value={assetName} onChange={(e) => setAssetName(e.target.value)} />
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.serialNumber')}</span>
                <input type="text" value={assetSerialNumber} onChange={(e) => setAssetSerialNumber(e.target.value)} />
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.supplier')}</span>
                <select value={assetSupplierId} onChange={(e) => setAssetSupplierId(e.target.value)}>
                  <option value="">{t('accounting.fixedAssets.fields.noSupplier')}</option>
                  {suppliers.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.name}
                    </option>
                  ))}
                </select>
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.acquisitionDate')} *</span>
                <input required type="date" value={acquisitionDate} onChange={(e) => setAcquisitionDate(e.target.value)} />
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.capitalizationDate')}</span>
                <input type="date" value={capitalizationDate} onChange={(e) => setCapitalizationDate(e.target.value)} />
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.cost')} *</span>
                <input required type="number" step="0.01" min="0.01" value={assetCost} onChange={(e) => setAssetCost(e.target.value)} />
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.residualValue')}</span>
                <input type="number" step="0.01" min="0" value={residualValue} onChange={(e) => setResidualValue(e.target.value)} />
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.method')} *</span>
                <select
                  value={depreciationMethod}
                  onChange={(e) => setDepreciationMethod(e.target.value as DepreciationMethod)}
                >
                  <option value="SLM">{t('accounting.fixedAssets.method.SLM')}</option>
                  <option value="WDV">{t('accounting.fixedAssets.method.WDV')}</option>
                </select>
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.usefulLifeMonths')}</span>
                <input type="number" min="1" value={usefulLifeMonths} onChange={(e) => setUsefulLifeMonths(e.target.value)} />
              </label>

              {depreciationMethod === 'WDV' && (
                <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                  <span>{t('accounting.fixedAssets.fields.wdvRate')}</span>
                  <input type="number" step="0.01" min="0.01" max="100" value={wdvAnnualRate} onChange={(e) => setWdvAnnualRate(e.target.value)} />
                </label>
              )}

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px', gridColumn: '1 / -1' }}>
                <span>{t('accounting.fixedAssets.fields.description')}</span>
                <textarea rows={2} value={assetDescription} onChange={(e) => setAssetDescription(e.target.value)} />
              </label>

              <div style={{ gridColumn: '1 / -1', display: 'flex', justifyContent: 'flex-end', gap: '8px', marginTop: '8px' }}>
                <button type="button" className="btn-secondary" onClick={() => setAssetModalOpen(false)}>
                  {t('accounting.fixedAssets.actions.cancel')}
                </button>
                <button
                  type="submit"
                  className="btn-primary"
                  style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
                  disabled={saving}
                >
                  {saving ? t('accounting.fixedAssets.actions.saving') : t('accounting.fixedAssets.actions.save')}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* CATEGORY CREATE / EDIT MODAL */}
      {catModalOpen && (
        <div className="modal-overlay" role="dialog" aria-modal="true" aria-label={editingCat ? t('accounting.fixedAssets.modal.editCategory') : t('accounting.fixedAssets.modal.createCategory')}>
          <div className="modal-content" style={{ maxWidth: '640px', width: '95%' }}>
            <h3 style={{ marginTop: 0 }}>
              {editingCat ? t('accounting.fixedAssets.modal.editCategory') : t('accounting.fixedAssets.modal.createCategory')}
            </h3>
            {editingCat && (
              <p style={{ margin: '0 0 12px', fontSize: '0.8rem', color: '#9a3412', backgroundColor: '#fff7ed', padding: '8px 10px', borderRadius: '6px' }}>
                {t('accounting.fixedAssets.referencedCategoryNotice')}
              </p>
            )}
            <form onSubmit={handleSaveCategory} style={{ display: 'grid', gridTemplateColumns: 'repeat(2, minmax(0, 1fr))', gap: '12px' }}>
              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.categoryCode')} *</span>
                <input required type="text" value={catCode} onChange={(e) => setCatCode(e.target.value)} />
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.categoryName')} *</span>
                <input required type="text" value={catName} onChange={(e) => setCatName(e.target.value)} />
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.defaultMethod')} *</span>
                <select
                  value={catDefaultMethod}
                  onChange={(e) => setCatDefaultMethod(e.target.value as DepreciationMethod)}
                >
                  <option value="SLM">{t('accounting.fixedAssets.method.SLM')}</option>
                  <option value="WDV">{t('accounting.fixedAssets.method.WDV')}</option>
                </select>
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.defaultLife')} *</span>
                <input required type="number" min="1" value={catDefaultLife} onChange={(e) => setCatDefaultLife(e.target.value)} />
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.defaultResidualPct')} *</span>
                <input required type="number" step="0.01" min="0" max="100" value={catDefaultResidualPct} onChange={(e) => setCatDefaultResidualPct(e.target.value)} />
              </label>

              {editingCat && (
                <label style={{ display: 'flex', alignItems: 'center', gap: '8px', alignSelf: 'end', paddingBottom: '6px' }}>
                  <input type="checkbox" checked={catIsActive} onChange={(e) => setCatIsActive(e.target.checked)} />
                  <span>{t('accounting.fixedAssets.fields.activeStatus')}</span>
                </label>
              )}

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.assetAccount')} *</span>
                <select required value={catAssetAccountId} onChange={(e) => setCatAssetAccountId(e.target.value)}>
                  <option value="">{t('accounting.fixedAssets.fields.selectAccount')}</option>
                  {assetAccounts.map((a) => (
                    <option key={a.id} value={a.id}>
                      {a.accountCode} — {a.accountName}
                    </option>
                  ))}
                </select>
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.accumDeprAccount')} *</span>
                <select required value={catAccumDeprAccountId} onChange={(e) => setCatAccumDeprAccountId(e.target.value)}>
                  <option value="">{t('accounting.fixedAssets.fields.selectAccount')}</option>
                  {assetAccounts.map((a) => (
                    <option key={a.id} value={a.id}>
                      {a.accountCode} — {a.accountName}
                    </option>
                  ))}
                </select>
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.deprExpenseAccount')} *</span>
                <select required value={catDeprExpenseAccountId} onChange={(e) => setCatDeprExpenseAccountId(e.target.value)}>
                  <option value="">{t('accounting.fixedAssets.fields.selectAccount')}</option>
                  {expenseAccounts.map((a) => (
                    <option key={a.id} value={a.id}>
                      {a.accountCode} — {a.accountName}
                    </option>
                  ))}
                </select>
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.fields.disposalAccount')} *</span>
                <select required value={catDisposalAccountId} onChange={(e) => setCatDisposalAccountId(e.target.value)}>
                  <option value="">{t('accounting.fixedAssets.fields.selectAccount')}</option>
                  {disposalAccounts.map((a) => (
                    <option key={a.id} value={a.id}>
                      {a.accountCode} — {a.accountName}
                    </option>
                  ))}
                </select>
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px', gridColumn: '1 / -1' }}>
                <span>{t('accounting.fixedAssets.fields.description')}</span>
                <textarea rows={2} value={catDescription} onChange={(e) => setCatDescription(e.target.value)} />
              </label>

              <div style={{ gridColumn: '1 / -1', display: 'flex', justifyContent: 'flex-end', gap: '8px', marginTop: '8px' }}>
                <button type="button" className="btn-secondary" onClick={() => setCatModalOpen(false)}>
                  {t('accounting.fixedAssets.actions.cancel')}
                </button>
                <button
                  type="submit"
                  className="btn-primary"
                  style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
                  disabled={saving}
                >
                  {saving ? t('accounting.fixedAssets.actions.saving') : t('accounting.fixedAssets.actions.save')}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
      {/* CAPITALIZE ASSET MODAL */}
      {capAsset && (
        <div className="modal-overlay" role="dialog" aria-modal="true" aria-label={t('accounting.fixedAssets.modal.capitalizeAsset')}>
          <div className="modal-content" style={{ maxWidth: '640px', width: '95%' }}>
            <h3 style={{ marginTop: 0 }}>
              {t('accounting.fixedAssets.modal.capitalizeAsset')} — {capAsset.assetCode}
            </h3>
            <form onSubmit={handleConfirmCapitalize} style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}>
              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.capitalization.sourceType')} *</span>
                <select
                  value={capSourceType}
                  onChange={(e) => setCapSourceType(e.target.value as CapitalizationSource)}
                >
                  <option value="DIRECT_ACQUISITION">
                    {t('accounting.fixedAssets.capitalization.directAcquisition')}
                  </option>
                  <option value="EXISTING_TRANSACTION">
                    {t('accounting.fixedAssets.capitalization.existingTransaction')}
                  </option>
                </select>
              </label>

              {capSourceType === 'DIRECT_ACQUISITION' ? (
                <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                  <span>{t('accounting.fixedAssets.capitalization.fundingAccount')} *</span>
                  <select
                    required
                    value={capFundingAccountId}
                    onChange={(e) => setCapFundingAccountId(e.target.value)}
                  >
                    <option value="">{t('accounting.fixedAssets.capitalization.selectFundingAccount')}</option>
                    {(capOptions?.fundingAccounts || []).map((acc) => (
                      <option key={acc.id} value={acc.id}>
                        {acc.accountCode} — {acc.accountName} ({acc.accountType})
                      </option>
                    ))}
                  </select>
                </label>
              ) : (
                <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                  <span>{t('accounting.fixedAssets.capitalization.existingTx')} *</span>
                  {(capOptions?.eligibleVouchers?.length || 0) === 0 &&
                  (capOptions?.eligibleJournalEntries?.length || 0) === 0 ? (
                    <div style={{ padding: '8px 10px', backgroundColor: '#f9fafb', border: '1px solid #e5e7eb', borderRadius: '6px', fontSize: '0.85rem', color: '#6b7280' }}>
                      {t('accounting.fixedAssets.capitalization.noEligibleTx')}
                    </div>
                  ) : (
                    <select
                      required
                      value={capSelectedTx}
                      onChange={(e) => setCapSelectedTx(e.target.value)}
                    >
                      <option value="">{t('accounting.fixedAssets.capitalization.selectExistingTx')}</option>
                      {(capOptions?.eligibleVouchers || []).map((v) => (
                        <option key={`VOUCHER:${v.id}`} value={`VOUCHER:${v.id}`}>
                          Voucher {v.number} ({v.date}) — {formatCurrency(v.amount, currencySymbol)}
                        </option>
                      ))}
                      {(capOptions?.eligibleJournalEntries || []).map((je) => (
                        <option key={`JE:${je.id}`} value={`JE:${je.id}`}>
                          Journal {je.number} ({je.date}) — {formatCurrency(je.amount, currencySymbol)}
                        </option>
                      ))}
                    </select>
                  )}
                </label>
              )}

              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2, minmax(0, 1fr))', gap: '12px' }}>
                <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                  <span>{t('accounting.fixedAssets.fields.capitalizationDate')} *</span>
                  <input required type="date" value={capDate} onChange={(e) => setCapDate(e.target.value)} />
                </label>

                <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                  <span>{t('accounting.fixedAssets.capitalization.amount')} *</span>
                  <input
                    required
                    type="number"
                    step="0.01"
                    min="0.01"
                    value={capAmount}
                    onChange={(e) => setCapAmount(e.target.value)}
                  />
                </label>
              </div>

              {capSourceType === 'DIRECT_ACQUISITION' && (
                <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                  <span>{t('accounting.fixedAssets.capitalization.reference')}</span>
                  <input type="text" value={capRefNumber} onChange={(e) => setCapRefNumber(e.target.value)} />
                </label>
              )}

              {/* Accounting Impact Preview */}
              <div
                style={{
                  padding: '10px 12px',
                  borderRadius: '8px',
                  backgroundColor: '#fff7ed',
                  border: '1px solid #fdba74',
                  fontSize: '0.85rem',
                  color: '#9a3412',
                }}
              >
                <strong>{t('accounting.fixedAssets.capitalization.previewTitle')}:</strong>{' '}
                {capSourceType === 'DIRECT_ACQUISITION'
                  ? t('accounting.fixedAssets.capitalization.previewDirect', {
                      assetAccount: capOptions
                        ? `${capOptions.assetAccountCode} — ${capOptions.assetAccountName}`
                        : capAsset.categoryName || '',
                      fundingAccount:
                        capOptions?.fundingAccounts.find((a) => a.id === capFundingAccountId)?.accountName || '—',
                      amount: formatCurrency(Number(capAmount || 0), currencySymbol),
                    })
                  : t('accounting.fixedAssets.capitalization.previewExisting', {
                      txRef: capSelectedTx || '—',
                      amount: formatCurrency(Number(capAmount || 0), currencySymbol),
                    })}
              </div>

              <label style={{ display: 'flex', alignItems: 'center', gap: '8px', fontSize: '0.875rem' }}>
                <input
                  type="checkbox"
                  checked={capConfirmed}
                  onChange={(e) => setCapConfirmed(e.target.checked)}
                />
                <span>{t('accounting.fixedAssets.capitalization.confirmCheckbox')}</span>
              </label>

              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '8px', marginTop: '4px' }}>
                <button type="button" className="btn-secondary" onClick={() => setCapAsset(null)}>
                  {t('accounting.fixedAssets.actions.cancel')}
                </button>
                <button
                  type="submit"
                  className="btn-primary"
                  style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
                  disabled={
                    saving ||
                    !capConfirmed ||
                    (capSourceType === 'DIRECT_ACQUISITION' ? !capFundingAccountId : !capSelectedTx)
                  }
                >
                  {saving
                    ? t('accounting.fixedAssets.actions.saving')
                    : t('accounting.fixedAssets.actions.confirmCapitalize')}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
      {/* DEPRECIATION SCHEDULE MODAL */}
      {schedAsset && (
        <div className="modal-overlay" role="dialog" aria-modal="true" aria-label={t('accounting.fixedAssets.modal.depreciationSchedule')}>
          <div className="modal-content" style={{ maxWidth: '860px', width: '96%', maxHeight: '90vh', overflowY: 'auto' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '10px' }}>
              <h3 style={{ margin: 0 }}>
                {t('accounting.fixedAssets.modal.depreciationSchedule')} — {schedAsset.assetCode} ({schedAsset.name})
              </h3>
              <button type="button" className="btn-secondary" onClick={() => setSchedAsset(null)}>
                {t('accounting.fixedAssets.actions.close')}
              </button>
            </div>

            {/* General accounting depreciation disclaimer */}
            <div
              role="note"
              style={{
                padding: '8px 12px',
                borderRadius: '6px',
                backgroundColor: '#fff7ed',
                border: '1px solid #fdba74',
                color: '#9a3412',
                fontSize: '0.82rem',
                marginBottom: '12px',
              }}
            >
              {t('accounting.fixedAssets.schedule.disclaimer')}
            </div>

            {/* Summary grid */}
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, minmax(0, 1fr))', gap: '8px', marginBottom: '12px', fontSize: '0.85rem' }}>
              <div style={{ padding: '8px', backgroundColor: '#f9fafb', borderRadius: '6px' }}>
                <div style={{ color: '#6b7280' }}>{t('accounting.fixedAssets.fields.method')}</div>
                <strong>{schedSummary?.method || schedAsset.depreciationMethod}</strong>
                {(schedSummary?.method || schedAsset.depreciationMethod) === 'WDV' && (schedSummary?.wdvAnnualRate ?? schedAsset.wdvAnnualRate) != null && (
                  <span> ({schedSummary?.wdvAnnualRate ?? schedAsset.wdvAnnualRate}%)</span>
                )}
              </div>
              <div style={{ padding: '8px', backgroundColor: '#f9fafb', borderRadius: '6px' }}>
                <div style={{ color: '#6b7280' }}>{t('accounting.fixedAssets.fields.usefulLifeMonths')}</div>
                <strong>{schedSummary?.usefulLifeMonths ?? schedAsset.usefulLifeMonths}</strong>
              </div>
              <div style={{ padding: '8px', backgroundColor: '#f9fafb', borderRadius: '6px' }}>
                <div style={{ color: '#6b7280' }}>{t('accounting.fixedAssets.fields.residualValue')}</div>
                <strong>{formatCurrency(schedSummary?.residualValue ?? schedAsset.residualValue, currencySymbol)}</strong>
              </div>
              <div style={{ padding: '8px', backgroundColor: '#f9fafb', borderRadius: '6px' }}>
                <div style={{ color: '#6b7280' }}>{t('accounting.fixedAssets.schedule.version')}</div>
                <strong>v{schedSummary?.activeScheduleVersion ?? 0}</strong>
                {schedIsPreview && (
                  <span style={{ marginLeft: '6px', color: '#c2410c', fontSize: '0.75rem' }}>
                    {t('accounting.fixedAssets.schedule.previewBadge')}
                  </span>
                )}
              </div>
              <div style={{ padding: '8px', backgroundColor: '#f9fafb', borderRadius: '6px' }}>
                <div style={{ color: '#6b7280' }}>{t('accounting.fixedAssets.schedule.totalPlanned')}</div>
                <strong>{formatCurrency(schedSummary?.totalPlannedDepreciation ?? 0, currencySymbol)}</strong>
              </div>
              <div style={{ padding: '8px', backgroundColor: '#f9fafb', borderRadius: '6px' }}>
                <div style={{ color: '#6b7280' }}>{t('accounting.fixedAssets.schedule.remainingNbv')}</div>
                <strong>{formatCurrency(schedSummary?.remainingNbv ?? schedAsset.netBookValue, currencySymbol)}</strong>
              </div>
            </div>

            {/* Generation Controls (OWNER/ADMIN only) */}
            {canManage && (
              <div style={{ display: 'flex', gap: '10px', alignItems: 'flex-end', flexWrap: 'wrap', marginBottom: '12px' }}>
                <label style={{ display: 'flex', flexDirection: 'column', gap: '4px', fontSize: '0.85rem' }}>
                  <span>{t('accounting.fixedAssets.schedule.endDate')}</span>
                  <input type="date" value={schedEndDate} onChange={(e) => setSchedEndDate(e.target.value)} />
                </label>
                <button
                  type="button"
                  className="btn-secondary"
                  disabled={saving || !schedEndDate}
                  onClick={() => handleGenerateSchedule(true)}
                >
                  {t('accounting.fixedAssets.actions.previewSchedule')}
                </button>
                <button
                  type="button"
                  className="btn-primary"
                  style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
                  disabled={saving || !schedEndDate}
                  onClick={() => handleGenerateSchedule(false)}
                >
                  {saving ? t('accounting.fixedAssets.actions.saving') : t('accounting.fixedAssets.actions.saveSchedule')}
                </button>
              </div>
            )}

            {schedLines.length === 0 ? (
              <div style={{ padding: '20px', textAlign: 'center', color: '#6b7280', backgroundColor: '#f9fafb', borderRadius: '6px' }}>
                {t('accounting.fixedAssets.schedule.empty')}
              </div>
            ) : (
              <div style={{ overflowX: 'auto', border: '1px solid #e5e7eb', borderRadius: '8px' }}>
                <table className="data-table" style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.85rem' }}>
                  <thead>
                    <tr style={{ backgroundColor: '#f9fafb', textAlign: 'left' }}>
                      {canManage && <th style={{ padding: '8px 10px' }} />}
                      <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.schedule.period')}</th>
                      <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.schedule.startDate')}</th>
                      <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.schedule.endDateCol')}</th>
                      <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.schedule.openingNbv')}</th>
                      <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.schedule.depreciation')}</th>
                      <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.schedule.closingAccum')}</th>
                      <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.schedule.closingNbv')}</th>
                      <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.fields.status')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {schedLines.map((line) => (
                      <tr key={`${line.scheduleVersion}-${line.periodNumber}`} style={{ borderTop: '1px solid #e5e7eb' }}>
                        {canManage && (
                          <td style={{ padding: '8px 10px' }}>
                            {line.status === 'PLANNED' && line.id && !schedIsPreview && (
                              <input
                                type="checkbox"
                                aria-label={`Select period ${line.periodNumber}`}
                                checked={selectedScheduleIds.includes(line.id)}
                                onChange={() => toggleScheduleLine(line.id!)}
                              />
                            )}
                          </td>
                        )}
                        <td style={{ padding: '8px 10px' }}>#{line.periodNumber} (v{line.scheduleVersion})</td>
                        <td style={{ padding: '8px 10px' }}>{line.periodStartDate}</td>
                        <td style={{ padding: '8px 10px' }}>{line.periodEndDate}</td>
                        <td style={{ padding: '8px 10px', textAlign: 'right' }}>{formatCurrency(line.openingNbv, currencySymbol)}</td>
                        <td style={{ padding: '8px 10px', textAlign: 'right', fontWeight: 600 }}>
                          {formatCurrency(line.depreciationAmount, currencySymbol)}
                        </td>
                        <td style={{ padding: '8px 10px', textAlign: 'right' }}>
                          {formatCurrency(line.closingAccumulatedDepreciation, currencySymbol)}
                        </td>
                        <td style={{ padding: '8px 10px', textAlign: 'right' }}>{formatCurrency(line.closingNbv, currencySymbol)}</td>
                        <td style={{ padding: '8px 10px' }}>{t(`accounting.fixedAssets.schedule.status.${line.status}`)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}

            {/* Posting Controls (OWNER/ADMIN) */}
            {canManage && selectedScheduleIds.length > 0 && (
              <div style={{ marginTop: '14px', padding: '12px', borderRadius: '8px', border: '1px solid #e5e7eb', backgroundColor: '#f9fafb', display: 'flex', flexDirection: 'column', gap: '10px' }}>
                <div style={{ display: 'flex', gap: '10px', alignItems: 'flex-end', flexWrap: 'wrap' }}>
                  <label style={{ display: 'flex', flexDirection: 'column', gap: '4px', fontSize: '0.85rem' }}>
                    <span>{t('accounting.fixedAssets.posting.date')}</span>
                    <input type="date" value={postDate} onChange={(e) => setPostDate(e.target.value)} />
                  </label>
                  <button
                    type="button"
                    className="btn-secondary"
                    disabled={saving}
                    onClick={handlePreviewPosting}
                  >
                    {t('accounting.fixedAssets.posting.previewBtn')}
                  </button>
                </div>

                {postPreview && (
                  <div style={{ padding: '10px', borderRadius: '6px', backgroundColor: '#fff7ed', border: '1px solid #fdba74', fontSize: '0.85rem', display: 'flex', flexDirection: 'column', gap: '6px' }}>
                    <strong>{t('accounting.fixedAssets.posting.previewTitle')}</strong>
                    <div>
                      <strong>{t('accounting.fixedAssets.posting.total')}:</strong>{' '}
                      {formatCurrency(postPreview.totalDepreciation, currencySymbol)} |{' '}
                      <strong>{t('accounting.fixedAssets.posting.date')}:</strong> {postPreview.postingDate}
                      {postPreview.accountingPeriodName && (
                        <> | <strong>{t('accounting.fixedAssets.posting.period')}:</strong> {postPreview.accountingPeriodName}</>
                      )}
                    </div>
                    {postPreview.lines.length > 0 && (
                      <div>
                        <strong>{t('accounting.fixedAssets.posting.debitAccount')}:</strong> {postPreview.lines[0].debitAccountName} |{' '}
                        <strong>{t('accounting.fixedAssets.posting.creditAccount')}:</strong> {postPreview.lines[0].creditAccountName}
                      </div>
                    )}
                    <label style={{ display: 'flex', alignItems: 'center', gap: '8px', marginTop: '4px' }}>
                      <input
                        type="checkbox"
                        checked={postConfirmed}
                        onChange={(e) => setPostConfirmed(e.target.checked)}
                      />
                      <span>{t('accounting.fixedAssets.posting.confirmCheckbox')}</span>
                    </label>
                    <div>
                      <button
                        type="button"
                        className="btn-primary"
                        style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
                        disabled={saving || !postConfirmed}
                        onClick={handleConfirmPostDepreciation}
                      >
                        {t('accounting.fixedAssets.posting.confirmBtn')}
                      </button>
                    </div>
                  </div>
                )}
              </div>
            )}

            {/* Posting History */}
            {postingsHistory.length > 0 && (
              <div style={{ marginTop: '16px' }}>
                <h4 style={{ margin: '0 0 8px' }}>{t('accounting.fixedAssets.posting.historyTitle')}</h4>
                <div style={{ overflowX: 'auto', border: '1px solid #e5e7eb', borderRadius: '8px' }}>
                  <table className="data-table" style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.83rem' }}>
                    <thead>
                      <tr style={{ backgroundColor: '#f9fafb', textAlign: 'left' }}>
                        <th style={{ padding: '6px 10px' }}>{t('accounting.fixedAssets.schedule.period')}</th>
                        <th style={{ padding: '6px 10px' }}>{t('accounting.fixedAssets.posting.date')}</th>
                        <th style={{ padding: '6px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.schedule.depreciation')}</th>
                        <th style={{ padding: '6px 10px' }}>{t('accounting.fixedAssets.posting.journalRef')}</th>
                        <th style={{ padding: '6px 10px' }}>{t('accounting.fixedAssets.fields.status')}</th>
                        {canManage && <th style={{ padding: '6px 10px', textAlign: 'right' }}>{t('members.actions')}</th>}
                      </tr>
                    </thead>
                    <tbody>
                      {postingsHistory.map((p) => (
                        <tr key={p.scheduleLineId} style={{ borderTop: '1px solid #e5e7eb' }}>
                          <td style={{ padding: '6px 10px' }}>#{p.periodNumber}</td>
                          <td style={{ padding: '6px 10px' }}>{p.postingDate || p.periodEndDate}</td>
                          <td style={{ padding: '6px 10px', textAlign: 'right' }}>{formatCurrency(p.depreciationAmount, currencySymbol)}</td>
                          <td style={{ padding: '6px 10px' }}>{p.journalEntryNumber || p.journalEntryId || '—'}</td>
                          <td style={{ padding: '6px 10px' }}>
                            {t(`accounting.fixedAssets.schedule.status.${p.status}`)}
                            {p.reversalReason && <div style={{ fontSize: '0.75rem', color: '#6b7280' }}>{p.reversalReason}</div>}
                          </td>
                          {canManage && (
                            <td style={{ padding: '6px 10px', textAlign: 'right' }}>
                              {p.status === 'POSTED' && (
                                <button
                                  type="button"
                                  className="btn-secondary"
                                  onClick={() => {
                                    setReversingLineId(p.scheduleLineId);
                                    setReverseReason('');
                                  }}
                                >
                                  {t('accounting.fixedAssets.posting.reverseBtn')}
                                </button>
                              )}
                            </td>
                          )}
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                {reversingLineId && canManage && (
                  <div style={{ marginTop: '10px', padding: '10px', borderRadius: '6px', border: '1px solid #fecaca', backgroundColor: '#fef2f2', display: 'flex', gap: '8px', alignItems: 'center', flexWrap: 'wrap' }}>
                    <input
                      type="text"
                      aria-label={t('accounting.fixedAssets.posting.reverseReason')}
                      placeholder={t('accounting.fixedAssets.posting.reverseReason')}
                      value={reverseReason}
                      onChange={(e) => setReverseReason(e.target.value)}
                      style={{ flex: '1 1 220px', padding: '6px 8px', borderRadius: '6px', border: '1px solid #d1d5db' }}
                    />
                    <button
                      type="button"
                      className="btn-primary"
                      style={{ backgroundColor: '#dc2626', borderColor: '#dc2626' }}
                      disabled={saving || !reverseReason.trim()}
                      onClick={handleConfirmReversePosting}
                    >
                      {t('accounting.fixedAssets.posting.confirmReverseBtn')}
                    </button>
                    <button type="button" className="btn-secondary" onClick={() => setReversingLineId(null)}>
                      {t('accounting.fixedAssets.actions.cancel')}
                    </button>
                  </div>
                )}
              </div>
            )}
          </div>
        </div>
      )}
      {/* DISPOSALS REGISTER SECTION */}
      {subTab === 'disposals' && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}>
          <div style={{ display: 'flex', gap: '10px', alignItems: 'center' }}>
            <select
              aria-label={t('accounting.fixedAssets.disposal.type')}
              value={disposalFilterType}
              onChange={(e) => {
                setDisposalFilterType(e.target.value);
                setDisposalPageNum(0);
              }}
              style={{ padding: '8px 10px', borderRadius: '6px', border: '1px solid #d1d5db' }}
            >
              <option value="">{t('accounting.fixedAssets.disposal.allTypes')}</option>
              <option value="SALE">{t('accounting.fixedAssets.disposal.type.SALE')}</option>
              <option value="WRITE_OFF">{t('accounting.fixedAssets.disposal.type.WRITE_OFF')}</option>
            </select>
          </div>

          {disposalsPage.content.length === 0 ? (
            <div style={{ padding: '24px', textAlign: 'center', color: '#6b7280', backgroundColor: '#f9fafb', borderRadius: '8px', border: '1px solid #e5e7eb' }}>
              {t('accounting.fixedAssets.disposal.empty')}
            </div>
          ) : (
            <div style={{ overflowX: 'auto', border: '1px solid #e5e7eb', borderRadius: '8px' }}>
              <table className="data-table" style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.875rem' }}>
                <thead>
                  <tr style={{ backgroundColor: '#f9fafb', textAlign: 'left' }}>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.fields.assetCode')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.disposal.type')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.disposal.date')}</th>
                    <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.disposal.nbv')}</th>
                    <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.disposal.proceeds')}</th>
                    <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('accounting.fixedAssets.disposal.gainLoss')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.posting.journalRef')}</th>
                    <th style={{ padding: '8px 10px' }}>{t('accounting.fixedAssets.fields.status')}</th>
                    {canManage && <th style={{ padding: '8px 10px', textAlign: 'right' }}>{t('members.actions')}</th>}
                  </tr>
                </thead>
                <tbody>
                  {disposalsPage.content.map((d) => (
                    <tr key={d.id} style={{ borderTop: '1px solid #e5e7eb' }}>
                      <td style={{ padding: '8px 10px', fontWeight: 600 }}>
                        {d.assetCode} — {d.assetName}
                      </td>
                      <td style={{ padding: '8px 10px' }}>{t(`accounting.fixedAssets.disposal.type.${d.disposalType}`)}</td>
                      <td style={{ padding: '8px 10px' }}>{d.disposalDate}</td>
                      <td style={{ padding: '8px 10px', textAlign: 'right' }}>{formatCurrency(d.netBookValue, currencySymbol)}</td>
                      <td style={{ padding: '8px 10px', textAlign: 'right' }}>{formatCurrency(d.proceedsAmount, currencySymbol)}</td>
                      <td style={{ padding: '8px 10px', textAlign: 'right' }}>{formatCurrency(d.gainLossAmount, currencySymbol)}</td>
                      <td style={{ padding: '8px 10px' }}>{d.journalEntryNumber || d.journalEntryId}</td>
                      <td style={{ padding: '8px 10px' }}>
                        {t(`accounting.fixedAssets.schedule.status.${d.status}`)}
                        {d.reversalReason && <div style={{ fontSize: '0.75rem', color: '#6b7280' }}>{d.reversalReason}</div>}
                      </td>
                      {canManage && (
                        <td style={{ padding: '8px 10px', textAlign: 'right' }}>
                          {d.status === 'POSTED' && (
                            <button
                              type="button"
                              className="btn-secondary"
                              onClick={() => {
                                setReversingDisposalId(d.id);
                                setReverseDisposalReason('');
                              }}
                            >
                              {t('accounting.fixedAssets.posting.reverseBtn')}
                            </button>
                          )}
                        </td>
                      )}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {reversingDisposalId && canManage && (
            <div style={{ padding: '10px', borderRadius: '6px', border: '1px solid #fecaca', backgroundColor: '#fef2f2', display: 'flex', gap: '8px', alignItems: 'center', flexWrap: 'wrap' }}>
              <input
                type="text"
                aria-label={t('accounting.fixedAssets.posting.reverseReason')}
                placeholder={t('accounting.fixedAssets.posting.reverseReason')}
                value={reverseDisposalReason}
                onChange={(e) => setReverseDisposalReason(e.target.value)}
                style={{ flex: '1 1 220px', padding: '6px 8px', borderRadius: '6px', border: '1px solid #d1d5db' }}
              />
              <button
                type="button"
                className="btn-primary"
                style={{ backgroundColor: '#dc2626', borderColor: '#dc2626' }}
                disabled={saving || !reverseDisposalReason.trim()}
                onClick={handleConfirmReverseDisposal}
              >
                {t('accounting.fixedAssets.posting.confirmReverseBtn')}
              </button>
              <button type="button" className="btn-secondary" onClick={() => setReversingDisposalId(null)}>
                {t('accounting.fixedAssets.actions.cancel')}
              </button>
            </div>
          )}
        </div>
      )}

      {/* REPORTS & EXPORTS SECTION */}
      {subTab === 'reports' && (
        <FixedAssetReportsView
          organizationId={organizationId}
          currencySymbol={currencySymbol}
          categories={categories}
        />
      )}

      {/* ASSET DISPOSAL MODAL */}
      {disposingAsset && (
        <div className="modal-overlay" role="dialog" aria-modal="true" aria-label={t('accounting.fixedAssets.disposal.modalTitle')}>
          <div className="modal-content" style={{ maxWidth: '720px', width: '96%', maxHeight: '90vh', overflowY: 'auto' }}>
            <h3 style={{ marginTop: 0 }}>
              {t('accounting.fixedAssets.disposal.modalTitle')} — {disposingAsset.assetCode}
            </h3>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2, minmax(0, 1fr))', gap: '12px' }}>
              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.disposal.type')} *</span>
                <select
                  value={disposalType}
                  onChange={(e) => {
                    setDisposalType(e.target.value as DisposalType);
                    setDisposalPreview(null);
                  }}
                >
                  <option value="SALE">{t('accounting.fixedAssets.disposal.type.SALE')}</option>
                  <option value="WRITE_OFF">{t('accounting.fixedAssets.disposal.type.WRITE_OFF')}</option>
                </select>
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <span>{t('accounting.fixedAssets.disposal.date')} *</span>
                <input
                  type="date"
                  value={disposalDate}
                  onChange={(e) => {
                    setDisposalDate(e.target.value);
                    setDisposalPreview(null);
                  }}
                />
              </label>

              {disposalType === 'SALE' && (
                <>
                  <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                    <span>{t('accounting.fixedAssets.disposal.proceeds')}</span>
                    <input
                      type="number"
                      step="0.01"
                      min="0"
                      value={disposalProceeds}
                      onChange={(e) => {
                        setDisposalProceeds(e.target.value);
                        setDisposalPreview(null);
                      }}
                    />
                  </label>

                  <label style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                    <span>{t('accounting.fixedAssets.disposal.proceedsAccount')}</span>
                    <select
                      value={disposalProceedsAccountId}
                      onChange={(e) => {
                        setDisposalProceedsAccountId(e.target.value);
                        setDisposalPreview(null);
                      }}
                    >
                      <option value="">{t('accounting.fixedAssets.fields.selectAccount')}</option>
                      {assetAccounts.map((a) => (
                        <option key={a.id} value={a.id}>
                          {a.accountCode} — {a.accountName}
                        </option>
                      ))}
                    </select>
                  </label>
                </>
              )}

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px', gridColumn: '1 / -1' }}>
                <span>{t('accounting.fixedAssets.disposal.gainLossAccount')}</span>
                <select
                  value={disposalGainLossAccountId}
                  onChange={(e) => {
                    setDisposalGainLossAccountId(e.target.value);
                    setDisposalPreview(null);
                  }}
                >
                  <option value="">{t('accounting.fixedAssets.disposal.categoryDefault')}</option>
                  {disposalAccounts.map((a) => (
                    <option key={a.id} value={a.id}>
                      {a.accountCode} — {a.accountName}
                    </option>
                  ))}
                </select>
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px', gridColumn: '1 / -1' }}>
                <span>{t('accounting.fixedAssets.disposal.reason')} *</span>
                <input
                  type="text"
                  value={disposalReason}
                  onChange={(e) => setDisposalReason(e.target.value)}
                />
              </label>

              <label style={{ display: 'flex', flexDirection: 'column', gap: '4px', gridColumn: '1 / -1' }}>
                <span>{t('accounting.fixedAssets.disposal.notes')}</span>
                <textarea rows={2} value={disposalNotes} onChange={(e) => setDisposalNotes(e.target.value)} />
              </label>
            </div>

            {disposalPreview && (
              <div style={{ marginTop: '12px', padding: '10px', borderRadius: '8px', backgroundColor: '#fff7ed', border: '1px solid #fdba74', fontSize: '0.85rem', display: 'flex', flexDirection: 'column', gap: '8px' }}>
                <strong>{t('accounting.fixedAssets.disposal.previewTitle')}</strong>
                <div>
                  <strong>{t('accounting.fixedAssets.fields.cost')}:</strong> {formatCurrency(disposalPreview.assetCost, currencySymbol)} |{' '}
                  <strong>{t('accounting.fixedAssets.fields.accumDepr')}:</strong> {formatCurrency(disposalPreview.accumulatedDepreciation, currencySymbol)} |{' '}
                  <strong>{t('accounting.fixedAssets.disposal.nbv')}:</strong> {formatCurrency(disposalPreview.netBookValue, currencySymbol)} |{' '}
                  <strong>{t('accounting.fixedAssets.disposal.proceeds')}:</strong> {formatCurrency(disposalPreview.proceedsAmount, currencySymbol)} |{' '}
                  <strong>{t('accounting.fixedAssets.disposal.gainLoss')}:</strong> {formatCurrency(disposalPreview.gainLossAmount, currencySymbol)}
                </div>
                <table className="data-table" style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.8rem', backgroundColor: '#ffffff' }}>
                  <thead>
                    <tr style={{ backgroundColor: '#f9fafb', textAlign: 'left' }}>
                      <th style={{ padding: '4px 8px' }}>Account</th>
                      <th style={{ padding: '4px 8px', textAlign: 'right' }}>Debit</th>
                      <th style={{ padding: '4px 8px', textAlign: 'right' }}>Credit</th>
                    </tr>
                  </thead>
                  <tbody>
                    {disposalPreview.journalLines.map((jl, idx) => (
                      <tr key={idx} style={{ borderTop: '1px solid #e5e7eb' }}>
                        <td style={{ padding: '4px 8px' }}>{jl.accountName}</td>
                        <td style={{ padding: '4px 8px', textAlign: 'right' }}>{formatCurrency(jl.debitAmount, currencySymbol)}</td>
                        <td style={{ padding: '4px 8px', textAlign: 'right' }}>{formatCurrency(jl.creditAmount, currencySymbol)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                <label style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                  <input
                    type="checkbox"
                    checked={disposalConfirmed}
                    onChange={(e) => setDisposalConfirmed(e.target.checked)}
                  />
                  <span>{t('accounting.fixedAssets.disposal.confirmCheckbox')}</span>
                </label>
              </div>
            )}

            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '8px', marginTop: '14px' }}>
              <button type="button" className="btn-secondary" onClick={() => setDisposingAsset(null)}>
                {t('accounting.fixedAssets.actions.cancel')}
              </button>
              <button
                type="button"
                className="btn-secondary"
                disabled={saving || !disposalDate || !disposalReason.trim()}
                onClick={handlePreviewDisposal}
              >
                {t('accounting.fixedAssets.disposal.previewBtn')}
              </button>
              <button
                type="button"
                className="btn-primary"
                style={{ backgroundColor: '#FF6600', borderColor: '#FF6600' }}
                disabled={saving || !disposalPreview || !disposalConfirmed}
                onClick={handleConfirmDisposal}
              >
                {t('accounting.fixedAssets.disposal.confirmBtn')}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
