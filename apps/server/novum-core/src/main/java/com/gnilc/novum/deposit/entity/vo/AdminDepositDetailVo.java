package com.gnilc.novum.deposit.entity.vo;

import com.gnilc.novum.payment.entity.enums.PaymentProvider;
import com.gnilc.novum.payment.entity.enums.PaymentTransactionStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** Admin Deposit 只读详情，不含 Channel secret 或 Callback Logs。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminDepositDetailVo extends AdminDepositVo {
    private PaymentTransactionStatus transactionStatus;
    private PaymentProvider provider;
    private String providerChannelCode;
    private String mchId;
    private String endpoint;
    private String providerTransactionNo;
    private String checkoutUrl;
    private String collectionRedirectUrl;
    private String callbackUrl;
    private String completionReason;
}
