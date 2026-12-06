package com.virtualca.service.gst;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

@Component
public class GstStatutoryRuleConfig {

    private final BigDecimal b2cLargeThreshold;
    private final LocalDate b2cLargeEffectiveFrom;

    public GstStatutoryRuleConfig(
            @Value("${gst.rules.b2c-large-threshold:250000}") BigDecimal b2cLargeThreshold,
            @Value("${gst.rules.b2c-large-effective-from:2017-07-01}") String b2cLargeEffectiveFrom) {
        this.b2cLargeThreshold = b2cLargeThreshold;
        this.b2cLargeEffectiveFrom = LocalDate.parse(b2cLargeEffectiveFrom);
    }

    public BigDecimal getB2cLargeThreshold(LocalDate periodEndDate) {
        if (periodEndDate != null && periodEndDate.isBefore(b2cLargeEffectiveFrom)) {
            return null;
        }
        return b2cLargeThreshold;
    }

    public LocalDate getB2cLargeEffectiveFrom() {
        return b2cLargeEffectiveFrom;
    }
}
