package com.gnilc.fission.payment.entity.dto;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;
import lombok.ToString;

/** 创建或更新支付通道的配置输入，执行密钥与查询密钥具有不同的保留和清除规则。 */
@Data
public class PaymentChannelDto {
    /** 必填通道标题，最多一百个 Unicode 码点，使用单个 ASCII 空格分隔且无首尾空白。 */
    private String title;
    /** 必填且已注册协议实现的 Provider。创建后此通道身份不得修改。 */
    private PaymentProvider provider;
    /** Provider 通道代码；SHPay 必须为空，其他 Provider 必填，且在该 Provider 下唯一。创建后此通道身份不得修改。 */
    private String providerChannelCode;
    /** Provider 分配的商户 ID；SHPay 使用规范正整数文本。 */
    private String mchId;
    /** SHPay 的规范正整数应用 ID，在该 Provider 下唯一；其他 Provider 必须为空。创建后此通道身份不得修改。 */
    private String appId;
    /** 当前代收发起 HTTPS 地址。 */
    private String collectionEndpoint;

    /** 创建时必填的代收密钥；更新时未提供或空白保留已有值，不返回给客户端。 */
    @ToString.Exclude
    private String collectionSecret;

    /** 当前代付发起 HTTPS 地址。 */
    private String transferEndpoint;

    /** 创建时必填的代付密钥；更新时未提供或空白保留已有值，不返回给客户端。 */
    @ToString.Exclude
    private String transferSecret;

    /** 代收订单查询 HTTPS 地址；{@code null} 清除该查询能力和对应密钥，空字符串不是清除值。 */
    private String collectionOrderQueryEndpoint;

    /** 代收订单查询独立密钥；已有能力更新时省略或空白保留原密钥，首次启用必须提供；清除地址时必须省略或空白。 */
    @ToString.Exclude
    private String collectionOrderQuerySecret;

    /** 代付订单查询 HTTPS 地址；{@code null} 清除该查询能力和对应密钥，空字符串不是清除值。 */
    private String transferOrderQueryEndpoint;

    /** 代付订单查询独立密钥；已有能力更新时省略或空白保留原密钥，首次启用必须提供；清除地址时必须省略或空白。 */
    @ToString.Exclude
    private String transferOrderQuerySecret;

    /** 商户余额查询 HTTPS 地址；{@code null} 清除该查询能力和对应密钥，空字符串不是清除值。 */
    private String mchBalanceQueryEndpoint;

    /** 商户余额查询独立密钥；已有能力更新时省略或空白保留原密钥，首次启用必须提供；清除地址时必须省略或空白。 */
    @ToString.Exclude
    private String mchBalanceQuerySecret;

    /** 可选的非负优先级；省略时使用零，较大值优先。 */
    private Integer priority;
    /** 必填的通道启用状态。 */
    private Boolean enabled;
}
