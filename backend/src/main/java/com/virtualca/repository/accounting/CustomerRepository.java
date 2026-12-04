package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.Customer;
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
public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    List<Customer> findByOrganizationIdAndIsActiveTrueOrderByNameAsc(UUID organizationId);

    List<Customer> findByOrganizationIdOrderByNameAsc(UUID organizationId);

    List<Customer> findByOrganizationIdOrderByCustomerCodeAsc(UUID organizationId);

    Optional<Customer> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Optional<Customer> findByOrganizationIdAndCustomerCode(UUID organizationId, String customerCode);

    boolean existsByOrganizationIdAndCustomerCode(UUID organizationId, String customerCode);

    boolean existsByOrganizationIdAndCustomerCodeAndIdNot(UUID organizationId, String customerCode, UUID id);

    boolean existsByOrganizationIdAndEmailIgnoreCase(UUID organizationId, String email);

    boolean existsByOrganizationIdAndEmailIgnoreCaseAndIdNot(UUID organizationId, String email, UUID id);

    boolean existsByOrganizationIdAndGstinIgnoreCase(UUID organizationId, String gstin);

    boolean existsByOrganizationIdAndGstinIgnoreCaseAndIdNot(UUID organizationId, String gstin, UUID id);

    long countByOrganizationId(UUID organizationId);

    List<Customer> findByOrganizationIdAndReceivableAccountId(UUID organizationId, UUID receivableAccountId);

    @Query("SELECT c FROM Customer c WHERE c.organizationId = :orgId " +
           "AND (:isActive IS NULL OR c.isActive = :isActive) " +
           "AND (:search IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(c.companyName) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(c.customerCode) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(c.email) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(c.phone) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(c.taxId) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(c.gstin) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(c.pan) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<Customer> searchCustomers(
            @Param("orgId") UUID orgId,
            @Param("search") String search,
            @Param("isActive") Boolean isActive,
            Pageable pageable);
}
