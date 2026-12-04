package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.Supplier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SupplierRepository extends JpaRepository<Supplier, UUID> {

    List<Supplier> findByOrganizationIdAndIsActiveTrueOrderByNameAsc(UUID organizationId);

    List<Supplier> findByOrganizationIdOrderByNameAsc(UUID organizationId);

    List<Supplier> findByOrganizationIdOrderBySupplierCodeAsc(UUID organizationId);

    Optional<Supplier> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Optional<Supplier> findByOrganizationIdAndSupplierCode(UUID organizationId, String supplierCode);

    boolean existsByOrganizationIdAndSupplierCode(UUID organizationId, String supplierCode);

    boolean existsByOrganizationIdAndSupplierCodeAndIdNot(UUID organizationId, String supplierCode, UUID id);

    boolean existsByOrganizationIdAndEmailIgnoreCase(UUID organizationId, String email);

    boolean existsByOrganizationIdAndEmailIgnoreCaseAndIdNot(UUID organizationId, String email, UUID id);

    boolean existsByOrganizationIdAndGstinIgnoreCase(UUID organizationId, String gstin);

    boolean existsByOrganizationIdAndGstinIgnoreCaseAndIdNot(UUID organizationId, String gstin, UUID id);

    long countByOrganizationId(UUID organizationId);

    List<Supplier> findByOrganizationIdAndPayableAccountId(UUID organizationId, UUID payableAccountId);

    @Query("SELECT s FROM Supplier s WHERE s.organizationId = :orgId " +
           "AND (:isActive IS NULL OR s.isActive = :isActive) " +
           "AND (:search IS NULL OR LOWER(s.name) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(s.companyName) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(s.supplierCode) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(s.email) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(s.phone) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(s.taxId) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(s.gstin) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(s.pan) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<Supplier> searchSuppliers(
            @Param("orgId") UUID orgId,
            @Param("search") String search,
            @Param("isActive") Boolean isActive,
            Pageable pageable);
}
