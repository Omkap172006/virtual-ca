import React, { useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { ChartOfAccount, Customer, Supplier } from '../../types/accounting';
import {
  GstCalculationResponse,
  GstDebitAdjustmentMode,
  GstDocumentLineRequest,
  GstDocumentRequest,
  GstDocumentResponse,
  GstDocumentType,
  GstHsnSacCode,
  GstOriginalDocumentOption,
  GstReturnableLineResponse,
  GstSupplyCategory,
  GstTaxRate,
  PaginatedGstOriginalDocuments,
} from '../../types/gst';
import {
  InventoryItem,
  InventorySettings,
  InventoryUnit,
  InventoryUnitConversion,
  InventoryWarehouse,
  StockBalance,
} from '../../types/inventory';

interface GstDocumentFormProps {
  initialDocument: GstDocumentResponse | null;
  defaultDocumentType?: GstDocumentType;
  customers: Customer[];
  suppliers: Supplier[];
  accounts: ChartOfAccount[];
  taxRates: GstTaxRate[];
  hsnCodes: GstHsnSacCode[];
  onFetchEligibleOriginals: (params: {
    documentType: GstDocumentType;
    partyId?: string;
    search?: string;
    page?: number;
    size?: number;
  }) => Promise<PaginatedGstOriginalDocuments>;
  onFetchDocumentById?: (id: string) => Promise<GstDocumentResponse>;
  onFetchReturnableLines?: (originalDocumentId: string, excludeDocumentId?: string) => Promise<GstReturnableLineResponse[]>;
  inventoryItems?: InventoryItem[];
  inventoryItemsTotalPages?: number;
  inventoryWarehouses?: InventoryWarehouse[];
  inventoryUnits?: InventoryUnit[];
  inventoryUnitConversions?: InventoryUnitConversion[];
  inventorySettings?: InventorySettings | null;
  inventoryError?: string | null;
  onSearchInventoryItems?: (searchTerm: string) => Promise<InventoryItem[]>;
  onFetchStockBalance?: (itemId: string, warehouseId: string) => Promise<StockBalance | null>;
  onRetryInventoryMasters?: () => void;
  orgStateCode?: string;
  onCalculatePreview: (payload: GstDocumentRequest) => Promise<GstCalculationResponse>;
  onSaveDraft: (payload: GstDocumentRequest) => Promise<void>;
  onUpdateDraft: (id: string, payload: GstDocumentRequest) => Promise<void>;
  onCancelForm: () => void;
}

const DOC_TYPES: GstDocumentType[] = [
  'SALES_INVOICE',
  'PURCHASE_BILL',
  'SALES_CREDIT_NOTE',
  'PURCHASE_CREDIT_NOTE',
  'SALES_DEBIT_NOTE',
  'PURCHASE_DEBIT_NOTE',
];

const isSalesType = (t: GstDocumentType): boolean =>
  t === 'SALES_INVOICE' || t === 'SALES_CREDIT_NOTE' || t === 'SALES_DEBIT_NOTE';

const isCreditOrDebitNote = (t: GstDocumentType): boolean =>
  t === 'SALES_CREDIT_NOTE' ||
  t === 'PURCHASE_CREDIT_NOTE' ||
  t === 'SALES_DEBIT_NOTE' ||
  t === 'PURCHASE_DEBIT_NOTE';

const SUPPLY_CATEGORIES: GstSupplyCategory[] = [
  'TAXABLE',
  'ZERO_RATED_EXPORT',
  'ZERO_RATED_SEZ',
  'NIL_RATED',
  'EXEMPT',
  'NON_GST',
];

const createEmptyLine = (defaultAccountId = ''): GstDocumentLineRequest => ({
  description: '',
  hsnSacCode: '',
  quantity: 1,
  unitPrice: 0,
  discountAmount: 0,
  taxRateId: null,
  accountId: defaultAccountId,
  itcEligible: true,
  supplyCategory: 'TAXABLE',
});

export const GstDocumentForm: React.FC<GstDocumentFormProps> = ({
  initialDocument,
  defaultDocumentType = 'SALES_INVOICE',
  customers,
  suppliers,
  accounts,
  taxRates,
  hsnCodes,
  onFetchEligibleOriginals,
  onFetchDocumentById,
  onFetchReturnableLines,
  inventoryItems = [],
  inventoryItemsTotalPages = 0,
  inventoryWarehouses = [],
  inventoryUnits = [],
  inventoryUnitConversions = [],
  inventorySettings = null,
  inventoryError = null,
  onSearchInventoryItems,
  onFetchStockBalance,
  onRetryInventoryMasters,
  orgStateCode = '',
  onCalculatePreview,
  onSaveDraft,
  onUpdateDraft,
  onCancelForm,
}) => {
  const { t } = useTranslation();

  const [documentType, setDocumentType] = useState<GstDocumentType>(
    initialDocument?.documentType || defaultDocumentType
  );
  const [documentDate, setDocumentDate] = useState(
    initialDocument?.documentDate || new Date().toISOString().slice(0, 10)
  );
  const [dueDate, setDueDate] = useState(initialDocument?.dueDate || '');
  const [partyId, setPartyId] = useState(initialDocument?.partyId || '');
  const [supplierStateCode, setSupplierStateCode] = useState(
    initialDocument?.supplierStateCode || orgStateCode
  );
  const [placeOfSupplyStateCode, setPlaceOfSupplyStateCode] = useState(
    initialDocument?.placeOfSupplyStateCode || orgStateCode
  );
  const [reverseCharge, setReverseCharge] = useState(initialDocument?.reverseCharge || false);
  const [originalDocumentId, setOriginalDocumentId] = useState(
    initialDocument?.originalDocumentId || ''
  );
  const [notes, setNotes] = useState(initialDocument?.notes || '');
  const [lines, setLines] = useState<GstDocumentLineRequest[]>(() => {
    if (initialDocument?.lines && initialDocument.lines.length > 0) {
      return initialDocument.lines.map((l) => ({
        description: l.description,
        hsnSacCode: l.hsnSacCode || '',
        quantity: l.quantity,
        unitPrice: l.unitPrice,
        discountAmount: l.discountAmount || 0,
        taxRateId: l.taxRateId || null,
        accountId: l.accountId,
        itcEligible: l.itcEligible,
        supplyCategory: l.supplyCategory || 'TAXABLE',
        itemId: l.itemId || null,
        warehouseId: l.warehouseId || null,
        unitId: l.unitId || null,
        originalDocumentLineId: l.originalDocumentLineId || null,
        debitAdjustmentMode: l.debitAdjustmentMode || null,
      }));
    }
    return [createEmptyLine(accounts[0]?.id || '')];
  });

  const [preview, setPreview] = useState<GstCalculationResponse | null>(null);
  const [calculating, setCalculating] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [origSearch, setOrigSearch] = useState('');
  const [origPage, setOrigPage] = useState(0);
  const [origTotalPages, setOrigTotalPages] = useState(0);
  const [origOptions, setOrigOptions] = useState<GstOriginalDocumentOption[]>([]);
  const [origLoading, setOrigLoading] = useState(false);
  const [origError, setOrigError] = useState<string | null>(null);
  const [preservedOrigOption, setPreservedOrigOption] = useState<GstOriginalDocumentOption | null>(null);

  const [returnableLines, setReturnableLines] = useState<GstReturnableLineResponse[]>([]);
  const [returnableLoading, setReturnableLoading] = useState(false);
  const [returnableError, setReturnableError] = useState<string | null>(null);

  const [itemSearch, setItemSearch] = useState('');
  const [searchedItems, setSearchedItems] = useState<InventoryItem[] | null>(null);
  const [itemSearching, setItemSearching] = useState(false);
  const [stockBalances, setStockBalances] = useState<
    Record<string, { loading: boolean; error?: string; balance?: StockBalance | null }>
  >({});

  useEffect(() => {
    setPreview(null);
  }, [documentType, documentDate, partyId, supplierStateCode, placeOfSupplyStateCode, lines]);

  const salesSide = isSalesType(documentType);
  const partyOptions = useMemo(() => {
    return salesSide
      ? customers.map((c) => ({ id: c.id, name: c.name, gstin: c.gstin }))
      : suppliers.map((s) => ({ id: s.id, name: s.name, gstin: s.gstin }));
  }, [salesSide, customers, suppliers]);

  const activeTaxRates = useMemo(() => taxRates.filter((r) => r.active), [taxRates]);
  const activeHsnCodes = useMemo(() => hsnCodes.filter((h) => h.active), [hsnCodes]);
  const activeAccounts = useMemo(() => accounts.filter((a) => a.isActive !== false), [accounts]);

  const isNoteType = isCreditOrDebitNote(documentType);
  const isCreditNote = documentType === 'PURCHASE_CREDIT_NOTE' || documentType === 'SALES_CREDIT_NOTE';
  const isDebitNote = documentType === 'PURCHASE_DEBIT_NOTE' || documentType === 'SALES_DEBIT_NOTE';
  const isBillOrInvoice = documentType === 'PURCHASE_BILL' || documentType === 'SALES_INVOICE';
  const showInventorySelectors = isBillOrInvoice || isDebitNote;

  const activeWarehouses = useMemo(
    () => inventoryWarehouses.filter((w) => w.active),
    [inventoryWarehouses]
  );
  const activeUnits = useMemo(() => inventoryUnits.filter((u) => u.active), [inventoryUnits]);
  const defaultWarehouseId = useMemo(
    () => activeWarehouses.find((w) => w.default)?.id || activeWarehouses[0]?.id || '',
    [activeWarehouses]
  );

  const availableInventoryItems = useMemo(() => {
    const base = searchedItems !== null ? searchedItems : inventoryItems;
    return base.filter((it) => it.active);
  }, [searchedItems, inventoryItems]);

  const initialLineMetaByItemId = useMemo(() => {
    const map: Record<string, { sku?: string | null; name?: string | null; warehouseCode?: string | null; unitCode?: string | null }> = {};
    if (initialDocument?.lines) {
      for (const l of initialDocument.lines) {
        if (l.itemId) {
          map[l.itemId] = {
            sku: l.itemSku,
            name: l.itemName,
            warehouseCode: l.warehouseCode,
            unitCode: l.unitCode,
          };
        }
      }
    }
    return map;
  }, [initialDocument]);

  useEffect(() => {
    if (!isBillOrInvoice && !isDebitNote) return;
    if (!onSearchInventoryItems) return;
    const trimmed = itemSearch.trim();
    if (!trimmed) {
      setSearchedItems(null);
      return;
    }
    let cancelled = false;
    const timer = window.setTimeout(() => {
      setItemSearching(true);
      onSearchInventoryItems(trimmed)
        .then((res) => {
          if (!cancelled) setSearchedItems(res);
        })
        .catch(() => {
          if (!cancelled) setSearchedItems([]);
        })
        .finally(() => {
          if (!cancelled) setItemSearching(false);
        });
    }, 250);
    return () => {
      cancelled = true;
      window.clearTimeout(timer);
    };
  }, [isBillOrInvoice, isDebitNote, itemSearch, onSearchInventoryItems]);

  useEffect(() => {
    if ((documentType !== 'SALES_INVOICE' && documentType !== 'SALES_DEBIT_NOTE') || !onFetchStockBalance) return;
    for (const l of lines) {
      if (documentType === 'SALES_DEBIT_NOTE' && (l.debitAdjustmentMode || 'VALUE_ONLY') !== 'QUANTITY_ADDITION') continue;
      if (!l.itemId || !l.warehouseId) continue;
      const item =
        availableInventoryItems.find((i) => i.id === l.itemId) ||
        inventoryItems.find((i) => i.id === l.itemId);
      if (item && item.itemType !== 'STOCK') continue;
      const key = `${l.itemId}:${l.warehouseId}`;
      if (stockBalances[key]) continue;
      setStockBalances((prev) => ({ ...prev, [key]: { loading: true } }));
      onFetchStockBalance(l.itemId, l.warehouseId)
        .then((bal) => {
          setStockBalances((prev) => ({ ...prev, [key]: { loading: false, balance: bal } }));
        })
        .catch((err: unknown) => {
          setStockBalances((prev) => ({
            ...prev,
            [key]: {
              loading: false,
              error: err instanceof Error ? err.message : 'Stock check failed',
            },
          }));
        });
    }
  }, [documentType, lines, availableInventoryItems, inventoryItems, stockBalances, onFetchStockBalance]);

  useEffect(() => {
    if ((!isCreditNote && !isDebitNote) || !originalDocumentId || !onFetchReturnableLines) {
      setReturnableLines([]);
      setReturnableError(null);
      setReturnableLoading(false);
      return;
    }
    let cancelled = false;
    setReturnableLoading(true);
    setReturnableError(null);
    const exclId = isCreditNote ? initialDocument?.id : undefined;
    onFetchReturnableLines(originalDocumentId, exclId)
      .then((res) => {
        if (cancelled) return;
        setReturnableLines(Array.isArray(res) ? res : []);
      })
      .catch((err: unknown) => {
        if (cancelled) return;
        setReturnableLines([]);
        setReturnableError(
          err instanceof Error
            ? err.message
            : t('gstDocs.origIneligibleError', 'Original document is no longer eligible')
        );
      })
      .finally(() => {
        if (!cancelled) setReturnableLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [isCreditNote, isDebitNote, originalDocumentId, initialDocument?.id, onFetchReturnableLines, t]);

  useEffect(() => {
    if (!isNoteType) {
      setOrigOptions([]);
      setOrigTotalPages(0);
      setOrigError(null);
      return;
    }
    let cancelled = false;
    setOrigLoading(true);
    setOrigError(null);
    onFetchEligibleOriginals({
      documentType,
      partyId: partyId || undefined,
      search: origSearch.trim() || undefined,
      page: origPage,
      size: 20,
    })
      .then((res) => {
        if (cancelled) return;
        setOrigOptions(Array.isArray(res?.content) ? res.content : []);
        setOrigTotalPages(res?.totalPages ?? 0);
      })
      .catch((err: unknown) => {
        if (cancelled) return;
        setOrigOptions([]);
        setOrigError(err instanceof Error ? err.message : 'Failed to load eligible original documents');
      })
      .finally(() => {
        if (!cancelled) setOrigLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [isNoteType, documentType, partyId, origSearch, origPage, onFetchEligibleOriginals]);

  useEffect(() => {
    if (!isNoteType || !originalDocumentId || !onFetchDocumentById) return;
    if (origOptions.some((o) => o.id === originalDocumentId)) return;
    if (preservedOrigOption?.id === originalDocumentId) return;
    let cancelled = false;
    onFetchDocumentById(originalDocumentId)
      .then((doc) => {
        if (cancelled || !doc) return;
        setPreservedOrigOption({
          id: doc.id,
          documentNumber: doc.documentNumber,
          documentType: doc.documentType,
          partyId: doc.partyId,
          partyName: doc.partyName,
          documentDate: doc.documentDate,
          grandTotal: doc.grandTotal,
        });
      })
      .catch(() => {
        // Ignore if original doc cannot be fetched separately
      });
    return () => {
      cancelled = true;
    };
  }, [isNoteType, originalDocumentId, origOptions, preservedOrigOption, onFetchDocumentById]);

  const eligibleOriginalDocs = useMemo(() => {
    if (
      originalDocumentId &&
      preservedOrigOption &&
      preservedOrigOption.id === originalDocumentId &&
      !origOptions.some((o) => o.id === originalDocumentId)
    ) {
      return [preservedOrigOption, ...origOptions];
    }
    return origOptions;
  }, [origOptions, originalDocumentId, preservedOrigOption]);

  const handlePartyChange = (selectedId: string) => {
    setPartyId(selectedId);
    setOrigPage(0);
    const party = partyOptions.find((p) => p.id === selectedId);
    if (party?.gstin && party.gstin.length >= 2) {
      const partyState = party.gstin.substring(0, 2);
      if (salesSide) {
        setPlaceOfSupplyStateCode(partyState);
      } else {
        setSupplierStateCode(partyState);
      }
    }
  };

  const handleTypeChange = (nextType: GstDocumentType) => {
    setDocumentType(nextType);
    setPartyId('');
    setOriginalDocumentId('');
    setOrigSearch('');
    setOrigPage(0);
    setPreservedOrigOption(null);
    setReturnableLines([]);
    setReturnableError(null);
    if (isSalesType(nextType)) {
      setReverseCharge(false);
      if (orgStateCode) setSupplierStateCode(orgStateCode);
    } else if (orgStateCode) {
      setPlaceOfSupplyStateCode(orgStateCode);
    }
  };

  const updateLine = (idx: number, patch: Partial<GstDocumentLineRequest>) => {
    setLines((prev) => prev.map((line, i) => (i === idx ? { ...line, ...patch } : line)));
  };

  const getSupportedUnitsForItem = (item?: InventoryItem): InventoryUnit[] => {
    if (!item) return [];
    const allowedIds = new Set<string>([item.baseUnitId]);
    for (const c of inventoryUnitConversions) {
      if (c.toUnitId === item.baseUnitId) allowedIds.add(c.fromUnitId);
      if (c.fromUnitId === item.baseUnitId) allowedIds.add(c.toUnitId);
    }
    return activeUnits.filter((u) => allowedIds.has(u.id));
  };

  const handleItemSelect = (idx: number, selectedItemId: string) => {
    if (!selectedItemId) {
      updateLine(idx, {
        itemId: null,
        warehouseId: null,
        unitId: null,
        ...(isDebitNote ? { debitAdjustmentMode: 'VALUE_ONLY' as GstDebitAdjustmentMode } : {}),
      });
      return;
    }
    const item =
      availableInventoryItems.find((i) => i.id === selectedItemId) ||
      inventoryItems.find((i) => i.id === selectedItemId);
    if (!item) return;

    const currentLine = lines[idx];
    const isStock = item.itemType === 'STOCK';
    const nextDebitMode: GstDebitAdjustmentMode | null = isDebitNote
      ? isStock && currentLine.debitAdjustmentMode === 'QUANTITY_ADDITION'
        ? 'QUANTITY_ADDITION'
        : 'VALUE_ONLY'
      : null;
    const isPurchaseSide = documentType === 'PURCHASE_BILL' || documentType === 'PURCHASE_DEBIT_NOTE';

    let candidateAccountId: string | null | undefined = null;
    if (documentType === 'PURCHASE_BILL') {
      candidateAccountId = isStock
        ? item.inventoryAccountId || inventorySettings?.defaultInventoryAccountId
        : item.purchaseAccountId;
    } else if (documentType === 'PURCHASE_DEBIT_NOTE') {
      candidateAccountId =
        isStock && nextDebitMode === 'QUANTITY_ADDITION'
          ? item.inventoryAccountId || inventorySettings?.defaultInventoryAccountId
          : item.purchaseAccountId;
    } else if (documentType === 'SALES_INVOICE' || documentType === 'SALES_DEBIT_NOTE') {
      candidateAccountId = item.salesAccountId;
    }
    const validAccountId =
      candidateAccountId && activeAccounts.some((a) => a.id === candidateAccountId)
        ? candidateAccountId
        : currentLine.accountId;

    const validTaxRateId =
      item.defaultTaxRateId && activeTaxRates.some((r) => r.id === item.defaultTaxRateId)
        ? item.defaultTaxRateId
        : currentLine.taxRateId;

    const defaultPrice = isPurchaseSide ? item.purchasePrice : item.sellingPrice;

    const needsWarehouse = isStock && (!isDebitNote || nextDebitMode === 'QUANTITY_ADDITION');

    updateLine(idx, {
      itemId: item.id,
      warehouseId: needsWarehouse ? defaultWarehouseId || null : null,
      unitId: item.baseUnitId,
      debitAdjustmentMode: nextDebitMode,
      description: item.description || item.name,
      hsnSacCode: item.hsnSacCode || currentLine.hsnSacCode || '',
      taxRateId: validTaxRateId ?? null,
      unitPrice: Number(defaultPrice ?? currentLine.unitPrice),
      accountId: validAccountId,
    });
  };

  const handleDebitModeChange = (idx: number, nextMode: GstDebitAdjustmentMode) => {
    const currentLine = lines[idx];
    const item = currentLine.itemId
      ? availableInventoryItems.find((i) => i.id === currentLine.itemId) ||
        inventoryItems.find((i) => i.id === currentLine.itemId)
      : undefined;
    const isStock = item?.itemType === 'STOCK';

    if (nextMode === 'VALUE_ONLY') {
      let nextAccId = currentLine.accountId;
      if (
        documentType === 'PURCHASE_DEBIT_NOTE' &&
        isStock &&
        item?.purchaseAccountId &&
        activeAccounts.some((a) => a.id === item.purchaseAccountId)
      ) {
        nextAccId = item.purchaseAccountId;
      }
      updateLine(idx, {
        debitAdjustmentMode: 'VALUE_ONLY',
        warehouseId: null,
        accountId: nextAccId,
      });
    } else {
      let nextAccId = currentLine.accountId;
      if (documentType === 'PURCHASE_DEBIT_NOTE' && isStock) {
        const invAcc = item?.inventoryAccountId || inventorySettings?.defaultInventoryAccountId;
        if (invAcc && activeAccounts.some((a) => a.id === invAcc)) {
          nextAccId = invAcc;
        }
      }
      updateLine(idx, {
        debitAdjustmentMode: 'QUANTITY_ADDITION',
        warehouseId: currentLine.warehouseId || defaultWarehouseId || null,
        accountId: nextAccId,
      });
    }
  };

  const handleDebitOrigLineSelect = (idx: number, origLineId: string) => {
    if (!origLineId) {
      updateLine(idx, { originalDocumentLineId: null });
      return;
    }
    const rl = returnableLines.find((r) => r.originalDocumentLineId === origLineId);
    if (!rl) {
      updateLine(idx, { originalDocumentLineId: origLineId });
      return;
    }
    updateLine(idx, {
      originalDocumentLineId: rl.originalDocumentLineId,
      itemId: rl.itemId || lines[idx].itemId || null,
      warehouseId: rl.warehouseId || lines[idx].warehouseId || defaultWarehouseId || null,
      unitId: rl.unitId || lines[idx].unitId || null,
      description: lines[idx].description || rl.description,
      hsnSacCode: lines[idx].hsnSacCode || rl.hsnSacCode || '',
      taxRateId: rl.taxRateId || lines[idx].taxRateId || null,
      unitPrice: Number(rl.unitPrice ?? lines[idx].unitPrice),
      accountId: rl.accountId || lines[idx].accountId,
    });
  };

  const handleHsnSelect = (idx: number, hsnCode: string) => {
    const matched = activeHsnCodes.find((h) => h.code === hsnCode);
    if (matched) {
      updateLine(idx, {
        hsnSacCode: matched.code,
        description: lines[idx].description || matched.description,
        taxRateId: matched.defaultTaxRateId || lines[idx].taxRateId || null,
      });
    } else {
      updateLine(idx, { hsnSacCode: hsnCode });
    }
  };

  const handleOriginalDocChange = (nextOrigId: string) => {
    setOriginalDocumentId(nextOrigId);
    if (nextOrigId && !partyId) {
      const matched = eligibleOriginalDocs.find((d) => d.id === nextOrigId);
      if (matched?.partyId) {
        handlePartyChange(matched.partyId);
      }
    }
  };

  const handleAddReturnLine = (rl: GstReturnableLineResponse) => {
    if (Number(rl.remainingReturnableQuantity) <= 0) return;
    const newLine: GstDocumentLineRequest = {
      description: rl.description,
      hsnSacCode: rl.hsnSacCode || '',
      quantity: Number(rl.remainingReturnableQuantity),
      unitPrice: Number(rl.unitPrice),
      discountAmount: Number(rl.discount || 0),
      taxRateId: rl.taxRateId || null,
      accountId: rl.accountId,
      itcEligible: rl.itcEligible,
      supplyCategory: rl.supplyCategory || 'TAXABLE',
      itemId: rl.itemId || null,
      warehouseId: rl.warehouseId || null,
      unitId: rl.unitId || null,
      originalDocumentLineId: rl.originalDocumentLineId,
    };
    setLines((prev) => {
      const isSingleEmpty =
        prev.length === 1 && !prev[0].description.trim() && !prev[0].originalDocumentLineId;
      return isSingleEmpty ? [newLine] : [...prev, newLine];
    });
  };

  const buildPayload = (): GstDocumentRequest => ({
    documentType,
    documentDate,
    dueDate: dueDate || null,
    partyId,
    supplierStateCode: supplierStateCode.trim() || undefined,
    placeOfSupplyStateCode: placeOfSupplyStateCode.trim() || undefined,
    reverseCharge: salesSide ? false : reverseCharge,
    originalDocumentId: originalDocumentId || null,
    notes: notes.trim() || undefined,
    lines: lines.map((l) => ({
      description: l.description.trim(),
      hsnSacCode: l.hsnSacCode?.trim() || undefined,
      quantity: Number(l.quantity),
      unitPrice: Number(l.unitPrice),
      discountAmount: Number(l.discountAmount || 0),
      taxRateId: l.taxRateId || null,
      accountId: l.accountId,
      itcEligible: salesSide ? true : l.itcEligible !== false,
      supplyCategory: l.supplyCategory || 'TAXABLE',
      itemId: l.itemId || null,
      warehouseId: l.warehouseId || null,
      unitId: l.unitId || null,
      originalDocumentLineId: l.originalDocumentLineId || null,
      debitAdjustmentMode: isDebitNote ? l.debitAdjustmentMode || 'VALUE_ONLY' : null,
    })),
  });

  const validateForm = (): string | null => {
    if (!partyId) return 'Please select a Customer or Supplier.';
    if (!documentDate) return 'Document date is required.';
    if (lines.length === 0) return 'At least one line item is required.';
    for (let i = 0; i < lines.length; i++) {
      const l = lines[i];
      if (!l.description.trim()) return `Line ${i + 1}: description is required.`;
      if (!l.accountId) return `Line ${i + 1}: ledger account is required.`;
      if (Number(l.quantity) <= 0) return `Line ${i + 1}: quantity must be greater than zero.`;
      if (Number(l.unitPrice) < 0) return `Line ${i + 1}: unit price cannot be negative.`;
      if (isBillOrInvoice && l.itemId) {
        const it =
          availableInventoryItems.find((item) => item.id === l.itemId) ||
          inventoryItems.find((item) => item.id === l.itemId);
        if (it?.itemType === 'STOCK' && !l.warehouseId) {
          return t('gstDocs.warehouseRequiredForStock', `Line ${i + 1}: warehouse is required for stock items.`);
        }
      }
      if (isDebitNote && (l.debitAdjustmentMode || 'VALUE_ONLY') === 'QUANTITY_ADDITION') {
        const it = l.itemId
          ? availableInventoryItems.find((item) => item.id === l.itemId) ||
            inventoryItems.find((item) => item.id === l.itemId)
          : undefined;
        if (it && it.itemType !== 'STOCK') {
          return t('gstDocs.qtyAdditionStockOnly', `Line ${i + 1}: additional stock quantity is only supported for STOCK items.`);
        }
        if (!originalDocumentId || !l.originalDocumentLineId) {
          return t('gstDocs.origLineRequiredForQty', `Line ${i + 1}: original document and line are required for additional stock quantity.`);
        }
        if (!l.warehouseId) {
          return t('gstDocs.warehouseRequiredForStock', `Line ${i + 1}: warehouse is required for stock items.`);
        }
      }
      if (l.originalDocumentLineId) {
        const matchedRl = returnableLines.find(
          (rl) => rl.originalDocumentLineId === l.originalDocumentLineId
        );
        if (matchedRl && Number(l.quantity) > Number(matchedRl.remainingReturnableQuantity)) {
          return t(
            'gstDocs.qtyExceedsRemaining',
            `Line ${i + 1}: return quantity exceeds remaining returnable quantity (${matchedRl.remainingReturnableQuantity})`
          );
        }
      }
    }
    return null;
  };

  const handleCalculate = async () => {
    const validationErr = validateForm();
    if (validationErr) {
      setError(validationErr);
      return;
    }
    setError(null);
    setCalculating(true);
    try {
      const res = await onCalculatePreview(buildPayload());
      setPreview(res);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to calculate GST preview');
    } finally {
      setCalculating(false);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const validationErr = validateForm();
    if (validationErr) {
      setError(validationErr);
      return;
    }
    setError(null);
    setSaving(true);
    try {
      const payload = buildPayload();
      if (initialDocument) {
        await onUpdateDraft(initialDocument.id, payload);
      } else {
        await onSaveDraft(payload);
      }
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to save GST document');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="content-card" style={{ marginBottom: '20px' }}>
      <h3>
        {initialDocument
          ? t('gstDocs.editTitle', 'Edit Draft GST Document')
          : t('gstDocs.createTitle', 'Create GST Document')}
      </h3>

      {error && (
        <div className="message error" role="alert">
          {error}
        </div>
      )}

      <form onSubmit={handleSubmit} className="org-form" noValidate>
        <div className="form-row">
          <div className="form-group">
            <label htmlFor="doc-type">{t('gstDocs.docType', 'Document Type')} *</label>
            <select
              id="doc-type"
              value={documentType}
              onChange={(e) => handleTypeChange(e.target.value as GstDocumentType)}
            >
              {DOC_TYPES.map((dt) => (
                <option key={dt} value={dt}>
                  {t(`gstDocs.types.${dt}`, dt)}
                </option>
              ))}
            </select>
          </div>

          <div className="form-group">
            <label htmlFor="doc-party">{t('gstDocs.party', 'Customer / Supplier')} *</label>
            <select id="doc-party" value={partyId} onChange={(e) => handlePartyChange(e.target.value)} required>
              <option value="">{t('gstDocs.selectParty', 'Select Party')}</option>
              {partyOptions.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name} {p.gstin ? `(${p.gstin})` : ''}
                </option>
              ))}
            </select>
          </div>

          <div className="form-group">
            <label htmlFor="doc-date">{t('gstDocs.docDate', 'Date')} *</label>
            <input id="doc-date" type="date" value={documentDate} onChange={(e) => setDocumentDate(e.target.value)} required />
          </div>

          <div className="form-group">
            <label htmlFor="doc-due-date">{t('gstDocs.dueDate', 'Due Date')}</label>
            <input id="doc-due-date" type="date" value={dueDate} onChange={(e) => setDueDate(e.target.value)} />
          </div>
        </div>

        <div className="form-row">
          <div className="form-group">
            <label htmlFor="doc-supp-state">{t('gstDocs.supplierState', 'Supplier State Code')}</label>
            <input
              id="doc-supp-state"
              type="text"
              maxLength={2}
              value={supplierStateCode}
              onChange={(e) => setSupplierStateCode(e.target.value)}
              placeholder="27"
            />
          </div>

          <div className="form-group">
            <label htmlFor="doc-pos-state">{t('gstDocs.posState', 'Place of Supply State Code')}</label>
            <input
              id="doc-pos-state"
              type="text"
              maxLength={2}
              value={placeOfSupplyStateCode}
              onChange={(e) => setPlaceOfSupplyStateCode(e.target.value)}
              placeholder="27"
            />
          </div>

          {isCreditOrDebitNote(documentType) && (
            <div className="form-group" style={{ gridColumn: 'span 2' }}>
              <label htmlFor="doc-orig">{t('gstDocs.originalDoc', 'Original Document (Optional)')}</label>
              <input
                id="doc-orig-search"
                type="search"
                value={origSearch}
                onChange={(e) => {
                  setOrigSearch(e.target.value);
                  setOrigPage(0);
                }}
                placeholder={t('gstDocs.searchOriginalPlaceholder', 'Search original document # or party...')}
                aria-label={t('gstDocs.searchOriginalPlaceholder', 'Search original document # or party...')}
                style={{ marginBottom: '6px' }}
              />
              <select id="doc-orig" value={originalDocumentId} onChange={(e) => handleOriginalDocChange(e.target.value)}>
                <option value="">{t('none', 'None')}</option>
                {eligibleOriginalDocs.map((d) => (
                  <option key={d.id} value={d.id}>
                    {d.documentNumber} — {d.partyName} (₹{Number(d.grandTotal).toFixed(2)})
                  </option>
                ))}
              </select>
              {origLoading && (
                <small style={{ color: '#666' }}>{t('gstDocs.loadingOriginals', 'Loading eligible documents...')}</small>
              )}
              {origError && (
                <small style={{ color: '#b91c1c' }} role="alert">{origError}</small>
              )}
              {!origLoading && !origError && eligibleOriginalDocs.length === 0 && (
                <small style={{ color: '#666' }}>{t('gstDocs.noEligibleOriginals', 'No eligible posted documents found.')}</small>
              )}
              {origTotalPages > 1 && (
                <div style={{ display: 'flex', gap: '8px', marginTop: '4px', alignItems: 'center' }}>
                  <button
                    type="button"
                    className="btn-secondary btn-sm"
                    disabled={origPage <= 0 || origLoading}
                    onClick={() => setOrigPage((p) => Math.max(0, p - 1))}
                  >
                    {t('gstDocs.prevPage', 'Previous')}
                  </button>
                  <button
                    type="button"
                    className="btn-secondary btn-sm"
                    disabled={origPage + 1 >= origTotalPages || origLoading}
                    onClick={() => setOrigPage((p) => p + 1)}
                  >
                    {t('gstDocs.nextPage', 'Next')}
                  </button>
                </div>
              )}
            </div>
          )}

          {!salesSide && (
            <div className="form-group" style={{ display: 'flex', alignItems: 'center', gap: '8px', paddingTop: '24px' }}>
              <input
                id="doc-rcm"
                type="checkbox"
                checked={reverseCharge}
                onChange={(e) => setReverseCharge(e.target.checked)}
                style={{ width: 'auto' }}
              />
              <label htmlFor="doc-rcm" style={{ margin: 0 }}>
                {t('gstDocs.reverseCharge', 'Reverse Charge (RCM)')}
              </label>
            </div>
          )}
        </div>

        {isCreditNote && originalDocumentId && onFetchReturnableLines && (
          <div
            style={{
              marginTop: '14px',
              marginBottom: '14px',
              padding: '12px',
              background: '#fffaf5',
              border: '1px solid #fed7aa',
              borderRadius: '8px',
            }}
          >
            <h4 style={{ margin: '0 0 8px', color: '#9a3412' }}>
              {t('gstDocs.selectOriginalLine', 'Select Original Line to Return')}
            </h4>
            {returnableLoading && (
              <div style={{ color: '#666' }}>{t('gstDocs.loadingReturnable', 'Loading returnable lines...')}</div>
            )}
            {returnableError && (
              <div className="message error" role="alert">
                {returnableError}
              </div>
            )}
            {!returnableLoading && !returnableError && returnableLines.length === 0 && (
              <div style={{ color: '#666' }}>{t('gstDocs.noReturnableLines', 'No returnable lines available.')}</div>
            )}
            {!returnableLoading && returnableLines.length > 0 && (
              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>#</th>
                      <th>{t('gstDocs.description', 'Description')}</th>
                      <th>{t('gstDocs.item', 'Item')}</th>
                      <th>{t('gstDocs.warehouse', 'Warehouse')}</th>
                      <th>{t('gstDocs.unit', 'Unit')}</th>
                      <th>{t('gstDocs.originalQty', 'Original Qty')}</th>
                      <th>{t('gstDocs.returnedQty', 'Previously Returned')}</th>
                      <th>{t('gstDocs.remainingQty', 'Remaining Qty')}</th>
                      <th>{t('gstDocs.unitPrice', 'Unit Price')}</th>
                      {documentType === 'SALES_CREDIT_NOTE' && (
                        <th>{t('gstDocs.originalIssueCost', 'Original Issue Cost')}</th>
                      )}
                      <th>{t('gst.common.actions', 'Actions')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {returnableLines.map((rl) => {
                      const exhausted = Number(rl.remainingReturnableQuantity) <= 0;
                      return (
                        <tr key={rl.originalDocumentLineId} style={exhausted ? { opacity: 0.6 } : undefined}>
                          <td>{rl.lineNumber}</td>
                          <td>{rl.description}</td>
                          <td>{rl.itemSku ? `${rl.itemSku} (${rl.itemName || ''})` : '—'}</td>
                          <td>{rl.warehouseCode || '—'}</td>
                          <td>{rl.unitCode || '—'}</td>
                          <td>{rl.originalQuantity}</td>
                          <td>{rl.returnedQuantity}</td>
                          <td><strong>{rl.remainingReturnableQuantity}</strong></td>
                          <td>₹{Number(rl.unitPrice).toFixed(2)}</td>
                          {documentType === 'SALES_CREDIT_NOTE' && (
                            <td>
                              {rl.originalIssueUnitCost != null
                                ? `₹${Number(rl.originalIssueUnitCost).toFixed(2)}`
                                : '—'}
                            </td>
                          )}
                          <td>
                            {exhausted ? (
                              <span className="badge badge-reversed">
                                {t('gstDocs.fullyReturned', 'Fully Returned')}
                              </span>
                            ) : (
                              <button
                                type="button"
                                className="btn-primary btn-sm"
                                onClick={() => handleAddReturnLine(rl)}
                              >
                                {t('gstDocs.addReturnLine', '+ Add Return Line')}
                              </button>
                            )}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        )}

        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', margin: '16px 0 8px', flexWrap: 'wrap', gap: '8px' }}>
          <h4 style={{ margin: 0 }}>{t('gstDocs.lines', 'Line Items')}</h4>
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px', flexWrap: 'wrap' }}>
            {showInventorySelectors && (inventoryItemsTotalPages > 1 || Boolean(onSearchInventoryItems)) && (inventoryItems.length > 0 || inventoryItemsTotalPages > 1) && (
              <input
                type="search"
                aria-label={t('gstDocs.searchItemPlaceholder', 'Search inventory items...')}
                placeholder={t('gstDocs.searchItemPlaceholder', 'Search inventory items...')}
                value={itemSearch}
                onChange={(e) => setItemSearch(e.target.value)}
                style={{ width: '210px', padding: '4px 8px' }}
              />
            )}
            {itemSearching && (
              <small style={{ color: '#666' }}>{t('gstDocs.loadingItems', 'Searching items...')}</small>
            )}
            <button
              type="button"
              className="btn-secondary btn-sm"
              onClick={() => setLines((prev) => [...prev, createEmptyLine(activeAccounts[0]?.id || '')])}
            >
              {t('gstDocs.addLine', '+ Add Line')}
            </button>
          </div>
        </div>

        {showInventorySelectors && inventoryError && (
          <div className="message error" role="alert" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '8px' }}>
            <span>{inventoryError}</span>
            {onRetryInventoryMasters && (
              <button type="button" className="btn-secondary btn-sm" onClick={onRetryInventoryMasters}>
                {t('gstDocs.retry', 'Retry')}
              </button>
            )}
          </div>
        )}

        <div className="table-responsive">
          <table className="data-table">
            <thead>
              <tr>
                {isDebitNote && <th>{t('gstDocs.adjustmentMode', 'Adjustment Mode')}</th>}
                {showInventorySelectors && <th>{t('gstDocs.item', 'Item')}</th>}
                {isDebitNote && <th>{t('gstDocs.originalLine', 'Original Line')}</th>}
                {showInventorySelectors && <th>{t('gstDocs.warehouse', 'Warehouse')}</th>}
                {showInventorySelectors && <th>{t('gstDocs.unit', 'Unit')}</th>}
                <th>{t('gstDocs.hsnSac', 'HSN / SAC')}</th>
                <th>{t('gstDocs.description', 'Description')} *</th>
                <th>{t('gstDocs.qty', 'Qty')} *</th>
                <th>{t('gstDocs.unitPrice', 'Unit Price')} *</th>
                <th>{t('gstDocs.discount', 'Discount')}</th>
                <th>{t('gstDocs.account', 'Ledger Account')} *</th>
                <th>{t('gstDocs.supplyCategory', 'Supply Category')}</th>
                <th>{t('gstDocs.taxRate', 'GST Rate')}</th>
                {!salesSide && <th>{t('gstDocs.itcEligible', 'ITC Eligible')}</th>}
                <th>{t('gst.common.actions', 'Actions')}</th>
              </tr>
            </thead>
            <tbody>
              {lines.map((line, idx) => {
                const matchedRl = line.originalDocumentLineId
                  ? returnableLines.find((rl) => rl.originalDocumentLineId === line.originalDocumentLineId)
                  : undefined;
                const lockPurchaseValuation =
                  documentType === 'PURCHASE_CREDIT_NOTE' && Boolean(line.itemId && line.originalDocumentLineId);
                const selectedItem = line.itemId
                  ? availableInventoryItems.find((i) => i.id === line.itemId) ||
                    inventoryItems.find((i) => i.id === line.itemId)
                  : undefined;
                const isStockItem = selectedItem?.itemType === 'STOCK';
                const debitMode: GstDebitAdjustmentMode = line.debitAdjustmentMode || 'VALUE_ONLY';
                const isDebitQtyAdd = isDebitNote && debitMode === 'QUANTITY_ADDITION';
                const showLineWarehouse = isStockItem && (isBillOrInvoice || isDebitQtyAdd);
                const showLineStock =
                  isStockItem &&
                  Boolean(line.itemId && line.warehouseId) &&
                  (documentType === 'SALES_INVOICE' || (documentType === 'SALES_DEBIT_NOTE' && isDebitQtyAdd));
                const supportedUnits = getSupportedUnitsForItem(selectedItem);
                const balKey = showLineStock ? `${line.itemId}:${line.warehouseId}` : '';
                const stockEntry = balKey ? stockBalances[balKey] : undefined;
                const savedMeta = line.itemId ? initialLineMetaByItemId[line.itemId] : undefined;
                const stockOrigLines = returnableLines.filter((rl) => rl.itemType === 'STOCK');
                return (
                <tr key={idx}>
                  {isDebitNote && (
                    <td>
                      <select
                        aria-label={`Line ${idx + 1} Adjustment Mode`}
                        value={debitMode}
                        onChange={(e) => handleDebitModeChange(idx, e.target.value as GstDebitAdjustmentMode)}
                      >
                        <option value="VALUE_ONLY">{t('gstDocs.modeValueOnly', 'Value-Only Adjustment')}</option>
                        <option value="QUANTITY_ADDITION" disabled={Boolean(line.itemId && !isStockItem)}>
                          {t('gstDocs.modeQuantityAddition', 'Additional Stock Quantity')}
                        </option>
                      </select>
                    </td>
                  )}
                  {showInventorySelectors && (
                    <td>
                      <select
                        aria-label={`Line ${idx + 1} Item`}
                        value={line.itemId || ''}
                        onChange={(e) => handleItemSelect(idx, e.target.value)}
                      >
                        <option value="">{t('gstDocs.manualCustomItem', 'Manual / Custom')}</option>
                        {line.itemId && !selectedItem && (
                          <option value={line.itemId}>
                            {savedMeta?.sku ? `${savedMeta.sku} - ${savedMeta.name || ''}` : line.itemId}
                          </option>
                        )}
                        {availableInventoryItems.map((it) => (
                          <option key={it.id} value={it.id}>
                            {it.sku ? `${it.sku} - ` : ''}{it.name} ({it.itemType})
                          </option>
                        ))}
                      </select>
                      {showLineStock && (
                        <small style={{ display: 'block', marginTop: '2px', color: stockEntry?.error ? '#b91c1c' : '#9a3412' }}>
                          {stockEntry?.loading
                            ? t('gstDocs.checkingStock', 'Checking stock...')
                            : stockEntry?.error
                              ? t('gstDocs.stockCheckFailed', 'Stock check failed')
                              : stockEntry
                                ? `${t('gstDocs.availableStock', 'Available')}: ${stockEntry.balance ? stockEntry.balance.quantityOnHand : 0} ${stockEntry.balance?.baseUnitCode || selectedItem?.baseUnitCode || ''}`
                                : ''}
                        </small>
                      )}
                    </td>
                  )}
                  {isDebitNote && (
                    <td>
                      {isDebitQtyAdd ? (
                        <select
                          aria-label={`Line ${idx + 1} Original Line`}
                          value={line.originalDocumentLineId || ''}
                          onChange={(e) => handleDebitOrigLineSelect(idx, e.target.value)}
                        >
                          <option value="">{t('gstDocs.selectOriginalLineOption', 'Select Original Line')}</option>
                          {stockOrigLines.map((rl) => (
                            <option key={rl.originalDocumentLineId} value={rl.originalDocumentLineId}>
                              #{rl.lineNumber} — {rl.itemSku || rl.description} ({rl.warehouseCode || '—'})
                            </option>
                          ))}
                        </select>
                      ) : (
                        <span>—</span>
                      )}
                    </td>
                  )}
                  {showInventorySelectors && (
                    <td>
                      {showLineWarehouse ? (
                        <select
                          aria-label={`Line ${idx + 1} Warehouse`}
                          value={line.warehouseId || ''}
                          onChange={(e) => updateLine(idx, { warehouseId: e.target.value || null })}
                        >
                          <option value="">{t('gstDocs.selectWarehouse', 'Select Warehouse')}</option>
                          {line.warehouseId && !activeWarehouses.some((w) => w.id === line.warehouseId) && (
                            <option value={line.warehouseId}>
                              {savedMeta?.warehouseCode || line.warehouseId}
                            </option>
                          )}
                          {activeWarehouses.map((w) => (
                            <option key={w.id} value={w.id}>
                              {w.code} - {w.name}
                            </option>
                          ))}
                        </select>
                      ) : (
                        <span>—</span>
                      )}
                    </td>
                  )}
                  {showInventorySelectors && (
                    <td>
                      {selectedItem ? (
                        <select
                          aria-label={`Line ${idx + 1} Unit`}
                          value={line.unitId || selectedItem.baseUnitId}
                          onChange={(e) => updateLine(idx, { unitId: e.target.value || null })}
                        >
                          {line.unitId && !supportedUnits.some((u) => u.id === line.unitId) && (
                            <option value={line.unitId}>
                              {savedMeta?.unitCode || line.unitId}
                            </option>
                          )}
                          {supportedUnits.map((u) => (
                            <option key={u.id} value={u.id}>
                              {u.code} - {u.name}
                            </option>
                          ))}
                        </select>
                      ) : (
                        <span>—</span>
                      )}
                    </td>
                  )}
                  <td>
                    <select
                      aria-label={`Line ${idx + 1} HSN/SAC`}
                      value={line.hsnSacCode || ''}
                      onChange={(e) => handleHsnSelect(idx, e.target.value)}
                    >
                      <option value="">—</option>
                      {activeHsnCodes.map((h) => (
                        <option key={h.id} value={h.code}>
                          {h.code} ({h.codeType})
                        </option>
                      ))}
                    </select>
                  </td>
                  <td>
                    <input
                      aria-label={`Line ${idx + 1} Description`}
                      type="text"
                      value={line.description}
                      onChange={(e) => updateLine(idx, { description: e.target.value })}
                      required
                    />
                    {line.originalDocumentLineId && (
                      <small style={{ display: 'block', color: '#9a3412', marginTop: '2px' }}>
                        {matchedRl?.itemSku ? `${matchedRl.itemSku}` : ''}
                        {matchedRl?.warehouseCode ? ` • ${matchedRl.warehouseCode}` : ''}
                        {matchedRl?.unitCode ? ` • ${matchedRl.unitCode}` : ''}
                        {matchedRl ? ` • ${t('gstDocs.remainingQty', 'Remaining Qty')}: ${matchedRl.remainingReturnableQuantity}` : ''}
                      </small>
                    )}
                  </td>
                  <td>
                    <input
                      aria-label={`Line ${idx + 1} Qty`}
                      type="number"
                      step="0.01"
                      min="0.01"
                      max={matchedRl ? Number(matchedRl.remainingReturnableQuantity) : undefined}
                      value={line.quantity}
                      onChange={(e) => updateLine(idx, { quantity: Number(e.target.value) })}
                      style={{ width: '80px' }}
                    />
                  </td>
                  <td>
                    <input
                      aria-label={`Line ${idx + 1} Unit Price`}
                      type="number"
                      step="0.01"
                      min="0"
                      value={line.unitPrice}
                      readOnly={lockPurchaseValuation}
                      title={lockPurchaseValuation ? 'Fixed to original purchase valuation' : undefined}
                      onChange={(e) => updateLine(idx, { unitPrice: Number(e.target.value) })}
                      style={{ width: '100px', background: lockPurchaseValuation ? '#f8fafc' : undefined }}
                    />
                  </td>
                  <td>
                    <input
                      aria-label={`Line ${idx + 1} Discount`}
                      type="number"
                      step="0.01"
                      min="0"
                      value={line.discountAmount || 0}
                      readOnly={lockPurchaseValuation}
                      title={lockPurchaseValuation ? 'Fixed to original purchase valuation' : undefined}
                      onChange={(e) => updateLine(idx, { discountAmount: Number(e.target.value) })}
                      style={{ width: '90px', background: lockPurchaseValuation ? '#f8fafc' : undefined }}
                    />
                  </td>
                  <td>
                    <select
                      aria-label={`Line ${idx + 1} Account`}
                      value={line.accountId}
                      onChange={(e) => updateLine(idx, { accountId: e.target.value })}
                    >
                      <option value="">{t('selectAccount', 'Select Account')}</option>
                      {activeAccounts.map((acc) => (
                        <option key={acc.id} value={acc.id}>
                          {acc.accountCode} - {acc.accountName}
                        </option>
                      ))}
                    </select>
                  </td>
                  <td>
                    <select
                      aria-label={`Line ${idx + 1} Supply Category`}
                      value={line.supplyCategory || 'TAXABLE'}
                      onChange={(e) => {
                        const nextCat = e.target.value as GstSupplyCategory;
                        const zeroOnly =
                          nextCat === 'NIL_RATED' || nextCat === 'EXEMPT' || nextCat === 'NON_GST';
                        updateLine(idx, {
                          supplyCategory: nextCat,
                          taxRateId: zeroOnly ? null : line.taxRateId,
                        });
                      }}
                    >
                      {SUPPLY_CATEGORIES.map((cat) => (
                        <option key={cat} value={cat}>
                          {t(`gstDocs.supplyCategories.${cat}`, cat)}
                        </option>
                      ))}
                    </select>
                  </td>
                  <td>
                    <select
                      aria-label={`Line ${idx + 1} Tax Rate`}
                      value={line.taxRateId || ''}
                      onChange={(e) => updateLine(idx, { taxRateId: e.target.value || null })}
                    >
                      <option value="">0% / Exempt</option>
                      {activeTaxRates.map((tr) => (
                        <option key={tr.id} value={tr.id}>
                          {tr.name} ({Number(tr.ratePercent).toFixed(2)}%)
                        </option>
                      ))}
                    </select>
                  </td>
                  {!salesSide && (
                    <td style={{ textAlign: 'center' }}>
                      <input
                        aria-label={`Line ${idx + 1} ITC Eligible`}
                        type="checkbox"
                        checked={line.itcEligible !== false}
                        onChange={(e) => updateLine(idx, { itcEligible: e.target.checked })}
                      />
                    </td>
                  )}
                  <td>
                    {lines.length > 1 && (
                      <button
                        type="button"
                        className="btn-secondary btn-sm"
                        onClick={() => setLines((prev) => prev.filter((_, i) => i !== idx))}
                      >
                        {t('gstDocs.removeLine', 'Remove')}
                      </button>
                    )}
                  </td>
                </tr>
                );
              })}
            </tbody>
          </table>
        </div>

        <div className="form-group" style={{ marginTop: '12px' }}>
          <label htmlFor="doc-notes">{t('gstDocs.notes', 'Notes')}</label>
          <input id="doc-notes" type="text" value={notes} onChange={(e) => setNotes(e.target.value)} />
        </div>

        {preview && (
          <div style={{ marginTop: '16px', padding: '14px', border: '1px solid #ffd5b8', borderRadius: '8px', background: '#fffaf5' }}>
            <h4 style={{ marginTop: 0 }}>{t('gstDocs.previewTitle', 'Live Tax Breakdown')} ({preview.supplyType})</h4>
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: '16px', fontSize: '0.95em' }}>
              <span><strong>{t('gstDocs.taxable', 'Taxable Amount')}:</strong> ₹{Number(preview.taxableTotal).toFixed(2)}</span>
              <span><strong>{t('gstDocs.cgst', 'CGST')}:</strong> ₹{Number(preview.cgstTotal).toFixed(2)}</span>
              <span><strong>{t('gstDocs.sgst', 'SGST')}:</strong> ₹{Number(preview.sgstTotal).toFixed(2)}</span>
              <span><strong>{t('gstDocs.igst', 'IGST')}:</strong> ₹{Number(preview.igstTotal).toFixed(2)}</span>
              <span><strong>{t('gstDocs.cess', 'Cess')}:</strong> ₹{Number(preview.cessTotal).toFixed(2)}</span>
              <span><strong>{t('gstDocs.roundOff', 'Round Off')}:</strong> ₹{Number(preview.roundOffAmount).toFixed(2)}</span>
              <span style={{ color: '#FF6600' }}><strong>{t('gstDocs.grandTotal', 'Grand Total')}:</strong> ₹{Number(preview.grandTotal).toFixed(2)}</span>
            </div>
          </div>
        )}

        <div className="form-actions" style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginTop: '16px' }}>
          <button type="button" className="btn-secondary" onClick={handleCalculate} disabled={calculating}>
            {calculating ? t('gstDocs.calculating', 'Calculating...') : t('gstDocs.calculateBtn', 'Calculate Tax Preview')}
          </button>
          <button type="submit" className="btn-primary" disabled={saving}>
            {initialDocument
              ? t('gstDocs.updateDraft', 'Update Draft')
              : t('gstDocs.saveDraft', 'Save Draft')}
          </button>
          <button type="button" className="btn-secondary" onClick={onCancelForm}>
            {t('cancel', 'Cancel')}
          </button>
        </div>
      </form>
    </div>
  );
};
