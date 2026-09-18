package com.gnilc.fission.deposit.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** 当前客户充值金额、状态及继续付款能力的摘要。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。 */
@Data
public class DepositSummaryVo {
    /** 充值对应的支付交易号。 */
    private String transactionNo;
    /** 创建交易时保存的支付通道标题快照。 */
    private String channelTitle;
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
    /** 记录创建的 UTC 时间点。 */
    private Instant createTime;
    /** 首次成功代收结果应用的 UTC 时间点；尚未成功时为 {@code null}。 */
    private Instant paidTime;
    /** 累计入账未达到本金、交易未关闭或失败且已有收银台地址时可继续付款；不等同于待支付状态。 */
    private Boolean canContinue;
}
