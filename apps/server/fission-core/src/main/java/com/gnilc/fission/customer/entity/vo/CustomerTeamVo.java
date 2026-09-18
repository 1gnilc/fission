package com.gnilc.fission.customer.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** 后台指定客户团队成员的身份与资金摘要。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CustomerTeamVo {
    /** 团队成员的客户主键，不是团队关系记录主键。 */
    private Long id;

    /** 国家电话区号，不含加号；与本地手机号共同确定客户身份。 */
    private String dialCode;

    /** 本地手机号，与国家电话区号共同确定客户身份，保留原始表示。 */
    private String phone;

    /** 展示昵称。 */
    private String nickname;

    /** 团队成员注册时间，使用 UTC 时间点。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant registrationTime;

    /** 是否按真实客户参与运营统计；当前分类会重新决定历史统计贡献，不改变访问权限或资金资格。 */
    private Boolean realCustomer;

    /** 账户启用状态：true 为启用，false 为停用。 */
    private Boolean status;

    /** 累计成功充值入账金额，单位为 NGN、两位小数；不含充值赠金和推荐奖励。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal depositTotal;

    /** 累计已支付提现的申请金额，单位为 NGN；包含已扣手续费，失败或拒绝的申请不计入。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal withdrawTotal;

    /** L1 直接推荐关系是否已取得首次充值资格；L2、L3 查询响应不提供此字段。 */
    private Boolean qualified;
}
