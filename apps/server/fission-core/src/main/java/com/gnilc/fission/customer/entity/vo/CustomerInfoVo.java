package com.gnilc.fission.customer.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.gnilc.fission.image.annotation.ObjectKeyToUrl;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** 当前已认证 Customer 的自助信息。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CustomerInfoVo {
    @JsonIgnore
    private Long id;
    @JsonIgnore
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant createTime;
    @JsonIgnore
    private Long userId;
    /** Phone Identity 的国家电话区号部分，不包含加号。 */
    private String dialCode;

    /** Phone Identity 的本地手机号部分。 */
    private String phone;

    /** 当前 Customer 的展示昵称。 */
    private String nickname;

    /** 当前 Customer 头像的 Managed Image Object Key。 */
    private String avatar;

    /** 在输出边界由头像 Object Key 派生的可访问地址。 */
    @ObjectKeyToUrl("avatar")
    private String avatarUrl;

    /** 当前 Customer 的可选邮箱。 */
    private String email;

    /** 是否已设置支付密码；仅表示 set/unset，不包含支付密码凭据。 */
    private Boolean paymentPasswordSet;

    /** 当前 Customer 的可用 NGN 余额。 */
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal balance;

    /** 当前 Customer 累计已付的 NGN Deposit Principal。 */
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal depositTotal;

    /** 当前 Customer 累计已付的 NGN Withdrawal 金额。 */
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal withdrawTotal;

    /** 金额字段使用的货币代码，当前固定为 {@code NGN}。 */
    private String currency;

    /** 当前 Customer 持有的不可变六位邀请码。 */
    private String invitationCode;

    @JsonIgnore
    private java.util.List<String> roleCodes;

}
