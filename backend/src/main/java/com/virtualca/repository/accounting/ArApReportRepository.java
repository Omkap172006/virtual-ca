package com.virtualca.repository.accounting;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.arap.*;
import com.virtualca.model.accounting.ArApPartyType;
import com.virtualca.model.gst.GstDocumentType;
import com.virtualca.model.gst.GstSettlementStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Repository
public class ArApReportRepository {

    private static final int SCALE = 4;

    @PersistenceContext
    private EntityManager entityManager;

    private static String baseOpenDocsCte(ArApPartyType partyType) {
        String docTypes = partyType == ArApPartyType.CUSTOMER
                ? "'SALES_INVOICE', 'SALES_DEBIT_NOTE'"
                : "'PURCHASE_BILL', 'PURCHASE_DEBIT_NOTE'";
        String gstPartyType = partyType == ArApPartyType.CUSTOMER ? "CUSTOMER" : "SUPPLIER";

        return """
                WITH doc_balances AS (
                    SELECT
                        d.id AS document_id,
                        d.document_type,
                        d.document_number,
                        d.document_date,
                        d.due_date,
                        COALESCE(d.due_date, d.document_date) AS effective_due_date,
                        (d.due_date IS NULL) AS due_date_fallback_used,
                        d.party_type,
                        d.party_id,
                        d.party_name,
                        d.reverse_charge,
                        CASE
                            WHEN d.document_type IN ('PURCHASE_BILL', 'PURCHASE_DEBIT_NOTE') AND d.reverse_charge = TRUE
                            THEN d.taxable_total
                            ELSE d.grand_total
                        END AS original_party_amount,
                        COALESCE(alloc.allocated_amount, 0) AS allocated_amount,
                        (CASE
                            WHEN d.document_type IN ('PURCHASE_BILL', 'PURCHASE_DEBIT_NOTE') AND d.reverse_charge = TRUE
                            THEN d.taxable_total
                            ELSE d.grand_total
                        END - COALESCE(alloc.allocated_amount, 0)) AS outstanding_amount,
                        GREATEST(0, (CAST(:asOfDate AS date) - COALESCE(d.due_date, d.document_date))) AS days_overdue
                    FROM gst_document d
                    LEFT JOIN (
                        SELECT target_gst_document_id, SUM(allocated_amount) AS allocated_amount
                        FROM ar_ap_allocation
                        WHERE organization_id = :orgId
                          AND status = 'ACTIVE'
                          AND allocation_date <= CAST(:asOfDate AS date)
                        GROUP BY target_gst_document_id
                    ) alloc ON alloc.target_gst_document_id = d.id
                    WHERE d.organization_id = :orgId
                      AND d.status = 'POSTED'
                      AND d.reversal_of_document_id IS NULL
                      AND d.document_date <= CAST(:asOfDate AS date)
                      AND d.party_type = '%s'
                      AND d.document_type IN (%s)
                ),
                open_docs AS (
                    SELECT * FROM doc_balances WHERE outstanding_amount > 0
                )
                """.formatted(gstPartyType, docTypes);
    }

    public ArApAgingSummaryDto fetchAgingSummary(UUID organizationId,
                                                 ArApPartyType partyType,
                                                 LocalDate asOfDate,
                                                 String currency) {
        String sql = baseOpenDocsCte(partyType) + """
                SELECT
                    COALESCE(SUM(outstanding_amount), 0) AS total_outstanding,
                    COALESCE(SUM(CASE WHEN days_overdue > 0 THEN outstanding_amount ELSE 0 END), 0) AS total_overdue,
                    COALESCE(SUM(CASE WHEN days_overdue = 0 THEN outstanding_amount ELSE 0 END), 0) AS current_amount,
                    COALESCE(SUM(CASE WHEN days_overdue BETWEEN 1 AND 30 THEN outstanding_amount ELSE 0 END), 0) AS d1_30,
                    COALESCE(SUM(CASE WHEN days_overdue BETWEEN 31 AND 60 THEN outstanding_amount ELSE 0 END), 0) AS d31_60,
                    COALESCE(SUM(CASE WHEN days_overdue BETWEEN 61 AND 90 THEN outstanding_amount ELSE 0 END), 0) AS d61_90,
                    COALESCE(SUM(CASE WHEN days_overdue > 90 THEN outstanding_amount ELSE 0 END), 0) AS d_over_90,
                    COUNT(*) AS open_doc_count,
                    COALESCE(SUM(CASE WHEN days_overdue > 0 THEN 1 ELSE 0 END), 0) AS overdue_doc_count,
                    COUNT(DISTINCT party_id) AS party_count
                FROM open_docs
                """;
        Query q = entityManager.createNativeQuery(sql);
        q.setParameter("orgId", organizationId);
        q.setParameter("asOfDate", Date.valueOf(asOfDate));
        Object[] row = (Object[]) q.getSingleResult();

        return new ArApAgingSummaryDto(
                organizationId,
                partyType,
                asOfDate,
                currency,
                bd(row[0]),
                bd(row[1]),
                bd(row[2]),
                bd(row[3]),
                bd(row[4]),
                bd(row[5]),
                bd(row[6]),
                num(row[7]),
                num(row[8]),
                num(row[9])
        );
    }

