package com.virtualca.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class OrganizationUpdateRequest {
    @NotBlank(message = "Business name is required")
    @Size(max = 255)
    private String businessName;

    @NotBlank(message = "Business category is required")
    private String businessCategory;

    @NotBlank(message = "Country is required")
    private String country;

    @NotBlank(message = "Interface language is required")
    @Pattern(regexp = "en|hi|mr", message = "Language must be en, hi, or mr")
    private String interfaceLanguage;

    @NotBlank(message = "Currency is required")
    private String currency;

    @Size(max = 500)
    private String businessAddress;

    @Size(max = 255)
    private String addressLine1;

    @Size(max = 255)
    private String addressLine2;

    @Size(max = 100)
    private String city;

    @Size(max = 6)
    private String pincode;

    @Size(max = 2)
    private String stateCode;

    @Email(message = "Contact email must be valid")
    private String contactEmail;

    @Size(max = 50)
    private String contactNumber;

    @Size(max = 100)
    private String taxId;

    public OrganizationUpdateRequest() {}

    public OrganizationUpdateRequest(String businessName, String businessCategory, String country,
                                   String interfaceLanguage, String currency) {
        this.businessName = businessName;
        this.businessCategory = businessCategory;
        this.country = country;
        this.interfaceLanguage = interfaceLanguage;
        this.currency = currency;
    }

    public OrganizationUpdateRequest(String businessName, String businessCategory, String country,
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
        private String businessCategory;
        private String country;
        private String interfaceLanguage;
        private String currency;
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

        public OrganizationUpdateRequest build() {
            return new OrganizationUpdateRequest(businessName, businessCategory, country,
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
}
