package com.gnilc.fission.customer.entity.dto;

import lombok.Data;
import lombok.ToString;

/** 通过邀请人邀请码创建客户电话身份的注册输入。 */
@Data
public class CustomerRegistrationDto {
    /** 国家电话区号，不含加号；与本地手机号共同确定客户身份。 */
    private String dialCode;

    /** 本地手机号，与国家电话区号共同确定客户身份，保留原始表示。 */
    private String phone;

    /** 注册使用的明文登录密码：8 至 64 个字符，不含空白，须满足大写、小写、数字、特殊字符中的至少三类。 */
    @ToString.Exclude
    private String password;

    /** 直接邀请人持有的六位数字邀请码，保留前导零，000000 无效。 */
    private String invitationCode;
}