    public PaginatedResponse<ArApPartyAgingRowDto> fetchPartyAging(UUID organizationId,
                                                                   ArApPartyType partyType,
                                                                   LocalDate asOfDate,
                                                                   String search,
                                                                   boolean overdueOnly,
                                                                   boolean msmeOnly,
                                                                   UUID specificPartyId,
                                                                   int page,
                                                                   int size) {
        String partyJoin = partyType == ArApPartyType.CUSTOMER
                ? "JOIN customer p ON p.id = o.party_id AND p.organization_id = :orgId"
                : "JOIN supplier p ON p.id = o.party_id AND p.organization_id = :orgId";
        String codeCol = partyType == ArApPartyType.CUSTOMER ? "p.customer_code" : "p.supplier_code";
        String msmeCols = partyType == ArApPartyType.CUSTOMER
                ? "FALSE AS is_msme, NULL AS msme_udyam_number"
                : "p.is_msme, p.msme_udyam_number";

        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        if (specificPartyId != null) {
            where.append(" AND o.party_id = :partyId ");
        }
        if (search != null && !search.isBlank()) {
            where.append(" AND (LOWER(p.name) LIKE :searchPattern OR LOWER(").append(codeCol).append(") LIKE :searchPattern) ");
        }
        if (partyType == ArApPartyType.SUPPLIER && msmeOnly) {
            where.append(" AND p.is_msme = TRUE ");
        }
        String having = overdueOnly ? " HAVING COALESCE(SUM(CASE WHEN o.days_overdue > 0 THEN o.outstanding_amount ELSE 0 END), 0) > 0 " : "";

        String groupedSql = baseOpenDocsCte(partyType) + """
                SELECT
                    o.party_id,
                    %s AS party_code,
                    p.name AS party_name,
                    %s,
                    COALESCE(SUM(o.outstanding_amount), 0) AS total_outstanding,
                    COALESCE(SUM(CASE WHEN o.days_overdue > 0 THEN o.outstanding_amount ELSE 0 END), 0) AS total_overdue,
                    COALESCE(SUM(CASE WHEN o.days_overdue = 0 THEN o.outstanding_amount ELSE 0 END), 0) AS current_amount,
                    COALESCE(SUM(CASE WHEN o.days_overdue BETWEEN 1 AND 30 THEN o.outstanding_amount ELSE 0 END), 0) AS d1_30,
                    COALESCE(SUM(CASE WHEN o.days_overdue BETWEEN 31 AND 60 THEN o.outstanding_amount ELSE 0 END), 0) AS d31_60,
                    COALESCE(SUM(CASE WHEN o.days_overdue BETWEEN 61 AND 90 THEN o.outstanding_amount ELSE 0 END), 0) AS d61_90,
                    COALESCE(SUM(CASE WHEN o.days_overdue > 90 THEN o.outstanding_amount ELSE 0 END), 0) AS d_over_90,
                    COUNT(*) AS open_doc_count,
                    COALESCE(SUM(CASE WHEN o.days_overdue > 0 THEN 1 ELSE 0 END), 0) AS overdue_doc_count,
                    COALESCE(MAX(o.days_overdue), 0) AS max_days_overdue
                FROM open_docs o
                %s
                %s
                GROUP BY o.party_id, %s, p.name%s
                %s
                """.formatted(
                codeCol,
                msmeCols,
                partyJoin,
                where,
                codeCol,
                partyType == ArApPartyType.SUPPLIER ? ", p.is_msme, p.msme_udyam_number" : "",
                having
        );

        String countSql = "SELECT COUNT(*) FROM (" + groupedSql + ") t";
        Query countQuery = entityManager.createNativeQuery(countSql);
        bindPartyParams(countQuery, organizationId, asOfDate, search, specificPartyId);
        long total = num(countQuery.getSingleResult());

        String pagedSql = groupedSql + " ORDER BY total_outstanding DESC, party_name ASC LIMIT :limit OFFSET :offset";
        Query dataQuery = entityManager.createNativeQuery(pagedSql);
        bindPartyParams(dataQuery, organizationId, asOfDate, search, specificPartyId);
        dataQuery.setParameter("limit", size);
        dataQuery.setParameter("offset", page * size);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = dataQuery.getResultList();
        List<ArApPartyAgingRowDto> content = new ArrayList<>(rows.size());
        for (Object[] r : rows) {
            content.add(new ArApPartyAgingRowDto(
                    uuid(r[0]),
                    partyType,
                    str(r[1]),
                    str(r[2]),
                    bool(r[3]),
                    str(r[4]),
                    bd(r[5]),
                    bd(r[6]),
                    bd(r[7]),
                    bd(r[8]),
                    bd(r[9]),
                    bd(r[10]),
                    bd(r[11]),
                    num(r[12]),
                    num(r[13]),
                    (int) num(r[14])
            ));
        }
        int totalPages = size <= 0 ? 0 : (int) Math.ceil((double) total / size);
        return new PaginatedResponse<>(content, page, size, total, totalPages, (page + 1) >= totalPages);
    }

