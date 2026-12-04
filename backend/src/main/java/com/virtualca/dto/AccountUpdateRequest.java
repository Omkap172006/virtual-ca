package com.virtualca.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AccountUpdateRequest {

    @NotBlank(message = "Full name is required")
    @Size(max = 255)
    private String fullName;

    public AccountUpdateRequest() {}

    public AccountUpdateRequest(String fullName) {
        this.fullName = fullName;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }
}

