import React from 'react';

export interface EmptyStateProps {
  icon?: React.ReactNode;
  title: string;
  description?: string;
  action?: React.ReactNode;
}

export const EmptyState: React.FC<EmptyStateProps> = ({
  icon,
  title,
  description,
  action,
}) => (
  <div className="vca-empty">
    {icon && <div aria-hidden="true" style={{ fontSize: '1.75rem' }}>{icon}</div>}
    <h3 className="vca-empty-title">{title}</h3>
    {description && <p className="vca-empty-desc">{description}</p>}
    {action}
  </div>
);
