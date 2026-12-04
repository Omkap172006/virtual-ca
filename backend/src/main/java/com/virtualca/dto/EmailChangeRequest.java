package com.virtualca.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class EmailChangeRequest {

    @NotBlank(message = "New email is required")
    @Email(message = "Valid email is required")
    @Size(max = 255)
    private String newEmail;

    @NotBlank(message = "Current password is required to confirm email change")
    private String currentPassword;

    public EmailChangeRequest() {}

    public EmailChangeRequest(String newEmail, String currentPassword) {
        this.newEmail = newEmail;
        this.currentPassword = currentPassword;
    }

    public String getNewEmail() {
        return newEmail;
    }

    public void setNewEmail(String newEmail) {
        this.newEmail = newEmail;
    }

    public String getCurrentPassword() {
        return currentPassword;
    }

    public void setCurrentPassword(String currentPassword) {
        this.currentPassword = currentPassword;
    }
}

