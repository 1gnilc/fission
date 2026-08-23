package com.gnilc.fission.customer.entity.dto;

import lombok.Data;

/** Admin 设置或清空 Customer Daily Earning Rate Override 的输入。 */
@Data
public class CustomerDailyEarningRateDto {
    private Long customerId;
    private String dailyEarningRateOverride;
}