    public PaginatedResponse<ArApOutstandingDocumentDto> fetchOutstandingDocuments(UUID organizationId,
                                                                                    ArApPartyType partyType,
                                                                                    UUID partyId,
                                                                                    LocalDate asOfDate,
                                                                                    String search,
                                                                                    boolean overdueOnly,
                                                                                    boolean msmeOnly,
                                                                                    ArApAgingBucket agingBucket,
                                                                                    int page,
                                                                                    int size) {
        String joinSupplier = partyType == ArApPartyType.SUPPLIER
                ? "JOIN supplier s ON s.id = o.party_id AND s.organization_id = :orgId"
                : "";
        String msmeCols = partyType == ArApPartyType.SUPPLIER
                ? "s.is_msme, s.msme_udyam_number"
                : "FALSE AS is_msme, NULL AS msme_udyam_number";

        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        if (partyId != null) {
            where.append(" AND o.party_id = :partyId ");
        }
        if (search != null && !search.isBlank()) {
            where.append(" AND (LOWER(o.party_name) LIKE :searchPattern OR LOWER(o.document_number) LIKE :searchPattern) ");
        }
        if (overdueOnly) {
            where.append(" AND o.days_overdue > 0 ");
        }
        if (partyType == ArApPartyType.SUPPLIER && msmeOnly) {
            where.append(" AND s.is_msme = TRUE ");
        }
        if (agingBucket != null) {
            where.append(switch (agingBucket) {
                case CURRENT -> " AND o.days_overdue = 0 ";
                case DAYS_1_30 -> " AND o.days_overdue BETWEEN 1 AND 30 ";
                case DAYS_31_60 -> " AND o.days_overdue BETWEEN 31 AND 60 ";
                case DAYS_61_90 -> " AND o.days_overdue BETWEEN 61 AND 90 ";
                case DAYS_OVER_90 -> " AND o.days_overdue > 90 ";
            });
        }

        String baseFrom = baseOpenDocsCte(partyType) + """
                FROM open_docs o
                %s
                %s
                """.formatted(joinSupplier, where);

        // Extract CTE + FROM cleanly
        String cte = baseOpenDocsCte(partyType);
        String fromWhere = " FROM open_docs o " + joinSupplier + where;

        String countSql = cte + " SELECT COUNT(*) " + fromWhere;
        Query countQuery = entityManager.createNativeQuery(countSql);
        bindPartyParams(countQuery, organizationId, asOfDate, search, partyId);
        long total = num(countQuery.getSingleResult());

        String dataSql = cte + """
                SELECT
                    o.document_id,
                    o.document_type,
                    o.document_number,
                    o.document_date,
                    o.due_date,
                    o.effective_due_date,
                    o.due_date_fallback_used,
                    o.party_id,
                    o.party_name,
                    o.reverse_charge,
                    %s,
                    o.original_party_amount,
                    o.allocated_amount,
                    o.outstanding_amount,
                    o.days_overdue
                %s
                ORDER BY o.days_overdue DESC, o.effective_due_date ASC, o.document_number ASC
                LIMIT :limit OFFSET :offset
                """.formatted(msmeCols, fromWhere);

        Query dataQuery = entityManager.createNativeQuery(dataSql);
        bindPartyParams(dataQuery, organizationId, asOfDate, search, partyId);
        dataQuery.setParameter("limit", size);
        dataQuery.setParameter("offset", page * size);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = dataQuery.getResultList();
        List<ArApOutstandingDocumentDto> content = new ArrayList<>(rows.size());
        for (Object[] r : rows) {
            BigDecimal origAmt = bd(r[12]);
            BigDecimal allocAmt = bd(r[13]);
            BigDecimal outAmt = bd(r[14]);
            int daysOverdue = (int) num(r[15]);
            GstSettlementStatus status;
            if (allocAmt.compareTo(BigDecimal.ZERO) <= 0) {
                status = GstSettlementStatus.UNPAID;
            } else if (outAmt.compareTo(BigDecimal.ZERO) <= 0) {
                status = GstSettlementStatus.PAID;
            } else {
                status = GstSettlementStatus.PARTIAL;
            }
            content.add(new ArApOutstandingDocumentDto(
                    uuid(r[0]),
                    GstDocumentType.valueOf(str(r[1])),
                    str(r[2]),
                    localDate(r[3]),
                    localDate(r[4]),
                    localDate(r[5]),
                    bool(r[6]),
                    partyType,
                    uuid(r[7]),
                    str(r[8]),
                    bool(r[9]),
                    bool(r[10]),
                    str(r[11]),
                    origAmt,
                    allocAmt,
                    outAmt,
                    status,
                    daysOverdue,
                    classifyBucket(daysOverdue)
            ));
        }
        int totalPages = size <= 0 ? 0 : (int) Math.ceil((double) total / size);
        return new PaginatedResponse<>(content, page, size, total, totalPages, (page + 1) >= totalPages);
    }

