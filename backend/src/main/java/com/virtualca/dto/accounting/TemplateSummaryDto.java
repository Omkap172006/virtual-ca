package com.virtualca.dto.accounting;

public class TemplateSummaryDto {
    private String id;
    private String name;
    private String description;
    private int accountCount;

    public TemplateSummaryDto() {}

    public TemplateSummaryDto(String id, String name, String description, int accountCount) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.accountCount = accountCount;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getAccountCount() { return accountCount; }
    public void setAccountCount(int accountCount) { this.accountCount = accountCount; }
}

