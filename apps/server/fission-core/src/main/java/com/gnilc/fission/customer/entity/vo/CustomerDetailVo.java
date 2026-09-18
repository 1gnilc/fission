package com.gnilc.fission.customer.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.image.annotation.ObjectKeyToUrl;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** 后台查看指定客户的完整详情，不返回密码凭据。 空值字段通常省略，日收益率覆盖值未设置时仍显式输出 null。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CustomerDetailVo {
    /** 记录主键。 */
    private Long id;

    /** 记录创建时间，使用 UTC 时间点。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant createTime;

    /** 国家电话区号，不含加号；与本地手机号共同确定客户身份。 */
    private String dialCode;

    /** 本地手机号，与国家电话区号共同确定客户身份，保留原始表示。 */
    private String phone;

    /** 展示昵称。 */
    private String nickname;

    /** 可选头像的托管图片对象键；未设置时为空。 */
    private String avatarObjectKey;

    /** 由头像对象键派生的可访问地址；未设置头像时为空。 */
    @ObjectKeyToUrl("avatarObjectKey")
    private String avatarUrl;

    /** 可选邮箱，未设置时为空。 */
    private String email;

    /** 账户启用状态：true 为启用，false 为停用。 */
    private Boolean status;

    /** 是否按真实客户参与运营统计；当前分类会重新决定历史统计贡献，不改变访问权限或资金资格。 */
    private Boolean realCustomer;

    /** 是否已设置支付密码，仅返回设置状态，不返回密码或其哈希。 */
    private Boolean paymentPasswordSet;

    /** 可用余额的权威快照，单位为 NGN，精确到两位小数，余额变动由不可变流水留存证据。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal balance;

    /** 客户日收益率覆盖值，单位为百分比、最多两位小数，范围 0.01 至 100.00；null 表示采用产品日收益率，变更仅影响之后的收益计算。 对外以十进制字符串传输。 */
    @JsonInclude(JsonInclude.Include.ALWAYS)
    @FormatBigDecimal
    private BigDecimal dailyEarningRateOverride;

    /** 累计成功充值入账金额，单位为 NGN、两位小数；不含充值赠金和推荐奖励。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal depositTotal;

    /** 累计已支付提现的申请金额，单位为 NGN；包含已扣手续费，失败或拒绝的申请不计入。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal withdrawTotal;

    /** 金额使用的货币代码，当前固定为 NGN。 */
    private String currency;

    /** 已获得首次充值资格的直接推荐人数，每名直接推荐客户最多计入一次，不受真实客户统计分类影响。 */
    private Long qualifiedCount;

    /** L1 直接邀请注册人数，不按真实客户统计分类筛除。 */
    private Long directRegistrationCount;

    /** L1 推荐层级的团队人数，不按真实客户统计分类筛除。 */
    private Long level1TeamCount;

    /** L2 推荐层级的团队人数，不按真实客户统计分类筛除。 */
    private Long level2TeamCount;

    /** L3 推荐层级的团队人数，不按真实客户统计分类筛除。 */
    private Long level3TeamCount;

    /** 当前推荐奖励档位：REGULAR、GOLD、PLATINUM 或 DIAMOND，与 L1 至 L3 推荐层级不同。 */
    private String referralTier;

    /** 是否启用推荐档位自动晋级；手工设档后关闭，重新开启时按当前有效直推人数补足档位且不降级。 */
    private Boolean autoTier;

    /** 不可变的六位数字邀请码，保留前导零，000000 不可用。 */
    private String invitationCode;

    /** 不可变的直接邀请客户主键；顶层客户无邀请人时为空。 */
    private Long referrerId;

    /** 注册时解析到的客户端 IP。 */
    private String regIp;

    /** 注册 IP 对应的两位国家或地区代码，无法解析时为 unknown。 */
    private String regCountryCode;

    /** 注册 IP 对应的地区，无法解析时为 unknown。 */
    private String regRegion;

    /** 注册 IP 对应的城市，无法解析时为 unknown。 */
    private String regCity;

    /** 最近一次离线转在线时解析到的客户端 IP；尚未记录活动时为空。 */
    private String activeIp;

    /** 最近活跃 IP 对应的两位国家或地区代码；尚未记录活动时为空，记录后无法解析时为 unknown。 */
    private String activeCountryCode;

    /** 最近活跃 IP 对应的地区；尚未记录活动时为空，记录后无法解析时为 unknown。 */
    private String activeRegion;

    /** 最近活跃 IP 对应的城市；尚未记录活动时为空，记录后无法解析时为 unknown。 */
    private String activeCity;

    /** 当前是否仍在最近十五分钟的客户在线活动有效期内。 */
    private Boolean online;
}