    public MsmeAggregates fetchMsmeSuppliers(UUID organizationId,
                                             LocalDate asOfDate,
                                             String msmeFilter,
                                             boolean overdueOnly,
                                             int alertThresholdDays,
                                             String search,
                                             int page,
                                             int size) {
        String normalizedFilter = msmeFilter == null ? "ALL" : msmeFilter.trim().toUpperCase(Locale.ROOT);
        StringBuilder where = new StringBuilder(" WHERE s.organization_id = :orgId ");
        if ("MSME_ONLY".equals(normalizedFilter)) {
            where.append(" AND s.is_msme = TRUE ");
        } else if ("NON_MSME".equals(normalizedFilter)) {
            where.append(" AND s.is_msme = FALSE ");
        }
        if (search != null && !search.isBlank()) {
            where.append(" AND (LOWER(s.name) LIKE :searchPattern OR LOWER(s.supplier_code) LIKE :searchPattern OR LOWER(COALESCE(s.msme_udyam_number, '')) LIKE :searchPattern) ");
        }
        String having = overdueOnly
                ? " HAVING COALESCE(SUM(CASE WHEN o.days_overdue > 0 THEN o.outstanding_amount ELSE 0 END), 0) > 0 "
                : " HAVING COALESCE(SUM(o.outstanding_amount), 0) > 0 ";

        String cte = baseOpenDocsCte(ArApPartyType.SUPPLIER);
        String groupedSql = cte + """
                SELECT
                    s.id AS supplier_id,
                    s.supplier_code,
                    s.name AS supplier_name,
                    s.is_msme,
                    s.msme_udyam_number,
                    COALESCE(SUM(o.outstanding_amount), 0) AS total_outstanding,
                    COALESCE(SUM(CASE WHEN o.days_overdue > 0 THEN o.outstanding_amount ELSE 0 END), 0) AS total_overdue,
                    MIN(o.effective_due_date) AS earliest_due_date,
                    COALESCE(MAX(o.days_overdue), 0) AS max_days_overdue,
                    COUNT(o.document_id) AS open_doc_count
                FROM supplier s
                JOIN open_docs o ON o.party_id = s.id
                %s
                GROUP BY s.id, s.supplier_code, s.name, s.is_msme, s.msme_udyam_number
                %s
                """.formatted(where, having);

        // Summary totals strictly for MSME suppliers across the filtered/unfiltered org view
        String msmeTotalsSql = cte + """
                SELECT
                    COUNT(DISTINCT CASE WHEN s.is_msme = TRUE THEN s.id END) AS msme_supplier_count,
                    COALESCE(SUM(CASE WHEN s.is_msme = TRUE THEN o.outstanding_amount ELSE 0 END), 0) AS msme_outstanding,
                    COALESCE(SUM(CASE WHEN s.is_msme = TRUE AND o.days_overdue > 0 THEN o.outstanding_amount ELSE 0 END), 0) AS msme_overdue
                FROM supplier s
                JOIN open_docs o ON o.party_id = s.id
                WHERE s.organization_id = :orgId
                """;
        Query totalsQuery = entityManager.createNativeQuery(msmeTotalsSql);
        totalsQuery.setParameter("orgId", organizationId);
        totalsQuery.setParameter("asOfDate", Date.valueOf(asOfDate));
        Object[] totalsRow = (Object[]) totalsQuery.getSingleResult();

        String thresholdCountSql = cte + """
                SELECT COUNT(*) FROM (
                    SELECT s.id
                    FROM supplier s
                    JOIN open_docs o ON o.party_id = s.id
                    WHERE s.organization_id = :orgId AND s.is_msme = TRUE
                    GROUP BY s.id
                    HAVING COALESCE(SUM(CASE WHEN o.days_overdue > 0 THEN o.outstanding_amount ELSE 0 END), 0) > 0
                       AND COALESCE(MAX(o.days_overdue), 0) >= :threshold
                ) t
                """;
        Query thresholdQuery = entityManager.createNativeQuery(thresholdCountSql);
        thresholdQuery.setParameter("orgId", organizationId);
        thresholdQuery.setParameter("asOfDate", Date.valueOf(asOfDate));
        thresholdQuery.setParameter("threshold", alertThresholdDays);
        long exceedingThreshold = num(thresholdQuery.getSingleResult());

        String countSql = "SELECT COUNT(*) FROM (" + groupedSql + ") t";
        Query countQuery = entityManager.createNativeQuery(countSql);
        bindPartyParams(countQuery, organizationId, asOfDate, search, null);
        long total = num(countQuery.getSingleResult());

        String dataSql = groupedSql + " ORDER BY max_days_overdue DESC, total_outstanding DESC, supplier_name ASC LIMIT :limit OFFSET :offset";
        Query dataQuery = entityManager.createNativeQuery(dataSql);
        bindPartyParams(dataQuery, organizationId, asOfDate, search, null);
        dataQuery.setParameter("limit", size);
        dataQuery.setParameter("offset", page * size);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = dataQuery.getResultList();
        List<ArApMsmeRawRow> rawRows = new ArrayList<>(rows.size());
        for (Object[] r : rows) {
            rawRows.add(new ArApMsmeRawRow(
                    uuid(r[0]),
                    str(r[1]),
                    str(r[2]),
                    bool(r[3]),
                    str(r[4]),
                    bd(r[5]),
                    bd(r[6]),
                    localDate(r[7]),
                    (int) num(r[8]),
                    num(r[9])
            ));
        }
        return new MsmeAggregates(
                num(totalsRow[0]),
                bd(totalsRow[1]),
                bd(totalsRow[2]),
                exceedingThreshold,
                total,
                rawRows
        );
    }

    public record ArApMsmeRawRow(
            UUID supplierId,
            String supplierCode,
            String supplierName,
            boolean isMsme,
            String msmeUdyamNumber,
            BigDecimal totalOutstanding,
            BigDecimal totalOverdue,
            LocalDate earliestDueDate,
            int maxDaysOverdue,
            long openDocumentCount
    ) {}

