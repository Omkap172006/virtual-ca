package com.virtualca.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;
import java.util.UUID;

public class OrganizationResponse {
    private UUID id;
    private String businessName;
    private String businessCategory;
    private String country;
    private String interfaceLanguage;
    private String currency;
    @JsonProperty("isActive")
    private boolean isActive = true;
    private String businessAddress;
    private String addressLine1;
    private String addressLine2;
    private String city;
    private String pincode;
    private String stateCode;
    private String contactEmail;
    private String contactNumber;
    private String taxId;
    private String currentRole;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public OrganizationResponse() {}

    public OrganizationResponse(UUID id, String businessName, String businessCategory, String country,
                                String interfaceLanguage, String currency, boolean isActive,
                                String businessAddress, String contactEmail, String contactNumber,
                                String taxId, String currentRole, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
        this.id = id;
        this.businessName = businessName;
        this.businessCategory = businessCategory;
        this.country = country;
        this.interfaceLanguage = interfaceLanguage;
        this.currency = currency;
        this.isActive = isActive;
        this.businessAddress = businessAddress;
        this.contactEmail = contactEmail;
        this.contactNumber = contactNumber;
        this.taxId = taxId;
        this.currentRole = currentRole;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private UUID id;
        private String businessName;
        private String businessCategory;
        private String country;
        private String interfaceLanguage;
        private String currency;
        private boolean isActive = true;
        private String businessAddress;
    private String addressLine1;
    private String addressLine2;
    private String city;
    private String pincode;
    private String stateCode;
        private String contactEmail;
        private String contactNumber;
        private String taxId;
        private String currentRole;
        private OffsetDateTime createdAt;
        private OffsetDateTime updatedAt;

        public Builder id(UUID id) {
            this.id = id;
            return this;
        }

        public Builder businessName(String businessName) {
            this.businessName = businessName;
            return this;
        }

        public Builder businessCategory(String businessCategory) {
            this.businessCategory = businessCategory;
            return this;
        }

        public Builder country(String country) {
            this.country = country;
            return this;
        }

        public Builder interfaceLanguage(String interfaceLanguage) {
            this.interfaceLanguage = interfaceLanguage;
            return this;
        }

        public Builder currency(String currency) {
            this.currency = currency;
            return this;
        }

        public Builder isActive(boolean isActive) {
            this.isActive = isActive;
            return this;
        }

        public Builder businessAddress(String businessAddress) {
            this.businessAddress = businessAddress;
            return this;
        }

        public Builder contactEmail(String contactEmail) {
            this.contactEmail = contactEmail;
            return this;
        }

        public Builder contactNumber(String contactNumber) {
            this.contactNumber = contactNumber;
            return this;
        }

        public Builder taxId(String taxId) {
            this.taxId = taxId;
            return this;
        }

        public Builder currentRole(String currentRole) {
            this.currentRole = currentRole;
            return this;
        }

        public Builder createdAt(OffsetDateTime createdAt) {
            this.createdAt = createdAt;
            return this;
        }

        public Builder updatedAt(OffsetDateTime updatedAt) {
            this.updatedAt = updatedAt;
            return this;
        }

        public OrganizationResponse build() {
            return new OrganizationResponse(id, businessName, businessCategory, country, interfaceLanguage, currency,
                    isActive, businessAddress, contactEmail, contactNumber, taxId, currentRole, createdAt, updatedAt);
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getBusinessName() {
        return businessName;
    }

    public void setBusinessName(String businessName) {
        this.businessName = businessName;
    }

    public String getBusinessCategory() {
        return businessCategory;
    }

    public void setBusinessCategory(String businessCategory) {
        this.businessCategory = businessCategory;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getInterfaceLanguage() {
        return interfaceLanguage;
    }

    public void setInterfaceLanguage(String interfaceLanguage) {
        this.interfaceLanguage = interfaceLanguage;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    @JsonProperty("isActive")
    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        isActive = active;
    }

    public String getBusinessAddress() {
        return businessAddress;
    }

    public void setBusinessAddress(String businessAddress) {
        this.businessAddress = businessAddress;
    }

    public String getAddressLine1() {
        return addressLine1;
    }

    public void setAddressLine1(String addressLine1) {
        this.addressLine1 = addressLine1;
    }

    public String getAddressLine2() {
        return addressLine2;
    }

    public void setAddressLine2(String addressLine2) {
        this.addressLine2 = addressLine2;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getPincode() {
        return pincode;
    }

    public void setPincode(String pincode) {
        this.pincode = pincode;
    }

    public String getStateCode() {
        return stateCode;
    }

    public void setStateCode(String stateCode) {
        this.stateCode = stateCode;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public void setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }

    public String getTaxId() {
        return taxId;
    }

    public void setTaxId(String taxId) {
        this.taxId = taxId;
    }

    public String getCurrentRole() {
        return currentRole;
    }

    public void setCurrentRole(String currentRole) {
        this.currentRole = currentRole;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(OffsetDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
