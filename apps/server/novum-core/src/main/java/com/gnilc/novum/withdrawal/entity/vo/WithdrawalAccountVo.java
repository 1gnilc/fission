package com.gnilc.novum.withdrawal.entity.vo;

import com.gnilc.novum.payment.entity.enums.PaymentProvider;
import lombok.Data;

/** Customer 可见的 Withdrawal Account。 */
@Data
public class WithdrawalAccountVo {
    private Long id;
    private Long paymentBankId;
    private PaymentProvider provider;
    private String providerChannelCode;
    private String accountHolder;
    private String accountNumber;
    private String bankCode;
    private String bankName;
    private Boolean available;
}
