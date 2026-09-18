package com.gnilc.fission.deposit.entity.vo;

import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 管理员查看的充值付款详情；继承充值概览并补充交易及回调信息。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DepositDetailVo extends DepositVo {
    /** 对应代收支付交易的记录 ID。 */
    private Long paymentTransactionId;
    /** 对应支付交易状态，区别于继承的充值业务状态。 */
    private PaymentTransactionStatus transactionStatus;
    /** Provider 的父交易编号；尚未取得时可为 {@code null}。 */
    private String providerTransactionNo;
    /** 已保存的收银台地址；发起未完成或没有取得地址时可为 {@code null}。 */
    private String checkoutUrl;
    /** 创建交易时冻结的浏览器付款返回地址。 */
    private String collectionRedirectUrl;
    /** 创建交易时冻结的 Provider 后端回调地址。 */
    private String callbackUrl;
    /** 管理员人工完成时记录的原因；Provider 完成时可为 {@code null}。 */
    private String completionReason;
}
