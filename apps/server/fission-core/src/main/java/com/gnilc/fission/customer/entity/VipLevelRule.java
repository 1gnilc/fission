package com.gnilc.fission.customer.entity;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.utils.ExactIntegerConverter;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class VipLevelRule {
    @JsonDeserialize(converter = ExactIntegerConverter.class)
    private Integer vipLevel;
    @FormatBigDecimal
    private BigDecimal experienceThreshold;
    @FormatBigDecimal
    private BigDecimal vipBonusRate;
}
