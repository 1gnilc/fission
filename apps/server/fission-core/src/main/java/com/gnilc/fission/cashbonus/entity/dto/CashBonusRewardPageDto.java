package com.gnilc.fission.cashbonus.entity.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@EqualsAndHashCode(callSuper = true)
public class CashBonusRewardPageDto extends PageParams {
    private Long customerId;
    private String phone;
    private BigDecimal minAmount;
    private BigDecimal maxAmount;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant paidFrom;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant paidTo;
}
