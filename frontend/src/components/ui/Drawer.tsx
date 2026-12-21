import React, { useEffect } from 'react';

export interface DrawerProps {
  open: boolean;
  title: string;
  side?: 'left' | 'right';
  onClose: () => void;
  closeLabel?: string;
  children: React.ReactNode;
}

export const Drawer: React.FC<DrawerProps> = ({
  open,
  title,
  side = 'right',
  onClose,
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
    <div className={`vca-drawer-overlay ${side === 'left' ? 'left' : ''}`.trim()} onClick={onClose}>
      <aside
        role="dialog"
        aria-modal="true"
        aria-label={title}
        className="vca-drawer"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="vca-modal-header">
          <h2 style={{ margin: 0, fontSize: '1.05rem', fontWeight: 600 }}>{title}</h2>
          <button
            type="button"
            aria-label={closeLabel}
            onClick={onClose}
            style={{ background: 'none', border: 'none', cursor: 'pointer', fontSize: '1.25rem', lineHeight: 1 }}
          >
            ×
          </button>
        </div>
        <div className="vca-drawer-body">{children}</div>
      </aside>
    </div>
  );
};
