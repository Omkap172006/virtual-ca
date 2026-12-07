package com.virtualca.dto.inventory;

import com.virtualca.model.inventory.InventoryMovementStatus;
import com.virtualca.model.inventory.InventoryMovementType;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class StockMovementResponse {

    private UUID id;
    private UUID organizationId;
    private String movementNumber;
    private InventoryMovementType movementType;
    private String sourceType;
    private UUID sourceId;
    private LocalDate movementDate;
    private InventoryMovementStatus status;
    private UUID reversalOfMovementId;
    private UUID reversedByMovementId;
    private UUID journalEntryId;
    private String notes;
    private OffsetDateTime postedAt;
    private OffsetDateTime reversedAt;
    private OffsetDateTime createdAt;
    private long version;
    private List<StockMovementLineResponse> lines = Collections.emptyList();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public String getMovementNumber() { return movementNumber; }
    public void setMovementNumber(String movementNumber) { this.movementNumber = movementNumber; }
    public InventoryMovementType getMovementType() { return movementType; }
    public void setMovementType(InventoryMovementType movementType) { this.movementType = movementType; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public UUID getSourceId() { return sourceId; }
    public void setSourceId(UUID sourceId) { this.sourceId = sourceId; }
    public LocalDate getMovementDate() { return movementDate; }
    public void setMovementDate(LocalDate movementDate) { this.movementDate = movementDate; }
    public InventoryMovementStatus getStatus() { return status; }
    public void setStatus(InventoryMovementStatus status) { this.status = status; }
    public UUID getReversalOfMovementId() { return reversalOfMovementId; }
    public void setReversalOfMovementId(UUID reversalOfMovementId) { this.reversalOfMovementId = reversalOfMovementId; }
    public UUID getReversedByMovementId() { return reversedByMovementId; }
    public void setReversedByMovementId(UUID reversedByMovementId) { this.reversedByMovementId = reversedByMovementId; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public OffsetDateTime getPostedAt() { return postedAt; }
    public void setPostedAt(OffsetDateTime postedAt) { this.postedAt = postedAt; }
    public OffsetDateTime getReversedAt() { return reversedAt; }
    public void setReversedAt(OffsetDateTime reversedAt) { this.reversedAt = reversedAt; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
    public List<StockMovementLineResponse> getLines() { return lines; }
    public void setLines(List<StockMovementLineResponse> lines) { this.lines = lines; }
}
