package com.gnilc.fission.deposit.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** 管理员查看的充值、所属客户及支付通道快照概览。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。 */
@Data
public class DepositVo {
    /** 充值记录 ID。 */
    private Long id;
    /** 充值对应的支付交易号。 */
    private String transactionNo;
    /** 所属客户 ID。 */
    private Long customerId;
    /** 客户手机身份的国家电话区号，不含加号。 */
    private String dialCode;
    /** 客户手机身份中的本地号码。 */
    private String phone;
    /** 客户当前昵称。 */
    private String nickname;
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
    /** 充值目标本金快照，单位 NGN、两位小数；作为赠金门槛，不限制实际收款总额。 */
    @FormatBigDecimal
    private BigDecimal principal;
    /** 创建充值时冻结的赠金，单位 NGN、两位小数；累计入账首次达到本金时发放一次。 */
    @FormatBigDecimal
    private BigDecimal gift;
    /** 累计已应用的代收入账金额，单位 NGN、两位小数，不含赠金。 */
    @FormatBigDecimal
    private BigDecimal paidAmount;
    /** 已入账充值金额与已达门槛赠金之和，单位 NGN、两位小数。 */
    @FormatBigDecimal
    private BigDecimal credit;
    /** 充值业务状态。 */
    private DepositStatus status;
    /** 首次完成的来源；尚未完成时可为 {@code null}。 */
    private PaymentCompletionSource source;
    /** 记录创建的 UTC 时间点。 */
    private Instant createTime;
    /** 首次成功代收结果应用的 UTC 时间点；尚未成功时为 {@code null}。 */
    private Instant paidTime;
}
