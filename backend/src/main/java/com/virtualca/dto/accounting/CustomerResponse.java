package com.virtualca.dto.accounting;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public class CustomerResponse {

    private UUID id;
    private UUID organizationId;
    private String customerCode;
    private String name;
    private String companyName;
    private String contactPerson;
    private String email;
    private String phone;
    private String address;
    private String billingAddress;
    private String shippingAddress;
    private String country;
    private String state;
    private String taxId;
    private String gstin;
    private String pan;
    private String currency;
    private BigDecimal creditLimit = BigDecimal.ZERO;
    private BigDecimal openingBalance = BigDecimal.ZERO;
    private String paymentTerms;
    private UUID receivableAccountId;
    private String receivableAccountCode;
    private String receivableAccountName;
    private BigDecimal outstandingBalance = BigDecimal.ZERO;
    private boolean isActive;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public CustomerResponse() {}

    public CustomerResponse(UUID id, UUID organizationId, String name, String email, String phone,
                            String address, String taxId, UUID receivableAccountId, boolean isActive, OffsetDateTime createdAt) {
        this.id = id;
        this.organizationId = organizationId;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.address = address;
        this.billingAddress = address;
        this.taxId = taxId;
        this.gstin = taxId;
        this.receivableAccountId = receivableAccountId;
        this.isActive = isActive;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public String getCustomerCode() { return customerCode; }
    public void setCustomerCode(String customerCode) { this.customerCode = customerCode; }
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
    public String getBillingAddress() { return billingAddress != null ? billingAddress : address; }
    public void setBillingAddress(String billingAddress) { this.billingAddress = billingAddress; }
    public String getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(String shippingAddress) { this.shippingAddress = shippingAddress; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getTaxId() { return taxId; }
    public void setTaxId(String taxId) { this.taxId = taxId; }
    public String getGstin() { return gstin != null ? gstin : taxId; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public String getPan() { return pan; }
    public void setPan(String pan) { this.pan = pan; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getCreditLimit() { return creditLimit != null ? creditLimit : BigDecimal.ZERO; }
    public void setCreditLimit(BigDecimal creditLimit) { this.creditLimit = creditLimit; }
    public BigDecimal getOpeningBalance() { return openingBalance != null ? openingBalance : BigDecimal.ZERO; }
    public void setOpeningBalance(BigDecimal openingBalance) { this.openingBalance = openingBalance != null ? openingBalance : BigDecimal.ZERO; }
    public String getPaymentTerms() { return paymentTerms; }
    public void setPaymentTerms(String paymentTerms) { this.paymentTerms = paymentTerms; }
    public UUID getReceivableAccountId() { return receivableAccountId; }
    public void setReceivableAccountId(UUID receivableAccountId) { this.receivableAccountId = receivableAccountId; }
    public String getReceivableAccountCode() { return receivableAccountCode; }
    public void setReceivableAccountCode(String receivableAccountCode) { this.receivableAccountCode = receivableAccountCode; }
    public String getReceivableAccountName() { return receivableAccountName; }
    public void setReceivableAccountName(String receivableAccountName) { this.receivableAccountName = receivableAccountName; }
    public BigDecimal getOutstandingBalance() { return outstandingBalance != null ? outstandingBalance : BigDecimal.ZERO; }
    public void setOutstandingBalance(BigDecimal outstandingBalance) { this.outstandingBalance = outstandingBalance; }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
