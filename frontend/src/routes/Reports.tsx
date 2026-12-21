import React, { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../context/AuthContext';
import { Badge, Card, CardAccent, EmptyState, FilterBar, PageHeader } from '../components/ui';

type ReportCategoryId =
  | 'financial'
  | 'arap'
  | 'banking'
  | 'inventory'
  | 'fixedAssets'
  | 'gst'
  | 'payroll'
  | 'expenses';

interface ReportDefinition {
  id: string;
  category: ReportCategoryId;
  nameKey: string;
  descKey: string;
  to: string;
  accent: CardAccent;
  exports: string[];
}

const REPORT_CATEGORIES: Array<{ id: ReportCategoryId; labelKey: string }> = [
  { id: 'financial', labelKey: 'reportsHub.cat.financial' },
  { id: 'arap', labelKey: 'reportsHub.cat.arap' },
  { id: 'banking', labelKey: 'reportsHub.cat.banking' },
  { id: 'inventory', labelKey: 'reportsHub.cat.inventory' },
  { id: 'fixedAssets', labelKey: 'reportsHub.cat.fixedAssets' },
  { id: 'gst', labelKey: 'reportsHub.cat.gst' },
  { id: 'payroll', labelKey: 'reportsHub.cat.payroll' },
  { id: 'expenses', labelKey: 'reportsHub.cat.expenses' },
];

const REPORT_DEFINITIONS: ReportDefinition[] = [
  {
    id: 'financial-statements',
    category: 'financial',
    nameKey: 'reportsHub.rep.financial.name',
    descKey: 'reportsHub.rep.financial.desc',
    to: '/accounting',
    accent: 'primary',
    exports: ['CSV', 'XLSX', 'PDF'],
  },
  {
    id: 'comparative-statements',
    category: 'financial',
    nameKey: 'reportsHub.rep.comparative.name',
    descKey: 'reportsHub.rep.comparative.desc',
    to: '/accounting',
    accent: 'analytics',
    exports: ['CSV'],
  },
  {
    id: 'cost-centre-reports',
    category: 'financial',
    nameKey: 'reportsHub.rep.costCentre.name',
    descKey: 'reportsHub.rep.costCentre.desc',
    to: '/accounting',
    accent: 'analytics',
    exports: ['CSV'],
  },
  {
    id: 'arap-aging',
    category: 'arap',
    nameKey: 'reportsHub.rep.arap.name',
    descKey: 'reportsHub.rep.arap.desc',
    to: '/accounting',
    accent: 'finance',
    exports: ['CSV', 'XLSX', 'PDF'],
  },
  {
    id: 'banking-reports',
    category: 'banking',
    nameKey: 'reportsHub.rep.banking.name',
    descKey: 'reportsHub.rep.banking.desc',
    to: '/accounting',
    accent: 'finance',
    exports: ['CSV', 'XLSX', 'PDF'],
  },
  {
    id: 'inventory-reports',
    category: 'inventory',
    nameKey: 'reportsHub.rep.inventory.name',
    descKey: 'reportsHub.rep.inventory.desc',
    to: '/inventory',
    accent: 'warning',
    exports: ['CSV', 'XLSX', 'PDF'],
  },
  {
    id: 'fixed-asset-reports',
    category: 'fixedAssets',
    nameKey: 'reportsHub.rep.fixedAssets.name',
    descKey: 'reportsHub.rep.fixedAssets.desc',
    to: '/accounting',
    accent: 'primary',
    exports: ['CSV', 'XLSX', 'PDF'],
  },
  {
    id: 'gst-returns',
    category: 'gst',
    nameKey: 'reportsHub.rep.gst.name',
    descKey: 'reportsHub.rep.gst.desc',
    to: '/tax-compliance',
    accent: 'success',
    exports: ['JSON', 'CSV'],
  },
  {
    id: 'payroll-tds',
    category: 'payroll',
    nameKey: 'reportsHub.rep.payroll.name',
    descKey: 'reportsHub.rep.payroll.desc',
    to: '/payroll',
    accent: 'hr',
    exports: ['CSV', 'XLSX', 'PDF'],
  },
  {
    id: 'expense-reports',
    category: 'expenses',
    nameKey: 'reportsHub.rep.expenses.name',
    descKey: 'reportsHub.rep.expenses.desc',
    to: '/expenses',
    accent: 'warning',
    exports: ['CSV', 'XLSX', 'PDF'],
  },
];

export const Reports: React.FC = () => {
  const { t } = useTranslation();
  const { activeOrgId, userOrganizations } = useAuth();
  const [search, setSearch] = useState('');
  const [selectedCategory, setSelectedCategory] = useState<ReportCategoryId | 'all'>('all');

  const activeOrg = userOrganizations?.find((o) => o.id === activeOrgId);

  const filteredReports = useMemo(() => {
    const q = search.trim().toLowerCase();
    return REPORT_DEFINITIONS.filter((r) => {
      if (selectedCategory !== 'all' && r.category !== selectedCategory) return false;
      if (!q) return true;
      const name = t(r.nameKey).toLowerCase();
      const desc = t(r.descKey).toLowerCase();
      const cat = t(`reportsHub.cat.${r.category}`).toLowerCase();
      return name.includes(q) || desc.includes(q) || cat.includes(q);
    });
  }, [search, selectedCategory, t]);

  const description = [
    t('reportsHub.description'),
    activeOrg?.businessName,
    t('reportsHub.countLabel', { count: REPORT_DEFINITIONS.length }),
  ]
    .filter(Boolean)
    .join(' · ');

  return (
    <div className="vca-reports-hub">
      <PageHeader title={t('reportsHub.title')} description={description} />

      <FilterBar
        searchValue={search}
        onSearchChange={setSearch}
        searchPlaceholder={t('reportsHub.searchPlaceholder')}
        searchLabel={t('reportsHub.searchPlaceholder')}
        onClear={search || selectedCategory !== 'all' ? () => { setSearch(''); setSelectedCategory('all'); } : undefined}
        clearLabel={t('reportsHub.clearFilters')}
      />

      <div className="vca-cat-pills" role="tablist" aria-label={t('reportsHub.allCategories')}>
        <button
          type="button"
          role="tab"
          aria-selected={selectedCategory === 'all'}
          className={`vca-cat-pill ${selectedCategory === 'all' ? 'active' : ''}`.trim()}
          onClick={() => setSelectedCategory('all')}
        >
          {t('reportsHub.allCategories')} ({REPORT_DEFINITIONS.length})
        </button>
        {REPORT_CATEGORIES.map((cat) => {
          const count = REPORT_DEFINITIONS.filter((r) => r.category === cat.id).length;
          return (
            <button
              key={cat.id}
              type="button"
              role="tab"
              aria-selected={selectedCategory === cat.id}
              className={`vca-cat-pill ${selectedCategory === cat.id ? 'active' : ''}`.trim()}
              onClick={() => setSelectedCategory(cat.id)}
            >
              {t(cat.labelKey)} ({count})
            </button>
          );
        })}
      </div>

      {filteredReports.length === 0 ? (
        <Card>
          <EmptyState title={t('reportsHub.emptyTitle')} description={t('reportsHub.emptyDesc')} />
        </Card>
      ) : (
        <div className="vca-reports-grid">
          {filteredReports.map((rep) => (
            <Card
              key={rep.id}
              accent={rep.accent}
              interactive
              header={
                <>
                  <Badge variant="neutral">{t(`reportsHub.cat.${rep.category}`)}</Badge>
                  <div style={{ display: 'flex', gap: '4px', flexWrap: 'wrap' }}>
                    {rep.exports.map((fmt) => (
                      <Badge key={fmt} variant="primary">{fmt}</Badge>
                    ))}
                  </div>
                </>
              }
              footer={
                <div className="vca-report-meta">
                  <Link to={rep.to} className="vca-report-link">
                    {t('reportsHub.openReport')} →
                  </Link>
                </div>
              }
            >
              <h2 className="vca-report-card-title">{t(rep.nameKey)}</h2>
              <p className="vca-report-card-desc">{t(rep.descKey)}</p>
            </Card>
          ))}
        </div>
      )}
    </div>
  );
};

export default Reports;
