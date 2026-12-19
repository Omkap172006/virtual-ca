package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.CostCentreRequest;
import com.virtualca.dto.accounting.CostCentreResponse;
import com.virtualca.dto.accounting.CostCentreTreeNode;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.CostCentre;
import com.virtualca.repository.accounting.CostCentreRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class CostCentreService {

    private final CostCentreRepository repository;
    private final AuditLogService auditLogService;

    public CostCentreService(CostCentreRepository repository, AuditLogService auditLogService) {
        this.repository = repository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public CostCentreResponse create(UUID orgId, CostCentreRequest request, UUID actorId, String actorEmail) {
        String code = normalizeCode(request.getCode());
        String name = normalizeName(request.getName());
        if (repository.existsByOrganizationIdAndCodeIgnoreCase(orgId, code)) {
            throw new IllegalArgumentException("Cost centre code '" + code + "' already exists in this organization");
        }

        CostCentre parent = null;
        if (request.getParentId() != null) {
            parent = loadAndValidateParent(orgId, null, request.getParentId());
        }

        CostCentre cc = new CostCentre();
        cc.setOrganizationId(orgId);
        cc.setCode(code);
        cc.setName(name);
        cc.setDescription(trimToNull(request.getDescription()));
        cc.setParentId(parent != null ? parent.getId() : null);
        cc.setActive(true);
        cc.setCreatedBy(actorId);

        CostCentre saved = repository.saveAndFlush(cc);
        auditLogService.logEvent(orgId, actorId, actorEmail, "COST_CENTRE_CREATED",
                "Created cost centre " + saved.getCode() + " - " + saved.getName());
        return toResponse(saved, parent);
    }

    @Transactional
    public CostCentreResponse update(UUID orgId, UUID id, CostCentreRequest request, UUID actorId, String actorEmail) {
        UUID newParentId = request.getParentId();
        // Acquire locks in deterministic ascending UUID order to prevent deadlocks on concurrent reparenting
        if (newParentId != null && !newParentId.equals(id)) {
            List<UUID> lockOrder = new ArrayList<>(List.of(id, newParentId));
            Collections.sort(lockOrder);
            for (UUID lockId : lockOrder) {
                repository.findByIdAndOrganizationIdForUpdate(lockId, orgId);
            }
        }
        CostCentre cc = repository.findByIdAndOrganizationIdForUpdate(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Cost centre not found with id: " + id));

        String code = normalizeCode(request.getCode());
        String name = normalizeName(request.getName());
        if (repository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(orgId, code, id)) {
            throw new IllegalArgumentException("Cost centre code '" + code + "' already exists in this organization");
        }

        UUID oldParentId = cc.getParentId();
        CostCentre parent = null;
        if (newParentId != null) {
            parent = loadAndValidateParent(orgId, id, newParentId);
        }

        cc.setCode(code);
        cc.setName(name);
        cc.setDescription(trimToNull(request.getDescription()));
        cc.setParentId(parent != null ? parent.getId() : null);

        CostCentre saved = repository.saveAndFlush(cc);
        auditLogService.logEvent(orgId, actorId, actorEmail, "COST_CENTRE_UPDATED",
                "Updated cost centre " + saved.getCode() + " - " + saved.getName());

        if (!Objects.equals(oldParentId, newParentId)) {
            auditLogService.logEvent(orgId, actorId, actorEmail, "COST_CENTRE_PARENT_CHANGED",
                    "Changed parent of cost centre " + saved.getCode() +
                            " from " + (oldParentId != null ? oldParentId : "ROOT") +
                            " to " + (newParentId != null ? newParentId : "ROOT"));
        }

        return toResponse(saved, parent);
    }

    @Transactional
    public CostCentreResponse deactivate(UUID orgId, UUID id, UUID actorId, String actorEmail) {
        CostCentre cc = repository.findByIdAndOrganizationIdForUpdate(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Cost centre not found with id: " + id));

        if (!cc.isActive()) {
            return toResponse(cc, loadParentQuietly(orgId, cc.getParentId()));
        }

        if (repository.existsByOrganizationIdAndParentIdAndIsActiveTrue(orgId, id)) {
            throw new IllegalStateException(
                    "Cannot deactivate cost centre '" + cc.getCode() + "' because it has active child cost centres. Deactivate child cost centres first.");
        }

        cc.setActive(false);
        CostCentre saved = repository.save(cc);
        auditLogService.logEvent(orgId, actorId, actorEmail, "COST_CENTRE_DEACTIVATED",
                "Deactivated cost centre " + saved.getCode() + " - " + saved.getName());
        return toResponse(saved, loadParentQuietly(orgId, saved.getParentId()));
    }

    @Transactional
    public CostCentreResponse activate(UUID orgId, UUID id, UUID actorId, String actorEmail) {
        CostCentre cc = repository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Cost centre not found with id: " + id));

        if (cc.isActive()) {
            return toResponse(cc, loadParentQuietly(orgId, cc.getParentId()));
        }

        CostCentre parent = null;
        if (cc.getParentId() != null) {
            parent = repository.findByIdAndOrganizationId(cc.getParentId(), orgId)
                    .orElseThrow(() -> new IllegalStateException("Parent cost centre not found in this organization"));
            if (!parent.isActive()) {
                throw new IllegalStateException(
                        "Cannot activate cost centre '" + cc.getCode() + "' while parent '" + parent.getCode() + "' is inactive. Activate parent first.");
            }
        }

        cc.setActive(true);
        CostCentre saved = repository.save(cc);
        auditLogService.logEvent(orgId, actorId, actorEmail, "COST_CENTRE_ACTIVATED",
                "Activated cost centre " + saved.getCode() + " - " + saved.getName());
        return toResponse(saved, parent);
    }

    @Transactional(readOnly = true)
    public CostCentreResponse getById(UUID orgId, UUID id) {
        CostCentre cc = repository.findByIdAndOrganizationId(id, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Cost centre not found with id: " + id));
        return toResponse(cc, loadParentQuietly(orgId, cc.getParentId()));
    }

    @Transactional(readOnly = true)
    public Page<CostCentreResponse> list(UUID orgId, String search, Boolean active, Pageable pageable) {
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        Page<CostCentre> page = repository.search(orgId, cleanSearch, active, pageable);

        Map<UUID, CostCentre> allById = repository.findByOrganizationIdOrderByCodeAsc(orgId).stream()
                .collect(Collectors.toMap(CostCentre::getId, c -> c));

        return page.map(cc -> toResponse(cc, cc.getParentId() != null ? allById.get(cc.getParentId()) : null));
    }

    @Transactional(readOnly = true)
    public List<CostCentreTreeNode> getTree(UUID orgId, boolean activeOnly) {
        List<CostCentre> all = repository.findByOrganizationIdOrderByCodeAsc(orgId).stream()
                .filter(c -> !activeOnly || c.isActive())
                .collect(Collectors.toList());

        Map<UUID, CostCentreTreeNode> nodeMap = new LinkedHashMap<>();
        for (CostCentre c : all) {
            CostCentreTreeNode node = new CostCentreTreeNode();
            node.setId(c.getId());
            node.setCode(c.getCode());
            node.setName(c.getName());
            node.setDescription(c.getDescription());
            node.setParentId(c.getParentId());
            node.setActive(c.isActive());
            nodeMap.put(c.getId(), node);
        }

        List<CostCentreTreeNode> roots = new ArrayList<>();
        for (CostCentre c : all) {
            CostCentreTreeNode node = nodeMap.get(c.getId());
            UUID pId = c.getParentId();
            if (pId == null || !nodeMap.containsKey(pId) || wouldCreateTreeCycle(nodeMap, c.getId(), pId)) {
                roots.add(node);
            } else {
                nodeMap.get(pId).getChildren().add(node);
            }
        }
        return roots;
    }

    private CostCentre loadAndValidateParent(UUID orgId, UUID selfId, UUID parentId) {
        if (selfId != null && selfId.equals(parentId)) {
            throw new IllegalArgumentException("A cost centre cannot be its own parent");
        }
        CostCentre parent = repository.findByIdAndOrganizationId(parentId, orgId)
                .orElseThrow(() -> new IllegalArgumentException("Parent cost centre not found in this organization"));
        if (!parent.isActive()) {
            throw new IllegalArgumentException("Parent cost centre '" + parent.getCode() + "' is inactive");
        }

        if (selfId != null) {
            // Iteratively walk ancestor chain to prevent cycles in arbitrarily deep hierarchies
            Set<UUID> visited = new HashSet<>();
            visited.add(selfId);
            UUID cursor = parent.getId();
            while (cursor != null) {
                if (!visited.add(cursor)) {
                    throw new IllegalArgumentException("Invalid hierarchy: assigning this parent would create a cycle");
                }
                CostCentre ancestor = repository.findByIdAndOrganizationId(cursor, orgId).orElse(null);
                cursor = ancestor != null ? ancestor.getParentId() : null;
            }
        }
        return parent;
    }

    private boolean wouldCreateTreeCycle(Map<UUID, CostCentreTreeNode> nodeMap, UUID nodeId, UUID parentId) {
        Set<UUID> visited = new HashSet<>();
        visited.add(nodeId);
        UUID cursor = parentId;
        while (cursor != null && nodeMap.containsKey(cursor)) {
            if (!visited.add(cursor)) {
                return true;
            }
            cursor = nodeMap.get(cursor).getParentId();
        }
        return false;
    }

    private CostCentre loadParentQuietly(UUID orgId, UUID parentId) {
        if (parentId == null) return null;
        return repository.findByIdAndOrganizationId(parentId, orgId).orElse(null);
    }

    private CostCentreResponse toResponse(CostCentre cc, CostCentre parent) {
        CostCentreResponse r = new CostCentreResponse();
        r.setId(cc.getId());
        r.setOrganizationId(cc.getOrganizationId());
        r.setCode(cc.getCode());
        r.setName(cc.getName());
        r.setDescription(cc.getDescription());
        r.setParentId(cc.getParentId());
        if (parent != null) {
            r.setParentCode(parent.getCode());
            r.setParentName(parent.getName());
        }
        r.setActive(cc.isActive());
        r.setCreatedBy(cc.getCreatedBy());
        r.setCreatedAt(cc.getCreatedAt());
        r.setUpdatedAt(cc.getUpdatedAt());
        return r;
    }

    private String normalizeCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            throw new IllegalArgumentException("Cost centre code is required");
        }
        return code.trim().toUpperCase();
    }

    private String normalizeName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Cost centre name is required");
        }
        return name.trim();
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String t = value.trim();
        return t.isEmpty() ? null : t;
    }
}
