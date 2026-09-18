package com.gnilc.fission.payment.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.Instant;

/** 管理员查询支付交易的分页条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PaymentTransactionPageDto extends PageParams {
    /** 平台支付交易号精确筛选；为 {@code null} 或空字符串时不限制。 */
    private String transactionNo;
    /** Provider 父交易编号精确筛选；为 {@code null} 或空字符串时不限制。 */
    private String providerTransactionNo;
    /** 可选的所属业务记录类型筛选。 */
    private PaymentTransactionType type;
    /** 可选的支付交易状态筛选。 */
    private PaymentTransactionStatus status;
    /** 可选的 Provider 筛选。 */
    private PaymentProvider provider;
    /** 发起时间下限，UTC 时间点，包含边界。 */
    private Instant initiatedFrom;
    /** 发起时间上限，UTC 时间点，包含边界且不得早于下限。 */
    private Instant initiatedTo;
}
