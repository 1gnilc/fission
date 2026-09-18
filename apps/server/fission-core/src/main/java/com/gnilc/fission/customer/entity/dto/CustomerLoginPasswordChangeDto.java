package com.gnilc.fission.customer.entity.dto;

import lombok.Data;
import lombok.ToString;

/** 当前客户校验旧密码后修改登录密码的输入。 */
@Data
public class CustomerLoginPasswordChangeDto {
    /** 当前登录密码明文，用于验证修改资格。 */
    @ToString.Exclude
    private String currentPassword;

    /** 新登录密码明文：8 至 64 个字符，无空白，满足大写、小写、数字、特殊字符中的至少三类；成功修改不撤销已有会话。 */
    @ToString.Exclude
    private String newPassword;
}
