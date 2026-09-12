package com.gnilc.fission.statistics.entity.bo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** 一个统计时间桶的数据库聚合结果。 */
@Data
public class StatisticsTrendPointBo {
    private Instant bucketStart;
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
