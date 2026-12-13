package com.virtualca.dto.accounting;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public class SupplierRequest {

    private String supplierCode;

    @NotBlank(message = "Supplier name is required")
    @Size(max = 255)
    private String name;

    @Size(max = 255)
    private String companyName;

    private String contactPerson;
    private String email;
    private String phone;
    private String address;
    private String country = "India";
    private String state;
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
    private String taxId;
    private String gstin;
    private String pan;
    private String currency = "INR";
    private BigDecimal openingBalance = BigDecimal.ZERO;
    private String paymentTerms;
    private UUID payableAccountId;
    @JsonProperty("isMsme")
    private boolean isMsme = false;
    @Size(max = 30)
    private String msmeUdyamNumber;

    public SupplierRequest() {}

    public SupplierRequest(String name, String email, String phone, String address, String taxId, UUID payableAccountId) {
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.address = address;
        this.taxId = taxId;
        this.gstin = taxId;
        this.payableAccountId = payableAccountId;
    }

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
    @JsonProperty("isMsme")
    public boolean isMsme() { return isMsme; }
    @JsonProperty("isMsme")
    public void setMsme(boolean msme) { isMsme = msme; }
    public String getMsmeUdyamNumber() { return msmeUdyamNumber; }
    public void setMsmeUdyamNumber(String msmeUdyamNumber) { this.msmeUdyamNumber = msmeUdyamNumber; }
}
