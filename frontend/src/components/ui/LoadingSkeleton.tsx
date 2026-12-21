import React from 'react';

export interface LoadingSkeletonProps {
  variant?: 'card' | 'table' | 'line';
  rows?: number;
  label?: string;
}

export const LoadingSkeleton: React.FC<LoadingSkeletonProps> = ({
  variant = 'line',
  rows = 3,
  label = 'Loading…',
}) => (
  <div role="status" aria-label={label} aria-busy="true" style={{ display: 'grid', gap: '10px' }}>
    {variant === 'card' && (
      <div className="vca-skeleton" style={{ height: '96px', width: '100%' }} />
    )}
    {variant === 'table' &&
      Array.from({ length: rows }).map((_, i) => (
        <div key={i} className="vca-skeleton" style={{ height: '38px', width: '100%' }} />
      ))}
    {variant === 'line' &&
      Array.from({ length: rows }).map((_, i) => (
        <div key={i} className="vca-skeleton" style={{ height: '16px', width: i === rows - 1 ? '65%' : '100%' }} />
      ))}
  </div>
);
