package com.virtualca.dto.accounting.fixedassets;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class DepreciationPostRequest {

    private List<UUID> scheduleLineIds;
    private LocalDate postingDate;
    private String idempotencyKey;
    private String description;

    public List<UUID> getScheduleLineIds() { return scheduleLineIds; }
    public void setScheduleLineIds(List<UUID> scheduleLineIds) { this.scheduleLineIds = scheduleLineIds; }
    public LocalDate getPostingDate() { return postingDate; }
    public void setPostingDate(LocalDate postingDate) { this.postingDate = postingDate; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
