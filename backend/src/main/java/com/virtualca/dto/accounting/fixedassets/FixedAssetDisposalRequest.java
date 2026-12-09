package com.virtualca.dto.accounting.fixedassets;

import com.virtualca.model.accounting.DisposalType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class FixedAssetDisposalRequest {

    private DisposalType disposalType;
    private LocalDate disposalDate;
    private BigDecimal proceedsAmount;
    private UUID proceedsAccountId;
    private UUID gainLossAccountId;
    private String reason;
    private String notes;
    private String idempotencyKey;

    public DisposalType getDisposalType() { return disposalType; }
    public void setDisposalType(DisposalType disposalType) { this.disposalType = disposalType; }
    public LocalDate getDisposalDate() { return disposalDate; }
    public void setDisposalDate(LocalDate disposalDate) { this.disposalDate = disposalDate; }
    public BigDecimal getProceedsAmount() { return proceedsAmount; }
    public void setProceedsAmount(BigDecimal proceedsAmount) { this.proceedsAmount = proceedsAmount; }
    public UUID getProceedsAccountId() { return proceedsAccountId; }
    public void setProceedsAccountId(UUID proceedsAccountId) { this.proceedsAccountId = proceedsAccountId; }
    public UUID getGainLossAccountId() { return gainLossAccountId; }
    public void setGainLossAccountId(UUID gainLossAccountId) { this.gainLossAccountId = gainLossAccountId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
}
