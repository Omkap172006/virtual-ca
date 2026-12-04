package com.virtualca.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class UpdateMemberRoleRequest {

    @NotBlank(message = "Role is required")
    @Pattern(regexp = "(?i)OWNER|ADMIN|MEMBER", message = "Role must be OWNER, ADMIN, or MEMBER")
    private String role;

    public UpdateMemberRoleRequest() {}

    public UpdateMemberRoleRequest(String role) {
        this.role = role;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }
}

