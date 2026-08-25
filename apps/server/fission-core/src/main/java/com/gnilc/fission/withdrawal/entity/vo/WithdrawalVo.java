package com.gnilc.fission.withdrawal.entity.vo;

import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import lombok.Data;

import java.time.Instant;

/** Customer 可见 Withdrawal snapshot。 */
@Data
public class WithdrawalVo {
    private Long id;
    private Long paymentBankId;
    private String accountHolder;
    private String accountNumber;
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
