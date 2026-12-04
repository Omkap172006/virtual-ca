package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.JournalSequence;
import com.virtualca.model.accounting.JournalSequenceId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface JournalSequenceRepository extends JpaRepository<JournalSequence, JournalSequenceId> {

    @Query(value = """
            INSERT INTO journal_sequence (organization_id, fiscal_year, last_sequence_number)
            VALUES (:organizationId, :fiscalYear, 1)
            ON CONFLICT (organization_id, fiscal_year)
            DO UPDATE SET last_sequence_number = journal_sequence.last_sequence_number + 1
            RETURNING last_sequence_number
            """, nativeQuery = true)
    Long getNextSequenceNumber(@Param("organizationId") UUID organizationId, @Param("fiscalYear") int fiscalYear);
}

