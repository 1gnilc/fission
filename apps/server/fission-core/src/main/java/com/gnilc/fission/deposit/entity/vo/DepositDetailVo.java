package com.gnilc.fission.deposit.entity.vo;

import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** Deposit 付款详情，不含渠道凭据或回调日志。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DepositDetailVo extends DepositVo {
    private Long paymentTransactionId;
    private PaymentTransactionStatus transactionStatus;
    private String providerTransactionNo;
    private String checkoutUrl;
    private String collectionRedirectUrl;
    private String callbackUrl;
    private String completionReason;
}
