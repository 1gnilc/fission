package com.gnilc.fission.customer.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** Customer Administration 中的 Team Customer。 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CustomerTeamVo {
    /** Team Customer ID。 */
    private Long id;

    /** Phone Identity 的国家电话区号。 */
    private String dialCode;

    /** Phone Identity 的本地手机号。 */
    private String phone;

    /** 直接邀请人的国家电话区号。 */
    private String referrerDialCode;

    /** 直接邀请人的本地手机号。 */
    private String referrerPhone;

    /** Team Customer 昵称。 */
    private String nickname;

    /** Team Customer 注册时间。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant registrationTime;

    /** 是否为参与运营统计的真实 Customer。 */
    private Boolean realCustomer;

    /** Customer Account Status。 */
    private Boolean status;

    /** 累计成功充值金额。 */
    @FormatBigDecimal
    private BigDecimal depositTotal;

    /** 累计已支付提现金额。 */
    @FormatBigDecimal
    private BigDecimal withdrawTotal;

    /** L1 Team Customer 是否为 Qualified Direct Referral。 */
    private Boolean qualified;
}
