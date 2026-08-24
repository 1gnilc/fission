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

/** 隐私最小化的 Team Customer。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TeamCustomerVo {
    /** Team Customer 头像 Object Key。 */
    private String avatar;

    /** Team Customer 头像公开地址。 */
    @ObjectKeyToUrl("avatar")
    private String avatarUrl;

    /** 后端脱敏后的 Team Customer 昵称。 */
    private String nickname;

    /** 仅供查询结果脱敏使用的国家电话区号。 */
    @JsonIgnore
    private String dialCode;

    /** 后端脱敏后的 Team Customer Phone Identity。 */
    private String phone;

    /** Team Customer 注册时间。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant registrationTime;

    /** Team Customer 累计已付 Deposit Principal。 */
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal depositTotal;

    /** Team Customer 累计已付 Withdrawal 金额。 */
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal withdrawTotal;

    /** L1 Team Customer 是否为 Qualified Direct Referral。 */
    private Boolean qualified;
}
