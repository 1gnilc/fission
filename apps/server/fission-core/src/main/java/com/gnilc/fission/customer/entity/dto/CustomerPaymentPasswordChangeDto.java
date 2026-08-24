package com.gnilc.fission.customer.entity.dto;

import lombok.Data;
import lombok.ToString;

/** 当前 Customer 支付密码修改输入。 */
@Data
public class CustomerPaymentPasswordChangeDto {
    /** 当前支付密码明文；首次设置时可为空。 */
    @ToString.Exclude
    private String currentPassword;

    /** 新支付密码明文。 */
    @ToString.Exclude
    private String newPassword;
}
