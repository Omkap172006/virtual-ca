package com.virtualca.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class OrganizationCreateRequest {
    @NotBlank(message = "Business name is required")
    @Size(max = 255)
    private String businessName;

    @NotBlank(message = "Business category is required")
    private String businessCategory = "Retail & E-commerce";

    @NotBlank(message = "Country is required")
    private String country = "India";

    @NotBlank(message = "Interface language is required")
    @Pattern(regexp = "en|hi|mr", message = "Language must be en, hi, or mr")
    private String interfaceLanguage = "mr";

    @NotBlank(message = "Currency is required")
    private String currency = "INR";

    @Size(max = 500)
    private String businessAddress;

    @Email(message = "Contact email must be valid")
    private String contactEmail;

    @Size(max = 50)
    private String contactNumber;

    @Size(max = 100)
    private String taxId;

    public OrganizationCreateRequest() {}

    public OrganizationCreateRequest(String businessName, String businessCategory, String country,
                                   String interfaceLanguage, String currency) {
        this.businessName = businessName;
        this.businessCategory = businessCategory;
        this.country = country;
        this.interfaceLanguage = interfaceLanguage;
        this.currency = currency;
    }

    public OrganizationCreateRequest(String businessName, String businessCategory, String country,
                                   String interfaceLanguage, String currency, String businessAddress,
                                   String contactEmail, String contactNumber, String taxId) {
        this.businessName = businessName;
        this.businessCategory = businessCategory;
        this.country = country;
        this.interfaceLanguage = interfaceLanguage;
        this.currency = currency;
        this.businessAddress = businessAddress;
        this.contactEmail = contactEmail;
        this.contactNumber = contactNumber;
        this.taxId = taxId;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String businessName;
        private String businessCategory = "Retail & E-commerce";
        private String country = "India";
        private String interfaceLanguage = "mr";
        private String currency = "INR";
        private String businessAddress;
        private String contactEmail;
        private String contactNumber;
        private String taxId;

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

        public OrganizationCreateRequest build() {
            return new OrganizationCreateRequest(businessName, businessCategory, country,
                    interfaceLanguage, currency, businessAddress, contactEmail, contactNumber, taxId);
        }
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

    public String getBusinessAddress() {
        return businessAddress;
    }

    public void setBusinessAddress(String businessAddress) {
        this.businessAddress = businessAddress;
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
}