    public record MsmeAggregates(
            long totalMsmeSuppliers,
            BigDecimal totalMsmeOutstanding,
            BigDecimal totalMsmeOverdue,
            long msmeSuppliersExceedingThreshold,
            long totalElements,
            List<ArApMsmeRawRow> rows
    ) {}

    public CreditExposureAggregates fetchCreditExposure(UUID organizationId,
                                                        LocalDate asOfDate,
                                                        String search,
                                                        boolean exceededOnly,
                                                        int page,
                                                        int size) {
        String cte = baseOpenDocsCte(ArApPartyType.CUSTOMER);
        StringBuilder where = new StringBuilder(" WHERE c.organization_id = :orgId AND c.is_active = TRUE ");
        if (search != null && !search.isBlank()) {
            where.append(" AND (LOWER(c.name) LIKE :searchPattern OR LOWER(c.customer_code) LIKE :searchPattern) ");
        }
        if (exceededOnly) {
            where.append(" AND COALESCE(c.credit_limit, 0) > 0 AND COALESCE(ar.open_receivables, 0) > COALESCE(c.credit_limit, 0) ");
        }

        String baseSql = cte + """
                , cust_ar AS (
                    SELECT o.party_id AS customer_id, COALESCE(SUM(o.outstanding_amount), 0) AS open_receivables
                    FROM open_docs o
                    GROUP BY o.party_id
                )
                SELECT
                    c.id,
                    c.customer_code,
                    c.name,
                    COALESCE(c.credit_limit, 0) AS credit_limit,
                    COALESCE(ar.open_receivables, 0) AS open_receivables
                FROM customer c
                LEFT JOIN cust_ar ar ON ar.customer_id = c.id
                %s
                """.formatted(where);

        String totalsSql = cte + """
                , cust_ar AS (
                    SELECT o.party_id AS customer_id, COALESCE(SUM(o.outstanding_amount), 0) AS open_receivables
                    FROM open_docs o
                    GROUP BY o.party_id
                )
                SELECT
                    COALESCE(SUM(CASE WHEN COALESCE(c.credit_limit, 0) > 0 AND COALESCE(ar.open_receivables, 0) > COALESCE(c.credit_limit, 0) THEN 1 ELSE 0 END), 0) AS exceeded_count,
                    COALESCE(SUM(COALESCE(c.credit_limit, 0)), 0) AS total_limit,
                    COALESCE(SUM(COALESCE(ar.open_receivables, 0)), 0) AS total_open,
                    COALESCE(SUM(CASE WHEN COALESCE(c.credit_limit, 0) > 0 AND COALESCE(ar.open_receivables, 0) > COALESCE(c.credit_limit, 0)
                                      THEN COALESCE(ar.open_receivables, 0) - COALESCE(c.credit_limit, 0) ELSE 0 END), 0) AS total_excess
                FROM customer c
                LEFT JOIN cust_ar ar ON ar.customer_id = c.id
                WHERE c.organization_id = :orgId AND c.is_active = TRUE
                """;
        Query totalsQuery = entityManager.createNativeQuery(totalsSql);
        totalsQuery.setParameter("orgId", organizationId);
        totalsQuery.setParameter("asOfDate", Date.valueOf(asOfDate));
        Object[] totalsRow = (Object[]) totalsQuery.getSingleResult();

        String countSql = "SELECT COUNT(*) FROM (" + baseSql + ") t";
        Query countQuery = entityManager.createNativeQuery(countSql);
        bindPartyParams(countQuery, organizationId, asOfDate, search, null);
        long total = num(countQuery.getSingleResult());

        String dataSql = baseSql + " ORDER BY open_receivables DESC, c.name ASC LIMIT :limit OFFSET :offset";
        Query dataQuery = entityManager.createNativeQuery(dataSql);
        bindPartyParams(dataQuery, organizationId, asOfDate, search, null);
        dataQuery.setParameter("limit", size);
        dataQuery.setParameter("offset", page * size);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = dataQuery.getResultList();
        List<ArApCreditExposureRowDto> mapped = new ArrayList<>(rows.size());
        for (Object[] r : rows) {
            BigDecimal limit = bd(r[3]);
            BigDecimal open = bd(r[4]);
            BigDecimal utilPct;
            BigDecimal avail;
            BigDecimal excess;
            String warn;
            if (limit.compareTo(BigDecimal.ZERO) <= 0) {
                utilPct = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                avail = BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
                excess = BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
                warn = "NO_LIMIT";
            } else {
                utilPct = open.multiply(new BigDecimal("100")).divide(limit, 2, RoundingMode.HALF_UP);
                if (open.compareTo(limit) > 0) {
                    avail = BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
                    excess = open.subtract(limit).setScale(SCALE, RoundingMode.HALF_UP);
                    warn = "EXCEEDED";
                } else {
                    avail = limit.subtract(open).setScale(SCALE, RoundingMode.HALF_UP);
                    excess = BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
                    warn = utilPct.compareTo(new BigDecimal("80.00")) >= 0 ? "NEAR_LIMIT" : "WITHIN_LIMIT";
                }
            }
            mapped.add(new ArApCreditExposureRowDto(
                    uuid(r[0]), str(r[1]), str(r[2]), limit, open, utilPct, avail, excess, warn));
        }
        return new CreditExposureAggregates(
                num(totalsRow[0]), bd(totalsRow[1]), bd(totalsRow[2]), bd(totalsRow[3]), total, mapped);
    }

