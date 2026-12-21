import React from 'react';

export type CardAccent = 'primary' | 'analytics' | 'finance' | 'hr' | 'success' | 'warning' | 'error';
export type CardTint = 'primary' | 'analytics' | 'finance' | 'hr';

export interface CardProps extends React.HTMLAttributes<HTMLDivElement> {
  accent?: CardAccent;
  tint?: CardTint;
  interactive?: boolean;
  header?: React.ReactNode;
  footer?: React.ReactNode;
}

export const Card: React.FC<CardProps> = ({
  accent,
  tint,
  interactive = false,
  header,
  footer,
  className = '',
  children,
  ...rest
}) => {
  const classes = [
    'vca-card',
    accent ? `vca-card-accent-${accent}` : '',
    tint ? `vca-card-tinted-${tint}` : '',
    interactive ? 'vca-card-interactive' : '',
    className,
  ]
    .filter(Boolean)
    .join(' ');

  return (
    <div className={classes} {...rest}>
      {header && <div className="vca-card-header">{header}</div>}
      {children}
      {footer && <div className="vca-card-footer">{footer}</div>}
    </div>
  );
};
