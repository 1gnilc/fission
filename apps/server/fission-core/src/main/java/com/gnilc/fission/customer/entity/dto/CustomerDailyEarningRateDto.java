package com.gnilc.fission.customer.entity.dto;

import lombok.Data;

/** 管理员设置或清空客户日收益率覆盖值的输入。 */
@Data
public class CustomerDailyEarningRateDto {
    /** 客户主键，与 RBAC 用户主键不同。 */
    private Long customerId;
    /** 日收益率百分比的十进制字符串，范围 0.01 至 100.00、最多两位有效小数；null 清空覆盖值，空字符串无效。 */
    private String dailyEarningRateOverride;
}
