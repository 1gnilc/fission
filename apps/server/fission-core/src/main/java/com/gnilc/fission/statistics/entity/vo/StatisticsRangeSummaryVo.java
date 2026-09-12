package com.gnilc.fission.statistics.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;

/** 区间汇总。 */
@Data
public class StatisticsRangeSummaryVo {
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
