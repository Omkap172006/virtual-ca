package com.virtualca.repository.hr;

import com.virtualca.model.hr.PayrollTaxConfig;
import com.virtualca.model.hr.TaxConfigStatus;
import com.virtualca.model.hr.TaxRegime;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayrollTaxConfigRepository extends JpaRepository<PayrollTaxConfig, UUID> {

    Optional<PayrollTaxConfig> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM PayrollTaxConfig c WHERE c.id = :id AND c.organizationId = :orgId")
    Optional<PayrollTaxConfig> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID organizationId);

    Optional<PayrollTaxConfig> findByOrganizationIdAndFinancialYearAndRegimeAndStatus(
            UUID organizationId, String financialYear, TaxRegime regime, TaxConfigStatus status);

    @Query("SELECT COALESCE(MAX(c.configVersion), 0) FROM PayrollTaxConfig c " +
           "WHERE c.organizationId = :orgId AND c.financialYear = :fy AND c.regime = :regime")
    int findMaxVersion(@Param("orgId") UUID organizationId, @Param("fy") String financialYear, @Param("regime") TaxRegime regime);

    List<PayrollTaxConfig> findByOrganizationIdOrderByFinancialYearDescRegimeAscConfigVersionDesc(UUID organizationId);

    List<PayrollTaxConfig> findByOrganizationIdAndFinancialYearOrderByRegimeAscConfigVersionDesc(
            UUID organizationId, String financialYear);
}
