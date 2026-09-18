package com.gnilc.fission.deposit.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.Instant;

/** 管理员查询充值完整记录的分页条件；各筛选条件可省略。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DepositQueryDto extends PageParams {
    /** 支付交易号精确筛选；为 {@code null} 或空字符串时不限制。 */
    private String transactionNo;
    /** 客户国家电话区号精确筛选；与本地号码同时提供或同时省略。 */
    private String dialCode;
    /** 客户本地号码精确筛选；与国家电话区号同时提供或同时省略。 */
    private String phone;
    /** 充值业务状态筛选；省略时不限制。 */
    private DepositStatus status;
    /** 首次完成来源筛选，区分 Provider 与管理员确认。 */
    private PaymentCompletionSource source;
    /** 支付通道快照 ID 筛选。 */
    private Long paymentChannelId;
    /** 目标本金下限，单位 NGN，非负、最多两位有效小数，包含边界。 */
    private BigDecimal principalMin;
    /** 目标本金上限，单位 NGN，非负、最多两位有效小数，包含边界且不得小于下限。 */
    private BigDecimal principalMax;
    /** 创建时间下限，UTC 时间点，包含边界。 */
    private Instant createdFrom;
    /** 创建时间上限，UTC 时间点，包含边界且不得早于下限。 */
    private Instant createdTo;
    /** 首次付款完成时间下限，UTC 时间点，包含边界。 */
    private Instant paidFrom;
    /** 首次付款完成时间上限，UTC 时间点，包含边界且不得早于下限。 */
    private Instant paidTo;
}
