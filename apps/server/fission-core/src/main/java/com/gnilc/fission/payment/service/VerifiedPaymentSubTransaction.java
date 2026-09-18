package com.gnilc.fission.payment.service;

import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import lombok.Value;

import java.math.BigDecimal;

/** 供支付结果应用流程使用的 Provider 或管理员确认事实；字段组合由应用入口校验。 */
@Value
public class VerifiedPaymentSubTransaction {
    /** 必填的代收或代付操作。 */
    PaymentOperation operation;
    /** 必填且格式有效的所属平台支付交易号。 */
    String transactionNo;
    /** 代收必填 INITIAL 或 REPEAT；代付必须为 {@code null}，管理员确认代收只能使用 INITIAL。 */
    PaymentSubTransactionType paymentType;
    /** 必填的已确认业务结果；代收只能为成功，代付可为成功或失败。 */
    PaymentSubTransactionOutcome outcome;
    /** Provider 父交易编号；Provider 来源必填，管理员确认时可沿用尚为空的已有值。 */
    String providerTransactionNo;
    /** Provider 付款级编号；Provider 来源必填，管理员确认必须为 {@code null}。 */
    String paymentNo;
    /** 必填的原始金额，单位 NGN，正数且最多十七位整数和六位有效小数；代付另外要求整数。 */
    BigDecimal providerAmount;
    /** 必填的事实来源，区分 Provider 协议结果与管理员人工确认。 */
    PaymentCompletionSource source;
    /** 管理员来源必填的 RBAC 用户主键（{@code az_user.id}）；Provider 来源必须为 {@code null}。 */
    Long adminId;
    /** 人工确认原因；管理员代收必填、代付可空，Provider 来源必须为 {@code null}。 */
    String reason;
}
