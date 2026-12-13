import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../context/AuthContext';
import { useEInvoiceApi } from '../../hooks/useEInvoiceApi';
import { GstDocumentResponse, GstEInvoiceResponse } from '../../types/gst';

interface GstDocumentDetailModalProps {
  document: GstDocumentResponse;
  canManage: boolean;
  onClose: () => void;
  onEdit: (doc: GstDocumentResponse) => void;
  onApprove: (id: string) => Promise<void>;
  onPost: (id: string) => Promise<void>;
  onCancelDoc: (id: string) => Promise<void>;
  onReverse: (id: string, reason?: string) => Promise<void>;
  onSelectOriginalDocument?: (id: string) => void;
}

export const GstDocumentDetailModal: React.FC<GstDocumentDetailModalProps> = ({
  document: doc,
  canManage,
  onClose,
  onEdit,
  onApprove,
  onPost,
  onCancelDoc,
  onReverse,
  onSelectOriginalDocument,
}) => {
  const { t } = useTranslation();
  const { activeOrgId } = useAuth();
  const { getEInvoice } = useEInvoiceApi();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [reverseReason, setReverseReason] = useState('');
  const [eInvoice, setEInvoice] = useState<GstEInvoiceResponse | null>(null);

  const isSalesEligible =
    doc.status === 'POSTED' &&
    (doc.documentType === 'SALES_INVOICE' ||
      doc.documentType === 'SALES_CREDIT_NOTE' ||
      doc.documentType === 'SALES_DEBIT_NOTE');

  useEffect(() => {
    let active = true;
    if (!activeOrgId || !isSalesEligible) {
      setEInvoice(null);
      return;
    }
    getEInvoice(activeOrgId, doc.id)
      .then((res) => {
        if (active) setEInvoice(res);
      })
      .catch(() => {
        if (active) setEInvoice(null);
      });
    return () => {
      active = false;
    };
  }, [activeOrgId, doc.id, getEInvoice, isSalesEligible]);

  const handleAction = async (fn: () => Promise<void>) => {
    setError(null);
    setBusy(true);
    try {
      await fn();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Action failed');
    } finally {
      setBusy(false);
    }
  };

  const isDraft = doc.status === 'DRAFT';
  const isApproved = doc.status === 'APPROVED';
  const isPosted = doc.status === 'POSTED';

  return (
    <div className="content-card" style={{ marginBottom: '20px', border: '2px solid #FF6600' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px', marginBottom: '12px' }}>
        <div>
          <h3 style={{ margin: 0 }}>
            {doc.documentNumber} — {t(`gstDocs.types.${doc.documentType}`, doc.documentType)}
          </h3>
          <span className={`badge ${isPosted ? 'badge-posted' : doc.status === 'REVERSED' || doc.status === 'CANCELLED' ? 'badge-reversed' : ''}`}>
            {doc.status}
          </span>
        </div>
        <button type="button" className="btn-secondary btn-sm" onClick={onClose}>
          {t('cancel', 'Cancel')}
        </button>
      </div>

      {error && (
        <div className="message error" role="alert">
          {error}
        </div>
      )}

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: '12px', marginBottom: '16px', fontSize: '0.95em' }}>
        <div><strong>{t('gstDocs.party', 'Customer / Supplier')}:</strong> {doc.partyName} {doc.partyGstin ? `(${doc.partyGstin})` : ''}</div>
        <div><strong>{t('gstDocs.docDate', 'Date')}:</strong> {doc.documentDate}</div>
        <div><strong>{t('gstDocs.supplyType', 'Supply Type')}:</strong> {doc.supplyType} ({doc.supplierStateCode} → {doc.placeOfSupplyStateCode})</div>
        <div><strong>{t('gstDocs.reverseCharge', 'Reverse Charge (RCM)')}:</strong> {doc.reverseCharge ? 'Yes' : 'No'}</div>
        {doc.journalEntryId && (
          <div><strong>{t('gstDocs.journalRef', 'Journal Entry ID')}:</strong> <code>{doc.journalEntryId}</code></div>
        )}
        {doc.stockMovementId && (
          <div><strong>{t('gstDocs.stockMovementRef', 'Stock Movement ID')}:</strong> <code>{doc.stockMovementId}</code></div>
        )}
        {doc.cogsJournalEntryId && (
          <div><strong>{t('gstDocs.cogsJournalRef', 'COGS Journal ID')}:</strong> <code>{doc.cogsJournalEntryId}</code></div>
        )}
        {eInvoice && (
          <div>
            <strong>{t('einvoice.details.heading', 'E-Invoice')}:</strong>{' '}
            <span>{t(`einvoice.status.${eInvoice.status}`, eInvoice.status)}</span>
            {eInvoice.irn ? <> (<code>{eInvoice.irn}</code>)</> : null}
          </div>
        )}
        {doc.originalDocumentId && (
          <div>
            <strong>{t('gstDocs.originalDoc', 'Original Document')}:</strong>{' '}
            {onSelectOriginalDocument ? (
              <button type="button" className="btn-secondary btn-sm" onClick={() => onSelectOriginalDocument(doc.originalDocumentId!)}>
                {doc.originalDocumentId}
              </button>
            ) : (
              <code>{doc.originalDocumentId}</code>
            )}
          </div>
        )}
      </div>

      <div className="table-responsive">
        <table className="data-table">
          <thead>
            <tr>
              <th>#</th>
              <th>{t('gstDocs.description', 'Description')}</th>
              <th>{t('gstDocs.hsnSac', 'HSN / SAC')}</th>
              <th>{t('gstDocs.supplyCategory', 'Supply Category')}</th>
              <th>{t('gstDocs.qty', 'Qty')}</th>
              <th>{t('gstDocs.unitPrice', 'Unit Price')}</th>
              <th>{t('gstDocs.taxable', 'Taxable Amount')}</th>
              <th>{t('gstDocs.cgst', 'CGST')}</th>
              <th>{t('gstDocs.sgst', 'SGST')}</th>
              <th>{t('gstDocs.igst', 'IGST')}</th>
              <th>{t('gstDocs.cess', 'Cess')}</th>
              <th>{t('gstDocs.grandTotal', 'Grand Total')}</th>
            </tr>
          </thead>
          <tbody>
            {doc.lines.map((line) => (
              <tr key={line.lineNumber}>
                <td>{line.lineNumber}</td>
                <td>
                  {line.description}
                  {(line.itemSku || line.warehouseCode || line.unitCode || line.originalDocumentLineId || line.debitAdjustmentMode) && (
                    <div style={{ fontSize: '0.82em', color: '#64748b', marginTop: '2px' }}>
                      {line.debitAdjustmentMode ? `${t(line.debitAdjustmentMode === 'QUANTITY_ADDITION' ? 'gstDocs.modeQuantityAddition' : 'gstDocs.modeValueOnly', line.debitAdjustmentMode)} • ` : ''}
                      {line.itemSku ? `${line.itemSku}${line.itemName ? ` (${line.itemName})` : ''}` : ''}
                      {line.warehouseCode ? ` • ${t('gstDocs.warehouse', 'Warehouse')}: ${line.warehouseCode}` : ''}
                      {line.unitCode ? ` • ${t('gstDocs.unit', 'Unit')}: ${line.unitCode}` : ''}
                      {line.originalDocumentLineId ? ` • Orig: ${line.originalDocumentLineId}` : ''}
                    </div>
                  )}
                </td>
                <td>{line.hsnSacCode || '—'}</td>
                <td>{t(`gstDocs.supplyCategories.${line.supplyCategory || 'TAXABLE'}`, line.supplyCategory || 'TAXABLE')}</td>
                <td>{line.quantity}</td>
                <td>₹{Number(line.unitPrice).toFixed(2)}</td>
                <td>₹{Number(line.taxableValue).toFixed(2)}</td>
                <td>₹{Number(line.cgstAmount).toFixed(2)}</td>
                <td>₹{Number(line.sgstAmount).toFixed(2)}</td>
                <td>₹{Number(line.igstAmount).toFixed(2)}</td>
                <td>₹{Number(line.cessAmount).toFixed(2)}</td>
                <td><strong>₹{Number(line.lineTotal).toFixed(2)}</strong></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div style={{ display: 'flex', flexWrap: 'wrap', gap: '16px', marginTop: '14px', padding: '12px', background: '#fffaf5', borderRadius: '8px' }}>
        <span><strong>{t('gstDocs.taxable', 'Taxable Amount')}:</strong> ₹{Number(doc.taxableTotal).toFixed(2)}</span>
        <span><strong>{t('gstDocs.cgst', 'CGST')}:</strong> ₹{Number(doc.cgstTotal).toFixed(2)}</span>
        <span><strong>{t('gstDocs.sgst', 'SGST')}:</strong> ₹{Number(doc.sgstTotal).toFixed(2)}</span>
        <span><strong>{t('gstDocs.igst', 'IGST')}:</strong> ₹{Number(doc.igstTotal).toFixed(2)}</span>
        <span><strong>{t('gstDocs.cess', 'Cess')}:</strong> ₹{Number(doc.cessTotal).toFixed(2)}</span>
        <span style={{ color: '#FF6600' }}><strong>{t('gstDocs.grandTotal', 'Grand Total')}:</strong> ₹{Number(doc.grandTotal).toFixed(2)}</span>
      </div>

      {canManage && (
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: '8px', alignItems: 'center', marginTop: '16px' }}>
          {isDraft && (
            <>
              <button type="button" className="btn-secondary" onClick={() => onEdit(doc)} disabled={busy}>
                {t('gst.common.edit', 'Edit')}
              </button>
              <button type="button" className="btn-secondary" onClick={() => handleAction(() => onApprove(doc.id))} disabled={busy}>
                {t('gstDocs.approve', 'Approve')}
              </button>
            </>
          )}

          {(isDraft || isApproved) && (
            <>
              <button
                type="button"
                className="btn-primary"
                disabled={busy}
                onClick={() => {
                  if (window.confirm(t('gstDocs.confirmPost', 'Post this GST document to the General Ledger? Posted documents cannot be edited.'))) {
                    handleAction(() => onPost(doc.id));
                  }
                }}
              >
                {t('gstDocs.post', 'Post to Ledger')}
              </button>
              <button
                type="button"
                className="btn-secondary"
                disabled={busy}
                onClick={() => {
                  if (window.confirm(t('gstDocs.confirmCancel', 'Cancel this draft/approved GST document?'))) {
                    handleAction(() => onCancelDoc(doc.id));
                  }
                }}
              >
                {t('gstDocs.cancelDoc', 'Cancel Document')}
              </button>
            </>
          )}

          {isPosted && (
            <>
              <input
                type="text"
                value={reverseReason}
                onChange={(e) => setReverseReason(e.target.value)}
                placeholder="Reversal reason (optional)"
                aria-label="Reversal reason"
                style={{ maxWidth: '240px' }}
              />
              <button
                type="button"
                className="btn-secondary"
                disabled={busy}
                onClick={() => {
                  if (window.confirm(t('gstDocs.confirmReverse', 'Reverse this posted GST document and its linked journal entry?'))) {
                    handleAction(() => onReverse(doc.id, reverseReason || undefined));
                  }
                }}
              >
                {t('gstDocs.reverse', 'Reverse Document')}
              </button>
            </>
          )}
        </div>
      )}
    </div>
  );
};
