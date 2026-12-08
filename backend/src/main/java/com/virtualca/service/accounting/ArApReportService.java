package com.virtualca.service.accounting;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.arap.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.ArApAllocationRepository;
import com.virtualca.repository.accounting.ArApReportRepository;
import com.virtualca.repository.accounting.CustomerRepository;
import com.virtualca.repository.accounting.SupplierRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class ArApReportService {

    private static final int SCALE = 4;
    private static final int MAX_PAGE_SIZE = 100;

    public static final String MSME_STATUTORY_DISCLAIMER =
            "Informational only: Accounting overdue status is based on document due date (or document date fallback) and does NOT determine legal coverage under Section 43B(h), statutory MSME overdue status, or statutory interest. Acceptance date, MSME classification validity, and statutory payment terms are not tracked.";

    public static final String STATUTORY_UNAVAILABLE_STATUS = "STATUTORY_DETERMINATION_UNAVAILABLE";

    private final ArApReportRepository reportRepository;
    private final ArApAllocationRepository allocationRepository;
    private final CustomerRepository customerRepository;
    private final SupplierRepository supplierRepository;
    private final OrganizationRepository organizationRepository;
    private final ArApSettlementService settlementService;

    public ArApReportService(ArApReportRepository reportRepository,
                             ArApAllocationRepository allocationRepository,
                             CustomerRepository customerRepository,
                             SupplierRepository supplierRepository,
                             OrganizationRepository organizationRepository,
                             ArApSettlementService settlementService) {
        this.reportRepository = reportRepository;
        this.allocationRepository = allocationRepository;
        this.customerRepository = customerRepository;
        this.supplierRepository = supplierRepository;
        this.organizationRepository = organizationRepository;
        this.settlementService = settlementService;
    }

    @Transactional(readOnly = true)
    public ArApAgingSummaryDto getReceivablesSummary(UUID organizationId, LocalDate asOfDate) {
        LocalDate effectiveDate = resolveAsOfDate(asOfDate);
        return reportRepository.fetchAgingSummary(
                organizationId, ArApPartyType.CUSTOMER, effectiveDate, resolveCurrency(organizationId));
    }

    @Transactional(readOnly = true)
    public ArApAgingSummaryDto getPayablesSummary(UUID organizationId, LocalDate asOfDate) {
        LocalDate effectiveDate = resolveAsOfDate(asOfDate);
        return reportRepository.fetchAgingSummary(
                organizationId, ArApPartyType.SUPPLIER, effectiveDate, resolveCurrency(organizationId));
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<ArApPartyAgingRowDto> getCustomerAging(UUID organizationId,
                                                                    LocalDate asOfDate,
                                                                    String search,
                                                                    boolean overdueOnly,
                                                                    int page,
                                                                    int size) {
        return reportRepository.fetchPartyAging(
                organizationId, ArApPartyType.CUSTOMER, resolveAsOfDate(asOfDate),
                search, overdueOnly, false, null, safePage(page), safeSize(size));
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<ArApPartyAgingRowDto> getSupplierAging(UUID organizationId,
                                                                    LocalDate asOfDate,
                                                                    String search,
                                                                    boolean overdueOnly,
                                                                    boolean msmeOnly,
                                                                    int page,
                                                                    int size) {
        return reportRepository.fetchPartyAging(
                organizationId, ArApPartyType.SUPPLIER, resolveAsOfDate(asOfDate),
                search, overdueOnly, msmeOnly, null, safePage(page), safeSize(size));
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<ArApOutstandingDocumentDto> getOutstandingDocuments(UUID organizationId,
                                                                                ArApPartyType partyType,
                                                                                UUID partyId,
                                                                                LocalDate asOfDate,
                                                                                String search,
                                                                                boolean overdueOnly,
                                                                                boolean msmeOnly,
                                                                                ArApAgingBucket agingBucket,
                                                                                int page,
                                                                                int size) {
        if (partyType == null) {
            throw new IllegalArgumentException("partyType is required (CUSTOMER or SUPPLIER)");
        }
        if (partyId != null) {
            validatePartyExists(organizationId, partyType, partyId);
        }
        return reportRepository.fetchOutstandingDocuments(
                organizationId, partyType, partyId, resolveAsOfDate(asOfDate),
                search, overdueOnly, msmeOnly, agingBucket, safePage(page), safeSize(size));
    }

    @Transactional(readOnly = true)
    public ArApPartyAgingDetailDto getPartyAgingDetail(UUID organizationId,
                                                       ArApPartyType partyType,
                                                       UUID partyId,
                                                       LocalDate asOfDate,
                                                       int page,
                                                       int size) {
        if (partyType == null || partyId == null) {
            throw new IllegalArgumentException("partyType and partyId are required");
        }
        LocalDate effectiveDate = resolveAsOfDate(asOfDate);
        int p = safePage(page);
        int s = safeSize(size);

        String partyCode;
        String partyName;
        boolean isMsme = false;
        String udyam = null;
        if (partyType == ArApPartyType.CUSTOMER) {
            Customer c = customerRepository.findByIdAndOrganizationId(partyId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Customer not found in organization"));
            partyCode = c.getCustomerCode();
            partyName = c.getName();
        } else {
            Supplier sup = supplierRepository.findByIdAndOrganizationId(partyId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier not found in organization"));
            partyCode = sup.getSupplierCode();
            partyName = sup.getName();
            isMsme = sup.isMsme();
            udyam = sup.getMsmeUdyamNumber();
        }

        PaginatedResponse<ArApPartyAgingRowDto> summaryPage = reportRepository.fetchPartyAging(
                organizationId, partyType, effectiveDate, null, false, false, partyId, 0, 1);
        ArApPartyAgingRowDto summary = summaryPage.getContent().isEmpty()
                ? zeroPartySummary(partyId, partyType, partyCode, partyName, isMsme, udyam)
                : summaryPage.getContent().get(0);

        PaginatedResponse<ArApOutstandingDocumentDto> openDocs = reportRepository.fetchOutstandingDocuments(
                organizationId, partyType, partyId, effectiveDate, null, false, false, null, p, s);

        UUID customerId = partyType == ArApPartyType.CUSTOMER ? partyId : null;
        UUID supplierId = partyType == ArApPartyType.SUPPLIER ? partyId : null;
        Page<ArApAllocation> allocPage = allocationRepository.findFiltered(
                organizationId, partyType, customerId, supplierId, PageRequest.of(p, s));
        List<ArApAllocationResponse> allocDtos = allocPage.getContent().stream().map(this::toAllocationResponse).toList();
        PaginatedResponse<ArApAllocationResponse> settlementHistory = new PaginatedResponse<>(
                allocDtos, allocPage.getNumber(), allocPage.getSize(),
                allocPage.getTotalElements(), allocPage.getTotalPages(), allocPage.isLast());

        return new ArApPartyAgingDetailDto(
                organizationId, partyType, partyId, partyCode, partyName, isMsme, udyam,
                effectiveDate, summary, openDocs, settlementHistory);
    }

    @Transactional(readOnly = true)
    public ArApMsmeReportDto getMsmeSupplierReport(UUID organizationId,
                                                   LocalDate asOfDate,
                                                   String msmeFilter,
                                                   boolean overdueOnly,
                                                   int alertThresholdDays,
                                                   String search,
                                                   int page,
                                                   int size) {
        LocalDate effectiveDate = resolveAsOfDate(asOfDate);
        int safeThreshold = Math.max(0, alertThresholdDays);
        int p = safePage(page);
        int s = safeSize(size);

        ArApReportRepository.MsmeAggregates agg = reportRepository.fetchMsmeSuppliers(
                organizationId, effectiveDate, msmeFilter, overdueOnly, safeThreshold, search, p, s);

        List<ArApMsmeSupplierRowDto> mapped = agg.rows().stream().map(r -> {
            String metadataStatus;
            String note;
            if (!r.isMsme()) {
                metadataStatus = "NON_MSME";
                note = "Supplier is not flagged as MSME; statutory Section 43B(h) determination is not applicable.";
            } else if (r.msmeUdyamNumber() == null || r.msmeUdyamNumber().isBlank()) {
                metadataStatus = "MSME_UDYAM_MISSING";
                note = "MSME flag recorded without Udyam number, acceptance date, or statutory terms; statutory determination unavailable.";
            } else {
                metadataStatus = "MSME_UDYAM_RECORDED";
                note = "Udyam recorded; acceptance date, classification validity, and statutory terms are not tracked, so statutory determination is unavailable.";
            }
            boolean alert = r.isMsme()
                    && r.totalOverdue().compareTo(BigDecimal.ZERO) > 0
                    && r.maxDaysOverdue() >= safeThreshold;
            return new ArApMsmeSupplierRowDto(
                    r.supplierId(),
                    r.supplierCode(),
                    r.supplierName(),
                    r.isMsme(),
                    r.msmeUdyamNumber(),
                    metadataStatus,
                    STATUTORY_UNAVAILABLE_STATUS,
                    note,
                    r.totalOutstanding(),
                    r.totalOverdue(),
                    r.earliestDueDate(),
                    r.maxDaysOverdue(),
                    r.openDocumentCount(),
                    alert
            );
        }).toList();

        int totalPages = s <= 0 ? 0 : (int) Math.ceil((double) agg.totalElements() / s);
        PaginatedResponse<ArApMsmeSupplierRowDto> paged = new PaginatedResponse<>(
                mapped, p, s, agg.totalElements(), totalPages, (p + 1) >= totalPages);

        return new ArApMsmeReportDto(
                organizationId,
                effectiveDate,
                resolveCurrency(organizationId),
                safeThreshold,
                agg.totalMsmeSuppliers(),
                agg.totalMsmeOutstanding(),
                agg.totalMsmeOverdue(),
                agg.msmeSuppliersExceedingThreshold(),
                MSME_STATUTORY_DISCLAIMER,
                paged
        );
    }

    @Transactional(readOnly = true)
    public ArApCreditExposureReportDto getCreditExposure(UUID organizationId,
                                                         LocalDate asOfDate,
                                                         String search,
                                                         boolean exceededOnly,
                                                         int page,
                                                         int size) {
        LocalDate effectiveDate = resolveAsOfDate(asOfDate);
        int p = safePage(page);
        int s = safeSize(size);
        ArApReportRepository.CreditExposureAggregates agg = reportRepository.fetchCreditExposure(
                organizationId, effectiveDate, search, exceededOnly, p, s);
        int totalPages = s <= 0 ? 0 : (int) Math.ceil((double) agg.totalElements() / s);
        PaginatedResponse<ArApCreditExposureRowDto> paged = new PaginatedResponse<>(
                agg.rows(), p, s, agg.totalElements(), totalPages, (p + 1) >= totalPages);
        return new ArApCreditExposureReportDto(
                organizationId,
                effectiveDate,
                resolveCurrency(organizationId),
                agg.customersExceedingLimit(),
                agg.totalCreditLimit(),
                agg.totalOpenReceivables(),
                agg.totalExcessExposure(),
                paged
        );
    }

    @Transactional(readOnly = true)
    public ArApAccountStatementDto getAccountStatement(UUID organizationId,
                                                       ArApPartyType partyType,
                                                       UUID partyId,
                                                       LocalDate fromDate,
                                                       LocalDate toDate) {
        if (partyType == null || partyId == null) {
            throw new IllegalArgumentException("partyType and partyId are required");
        }
        LocalDate effectiveTo = resolveAsOfDate(toDate);
        if (fromDate != null && fromDate.isAfter(effectiveTo)) {
            throw new IllegalArgumentException("fromDate cannot be after toDate");
        }

        String partyCode;
        String partyName;
        BigDecimal masterOpening;
        if (partyType == ArApPartyType.CUSTOMER) {
            Customer c = customerRepository.findByIdAndOrganizationId(partyId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Customer not found in organization"));
            partyCode = c.getCustomerCode();
            partyName = c.getName();
            masterOpening = c.getOpeningBalance() != null ? c.getOpeningBalance() : BigDecimal.ZERO;
        } else {
            Supplier sup = supplierRepository.findByIdAndOrganizationId(partyId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier not found in organization"));
            partyCode = sup.getSupplierCode();
            partyName = sup.getName();
            masterOpening = sup.getOpeningBalance() != null ? sup.getOpeningBalance() : BigDecimal.ZERO;
        }

        List<ArApReportRepository.StatementTxRow> allTxs = reportRepository.fetchStatementTransactions(
                organizationId, partyType, partyId, effectiveTo);

        BigDecimal running = masterOpening.setScale(SCALE, RoundingMode.HALF_UP);
        for (ArApReportRepository.StatementTxRow tx : allTxs) {
            if (fromDate != null && tx.transactionDate().isBefore(fromDate)) {
                running = running.add(tx.debitAmount()).subtract(tx.creditAmount()).setScale(SCALE, RoundingMode.HALF_UP);
            }
        }
        BigDecimal periodOpening = running;
        BigDecimal totalDebits = BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal totalCredits = BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
        List<ArApStatementLineDto> lines = new java.util.ArrayList<>();

        for (ArApReportRepository.StatementTxRow tx : allTxs) {
            if (fromDate == null || !tx.transactionDate().isBefore(fromDate)) {
                running = running.add(tx.debitAmount()).subtract(tx.creditAmount()).setScale(SCALE, RoundingMode.HALF_UP);
                totalDebits = totalDebits.add(tx.debitAmount()).setScale(SCALE, RoundingMode.HALF_UP);
                totalCredits = totalCredits.add(tx.creditAmount()).setScale(SCALE, RoundingMode.HALF_UP);
                lines.add(new ArApStatementLineDto(
                        tx.txId(),
                        tx.transactionDate(),
                        tx.entryType(),
                        tx.referenceNumber(),
                        tx.description(),
                        tx.debitAmount().setScale(SCALE, RoundingMode.HALF_UP),
                        tx.creditAmount().setScale(SCALE, RoundingMode.HALF_UP),
                        running
                ));
            }
        }

        UUID custId = partyType == ArApPartyType.CUSTOMER ? partyId : null;
        UUID suppId = partyType == ArApPartyType.SUPPLIER ? partyId : null;
        List<ArApAllocationResponse> allocations = allocationRepository
                .findFiltered(organizationId, partyType, custId, suppId, PageRequest.of(0, MAX_PAGE_SIZE))
                .getContent()
                .stream()
                .filter(a -> !a.getAllocationDate().isAfter(effectiveTo)
                        && (fromDate == null || !a.getAllocationDate().isBefore(fromDate)))
                .map(this::toAllocationResponse)
                .toList();

        ArApPartySettlementSummaryDto partySummary = settlementService.getPartySettlementSummary(
                organizationId, partyType, partyId);

        String basisNote = "Running balance starts from the party master opening balance plus posted non-reversed GST documents and party receipts/payments; reverse-charge purchase documents use taxable_total. Allocation and reversal records are listed separately for traceability without double counting.";

        return new ArApAccountStatementDto(
                organizationId,
                partyType,
                partyId,
                partyCode,
                partyName,
                resolveCurrency(organizationId),
                fromDate,
                effectiveTo,
                periodOpening,
                totalDebits,
                totalCredits,
                running,
                partySummary.totalOpenTargetOutstanding(),
                partySummary.totalUnallocatedAdvances(),
                partySummary.totalAvailableCreditNotes(),
                basisNote,
                lines,
                allocations
        );
    }

    @Transactional(readOnly = true)
    public ArApReconciliationReportDto getReconciliationReport(UUID organizationId,
                                                               boolean discrepanciesOnly,
                                                               int page,
                                                               int size) {
        int p = safePage(page);
        int s = safeSize(size);
        ArApReportRepository.ReconciliationAggregates agg = reportRepository.fetchReconciliationItems(
                organizationId, discrepanciesOnly, p, s);
        int totalPages = s <= 0 ? 0 : (int) Math.ceil((double) agg.totalFiltered() / s);
        PaginatedResponse<ArApReconciliationItemDto> paged = new PaginatedResponse<>(
                agg.rows(), p, s, agg.totalFiltered(), totalPages, (p + 1) >= totalPages);
        return new ArApReconciliationReportDto(
                organizationId,
                LocalDate.now(),
                agg.totalChecked(),
                agg.matchedCount(),
                agg.discrepancyCount(),
                paged
        );
    }

    private void validatePartyExists(UUID organizationId, ArApPartyType partyType, UUID partyId) {
        if (partyType == ArApPartyType.CUSTOMER) {
            customerRepository.findByIdAndOrganizationId(partyId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Customer not found in organization"));
        } else {
            supplierRepository.findByIdAndOrganizationId(partyId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier not found in organization"));
        }
    }

    private String resolveCurrency(UUID organizationId) {
        return organizationRepository.findById(organizationId)
                .map(Organization::getCurrency)
                .filter(c -> c != null && !c.isBlank())
                .orElse("INR");
    }

    private static LocalDate resolveAsOfDate(LocalDate asOfDate) {
        return asOfDate != null ? asOfDate : LocalDate.now();
    }

    private static int safePage(int page) {
        return Math.max(0, page);
    }

    private static int safeSize(int size) {
        return Math.min(MAX_PAGE_SIZE, Math.max(1, size));
    }

    private static ArApPartyAgingRowDto zeroPartySummary(UUID partyId, ArApPartyType partyType,
                                                         String partyCode, String partyName,
                                                         boolean isMsme, String udyam) {
        BigDecimal z = BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
        return new ArApPartyAgingRowDto(
                partyId, partyType, partyCode, partyName, isMsme, udyam,
                z, z, z, z, z, z, z, 0L, 0L, 0);
    }

    private ArApAllocationResponse toAllocationResponse(ArApAllocation a) {
        return new ArApAllocationResponse(
                a.getId(), a.getOrganizationId(), a.getPartyType(),
                a.getCustomerId(), a.getSupplierId(), a.getSourceType(),
                a.getSourceVoucherId(), a.getSourceGstDocumentId(), a.getTargetGstDocumentId(),
                a.getAllocatedAmount(), a.getAllocationDate(), a.getStatus(),
                a.getReversalReason(), a.getReversedAt(), a.getReversedBy(),
                a.getCreatedBy(), a.getCreatedAt());
    }
}
