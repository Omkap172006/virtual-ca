import React from 'react';
import { Button } from './Button';

export interface FilterBarProps {
  searchValue?: string;
  onSearchChange?: (value: string) => void;
  searchPlaceholder?: string;
  searchLabel?: string;
  onClear?: () => void;
  clearLabel?: string;
  children?: React.ReactNode;
}

export const FilterBar: React.FC<FilterBarProps> = ({
  searchValue = '',
  onSearchChange,
  searchPlaceholder = 'Search…',
  searchLabel = 'Search',
  onClear,
  clearLabel = 'Clear',
  children,
}) => (
  <div className="vca-filter-bar" role="search">
    {onSearchChange && (
      <input
        type="search"
        className="vca-filter-search"
        aria-label={searchLabel}
        placeholder={searchPlaceholder}
        value={searchValue}
        onChange={(e) => onSearchChange(e.target.value)}
      />
    )}
    {children}
    {onClear && (
      <Button variant="ghost" size="sm" onClick={onClear}>
        {clearLabel}
      </Button>
    )}
  </div>
);
