package com.virtualca.model.accounting;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "supplier")
public class Supplier {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "supplier_code", nullable = false)
    private String supplierCode;

    @Column(nullable = false)
    private String name;

    @Column(name = "company_name")
    private String companyName;

    @Column(name = "contact_person")
    private String contactPerson;

    private String email;
    private String phone;
    private String address;

    private String country;
    private String state;

    @Column(name = "address_line1", length = 255)
    private String addressLine1;

    @Column(name = "address_line2", length = 255)
    private String addressLine2;

    @Column(length = 100)
    private String city;

    @Column(length = 6)
    private String pincode;

    @Column(name = "state_code", length = 2)
    private String stateCode;

    @Column(name = "tax_id")
    private String taxId;

    private String gstin;
    private String pan;

    private String currency;

    @Column(name = "opening_balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal openingBalance = BigDecimal.ZERO;

    @Column(name = "payment_terms")
    private String paymentTerms;

    @Column(name = "payable_account_id")
    private UUID payableAccountId;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "is_msme", nullable = false)
    private boolean isMsme = false;

    @Column(name = "msme_udyam_number", length = 30)
    private String msmeUdyamNumber;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    public Supplier() {}

    public Supplier(UUID id, UUID organizationId, String supplierCode, String name, String companyName,
                    String contactPerson, String email, String phone, String address, String country, String state,
                    String taxId, String gstin, String pan, String currency, BigDecimal openingBalance,
                    String paymentTerms, UUID payableAccountId, boolean isActive,
                    OffsetDateTime createdAt, OffsetDateTime updatedAt) {
        this.id = id;
        this.organizationId = organizationId;
        this.supplierCode = supplierCode;
        this.name = name;
        this.companyName = companyName;
        this.contactPerson = contactPerson;
        this.email = email;
        this.phone = phone;
        this.address = address;
        this.country = country;
        this.state = state;
        this.taxId = taxId;
        this.gstin = gstin;
        this.pan = pan;
        this.currency = currency;
        this.openingBalance = openingBalance != null ? openingBalance : BigDecimal.ZERO;
        this.paymentTerms = paymentTerms;
        this.payableAccountId = payableAccountId;
        this.isActive = isActive;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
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
        private String taxId;
        private String gstin;
        private String pan;
        private String currency;
        private BigDecimal openingBalance = BigDecimal.ZERO;
        private String paymentTerms;
        private UUID payableAccountId;
        private boolean isActive = true;
        private OffsetDateTime createdAt;
        private OffsetDateTime updatedAt;

        public Builder id(UUID id) { this.id = id; return this; }
        public Builder organizationId(UUID organizationId) { this.organizationId = organizationId; return this; }
        public Builder supplierCode(String supplierCode) { this.supplierCode = supplierCode; return this; }
        public Builder name(String name) { this.name = name; return this; }
        public Builder companyName(String companyName) { this.companyName = companyName; return this; }
        public Builder contactPerson(String contactPerson) { this.contactPerson = contactPerson; return this; }
        public Builder email(String email) { this.email = email; return this; }
        public Builder phone(String phone) { this.phone = phone; return this; }
        public Builder address(String address) { this.address = address; return this; }
        public Builder country(String country) { this.country = country; return this; }
        public Builder state(String state) { this.state = state; return this; }
        public Builder taxId(String taxId) { this.taxId = taxId; return this; }
        public Builder gstin(String gstin) { this.gstin = gstin; return this; }
        public Builder pan(String pan) { this.pan = pan; return this; }
        public Builder currency(String currency) { this.currency = currency; return this; }
        public Builder openingBalance(BigDecimal openingBalance) { this.openingBalance = openingBalance; return this; }
        public Builder paymentTerms(String paymentTerms) { this.paymentTerms = paymentTerms; return this; }
        public Builder payableAccountId(UUID payableAccountId) { this.payableAccountId = payableAccountId; return this; }
        public Builder isActive(boolean isActive) { this.isActive = isActive; return this; }
        public Builder createdAt(OffsetDateTime createdAt) { this.createdAt = createdAt; return this; }
        public Builder updatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; return this; }

        public Supplier build() {
            return new Supplier(id, organizationId, supplierCode, name, companyName, contactPerson, email, phone, address,
                    country, state, taxId, gstin, pan, currency, openingBalance, paymentTerms, payableAccountId,
                    isActive, createdAt, updatedAt);
        }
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
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
    public boolean isMsme() { return isMsme; }
    public void setMsme(boolean msme) { isMsme = msme; }
    public String getMsmeUdyamNumber() { return msmeUdyamNumber; }
    public void setMsmeUdyamNumber(String msmeUdyamNumber) { this.msmeUdyamNumber = msmeUdyamNumber; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
