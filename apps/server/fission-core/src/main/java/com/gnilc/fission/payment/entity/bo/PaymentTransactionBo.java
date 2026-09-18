package com.gnilc.fission.payment.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import lombok.Data;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/** 一次代收交易或一次代付尝试的持久化事实，保留创建时执行快照和独立发起审计。 */
@Data
@TableName("nv_payment_transaction")
public class PaymentTransactionBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 支付交易记录 ID。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 记录创建的 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** 记录最近更新的 UTC 时间点；尚未更新时可为 {@code null}。 */
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;

    /** 所属业务记录类型，决定 refId 指向充值还是提现。 */
    private PaymentTransactionType type;
    /** 所属充值或提现业务记录 ID，不是 Provider 交易号。 */
    private Long refId;
    /** Provider 执行的代收或代付操作。 */
    private PaymentOperation operation;
    /** 平台不可变支付交易号；同一次执行的重试必须复用。 */
    private String transactionNo;
    /** 本次支付交易生命周期状态，区别于所属充值或提现业务状态。 */
    private PaymentTransactionStatus status;
    /** 创建时冻结的发起金额，单位 NGN；代收为目标本金、最多两位小数，代付为正整数净额，不随后续实收累计改变。 */
    private BigDecimal amount;
    /** 创建时冻结的发起 UTC 时间点，精确到整秒。 */
    private Instant initiatedAt;

    /** Provider 的父交易编号；尚未取得时为 {@code null}，首次绑定后不得替换为另一编号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String providerTransactionNo;

    /** 代收收银台地址；代付或尚未取得地址时为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String checkoutUrl;

    /** 代收浏览器返回地址快照；代付为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String collectionRedirectUrl;

    /** 创建时冻结的 Provider 后端回调地址。 */
    private String callbackUrl;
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
    /** 创建代付尝试时冻结的 Provider 银行路由代码；代收为 {@code null}。 */
    private String providerBankCode;
    /** 创建时冻结的 Provider 商户 ID。 */
    private String mchId;
    /** 创建时冻结的发起地址，不用于当前辅助查询。 */
    private String endpoint;

    /** 创建时冻结的发起及回调密钥；敏感值，不写入对象字符串或普通日志。 */
    @ToString.Exclude
    private String secret;

    /** 最终支付子交易结果的应用来源；尚未应用时为 {@code null}，发起阶段失败也可为空。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private PaymentCompletionSource completionSource;

    /** 人工确认最终结果的管理员对应的 RBAC 用户主键（{@code az_user.id}）；非人工确认时为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long completionAdminId;

    /** 首次应用最终支付子交易结果的 UTC 时间点；尚未应用时为 {@code null}，发起阶段失败也可为空。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Instant completionTime;

    /** 人工确认最终结果的可选原因；Provider 完成时为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String completionReason;

    /** 当前执行阶段保存的脱敏错误诊断；无错误时可为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String errorMsg;

    /** 最近一次发起请求的完整原文，外呼前独立事务保存；可能含敏感值，不参与对象字符串。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @ToString.Exclude
    private String requestData;

    /** 最近一次发起响应的完整原文，解析和验签前独立事务保存；重试记录新请求时先清空旧响应。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @ToString.Exclude
    private String responseData;
}
