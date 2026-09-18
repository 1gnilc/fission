package com.gnilc.fission.customer.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.image.annotation.ObjectKeyToUrl;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** 当前客户可见的脱敏团队成员摘要。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TeamCustomerVo {
    /** 可选头像的托管图片对象键；未设置时为空。 */
    private String avatarObjectKey;

    /** 由头像对象键派生的可访问地址；未设置头像时为空。 */
    @ObjectKeyToUrl("avatarObjectKey")
    private String avatarUrl;

    /** 服务器脱敏后的团队成员昵称。 */
    private String nickname;

    /** 用于在服务器脱敏手机号的国家电话区号，不序列化到 JSON。 */
    @JsonIgnore
    private String dialCode;

    /** 服务器脱敏后的团队成员完整电话身份。 */
    private String phone;

    /** 团队成员注册时间，使用 UTC 时间点。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant registrationTime;

    /** 累计成功充值入账金额，单位为 NGN、两位小数；不含充值赠金和推荐奖励。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal depositTotal;

    /** 累计已支付提现的申请金额，单位为 NGN；包含已扣手续费，失败或拒绝的申请不计入。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal withdrawTotal;

    /** L1 直接推荐关系是否已取得首次充值资格；L2、L3 查询响应不提供此字段。 */
    private Boolean qualified;
}
