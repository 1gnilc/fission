package com.gnilc.fission.payment.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/** 某个 Provider 下的商户支付通道配置；新交易复制执行快照，辅助查询读取当前查询配置。 */
@Data
@TableName("nv_payment_channel")
public class PaymentChannelBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 支付通道 ID。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 逻辑删除标记，零表示有效记录。 */
    private Integer del;

    /** 记录创建的 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** 记录最近更新的 UTC 时间点；尚未更新时可为 {@code null}。 */
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;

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

    /** 当前代收签名和验签密钥；不写入对象字符串或普通日志。 */
    @ToString.Exclude
    private String collectionSecret;

    /** 当前代付发起 HTTPS 地址。 */
    private String transferEndpoint;

    /** 当前代付签名和回调验签密钥；不写入对象字符串或普通日志。 */
    @ToString.Exclude
    private String transferSecret;

    /** 当前代收订单查询 HTTPS 地址；未配置时为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String collectionOrderQueryEndpoint;

    /** 代收订单查询独立密钥；对应查询未配置时为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @ToString.Exclude
    private String collectionOrderQuerySecret;

    /** 当前代付订单查询 HTTPS 地址；未配置时为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String transferOrderQueryEndpoint;

    /** 代付订单查询独立密钥；对应查询未配置时为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @ToString.Exclude
    private String transferOrderQuerySecret;

    /** 当前商户余额查询 HTTPS 地址；未配置时为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String mchBalanceQueryEndpoint;

    /** 商户余额查询独立密钥；对应查询未配置时为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @ToString.Exclude
    private String mchBalanceQuerySecret;

    /** 当前选项优先级，非负整数且数值越大越靠前；相同值按通道 ID 升序。 */
    private Integer priority;
    /** 当前是否允许选择该通道发起新交易；禁用不改变已有交易快照。 */
    private Boolean enabled;
    /** 最近一次成功商户余额查询返回的可用金额，单位 NGN，非负且最多六位有效小数；不是客户余额。尚未成功查询时为 {@code null}。 */
    private BigDecimal availableBalance;
}
