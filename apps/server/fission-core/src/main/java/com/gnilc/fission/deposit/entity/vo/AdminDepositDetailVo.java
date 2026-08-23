package com.gnilc.fission.deposit.entity.vo;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** Admin Deposit 只读详情，不含 Channel secret 或 Callback Logs。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminDepositDetailVo extends AdminDepositVo {
    private Long paymentTransactionId;
    private PaymentTransactionStatus transactionStatus;
    private PaymentProvider provider;
    private String providerChannelCode;
    private String providerTransactionNo;
    private String checkoutUrl;
    private String collectionRedirectUrl;
    private String callbackUrl;
    private String completionReason;
}