    public List<StatementTxRow> fetchStatementTransactions(UUID organizationId,
                                                           ArApPartyType partyType,
                                                           UUID partyId,
                                                           LocalDate toDate) {
        String gstPartyType = partyType == ArApPartyType.CUSTOMER ? "CUSTOMER" : "SUPPLIER";
        String voucherType = partyType == ArApPartyType.CUSTOMER ? "RECEIPT" : "PAYMENT";
        String partyCol = partyType == ArApPartyType.CUSTOMER ? "v.customer_id" : "v.supplier_id";
        String docTypes = partyType == ArApPartyType.CUSTOMER
                ? "'SALES_INVOICE', 'SALES_DEBIT_NOTE', 'SALES_CREDIT_NOTE'"
                : "'PURCHASE_BILL', 'PURCHASE_DEBIT_NOTE', 'PURCHASE_CREDIT_NOTE'";

        String sql = """
                SELECT tx_id, tx_date, entry_type, ref_number, description, debit_amt, credit_amt, created_ts
                FROM (
                    SELECT
                        d.id AS tx_id,
                        d.document_date AS tx_date,
                        d.document_type AS entry_type,
                        d.document_number AS ref_number,
                        COALESCE(d.notes, d.document_type) AS description,
                        CASE
                            WHEN d.document_type IN ('SALES_INVOICE', 'SALES_DEBIT_NOTE', 'PURCHASE_BILL', 'PURCHASE_DEBIT_NOTE')
                            THEN CASE WHEN d.document_type IN ('PURCHASE_BILL', 'PURCHASE_DEBIT_NOTE') AND d.reverse_charge = TRUE
                                      THEN d.taxable_total ELSE d.grand_total END
                            ELSE 0
                        END AS debit_amt,
                        CASE
                            WHEN d.document_type IN ('SALES_CREDIT_NOTE', 'PURCHASE_CREDIT_NOTE')
                            THEN CASE WHEN d.document_type = 'PURCHASE_CREDIT_NOTE' AND d.reverse_charge = TRUE
                                      THEN d.taxable_total ELSE d.grand_total END
                            ELSE 0
                        END AS credit_amt,
                        d.created_at AS created_ts
                    FROM gst_document d
                    WHERE d.organization_id = :orgId
                      AND d.party_type = '%s'
                      AND d.party_id = :partyId
                      AND d.status = 'POSTED'
                      AND d.reversal_of_document_id IS NULL
                      AND d.document_type IN (%s)
                      AND d.document_date <= CAST(:toDate AS date)

                    UNION ALL

                    SELECT
                        v.id AS tx_id,
                        v.voucher_date AS tx_date,
                        v.voucher_type AS entry_type,
                        v.voucher_number AS ref_number,
                        COALESCE(v.narration, v.voucher_type) AS description,
                        0 AS debit_amt,
                        v.amount AS credit_amt,
                        v.created_at AS created_ts
                    FROM accounting_voucher v
                    WHERE v.organization_id = :orgId
                      AND %s = :partyId
                      AND v.voucher_type = '%s'
                      AND v.status = 'POSTED'
                      AND v.reversal_of_voucher_id IS NULL
                      AND v.voucher_date <= CAST(:toDate AS date)
                ) combined
                ORDER BY tx_date ASC, created_ts ASC, tx_id ASC
                """.formatted(gstPartyType, docTypes, partyCol, voucherType);

        Query q = entityManager.createNativeQuery(sql);
        q.setParameter("orgId", organizationId);
        q.setParameter("partyId", partyId);
        q.setParameter("toDate", Date.valueOf(toDate));

        @SuppressWarnings("unchecked")
        List<Object[]> rows = q.getResultList();
        List<StatementTxRow> out = new ArrayList<>(rows.size());
        for (Object[] r : rows) {
            out.add(new StatementTxRow(
                    uuid(r[0]),
                    localDate(r[1]),
                    str(r[2]),
                    str(r[3]),
                    str(r[4]),
                    bd(r[5]),
                    bd(r[6])
            ));
        }
        return out;
    }

