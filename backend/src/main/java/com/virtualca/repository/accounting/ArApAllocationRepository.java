package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.ArApAllocation;
import com.virtualca.model.accounting.ArApAllocationStatus;
import com.virtualca.model.accounting.ArApPartyType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ArApAllocationRepository extends JpaRepository<ArApAllocation, UUID> {

    Optional<ArApAllocation> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM ArApAllocation a WHERE a.id = :id AND a.organizationId = :orgId")
    Optional<ArApAllocation> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID orgId);

    @Query("""
            SELECT a FROM ArApAllocation a
            WHERE a.organizationId = :orgId
              AND (:partyType IS NULL OR a.partyType = :partyType)
              AND (:customerId IS NULL OR a.customerId = :customerId)
              AND (:supplierId IS NULL OR a.supplierId = :supplierId)
            ORDER BY a.allocationDate DESC, a.createdAt DESC, a.id DESC
            """)
    Page<ArApAllocation> findFiltered(
            @Param("orgId") UUID orgId,
            @Param("partyType") ArApPartyType partyType,
            @Param("customerId") UUID customerId,
            @Param("supplierId") UUID supplierId,
            Pageable pageable);

    List<ArApAllocation> findByOrganizationIdAndTargetGstDocumentIdAndStatus(
            UUID organizationId, UUID targetGstDocumentId, ArApAllocationStatus status);

    @Query("""
            SELECT COALESCE(SUM(a.allocatedAmount), 0)
            FROM ArApAllocation a
            WHERE a.organizationId = :orgId
              AND a.targetGstDocumentId = :targetDocId
              AND a.status = com.virtualca.model.accounting.ArApAllocationStatus.ACTIVE
            """)
    BigDecimal sumActiveAllocationsForTarget(
            @Param("orgId") UUID organizationId,
            @Param("targetDocId") UUID targetGstDocumentId);

    @Query("""
            SELECT COALESCE(SUM(a.allocatedAmount), 0)
            FROM ArApAllocation a
            WHERE a.organizationId = :orgId
              AND a.sourceVoucherId = :voucherId
              AND a.status = com.virtualca.model.accounting.ArApAllocationStatus.ACTIVE
            """)
    BigDecimal sumActiveAllocationsForVoucher(
            @Param("orgId") UUID organizationId,
            @Param("voucherId") UUID sourceVoucherId);

    @Query("""
            SELECT COALESCE(SUM(a.allocatedAmount), 0)
            FROM ArApAllocation a
            WHERE a.organizationId = :orgId
              AND a.sourceGstDocumentId = :creditNoteId
              AND a.status = com.virtualca.model.accounting.ArApAllocationStatus.ACTIVE
            """)
    BigDecimal sumActiveAllocationsForCreditNote(
            @Param("orgId") UUID organizationId,
            @Param("creditNoteId") UUID sourceGstDocumentId);

    boolean existsByOrganizationIdAndTargetGstDocumentIdAndStatus(
            UUID organizationId, UUID targetGstDocumentId, ArApAllocationStatus status);

    boolean existsByOrganizationIdAndSourceVoucherIdAndStatus(
            UUID organizationId, UUID sourceVoucherId, ArApAllocationStatus status);

    boolean existsByOrganizationIdAndSourceGstDocumentIdAndStatus(
            UUID organizationId, UUID sourceGstDocumentId, ArApAllocationStatus status);
}
