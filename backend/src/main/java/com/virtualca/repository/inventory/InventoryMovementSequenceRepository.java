package com.virtualca.repository.inventory;

import com.virtualca.model.inventory.InventoryMovementSequence;
import com.virtualca.model.inventory.InventoryMovementSequenceId;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventoryMovementSequenceRepository extends JpaRepository<InventoryMovementSequence, InventoryMovementSequenceId> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM InventoryMovementSequence s WHERE s.organizationId = :orgId AND s.fiscalYear = :fy")
    Optional<InventoryMovementSequence> findForUpdate(@Param("orgId") UUID organizationId, @Param("fy") int fiscalYear);
}
