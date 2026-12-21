import React from 'react';

export type BadgeVariant = 'primary' | 'success' | 'warning' | 'error' | 'info' | 'neutral';

export interface BadgeProps extends React.HTMLAttributes<HTMLSpanElement> {
  variant?: BadgeVariant;
  icon?: React.ReactNode;
}

export const Badge: React.FC<BadgeProps> = ({
  variant = 'neutral',
  icon,
  className = '',
  children,
  ...rest
}) => (
  <span className={`vca-badge vca-badge-${variant} ${className}`.trim()} {...rest}>
    {icon}
    {children}
  </span>
);
