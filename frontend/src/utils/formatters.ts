/**
 * Presentation-only formatting utilities using Intl.NumberFormat('en-IN').
 * Do not perform financial arithmetic with floating-point numbers here.
 */

const inrFormatter = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

const decimalFormatter = new Intl.NumberFormat('en-IN', {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

export function formatINR(value: number | string | null | undefined): string {
  if (value === null || value === undefined || value === '') return '₹0.00';
  const num = typeof value === 'string' ? Number(value) : value;
  if (!Number.isFinite(num)) return '₹0.00';
  return inrFormatter.format(num);
}

export function formatDecimal(value: number | string | null | undefined): string {
  if (value === null || value === undefined || value === '') return '0.00';
  const num = typeof value === 'string' ? Number(value) : value;
  if (!Number.isFinite(num)) return '0.00';
  return decimalFormatter.format(num);
}

export function formatPercentage(
  value: number | string | null | undefined,
  notApplicable = false
): string {
  if (notApplicable || value === null || value === undefined || value === '') return 'N/A';
  const num = typeof value === 'string' ? Number(value) : value;
  if (!Number.isFinite(num)) return 'N/A';
  const prefix = num > 0 ? '+' : '';
  return `${prefix}${num.toFixed(2)}%`;
}

export function formatDate(value: string | Date | null | undefined, locale = 'en-IN'): string {
  if (!value) return '—';
  const date = typeof value === 'string' ? new Date(value) : value;
  if (Number.isNaN(date.getTime())) return String(value);
  return date.toLocaleDateString(locale, {
    year: 'numeric',
    month: 'short',
    day: '2-digit',
  });
}
