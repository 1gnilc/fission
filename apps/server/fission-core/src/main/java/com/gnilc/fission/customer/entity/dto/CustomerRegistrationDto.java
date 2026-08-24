package com.gnilc.fission.customer.entity.dto;

import lombok.Data;
import lombok.ToString;

/**
 * Customer 邀请注册输入。
 */
@Data
public class CustomerRegistrationDto {
    /** 注册手机号的国家电话区号，不包含加号。 */
    private String dialCode;

    /** 注册使用的本地手机号。 */
    private String phone;

    /** 仅用于创建 BCrypt 哈希的明文密码。 */
    @ToString.Exclude
    private String password;

    /** 邀请人持有的六位邀请码。 */
    private String invitationCode;
}
