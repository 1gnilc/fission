package com.gnilc.fission.customer.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.image.annotation.ObjectKeyToUrl;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** Customer Administration 列表摘要。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CustomerSummaryVo {
    /** 被管理 Customer 的主键。 */
    private Long id;

    private Integer vipLevel;
    @FormatBigDecimal
    private BigDecimal vipExperience;

    /** 被管理 Customer 的注册时间。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant createTime;

    /** Phone Identity 的国家电话区号部分，不包含加号。 */
    private String dialCode;

    /** Phone Identity 的本地手机号部分。 */
    private String phone;

    /** 被管理 Customer 的展示昵称。 */
    private String nickname;

    /** 被管理 Customer 头像的 Managed Image Object Key。 */
    private String avatar;

    /** 在输出边界由头像 Object Key 派生的可访问地址。 */
    @ObjectKeyToUrl("avatar")
    private String avatarUrl;

    /** 被管理 Customer 的可选邮箱。 */
    private String email;

    /** Customer Account Status；{@code true} 表示 enabled，{@code false} 表示 disabled。 */
    private Boolean status;

    private Boolean everDeposited;

    /** 是否为参与运营统计的真实 Customer。 */
    private Boolean realCustomer;

    /** 是否为代理 Customer。 */
    private Boolean agent;

    /** 直接邀请人的国家电话区号，不包含加号。 */
    private String referrerDialCode;

    /** 直接邀请人的本地手机号。 */
    private String referrerPhone;

    /** 是否已设置支付密码；仅表示 set/unset，不包含支付密码凭据。 */
    private Boolean paymentPasswordSet;

    /** 被管理 Customer 的可用 NGN 余额。 */
    @FormatBigDecimal
    private BigDecimal balance;

    @FormatBigDecimal
    private BigDecimal computeWalletBalance;

    @FormatBigDecimal
    private BigDecimal computeEarningTotal;

    /** 被管理 Customer 累计已付的 NGN Deposit Principal。 */
    @FormatBigDecimal
    private BigDecimal depositTotal;

    /** 被管理 Customer 累计已付的 NGN Withdrawal 金额。 */
    @FormatBigDecimal
    private BigDecimal withdrawTotal;

    /** 被管理 Customer 的 Qualified Direct Referral 数量。 */
    private Long qualifiedCount;

    /** 被管理 Customer 的 L1 直接注册人数。 */
    private Long directRegistrationCount;

    /** 被管理 Customer 当前的 Referral Tier。 */
    private String referralTier;

    /** 是否自动进行 Referral Tier Progression。 */
    private Boolean autoTier;

    /** 被管理 Customer 当前是否在线。 */
    private Boolean online;

    /** 最近一次离线到在线转换的时间。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant activeTime;

    /** Customer 注册时解析到的 Client IP。 */
    private String regIp;

    /** 注册 IP 对应的国家代码。 */
    private String regCountryCode;

    /** 注册和最近活跃国家/地区均不在当前正常配置中。 */
    private Boolean countryAbnormal;

    /** 注册 IP 对应的地区。 */
    private String regRegion;

    /** 注册 IP 对应的城市。 */
    private String regCity;

    /** 最近一次离线到在线转换时解析到的 Client IP。 */
    private String activeIp;

    /** Active IP 对应的国家代码。 */
    private String activeCountryCode;

    /** Active IP 对应的地区。 */
    private String activeRegion;

    /** Active IP 对应的城市。 */
    private String activeCity;

    /** 金额字段使用的货币代码，当前固定为 {@code NGN}。 */
    private String currency;
}
