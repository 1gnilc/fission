package com.gnilc.fission.customer.entity.dto;

import lombok.Data;

/** 将被管理 Customer 的支付密码重置为 unset 的输入。 */
@Data
public class CustomerPaymentPasswordResetDto {
    /** 被管理 Customer 的主键；请求不接受替代支付密码。 */
    private Long customerId;
}
