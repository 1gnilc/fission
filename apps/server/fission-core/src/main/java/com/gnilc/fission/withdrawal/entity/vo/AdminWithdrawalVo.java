package com.gnilc.fission.withdrawal.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** Admin Withdrawal 聚合行。 */
@Data
public class AdminWithdrawalVo {
    private Long id;
    private Long customerId;
    private String dialCode;
    private String phone;
    private String nickname;
    private Long paymentChannelId;
    private String channelTitle;
    private PaymentProvider provider;
    private String providerChannelCode;
    private String transactionNo;
    private Long paymentBankId;
    private boolean transferChannelAvailable;
    private String accountHolder;
    private String recipientDialCode;
    private String recipientPhone;
    private String accountNumber;
    private String bankName;
    @FormatBigDecimal
    private BigDecimal amount;
    @FormatBigDecimal
    private BigDecimal fee;
    @FormatBigDecimal
    private BigDecimal netAmount;
    private WithdrawalStatus status;
    private Instant createTime;
    private Instant reviewTime;
    private Instant paidTime;
    private String rejectionReason;
    private String remark;
    private String errorMsg;
    private String terminationReason;
}
