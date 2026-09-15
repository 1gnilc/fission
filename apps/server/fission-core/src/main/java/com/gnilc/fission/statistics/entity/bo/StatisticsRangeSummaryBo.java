package com.gnilc.fission.statistics.entity.bo;

import lombok.Data;

import java.math.BigDecimal;

/** 区间汇总的数据库聚合结果。 */
@Data
public class StatisticsRangeSummaryBo {
    private Long invitedRegistrationCustomerCount;
    private Long invitedEverDepositedCustomerCount;
    private Long directRegistrationCustomerCount;
    private Long directEverDepositedCustomerCount;
    private Long newCustomerCount;
    private Long depositCustomerCount;
    private Long firstDepositCustomerCount;
    private BigDecimal depositAmount;
    private BigDecimal withdrawalAmount;
    private Long activeCustomerCount;
}
