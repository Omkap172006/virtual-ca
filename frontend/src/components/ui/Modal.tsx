import React, { useEffect } from 'react';

export interface ModalProps {
  open: boolean;
  title: string;
  onClose: () => void;
  size?: 'md' | 'lg';
  footer?: React.ReactNode;
  closeLabel?: string;
  children: React.ReactNode;
}

export const Modal: React.FC<ModalProps> = ({
  open,
  title,
  onClose,
  size = 'md',
  footer,
  closeLabel = 'Close',
  children,
}) => {
  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open, onClose]);

  if (!open) return null;

  return (
    <div className="vca-overlay" onClick={onClose}>
      <div
        role="dialog"
        aria-modal="true"
        aria-label={title}
        className={`vca-modal ${size === 'lg' ? 'vca-modal-lg' : ''}`.trim()}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="vca-modal-header">
          <h2 style={{ margin: 0, fontSize: '1.1rem', fontWeight: 600 }}>{title}</h2>
          <button
            type="button"
            aria-label={closeLabel}
            onClick={onClose}
            style={{ background: 'none', border: 'none', cursor: 'pointer', fontSize: '1.25rem', lineHeight: 1 }}
          >
            ×
          </button>
        </div>
        <div className="vca-modal-body">{children}</div>
        {footer && <div className="vca-modal-footer">{footer}</div>}
      </div>
    </div>
  );
};
