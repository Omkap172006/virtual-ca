package com.virtualca.repository.hr;

import com.virtualca.model.hr.PayrollTaxRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PayrollTaxRuleRepository extends JpaRepository<PayrollTaxRule, UUID> {

    List<PayrollTaxRule> findByOrganizationIdAndTaxConfigIdOrderByDisplayOrderAsc(
            UUID organizationId, UUID taxConfigId);

    void deleteByOrganizationIdAndTaxConfigId(UUID organizationId, UUID taxConfigId);
}
