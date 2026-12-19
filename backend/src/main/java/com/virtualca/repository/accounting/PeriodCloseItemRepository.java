package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.PeriodCloseItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PeriodCloseItemRepository extends JpaRepository<PeriodCloseItem, UUID> {

    List<PeriodCloseItem> findByOrganizationIdAndChecklistIdOrderByCategoryAscCheckCodeAsc(
            UUID organizationId, UUID checklistId);

    Optional<PeriodCloseItem> findByIdAndOrganizationIdAndChecklistId(
            UUID id, UUID organizationId, UUID checklistId);

    Optional<PeriodCloseItem> findByOrganizationIdAndChecklistIdAndCheckCode(
            UUID organizationId, UUID checklistId, String checkCode);
}
