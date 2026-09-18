package com.gnilc.fission.customer.entity.dto;

import lombok.Data;
import lombok.ToString;

/** 当前客户首次设置或修改六位支付密码的输入。 */
@Data
public class CustomerPaymentPasswordChangeDto {
    /** 当前六位支付密码明文；首次设置时不要求，已有密码时必须验证。 */
    @ToString.Exclude
    private String currentPassword;

    /** 新的六位纯数字支付密码明文，前导零有效。 */
    @ToString.Exclude
    private String newPassword;
}
