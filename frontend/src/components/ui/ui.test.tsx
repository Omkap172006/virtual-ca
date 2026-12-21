import { render, screen, fireEvent } from '@testing-library/react';
import { describe, it, expect, vi } from 'vitest';
import {
  Button,
  Card,
  PageHeader,
  Badge,
  Alert,
  EmptyState,
  LoadingSkeleton,
  FilterBar,
  Modal,
  ConfirmDialog,
  Drawer,
  DataTable,
} from './index';
import { formatINR, formatDecimal, formatPercentage, formatDate } from '../../utils/formatters';

describe('UI-2 Design System Components', () => {
  it('renders Button variants, disabled and loading states', () => {
    const onClick = vi.fn();
    render(
      <div>
        <Button variant="primary" onClick={onClick}>Save</Button>
        <Button variant="danger" loading>Deleting</Button>
        <Button variant="outline" disabled>Disabled</Button>
      </div>
    );
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));
    expect(onClick).toHaveBeenCalledTimes(1);
    const loadingBtn = screen.getByRole('button', { name: 'Deleting' });
    expect(loadingBtn).toBeDisabled();
    expect(loadingBtn).toHaveAttribute('aria-busy', 'true');
    expect(screen.getByRole('button', { name: 'Disabled' })).toBeDisabled();
  });

  it('renders Card with accent, tint, header and footer', () => {
    render(
      <Card accent="finance" tint="finance" header={<span>Header</span>} footer={<span>Footer</span>}>
        Body Content
      </Card>
    );
    expect(screen.getByText('Header')).toBeInTheDocument();
    expect(screen.getByText('Body Content')).toBeInTheDocument();
    expect(screen.getByText('Footer')).toBeInTheDocument();
  });

  it('renders PageHeader, Badge, Alert with dismiss, EmptyState and LoadingSkeleton', () => {
    const onDismiss = vi.fn();
    render(
      <div>
        <PageHeader title="Invoices" description="Manage sales" actions={<Button>New</Button>} />
        <Badge variant="success">Paid</Badge>
        <Alert variant="error" onDismiss={onDismiss}>Something failed</Alert>
        <EmptyState title="No items" description="Create your first item" />
        <LoadingSkeleton variant="table" rows={2} label="Fetching rows" />
      </div>
    );
    expect(screen.getByRole('heading', { name: 'Invoices' })).toBeInTheDocument();
    expect(screen.getByText('Paid')).toHaveClass('vca-badge-success');
    expect(screen.getByRole('alert')).toHaveTextContent('Something failed');
    fireEvent.click(screen.getByRole('button', { name: 'Dismiss' }));
    expect(onDismiss).toHaveBeenCalledTimes(1);
    expect(screen.getByText('No items')).toBeInTheDocument();
    expect(screen.getByRole('status', { name: 'Fetching rows' })).toBeInTheDocument();
  });

  it('supports FilterBar search and clear', () => {
    const onSearch = vi.fn();
    const onClear = vi.fn();
    render(<FilterBar searchValue="abc" onSearchChange={onSearch} onClear={onClear} />);
    fireEvent.change(screen.getByRole('searchbox', { name: 'Search' }), { target: { value: 'xyz' } });
    expect(onSearch).toHaveBeenCalledWith('xyz');
    fireEvent.click(screen.getByRole('button', { name: 'Clear' }));
    expect(onClear).toHaveBeenCalledTimes(1);
  });

  it('handles Modal, ConfirmDialog and Drawer Escape key and actions', () => {
    const onClose = vi.fn();
    const onConfirm = vi.fn();
    const { rerender } = render(
      <Modal open title="Edit Item" onClose={onClose}>
        Modal Body
      </Modal>
    );
    expect(screen.getByRole('dialog', { name: 'Edit Item' })).toBeInTheDocument();
    fireEvent.keyDown(window, { key: 'Escape' });
    expect(onClose).toHaveBeenCalledTimes(1);

    rerender(
      <ConfirmDialog
        open
        title="Delete?"
        description="Cannot undo"
        variant="danger"
        onConfirm={onConfirm}
        onCancel={onClose}
      />
    );
    fireEvent.click(screen.getByRole('button', { name: 'Confirm' }));
    expect(onConfirm).toHaveBeenCalledTimes(1);

    rerender(
      <Drawer open title="Filters" side="left" onClose={onClose}>
        Drawer Content
      </Drawer>
    );
    expect(screen.getByRole('dialog', { name: 'Filters' })).toBeInTheDocument();
  });

  it('supports DataTable sorting, pagination, loading, empty and error states', () => {
    interface Row { id: string; name: string; amount: number; }
    const rows: Row[] = [
      { id: '1', name: 'Beta', amount: 200 },
      { id: '2', name: 'Alpha', amount: 100 },
      { id: '3', name: 'Gamma', amount: 300 },
    ];
    const columns = [
      { key: 'name', header: 'Name', sortable: true, sortValue: (r: Row) => r.name, render: (r: Row) => r.name },
      { key: 'amount', header: 'Amount', numeric: true, sortable: true, sortValue: (r: Row) => r.amount, render: (r: Row) => formatINR(r.amount) },
    ];

    const { rerender } = render(<DataTable columns={columns} rows={rows} rowKey={(r) => r.id} pageSize={2} />);
    expect(screen.getByText('Page 1 of 2 (3 rows)')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /Name/ }));
    expect(screen.getByText('Alpha')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Next' }));
    expect(screen.getByText('Gamma')).toBeInTheDocument();

    rerender(<DataTable columns={columns} rows={[]} rowKey={(r) => r.id} loading />);
    expect(screen.getByRole('status')).toBeInTheDocument();

    rerender(<DataTable columns={columns} rows={[]} rowKey={(r) => r.id} error="Load error" />);
    expect(screen.getByRole('alert')).toHaveTextContent('Load error');

    rerender(<DataTable columns={columns} rows={[]} rowKey={(r) => r.id} emptyTitle="Empty!" />);
    expect(screen.getByText('Empty!')).toBeInTheDocument();
  });

  it('formats INR, decimals, percentages and dates accurately', () => {
    expect(formatINR(123456.5)).toContain('1,23,456.50');
    expect(formatINR(null)).toBe('₹0.00');
    expect(formatDecimal('1234.5')).toBe('1,234.50');
    expect(formatPercentage(12.345)).toBe('+12.35%');
    expect(formatPercentage(0, true)).toBe('N/A');
    expect(formatDate('2026-04-01')).toContain('2026');
    expect(formatDate(null)).toBe('—');
  });
});
