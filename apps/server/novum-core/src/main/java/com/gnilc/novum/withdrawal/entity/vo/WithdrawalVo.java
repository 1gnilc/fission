package com.gnilc.novum.withdrawal.entity.vo;

import com.gnilc.novum.payment.entity.enums.PaymentProvider;
import com.gnilc.novum.withdrawal.entity.enums.WithdrawalStatus;
import lombok.Data;

import java.time.Instant;

/** Customer 可见 Withdrawal snapshot。 */
@Data
public class WithdrawalVo {
    private Long id;
    private PaymentProvider provider;
    private String providerChannelCode;
    private String accountHolder;
    private String accountNumber;
    private String bankCode;
    private String bankName;
    private String amount;
    private String fee;
    private String netAmount;
    private WithdrawalStatus status;
    private Instant createTime;
    private Instant reviewTime;
    private Instant paidTime;
    private String rejectionReason;
}
