package com.gnilc.novum.deposit.entity.vo;

import com.gnilc.novum.deposit.entity.enums.PaymentTransactionStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** Admin Deposit 只读详情，不含 Channel secret 或 Callback Logs。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminDepositDetailVo extends AdminDepositVo {
    private PaymentTransactionStatus transactionStatus;
    private String gateway;
    private String code;
    private String payUrl;
    private String redirectUrl;
    private String callbackUrl;
    private String adminReason;
}
