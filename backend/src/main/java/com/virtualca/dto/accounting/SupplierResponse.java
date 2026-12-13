package com.virtualca.dto.accounting;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public class SupplierResponse {

    private UUID id;
    private UUID organizationId;
    private String supplierCode;
    private String name;
    private String companyName;
    private String contactPerson;
    private String email;
    private String phone;
    private String address;
    private String country;
    private String state;
    private String addressLine1;
    private String addressLine2;
    private String city;
    private String pincode;
    private String stateCode;
    private String taxId;
    private String gstin;
    private String pan;
    private String currency;
    private BigDecimal openingBalance = BigDecimal.ZERO;
    private String paymentTerms;
    private UUID payableAccountId;
    private String payableAccountCode;
    private String payableAccountName;
    private BigDecimal outstandingBalance = BigDecimal.ZERO;
    @JsonProperty("isMsme")
    private boolean isMsme;
    private String msmeUdyamNumber;
    private boolean isActive;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public SupplierResponse() {}

    public SupplierResponse(UUID id, UUID organizationId, String name, String email, String phone,
                            String address, String taxId, UUID payableAccountId, boolean isActive, OffsetDateTime createdAt) {
        this.id = id;
        this.organizationId = organizationId;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.address = address;
        this.taxId = taxId;
        this.gstin = taxId;
        this.payableAccountId = payableAccountId;
        this.isActive = isActive;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public String getSupplierCode() { return supplierCode; }
    public void setSupplierCode(String supplierCode) { this.supplierCode = supplierCode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getContactPerson() { return contactPerson; }
    public void setContactPerson(String contactPerson) { this.contactPerson = contactPerson; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getAddressLine1() { return addressLine1; }
    public void setAddressLine1(String addressLine1) { this.addressLine1 = addressLine1; }
    public String getAddressLine2() { return addressLine2; }
    public void setAddressLine2(String addressLine2) { this.addressLine2 = addressLine2; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getPincode() { return pincode; }
    public void setPincode(String pincode) { this.pincode = pincode; }
    public String getStateCode() { return stateCode; }
    public void setStateCode(String stateCode) { this.stateCode = stateCode; }
    public String getTaxId() { return taxId; }
    public void setTaxId(String taxId) { this.taxId = taxId; }
    public String getGstin() { return gstin != null ? gstin : taxId; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public String getPan() { return pan; }
    public void setPan(String pan) { this.pan = pan; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getOpeningBalance() { return openingBalance != null ? openingBalance : BigDecimal.ZERO; }
    public void setOpeningBalance(BigDecimal openingBalance) { this.openingBalance = openingBalance != null ? openingBalance : BigDecimal.ZERO; }
    public String getPaymentTerms() { return paymentTerms; }
    public void setPaymentTerms(String paymentTerms) { this.paymentTerms = paymentTerms; }
    public UUID getPayableAccountId() { return payableAccountId; }
    public void setPayableAccountId(UUID payableAccountId) { this.payableAccountId = payableAccountId; }
    public String getPayableAccountCode() { return payableAccountCode; }
    public void setPayableAccountCode(String payableAccountCode) { this.payableAccountCode = payableAccountCode; }
    public String getPayableAccountName() { return payableAccountName; }
    public void setPayableAccountName(String payableAccountName) { this.payableAccountName = payableAccountName; }
    public BigDecimal getOutstandingBalance() { return outstandingBalance != null ? outstandingBalance : BigDecimal.ZERO; }
    public void setOutstandingBalance(BigDecimal outstandingBalance) { this.outstandingBalance = outstandingBalance; }
    @JsonProperty("isMsme")
    public boolean isMsme() { return isMsme; }
    @JsonProperty("isMsme")
    public void setMsme(boolean msme) { isMsme = msme; }
    public String getMsmeUdyamNumber() { return msmeUdyamNumber; }
    public void setMsmeUdyamNumber(String msmeUdyamNumber) { this.msmeUdyamNumber = msmeUdyamNumber; }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
