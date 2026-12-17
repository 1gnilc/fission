package com.gnilc.fission.cashbonus.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CashBonusRewardVo {
    private Long customerId;
    private String phone;
    private String dialCode;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant joinedAt;
    private Long rewardId;
    @FormatBigDecimal
    private BigDecimal paidAmount;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant paidAt;
    private Long ledgerId;
}
