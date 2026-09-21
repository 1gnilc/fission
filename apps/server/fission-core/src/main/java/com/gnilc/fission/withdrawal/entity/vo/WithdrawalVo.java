package com.gnilc.fission.withdrawal.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** Customer 可见 Withdrawal snapshot。 */
@Data
public class WithdrawalVo {
    private Long id;
    private Long paymentBankId;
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
}
