package com.gnilc.fission.customer.entity.dto;

import lombok.Data;
import lombok.ToString;

/** 管理员替换指定客户登录密码的输入，不要求旧密码。 */
@Data
public class CustomerLoginPasswordReplacementDto {
    /** 客户主键，与 RBAC 用户主键不同。 */
    private Long customerId;

    /** 管理员指定的新登录密码明文，须符合客户密码强度规则；替换不撤销已有客户会话。 */
    @ToString.Exclude
    private String newPassword;
}
