package com.gnilc.fission.payment.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 管理员查看的回调日志摘要及可选的关联支付子交易事实。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。
 */
@Data
public class ProviderCallbackLogVo {
    /** 本次回调投递的独立日志 ID。 */
    private Long id;
    /** 本次回调关联的权威支付子交易 ID；未产生或未匹配子交易时为 {@code null}。 */
    private Long paymentSubTransactionId;
    /** 代收付款类型 INITIAL 或 REPEAT；代付为 {@code null}。无关联子交易时为 {@code null}。 */
    private PaymentSubTransactionType paymentType;
    /** 已确认的支付业务结果；代收只记录成功，代付可记录成功或失败。无关联子交易时为 {@code null}。 */
    private PaymentSubTransactionOutcome outcome;
    /** Provider 付款级标识，区别于父交易编号；管理员人工确认形成的记录为 {@code null}。无关联子交易时为 {@code null}。 */
    private String paymentNo;
    /** 平台入账或代付金额，单位 NGN；代收逐笔 HALF_UP 到两位后可为零，代付为正整数。无关联子交易时为 {@code null}。 */
    @FormatBigDecimal
    private BigDecimal amount;
    /** 原始支付结果金额，单位 NGN，正数且最多六位有效小数；重复和冲突判断比较此原始数值，代付还须为整数。无关联子交易时为 {@code null}。 */
    @FormatBigDecimal
    private BigDecimal providerAmount;
    /** 完成本次回调处理并准备记录日志的 UTC 时间点。 */
    private Instant createTime;
    /** 路由绑定的平台支付交易号。 */
    private String transactionNo;
    /** 本次请求的 Content-Type 摘要，缺失时可为 {@code null}。 */
    private String contentType;
    /** 回调处理分类，独立于支付业务结果和 Provider ACK。 */
    private ProviderCallbackLogResult result;
    /** 稳定、脱敏的处理诊断，不等同于 Provider 确认正文。 */
    private String message;
    /** 保存日志时计划回复的 ACK HTTP 状态，不保证响应已写出或被 Provider 接收。 */
    private Integer httpStatus;
    /** 保存的回调报文是否因大小上限被截断。 */
    private Boolean truncated;
}
