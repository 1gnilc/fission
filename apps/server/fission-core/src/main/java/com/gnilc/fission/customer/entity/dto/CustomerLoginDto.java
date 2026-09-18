package com.gnilc.fission.customer.entity.dto;

import lombok.Data;
import lombok.ToString;

/** 使用电话身份登录客户会话的凭据。 */
@Data
public class CustomerLoginDto {
    /** 国家电话区号，不含加号；与本地手机号共同确定客户身份。 */
    private String dialCode;

    /** 本地手机号，与国家电话区号共同确定客户身份，保留原始表示。 */
    private String phone;

    /** 仅用于本次登录校验的明文登录密码。 */
    @ToString.Exclude
    private String password;
}
