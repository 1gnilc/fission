package com.gnilc.novum.withdrawal.entity.dto;

import lombok.Data;
import lombok.ToString;

/** 只验证 Customer 支付密码的 mutation 输入。 */
@Data
public class PaymentPasswordDto {
    @ToString.Exclude
    private String paymentPassword;
}
