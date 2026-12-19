package com.virtualca.dto.accounting;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class CostCentreTreeNode {

    private UUID id;
    private String code;
    private String name;
    private String description;
    private UUID parentId;
    private boolean active;
    private List<CostCentreTreeNode> children = new ArrayList<>();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public UUID getParentId() { return parentId; }
    public void setParentId(UUID parentId) { this.parentId = parentId; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public List<CostCentreTreeNode> getChildren() { return children; }
    public void setChildren(List<CostCentreTreeNode> children) { this.children = children; }
}
