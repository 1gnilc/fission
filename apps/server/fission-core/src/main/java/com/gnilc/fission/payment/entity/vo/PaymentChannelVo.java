package com.gnilc.fission.payment.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 管理员可见的支付通道配置摘要，不包含任何签名密钥。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。
 */
@Data
public class PaymentChannelVo {
    /** 支付通道 ID。 */
    private Long id;
    /** 支付通道展示标题。 */
    private String title;
    /** 当前通道使用的 Provider。创建后此通道身份不得修改。 */
    private PaymentProvider provider;
    /** Provider 通道代码；SHPay 必须为空，其他 Provider 必填，且在该 Provider 下唯一。创建后此通道身份不得修改。 */
    private String providerChannelCode;
    /** Provider 分配的商户 ID；SHPay 使用规范正整数文本。 */
    private String mchId;
    /** SHPay 的规范正整数应用 ID，在该 Provider 下唯一；其他 Provider 必须为空。创建后此通道身份不得修改。 */
    private String appId;
    /** 当前代收发起 HTTPS 地址。 */
    private String collectionEndpoint;
    /** 当前代付发起 HTTPS 地址。 */
    private String transferEndpoint;
    /** 当前代收订单查询 HTTPS 地址；未配置时为 {@code null}。 */
    private String collectionOrderQueryEndpoint;
    /** 当前代付订单查询 HTTPS 地址；未配置时为 {@code null}。 */
    private String transferOrderQueryEndpoint;
    /** 当前商户余额查询 HTTPS 地址；未配置时为 {@code null}。 */
    private String mchBalanceQueryEndpoint;
    /** 当前选项优先级，非负整数且数值越大越靠前；相同值按通道 ID 升序。 */
    private Integer priority;
    /** 当前是否允许选择该通道发起新交易；禁用不改变已有交易快照。 */
    private Boolean enabled;
    /** 最近一次成功商户余额查询返回的可用金额，单位 NGN，非负且最多六位有效小数；不是客户余额。尚未成功查询时为 {@code null}。 */
    @FormatBigDecimal
    private BigDecimal availableBalance;
}
