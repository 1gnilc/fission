package com.gnilc.fission.customer.entity.dto;

import lombok.Data;
import lombok.ToString;

/** 当前 Customer 登录密码修改输入。 */
@Data
public class CustomerLoginPasswordChangeDto {
    /** 当前登录密码明文。 */
    @ToString.Exclude
    private String currentPassword;

    /** 新登录密码明文。 */
    @ToString.Exclude
    private String newPassword;
}
