import React from 'react';

export interface PageHeaderProps {
  title: string;
  description?: string;
  breadcrumb?: React.ReactNode;
  actions?: React.ReactNode;
}

export const PageHeader: React.FC<PageHeaderProps> = ({
  title,
  description,
  breadcrumb,
  actions,
}) => (
  <header className="vca-page-header">
    <div>
      {breadcrumb && <div style={{ marginBottom: '4px', fontSize: '0.8rem' }}>{breadcrumb}</div>}
      <h1 className="vca-page-title">{title}</h1>
      {description && <p className="vca-page-desc">{description}</p>}
    </div>
    {actions && <div className="vca-page-actions">{actions}</div>}
  </header>
);
