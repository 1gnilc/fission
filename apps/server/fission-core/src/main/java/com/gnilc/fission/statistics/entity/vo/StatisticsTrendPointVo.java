package com.gnilc.fission.statistics.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** 一个统计时间桶。 */
@Data
public class StatisticsTrendPointVo {
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant bucketStart;
    private Long invitedRegistrationCustomerCount;
    private Long invitedEverDepositedCustomerCount;
    private Long directRegistrationCustomerCount;
    private Long directEverDepositedCustomerCount;
    private Long newCustomerCount;
    private Long depositCustomerCount;
    private Long firstDepositCustomerCount;
    @FormatBigDecimal
    private BigDecimal depositAmount;
    @FormatBigDecimal
    private BigDecimal withdrawalAmount;
    private Long activeCustomerCount;
}
