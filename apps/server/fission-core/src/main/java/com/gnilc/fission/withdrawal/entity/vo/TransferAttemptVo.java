package com.gnilc.fission.withdrawal.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** 某次代付执行的身份、配置快照及最终结果证据。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。 */
@Data
public class TransferAttemptVo {
    /** 本次代付尝试对应的支付交易记录 ID。 */
    private Long id;
    /** 本次代付尝试不可变的支付交易号，重试时复用。 */
    private String transactionNo;
    /** 本次支付交易状态，区别于提现请求状态。 */
    private PaymentTransactionStatus status;
    /** 创建交易时选择的支付通道 ID。 */
    private Long paymentChannelId;
    /** 创建交易时保存的支付通道标题快照。 */
    private String channelTitle;
    /** 交易使用的 Provider 快照。 */
    private PaymentProvider provider;
    /** Provider 通道代码快照；SHPay 使用应用 ID 时可为 {@code null}。 */
    private String providerChannelCode;
    /** Provider 应用 ID 快照，SHPay 使用；其他 Provider 可为 {@code null}。 */
    private String appId;
    /** Provider 父交易编号；尚未取得时为 {@code null}。 */
    private String providerTransactionNo;
    /** 提交时冻结的代付净额，单位 NGN，等于申请全额减手续费且必须为正整数。 */
    @FormatBigDecimal
    private BigDecimal amount;
    /** 本次尝试创建时冻结的发起 UTC 时间点，精确到整秒。 */
    private Instant initiatedAt;
    /** 本次尝试创建时冻结的 Provider 回调地址。 */
    private String callbackUrl;
    /** 本次尝试保存的脱敏错误信息；无错误时可为 {@code null}。 */
    private String errorMsg;
    /** 最终支付子交易结果的应用来源；尚未应用时为 {@code null}，发起阶段失败也可为空。 */
    private PaymentCompletionSource completionSource;
    /** 人工确认最终结果的管理员对应的 RBAC 用户主键（{@code az_user.id}）；非人工确认时为 {@code null}。 */
    private Long completionAdminId;
    /** 首次应用最终支付子交易结果的 UTC 时间点；尚未应用时为 {@code null}，发起阶段失败也可为空。 */
    private Instant completionTime;
    /** 人工确认最终结果的可选原因；Provider 完成时为 {@code null}。 */
    private String completionReason;
    /** 记录创建的 UTC 时间点。 */
    private Instant createTime;
    /** 记录最近更新的 UTC 时间点；尚未更新时可为 {@code null}。 */
    private Instant updateTime;
}
