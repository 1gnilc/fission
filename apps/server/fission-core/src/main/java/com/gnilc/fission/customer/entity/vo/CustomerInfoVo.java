package com.gnilc.fission.customer.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.image.annotation.ObjectKeyToUrl;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** 当前已认证客户的自助资料与资金摘要。 未设置的可选公开字段省略，内部身份与角色字段不输出。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CustomerInfoVo {
    /** 当前客户主键，仅内部组装使用，不序列化到 JSON。 */
    @JsonIgnore
    private Long id;
    /** 当前客户的 UTC 注册时间，仅内部使用，不序列化到 JSON。 */
    @JsonIgnore
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant createTime;
    /** 当前客户对应的 RBAC 用户主键，仅内部使用，不序列化到 JSON。 */
    @JsonIgnore
    private Long userId;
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

    /** 是否已设置支付密码，仅返回设置状态，不返回密码或其哈希。 */
    private Boolean paymentPasswordSet;

    /** 可用余额的权威快照，单位为 NGN，精确到两位小数，余额变动由不可变流水留存证据。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal balance;

    /** 累计成功充值入账金额，单位为 NGN、两位小数；不含充值赠金和推荐奖励。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal depositTotal;

    /** 累计已支付提现的申请金额，单位为 NGN；包含已扣手续费，失败或拒绝的申请不计入。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal withdrawTotal;

    /** 金额使用的货币代码，当前固定为 NGN。 */
    private String currency;

    /** 不可变的六位数字邀请码，保留前导零，000000 不可用。 */
    private String invitationCode;

    /** 当前客户角色编码，仅内部使用，不序列化到 JSON。 */
    @JsonIgnore
    private java.util.List<String> roleCodes;

}
