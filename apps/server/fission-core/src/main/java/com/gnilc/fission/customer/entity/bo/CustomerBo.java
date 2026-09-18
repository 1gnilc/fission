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

/** 客户身份、账户及资金快照的持久化记录。 */
@Data
@TableName("nv_customer")
public class CustomerBo implements Serializable {
    /** 序列化版本号。 */
    @Serial
    private static final long serialVersionUID = 1L;

    /** 记录主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 逻辑删除标记：0 表示有效，1 表示已删除。 */
    private Integer del;

    /** 记录创建时间，使用 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** 记录最近更新时间，使用 UTC 时间点；尚未更新时可为空。 */
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;

    /** 对应的 RBAC 全局用户主键，与客户或管理员主键不同。 */
    private Long userId;

    /** 国家电话区号，不含加号；与本地手机号共同确定客户身份。 */
    private String dialCode;

    /** 本地手机号，与国家电话区号共同确定客户身份，保留原始表示。 */
    private String phone;

    /** 登录密码的 BCrypt 哈希，不存储或返回明文。 */
    @ToString.Exclude
    private String password;

    /** 六位支付密码的 BCrypt 哈希；未设置或管理员重置后为 null。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @ToString.Exclude
    private String paymentPassword;

    /** 展示昵称。 */
    private String nickname;

    /** 可选头像的托管图片对象键；未设置时为空。 */
    @TableField(value = "avatar", updateStrategy = FieldStrategy.ALWAYS)
    private String avatarObjectKey;

    /** 可选邮箱，未设置时为空。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String email;

    /** 账户启用状态：true 为启用，false 为停用。 */
    private Boolean status;

    /** 是否按真实客户参与运营统计；当前分类会重新决定历史统计贡献，不改变访问权限或资金资格。 */
    private Boolean realCustomer = Boolean.TRUE;

    /** 可用余额的权威快照，单位为 NGN，精确到两位小数，余额变动由不可变流水留存证据。 */
    private BigDecimal balance;

    /** 客户日收益率覆盖值，单位为百分比、最多两位小数，范围 0.01 至 100.00；null 表示采用产品日收益率，变更仅影响之后的收益计算。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal dailyEarningRateOverride;

    /** 累计成功充值入账金额，单位为 NGN、两位小数；不含充值赠金和推荐奖励。 */
    private BigDecimal depositTotal;

    /** 累计已支付提现的申请金额，单位为 NGN；包含已扣手续费，失败或拒绝的申请不计入。 */
    private BigDecimal withdrawTotal;

    /** 已获得首次充值资格的直接推荐人数，每名直接推荐客户最多计入一次，不受真实客户统计分类影响。 */
    private Long qualifiedCount;

    /** 是否至少有一笔已支付充值；正数渠道实收舍入为零的平台入账仍可成立。 */
    private Boolean everDeposited;

    /** 是否曾成功购买收益产品；一经成立即永久具备提现资格，不随订单到期撤销。 */
    private Boolean everPurchasedProduct;

    /** 当前推荐奖励档位：REGULAR、GOLD、PLATINUM 或 DIAMOND，与 L1 至 L3 推荐层级不同。 */
    private String referralTier = TeamCustomerConstant.REFERRAL_TIER_REGULAR;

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
}
