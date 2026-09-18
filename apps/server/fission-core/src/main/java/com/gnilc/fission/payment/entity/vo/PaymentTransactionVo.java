package com.gnilc.fission.payment.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 管理员查看的支付交易事实摘要，不包含执行密钥或请求响应原文。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。
 */
@Data
public class PaymentTransactionVo {
    /** 支付交易记录 ID。 */
    private Long id;
    /** 平台不可变支付交易号；同一次执行的重试必须复用。 */
    private String transactionNo;
    /** 所属业务记录类型，决定 refId 指向充值还是提现。 */
    private PaymentTransactionType type;
    /** 所属充值或提现业务记录 ID，不是 Provider 交易号。 */
    private Long refId;
    /** Provider 执行的代收或代付操作。 */
    private PaymentOperation operation;
    /** 创建时冻结的发起金额，单位 NGN；代收为目标本金、最多两位小数，代付为正整数净额，不随后续实收累计改变。 */
    @FormatBigDecimal
    private BigDecimal amount;
    /** 本次支付交易生命周期状态，区别于所属充值或提现业务状态。 */
    private PaymentTransactionStatus status;
    /** 创建交易时保存的支付通道标题快照。 */
    private String channelTitle;
    /** 交易使用的 Provider 快照。 */
    private PaymentProvider provider;
    /** Provider 通道代码快照；SHPay 使用应用 ID 时可为 {@code null}。 */
    private String providerChannelCode;
    /** Provider 应用 ID 快照，SHPay 使用；其他 Provider 可为 {@code null}。 */
    private String appId;
    /** Provider 的父交易编号；尚未取得时为 {@code null}，首次绑定后不得替换为另一编号。 */
    private String providerTransactionNo;
    /** 创建时冻结的发起 UTC 时间点，精确到整秒。 */
    private Instant initiatedAt;
    /** 记录创建的 UTC 时间点。 */
    private Instant createTime;
    /** 首次应用最终支付子交易结果的 UTC 时间点；尚未应用时为 {@code null}，发起阶段失败也可为空。 */
    private Instant completionTime;
}