    public ReconciliationAggregates fetchReconciliationItems(UUID organizationId,
                                                             boolean discrepanciesOnly,
                                                             int page,
                                                             int size) {
        String checksCte = """
                WITH doc_expected AS (
                    SELECT
                        d.id AS entity_id,
                        d.document_number AS ref_num,
                        d.paid_amount AS stored_paid,
                        d.outstanding_amount AS stored_out,
                        CASE
                            WHEN d.reversal_of_document_id IS NULL
                                 AND d.document_type IN ('SALES_INVOICE', 'SALES_DEBIT_NOTE', 'PURCHASE_BILL', 'PURCHASE_DEBIT_NOTE')
                            THEN COALESCE(a.active_sum, 0)
                            ELSE 0
                        END AS exp_paid,
                        CASE
                            WHEN d.reversal_of_document_id IS NULL
                                 AND d.document_type IN ('SALES_INVOICE', 'SALES_DEBIT_NOTE', 'PURCHASE_BILL', 'PURCHASE_DEBIT_NOTE')
                            THEN GREATEST(0, (CASE WHEN d.document_type IN ('PURCHASE_BILL', 'PURCHASE_DEBIT_NOTE') AND d.reverse_charge = TRUE
                                                   THEN d.taxable_total ELSE d.grand_total END) - COALESCE(a.active_sum, 0))
                            ELSE 0
                        END AS exp_out
                    FROM gst_document d
                    LEFT JOIN (
                        SELECT target_gst_document_id, SUM(allocated_amount) AS active_sum
                        FROM ar_ap_allocation
                        WHERE organization_id = :orgId AND status = 'ACTIVE'
                        GROUP BY target_gst_document_id
                    ) a ON a.target_gst_document_id = d.id
                    WHERE d.organization_id = :orgId AND d.status = 'POSTED'
                ),
                voucher_expected AS (
                    SELECT
                        v.id AS entity_id,
                        v.voucher_number AS ref_num,
                        v.allocated_amount AS stored_alloc,
                        COALESCE(a.active_sum, 0) AS exp_alloc
                    FROM accounting_voucher v
                    LEFT JOIN (
                        SELECT source_voucher_id, SUM(allocated_amount) AS active_sum
                        FROM ar_ap_allocation
                        WHERE organization_id = :orgId AND status = 'ACTIVE'
                        GROUP BY source_voucher_id
                    ) a ON a.source_voucher_id = v.id
                    WHERE v.organization_id = :orgId
                      AND v.status = 'POSTED'
                      AND v.voucher_type IN ('RECEIPT', 'PAYMENT')
                      AND (v.customer_id IS NOT NULL OR v.supplier_id IS NOT NULL)
                ),
                all_checks AS (
                    SELECT
                        'GST_DOCUMENT' AS entity_type,
                        entity_id,
                        ref_num,
                        'paid_amount' AS field_name,
                        exp_paid AS expected_amount,
                        stored_paid AS stored_amount,
                        (stored_paid - exp_paid) AS diff,
                        CASE WHEN stored_paid = exp_paid THEN 'MATCHED' ELSE 'DISCREPANCY' END AS status,
                        CASE WHEN stored_paid = exp_paid
                             THEN 'Cached paid_amount matches active allocation sum.'
                             ELSE 'Cached gst_document.paid_amount disagrees with SUM(ACTIVE ar_ap_allocation.allocated_amount).'
                        END AS explanation
                    FROM doc_expected

                    UNION ALL

                    SELECT
                        'GST_DOCUMENT' AS entity_type,
                        entity_id,
                        ref_num,
                        'outstanding_amount' AS field_name,
                        exp_out AS expected_amount,
                        stored_out AS stored_amount,
                        (stored_out - exp_out) AS diff,
                        CASE WHEN stored_out = exp_out THEN 'MATCHED' ELSE 'DISCREPANCY' END AS status,
                        CASE WHEN stored_out = exp_out
                             THEN 'Cached outstanding_amount matches authoritative party amount minus active allocations.'
                             ELSE 'Cached gst_document.outstanding_amount disagrees with authoritative amount minus active allocations.'
                        END AS explanation
                    FROM doc_expected

                    UNION ALL

                    SELECT
                        'ACCOUNTING_VOUCHER' AS entity_type,
                        entity_id,
                        ref_num,
                        'allocated_amount' AS field_name,
                        exp_alloc AS expected_amount,
                        stored_alloc AS stored_amount,
                        (stored_alloc - exp_alloc) AS diff,
                        CASE WHEN stored_alloc = exp_alloc THEN 'MATCHED' ELSE 'DISCREPANCY' END AS status,
                        CASE WHEN stored_alloc = exp_alloc
                             THEN 'Cached voucher allocated_amount matches active source allocation sum.'
                             ELSE 'Cached accounting_voucher.allocated_amount disagrees with SUM(ACTIVE ar_ap_allocation.allocated_amount).'
                        END AS explanation
                    FROM voucher_expected

                    UNION ALL

                    SELECT
                        'AR_AP_ALLOCATION' AS entity_type,
                        al.id AS entity_id,
                        COALESCE(d.document_number, CAST(al.id AS text)) AS ref_num,
                        'party_consistency' AS field_name,
                        al.allocated_amount AS expected_amount,
                        al.allocated_amount AS stored_amount,
                        0 AS diff,
                        CASE
                            WHEN d.id IS NOT NULL
                                 AND d.party_type = al.party_type
                                 AND ((al.party_type = 'CUSTOMER' AND al.customer_id = d.party_id AND al.supplier_id IS NULL)
                                   OR (al.party_type = 'SUPPLIER' AND al.supplier_id = d.party_id AND al.customer_id IS NULL))
                            THEN 'MATCHED'
                            ELSE 'DISCREPANCY'
                        END AS status,
                        CASE
                            WHEN d.id IS NOT NULL
                                 AND d.party_type = al.party_type
                                 AND ((al.party_type = 'CUSTOMER' AND al.customer_id = d.party_id AND al.supplier_id IS NULL)
                                   OR (al.party_type = 'SUPPLIER' AND al.supplier_id = d.party_id AND al.customer_id IS NULL))
                            THEN 'Allocation party and target document party are consistent.'
                            ELSE 'Allocation party metadata does not match target document party or organization.'
                        END AS explanation
                    FROM ar_ap_allocation al
                    LEFT JOIN gst_document d ON d.id = al.target_gst_document_id AND d.organization_id = al.organization_id
                    WHERE al.organization_id = :orgId AND al.status = 'ACTIVE'
                )
                """;

        String summarySql = checksCte + """
                SELECT
                    COUNT(*) AS total_checked,
                    COALESCE(SUM(CASE WHEN status = 'MATCHED' THEN 1 ELSE 0 END), 0) AS matched_count,
                    COALESCE(SUM(CASE WHEN status = 'DISCREPANCY' THEN 1 ELSE 0 END), 0) AS discrepancy_count
                FROM all_checks
                """;
        Query summaryQuery = entityManager.createNativeQuery(summarySql);
        summaryQuery.setParameter("orgId", organizationId);
        Object[] sRow = (Object[]) summaryQuery.getSingleResult();

        String filterWhere = discrepanciesOnly ? " WHERE status = 'DISCREPANCY' " : "";
        String countSql = checksCte + " SELECT COUNT(*) FROM all_checks " + filterWhere;
        Query countQuery = entityManager.createNativeQuery(countSql);
        countQuery.setParameter("orgId", organizationId);
        long totalFiltered = num(countQuery.getSingleResult());

        String dataSql = checksCte + """
                SELECT entity_type, entity_id, ref_num, field_name, expected_amount, stored_amount, diff, status, explanation
                FROM all_checks
                %s
                ORDER BY CASE WHEN status = 'DISCREPANCY' THEN 0 ELSE 1 END, entity_type ASC, ref_num ASC, field_name ASC
                LIMIT :limit OFFSET :offset
                """.formatted(filterWhere);
        Query dataQuery = entityManager.createNativeQuery(dataSql);
        dataQuery.setParameter("orgId", organizationId);
        dataQuery.setParameter("limit", size);
        dataQuery.setParameter("offset", page * size);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = dataQuery.getResultList();
        List<ArApReconciliationItemDto> items = new ArrayList<>(rows.size());
        for (Object[] r : rows) {
            items.add(new ArApReconciliationItemDto(
                    str(r[0]), uuid(r[1]), str(r[2]), str(r[3]),
                    bd(r[4]), bd(r[5]), bd(r[6]), str(r[7]), str(r[8])));
        }
        return new ReconciliationAggregates(num(sRow[0]), num(sRow[1]), num(sRow[2]), totalFiltered, items);
    }

