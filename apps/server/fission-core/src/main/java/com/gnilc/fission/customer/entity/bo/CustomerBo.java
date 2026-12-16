package com.gnilc.fission.customer.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.customer.constant.TeamCustomerConstant;
import lombok.Data;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.math.BigDecimal;

/**
 * Customer 表映射。
 */
@Data
@TableName("nv_customer")
public class CustomerBo implements Serializable {
    /** 序列化版本号。 */
    @Serial
    private static final long serialVersionUID = 1L;

    /** Customer 主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** Customer 逻辑删除标记：{@code 0} 表示有效，{@code 1} 表示已删除。 */
    private Integer del;

    /** Customer 创建时间。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** Customer 最近更新时间。 */
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;

    /** Customer 对应的 RBAC User ID。 */
    private Long userId;

    /** 国家电话区号，不包含加号。 */
    private String dialCode;

    /** 校验通过后按原值存储的本地手机号。 */
    private String phone;

    /** Customer 登录密码的 BCrypt 哈希。 */
    @ToString.Exclude
    private String password;

    /** Customer 支付密码的 BCrypt 哈希，未设置时为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @ToString.Exclude
    private String paymentPassword;

    /** Customer 展示昵称。 */
    private String nickname;

    /** Customer 头像的 Managed Image Object Key。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String avatar;

    /** Customer 可选邮箱。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String email;

    /** Customer 账户是否允许访问。 */
    private Boolean status;

    /** 是否为参与运营统计的真实 Customer。 */
    private Boolean realCustomer = Boolean.TRUE;

    /** 是否为代理 Customer。 */
    private Boolean agent = Boolean.FALSE;

    /** Customer 可用 NGN 余额。 */
    private BigDecimal balance;

    private BigDecimal computeWalletBalance;

    private BigDecimal computeEarningTotal;

    /** 覆盖所有 Product 的 Customer Daily Earning Rate；未指定时为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal dailyEarningRateOverride;

    /** Customer 累计已付 Deposit Principal。 */
    private BigDecimal depositTotal;

    /** Customer 累计已付 Withdrawal 金额。 */
    private BigDecimal withdrawTotal;

    /** Qualified Direct Referral 数量。 */
    private Long qualifiedCount;

    /** 是否为已充值客户，即至少存在一笔状态为 PAID 的 Deposit。 */
    private Boolean everDeposited;

    /** 是否曾经成功购买过 Earning Product。 */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private Boolean everPurchasedProduct;

    @TableField(updateStrategy = FieldStrategy.NEVER)
    private Integer vipLevel = 0;

    @TableField(updateStrategy = FieldStrategy.NEVER)
    private BigDecimal vipExperience = BigDecimal.ZERO;

    /** Customer 当前 Referral Tier。 */
    private String referralTier = TeamCustomerConstant.REFERRAL_TIER_REGULAR;

    /** 是否自动进行 Referral Tier Progression。 */
    private Boolean autoTier;

    /** Customer 持有的不可变六位邀请码。 */
    private String invitationCode;

    /** Customer 的不可变直接邀请人 ID。 */
    private Long referrerId;

    /** Customer 注册时解析到的 Client IP。 */
    private String regIp;

    /** 注册 IP 对应的 ISO 3166-1 alpha-2 国家代码。 */
    private String regCountryCode;

    /** 注册 IP 对应的地区。 */
    private String regRegion;

    /** 注册 IP 对应的城市。 */
    private String regCity;

    /** 最近一次离线到在线转换的 Client IP。 */
    private String activeIp;

    /** Active IP 的国家代码或 unknown。 */
    private String activeCountryCode;

    /** Active IP 的地区或 unknown。 */
    private String activeRegion;

    /** Active IP 的城市或 unknown。 */
    private String activeCity;

    /** 最近一次离线到在线转换的时间。 */
    private Instant activeTime;
}
