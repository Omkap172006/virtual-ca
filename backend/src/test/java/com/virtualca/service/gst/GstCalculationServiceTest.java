package com.virtualca.service.gst;

import com.virtualca.dto.gst.GstCalculationResponse;
import com.virtualca.dto.gst.GstDocumentLineRequest;
import com.virtualca.model.gst.GstSupplyCategory;
import com.virtualca.model.gst.GstSupplyType;
import com.virtualca.model.gst.GstTaxRate;
import com.virtualca.repository.gst.GstTaxRateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GstCalculationServiceTest {

    @Mock
    private GstTaxRateRepository taxRateRepository;

    private GstCalculationService service;
    private UUID orgId;

    @BeforeEach
    void setUp() {
        service = new GstCalculationService(taxRateRepository);
        orgId = UUID.randomUUID();
    }

    @Test
    void calculate_intraState_splitsCgstAndSgstWithExactRounding() {
        UUID rateId = UUID.randomUUID();
        GstTaxRate rate = new GstTaxRate();
        rate.setId(rateId);
        rate.setOrganizationId(orgId);
        rate.setName("GST 18%");
        rate.setRatePercent(new BigDecimal("18.0000"));
        rate.setCessPercent(BigDecimal.ZERO);
        rate.setEffectiveFrom(LocalDate.of(2025, 4, 1));
        rate.setActive(true);
        when(taxRateRepository.findByIdAndOrganizationId(rateId, orgId)).thenReturn(Optional.of(rate));

        GstDocumentLineRequest line = new GstDocumentLineRequest();
        line.setDescription("Consulting Service");
        line.setQuantity(new BigDecimal("1"));
        line.setUnitPrice(new BigDecimal("1000.00"));
        line.setDiscountAmount(new BigDecimal("100.00"));
        line.setTaxRateId(rateId);
        line.setAccountId(UUID.randomUUID());

        GstCalculationResponse resp = service.calculate(orgId, LocalDate.of(2026, 4, 15), "27", "27", List.of(line));

        assertEquals(GstSupplyType.INTRA_STATE, resp.getSupplyType());
        assertEquals(new BigDecimal("900.00"), resp.getTaxableTotal());
        assertEquals(new BigDecimal("81.00"), resp.getCgstTotal());
        assertEquals(new BigDecimal("81.00"), resp.getSgstTotal());
        assertEquals(new BigDecimal("0.00"), resp.getIgstTotal());
        assertEquals(new BigDecimal("1062.00"), resp.getGrandTotal());
    }

    @Test
    void calculate_interStateWithCess_computesIgstAndCess() {
        GstDocumentLineRequest line = new GstDocumentLineRequest();
        line.setDescription("Luxury Equipment");
        line.setQuantity(new BigDecimal("2"));
        line.setUnitPrice(new BigDecimal("5000.00"));
        line.setTaxRatePercent(new BigDecimal("28.00"));
        line.setCessPercent(new BigDecimal("12.00"));
        line.setAccountId(UUID.randomUUID());

        GstCalculationResponse resp = service.calculate(orgId, LocalDate.of(2026, 4, 15), "27", "29", List.of(line));

        assertEquals(GstSupplyType.INTER_STATE, resp.getSupplyType());
        assertEquals(new BigDecimal("10000.00"), resp.getTaxableTotal());
        assertEquals(new BigDecimal("0.00"), resp.getCgstTotal());
        assertEquals(new BigDecimal("0.00"), resp.getSgstTotal());
        assertEquals(new BigDecimal("2800.00"), resp.getIgstTotal());
        assertEquals(new BigDecimal("1200.00"), resp.getCessTotal());
        assertEquals(new BigDecimal("14000.00"), resp.getGrandTotal());
    }

    @Test
    void calculate_outOfEffectiveDateRange_throws() {
        UUID rateId = UUID.randomUUID();
        GstTaxRate rate = new GstTaxRate();
        rate.setId(rateId);
        rate.setOrganizationId(orgId);
        rate.setName("Old GST 12%");
        rate.setRatePercent(new BigDecimal("12.0000"));
        rate.setEffectiveFrom(LocalDate.of(2020, 4, 1));
        rate.setEffectiveTo(LocalDate.of(2025, 3, 31));
        rate.setActive(true);
        when(taxRateRepository.findByIdAndOrganizationId(rateId, orgId)).thenReturn(Optional.of(rate));

        GstDocumentLineRequest line = new GstDocumentLineRequest();
        line.setDescription("Item");
        line.setQuantity(BigDecimal.ONE);
        line.setUnitPrice(new BigDecimal("100"));
        line.setTaxRateId(rateId);
        line.setAccountId(UUID.randomUUID());

        assertThrows(IllegalArgumentException.class,
                () -> service.calculate(orgId, LocalDate.of(2026, 4, 1), "27", "27", List.of(line)));
    }

    @Test
    void calculate_supplyCategoryDefaultsAndRejectsNonZeroTaxOnExemptNilNonGst() {
        GstDocumentLineRequest taxableDefault = new GstDocumentLineRequest();
        taxableDefault.setDescription("Standard");
        taxableDefault.setQuantity(BigDecimal.ONE);
        taxableDefault.setUnitPrice(new BigDecimal("100.00"));
        taxableDefault.setSupplyCategory(null);
        taxableDefault.setAccountId(UUID.randomUUID());

        GstCalculationResponse defRes = service.calculate(orgId, LocalDate.of(2026, 4, 1), "27", "27", List.of(taxableDefault));
        assertEquals(GstSupplyCategory.TAXABLE, defRes.getLines().get(0).getSupplyCategory());

        GstDocumentLineRequest exportLine = new GstDocumentLineRequest();
        exportLine.setDescription("Export service");
        exportLine.setQuantity(BigDecimal.ONE);
        exportLine.setUnitPrice(new BigDecimal("1000.00"));
        exportLine.setSupplyCategory(GstSupplyCategory.ZERO_RATED_EXPORT);
        exportLine.setTaxRatePercent(new BigDecimal("18.00"));
        exportLine.setAccountId(UUID.randomUUID());

        GstCalculationResponse expRes = service.calculate(orgId, LocalDate.of(2026, 4, 1), "27", "97", List.of(exportLine));
        assertEquals(GstSupplyCategory.ZERO_RATED_EXPORT, expRes.getLines().get(0).getSupplyCategory());

        for (GstSupplyCategory zeroCat : List.of(GstSupplyCategory.NIL_RATED, GstSupplyCategory.EXEMPT, GstSupplyCategory.NON_GST)) {
            GstDocumentLineRequest badLine = new GstDocumentLineRequest();
            badLine.setDescription("Invalid taxed " + zeroCat);
            badLine.setQuantity(BigDecimal.ONE);
            badLine.setUnitPrice(new BigDecimal("100.00"));
            badLine.setSupplyCategory(zeroCat);
            badLine.setTaxRatePercent(new BigDecimal("5.00"));
            badLine.setAccountId(UUID.randomUUID());

            assertThrows(IllegalArgumentException.class,
                    () -> service.calculate(orgId, LocalDate.of(2026, 4, 1), "27", "27", List.of(badLine)));
        }
    }
}
