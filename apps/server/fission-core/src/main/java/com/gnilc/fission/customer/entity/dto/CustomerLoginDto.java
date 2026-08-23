package com.gnilc.fission.customer.entity.dto;

import lombok.Data;
import lombok.ToString;

/**
 * Customer 登录凭据。
 */
@Data
public class CustomerLoginDto {
    /** 登录手机号的国家电话区号，不包含加号。 */
    private String dialCode;

    /** 登录使用的本地手机号。 */
    private String phone;

    /** 仅用于本次登录校验的明文密码。 */
    @ToString.Exclude
    private String password;
}