    public record CreditExposureAggregates(
            long customersExceedingLimit,
            BigDecimal totalCreditLimit,
            BigDecimal totalOpenReceivables,
            BigDecimal totalExcessExposure,
            long totalElements,
            List<ArApCreditExposureRowDto> rows
    ) {}

    public record StatementTxRow(
            UUID txId,
            LocalDate transactionDate,
            String entryType,
            String referenceNumber,
            String description,
            BigDecimal debitAmount,
            BigDecimal creditAmount
    ) {}

    public record ReconciliationAggregates(
            long totalChecked,
            long matchedCount,
            long discrepancyCount,
            long totalFiltered,
            List<ArApReconciliationItemDto> rows
    ) {}

    private static void bindPartyParams(Query q, UUID orgId, LocalDate asOfDate, String search, UUID partyId) {
        q.setParameter("orgId", orgId);
        q.setParameter("asOfDate", Date.valueOf(asOfDate));
        if (partyId != null) {
            q.setParameter("partyId", partyId);
        }
        if (search != null && !search.isBlank()) {
            q.setParameter("searchPattern", "%" + search.trim().toLowerCase(Locale.ROOT) + "%");
        }
    }

    public static ArApAgingBucket classifyBucket(int daysOverdue) {
        if (daysOverdue <= 0) return ArApAgingBucket.CURRENT;
        if (daysOverdue <= 30) return ArApAgingBucket.DAYS_1_30;
        if (daysOverdue <= 60) return ArApAgingBucket.DAYS_31_60;
        if (daysOverdue <= 90) return ArApAgingBucket.DAYS_61_90;
        return ArApAgingBucket.DAYS_OVER_90;
    }

    private static BigDecimal bd(Object val) {
        if (val == null) return BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
        if (val instanceof BigDecimal b) return b.setScale(SCALE, RoundingMode.HALF_UP);
        return new BigDecimal(val.toString()).setScale(SCALE, RoundingMode.HALF_UP);
    }

    private static long num(Object val) {
        if (val == null) return 0L;
        if (val instanceof Number n) return n.longValue();
        return Long.parseLong(val.toString());
    }

    private static boolean bool(Object val) {
        if (val == null) return false;
        if (val instanceof Boolean b) return b;
        return Boolean.parseBoolean(val.toString());
    }

    private static String str(Object val) {
        return val != null ? val.toString() : null;
    }

    private static UUID uuid(Object val) {
        if (val == null) return null;
        if (val instanceof UUID u) return u;
        return UUID.fromString(val.toString());
    }

    private static LocalDate localDate(Object val) {
        if (val == null) return null;
        if (val instanceof LocalDate ld) return ld;
        if (val instanceof Date d) return d.toLocalDate();
        return LocalDate.parse(val.toString());
    }
}
