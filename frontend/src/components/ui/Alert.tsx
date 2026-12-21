import React from 'react';

export type AlertVariant = 'success' | 'warning' | 'error' | 'info';

export interface AlertProps {
  variant?: AlertVariant;
  icon?: React.ReactNode;
  onDismiss?: () => void;
  dismissLabel?: string;
  children: React.ReactNode;
}

export const Alert: React.FC<AlertProps> = ({
  variant = 'info',
  icon,
  onDismiss,
  dismissLabel = 'Dismiss',
  children,
}) => (
  <div role={variant === 'error' ? 'alert' : 'status'} className={`vca-alert vca-alert-${variant}`}>
    <div style={{ display: 'flex', alignItems: 'flex-start', gap: '8px' }}>
      {icon && <span aria-hidden="true">{icon}</span>}
      <div>{children}</div>
    </div>
    {onDismiss && (
      <button
        type="button"
        onClick={onDismiss}
        aria-label={dismissLabel}
        style={{ background: 'none', border: 'none', cursor: 'pointer', color: 'inherit', fontWeight: 700 }}
      >
        ×
      </button>
    )}
  </div>
);
