package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.VoucherSequence;
import com.virtualca.model.accounting.VoucherSequenceId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface VoucherSequenceRepository extends JpaRepository<VoucherSequence, VoucherSequenceId> {

    @Query(value = """
            INSERT INTO voucher_sequence (organization_id, voucher_type, fiscal_year, last_sequence_number)
            VALUES (:organizationId, :voucherType, :fiscalYear, 1)
            ON CONFLICT (organization_id, voucher_type, fiscal_year)
            DO UPDATE SET last_sequence_number = voucher_sequence.last_sequence_number + 1
            RETURNING last_sequence_number
            """, nativeQuery = true)
    Long getNextSequenceNumber(@Param("organizationId") UUID organizationId,
                               @Param("voucherType") String voucherType,
                               @Param("fiscalYear") int fiscalYear);
}

