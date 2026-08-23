package com.gnilc.fission.customer.entity.dto;

import lombok.Data;
import lombok.ToString;

/** Customer 登录密码替换输入。 */
@Data
public class CustomerLoginPasswordReplacementDto {
    /** 被管理 Customer 的主键。 */
    private Long customerId;

    /** 新登录密码明文。 */
    @ToString.Exclude
    private String newPassword;
}
