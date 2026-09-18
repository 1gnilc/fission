package com.gnilc.fission.deposit.entity.dto;

import lombok.Data;

/** 客户创建充值并发起代收的输入。 */
@Data
public class DepositInitiateDto {
    /** 必填的充值本金十进制字符串，单位 NGN，正数且最多两位有效小数，必须匹配当前金额选项。 */
    private String amount;
    /** 必填的已启用支付通道 ID。 */
    private Long paymentChannelId;
    /** 付款后浏览器返回的 HTTP 或 HTTPS 地址；来源必须位于允许列表，不是 Provider 后端回调地址。 */
    private String redirectUrl;
}
