package com.gnilc.fission.withdrawal.entity.vo;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;

/** 可用于当前提现收款银行的已启用代付通道选项。 */
@Data
public class TransferChannelOptionVo {
    /** 支付通道 ID。 */
    private Long id;
    /** 当前支付通道标题。 */
    private String title;
    /** 通道所属 Provider，已确认支持收款银行路由。 */
    private PaymentProvider provider;
    /** 当前 Provider 通道代码；SHPay 使用应用 ID 时可为 {@code null}。 */
    private String providerChannelCode;
}
