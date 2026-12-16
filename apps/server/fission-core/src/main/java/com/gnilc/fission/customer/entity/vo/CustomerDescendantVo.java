package com.gnilc.fission.customer.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CustomerDescendantVo {
    private Long id;

    private Integer vipLevel;
    @FormatBigDecimal
    private BigDecimal vipExperience;

    private String dialCode;

    private String phone;

    private String referrerDialCode;

    private String referrerPhone;

    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant registrationTime;

    private Boolean realCustomer;

    @FormatBigDecimal
    private BigDecimal balance;

    @FormatBigDecimal
    private BigDecimal computeWalletBalance;

    @FormatBigDecimal
    private BigDecimal computeEarningTotal;

    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant activeTime;

    @FormatBigDecimal
    private BigDecimal depositTotal;

    @FormatBigDecimal
    private BigDecimal withdrawTotal;

    private Integer depth;
}
