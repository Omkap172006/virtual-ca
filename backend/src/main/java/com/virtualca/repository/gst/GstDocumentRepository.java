package com.virtualca.repository.gst;

import com.virtualca.dto.gst.GstOriginalDocumentOption;
import com.virtualca.model.gst.GstDocument;
import com.virtualca.model.gst.GstDocumentStatus;
import com.virtualca.model.gst.GstDocumentType;
import com.virtualca.model.gst.GstPartyType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GstDocumentRepository extends JpaRepository<GstDocument, UUID> {

    Optional<GstDocument> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM GstDocument d WHERE d.id = :id AND d.organizationId = :orgId")
    Optional<GstDocument> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID orgId);

    @Query("""
            SELECT d FROM GstDocument d
            WHERE d.organizationId = :orgId
              AND d.partyType = :partyType
              AND d.partyId = :partyId
              AND d.status = com.virtualca.model.gst.GstDocumentStatus.POSTED
              AND d.reversalOfDocumentId IS NULL
              AND d.outstandingAmount > 0
              AND d.documentType IN (
                  com.virtualca.model.gst.GstDocumentType.SALES_INVOICE,
                  com.virtualca.model.gst.GstDocumentType.PURCHASE_BILL,
                  com.virtualca.model.gst.GstDocumentType.SALES_DEBIT_NOTE,
                  com.virtualca.model.gst.GstDocumentType.PURCHASE_DEBIT_NOTE
              )
            ORDER BY d.documentDate ASC, d.createdAt ASC, d.id ASC
            """)
    List<GstDocument> findOpenTargetsForParty(
            @Param("orgId") UUID orgId,
            @Param("partyType") GstPartyType partyType,
            @Param("partyId") UUID partyId);

    @Query("""
            SELECT d FROM GstDocument d
            WHERE d.organizationId = :orgId
              AND d.partyType = :partyType
              AND d.partyId = :partyId
              AND d.status = com.virtualca.model.gst.GstDocumentStatus.POSTED
              AND d.reversalOfDocumentId IS NULL
              AND d.documentType IN (
                  com.virtualca.model.gst.GstDocumentType.SALES_CREDIT_NOTE,
                  com.virtualca.model.gst.GstDocumentType.PURCHASE_CREDIT_NOTE
              )
            ORDER BY d.documentDate ASC, d.createdAt ASC, d.id ASC
            """)
    List<GstDocument> findPostedCreditNotesForParty(
            @Param("orgId") UUID orgId,
            @Param("partyType") GstPartyType partyType,
            @Param("partyId") UUID partyId);

    @Query("""
            SELECT COALESCE(SUM(d.outstandingAmount), 0)
            FROM GstDocument d
            WHERE d.organizationId = :orgId
              AND d.partyType = com.virtualca.model.gst.GstPartyType.CUSTOMER
              AND d.partyId = :customerId
              AND d.status = com.virtualca.model.gst.GstDocumentStatus.POSTED
              AND d.reversalOfDocumentId IS NULL
              AND d.documentType IN (com.virtualca.model.gst.GstDocumentType.SALES_INVOICE,
                                     com.virtualca.model.gst.GstDocumentType.SALES_DEBIT_NOTE)
            """)
    BigDecimal sumCustomerOpenReceivables(
            @Param("orgId") UUID organizationId,
            @Param("customerId") UUID customerId);

    @Query("""
            SELECT COALESCE(SUM(d.grandTotal), 0) FROM GstDocument d
            WHERE d.organizationId = :orgId
              AND d.originalDocumentId = :originalDocId
              AND d.documentType IN :creditNoteTypes
              AND d.status NOT IN :excludedStatuses
              AND d.reversalOfDocumentId IS NULL
              AND (:excludeDocId IS NULL OR d.id <> :excludeDocId)
            """)
    BigDecimal sumActiveCreditNotesForOriginalDocument(
            @Param("orgId") UUID orgId,
            @Param("originalDocId") UUID originalDocId,
            @Param("creditNoteTypes") Collection<GstDocumentType> creditNoteTypes,
            @Param("excludedStatuses") Collection<GstDocumentStatus> excludedStatuses,
            @Param("excludeDocId") UUID excludeDocId);

    @Query("""
            SELECT d FROM GstDocument d
            WHERE d.organizationId = :orgId
              AND (:docType IS NULL OR d.documentType = :docType)
              AND (:status IS NULL OR d.status = :status)
              AND (:partyId IS NULL OR d.partyId = :partyId)
              AND (:startDate IS NULL OR d.documentDate >= :startDate)
              AND (:endDate IS NULL OR d.documentDate <= :endDate)
              AND (:search = '' OR LOWER(d.documentNumber) LIKE CONCAT('%', :search, '%')
                   OR LOWER(d.partyName) LIKE CONCAT('%', :search, '%'))
            ORDER BY d.documentDate DESC, d.createdAt DESC
            """)
    Page<GstDocument> findFiltered(
            @Param("orgId") UUID orgId,
            @Param("docType") GstDocumentType docType,
            @Param("status") GstDocumentStatus status,
            @Param("partyId") UUID partyId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("search") String search,
            Pageable pageable);

    @Query("""
            SELECT new com.virtualca.dto.gst.GstOriginalDocumentOption(
                d.id, d.documentNumber, d.documentType, d.partyId, d.partyName, d.documentDate, d.grandTotal
            )
            FROM GstDocument d
            WHERE d.organizationId = :orgId
              AND d.documentType = :origType
              AND d.status = com.virtualca.model.gst.GstDocumentStatus.POSTED
              AND d.reversalOfDocumentId IS NULL
              AND d.reversedByDocumentId IS NULL
              AND (:partyId IS NULL OR d.partyId = :partyId)
              AND (:search = '' OR LOWER(d.documentNumber) LIKE CONCAT('%', :search, '%')
                   OR LOWER(d.partyName) LIKE CONCAT('%', :search, '%'))
            ORDER BY d.documentDate DESC, d.createdAt DESC
            """)
    Page<GstOriginalDocumentOption> findEligibleOriginalDocuments(
            @Param("orgId") UUID orgId,
            @Param("origType") GstDocumentType origType,
            @Param("partyId") UUID partyId,
            @Param("search") String search,
            Pageable pageable);

    @Query("""
            SELECT d FROM GstDocument d
            WHERE d.organizationId = :orgId
              AND d.documentType IN :docTypes
              AND d.status IN :statuses
              AND d.documentDate >= :startDate
              AND d.documentDate <= :endDate
            ORDER BY d.documentDate ASC, d.createdAt ASC
            """)
    List<GstDocument> findForPeriodAndTypes(
            @Param("orgId") UUID orgId,
            @Param("docTypes") Collection<GstDocumentType> docTypes,
            @Param("statuses") Collection<GstDocumentStatus> statuses,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
}
