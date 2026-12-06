package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstSupplyType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class GstCalculationResponse {

    private String supplierStateCode;
    private String placeOfSupplyStateCode;
    private GstSupplyType supplyType;
    private BigDecimal subtotalAmount;
    private BigDecimal discountTotal;
    private BigDecimal taxableTotal;
    private BigDecimal cgstTotal;
    private BigDecimal sgstTotal;
    private BigDecimal igstTotal;
    private BigDecimal cessTotal;
    private BigDecimal roundOffAmount;
    private BigDecimal grandTotal;
    private List<GstDocumentLineResponse> lines = new ArrayList<>();

    public String getSupplierStateCode() { return supplierStateCode; }
    public void setSupplierStateCode(String supplierStateCode) { this.supplierStateCode = supplierStateCode; }
    public String getPlaceOfSupplyStateCode() { return placeOfSupplyStateCode; }
    public void setPlaceOfSupplyStateCode(String placeOfSupplyStateCode) { this.placeOfSupplyStateCode = placeOfSupplyStateCode; }
    public GstSupplyType getSupplyType() { return supplyType; }
    public void setSupplyType(GstSupplyType supplyType) { this.supplyType = supplyType; }
    public BigDecimal getSubtotalAmount() { return subtotalAmount; }
    public void setSubtotalAmount(BigDecimal subtotalAmount) { this.subtotalAmount = subtotalAmount; }
    public BigDecimal getDiscountTotal() { return discountTotal; }
    public void setDiscountTotal(BigDecimal discountTotal) { this.discountTotal = discountTotal; }
    public BigDecimal getTaxableTotal() { return taxableTotal; }
    public void setTaxableTotal(BigDecimal taxableTotal) { this.taxableTotal = taxableTotal; }
    public BigDecimal getCgstTotal() { return cgstTotal; }
    public void setCgstTotal(BigDecimal cgstTotal) { this.cgstTotal = cgstTotal; }
    public BigDecimal getSgstTotal() { return sgstTotal; }
    public void setSgstTotal(BigDecimal sgstTotal) { this.sgstTotal = sgstTotal; }
    public BigDecimal getIgstTotal() { return igstTotal; }
    public void setIgstTotal(BigDecimal igstTotal) { this.igstTotal = igstTotal; }
    public BigDecimal getCessTotal() { return cessTotal; }
    public void setCessTotal(BigDecimal cessTotal) { this.cessTotal = cessTotal; }
    public BigDecimal getRoundOffAmount() { return roundOffAmount; }
    public void setRoundOffAmount(BigDecimal roundOffAmount) { this.roundOffAmount = roundOffAmount; }
    public BigDecimal getGrandTotal() { return grandTotal; }
    public void setGrandTotal(BigDecimal grandTotal) { this.grandTotal = grandTotal; }
    public List<GstDocumentLineResponse> getLines() { return lines; }
    public void setLines(List<GstDocumentLineResponse> lines) { this.lines = lines; }
}
