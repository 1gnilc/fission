package com.gnilc.fission.withdrawal.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.Instant;

/** Withdrawal 完整记录的分页筛选。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class WithdrawalQueryDto extends PageParams {
    private String transactionNo;
    private String dialCode;
    private String phone;
    private WithdrawalStatus status;
    private BigDecimal amountMin;
    private BigDecimal amountMax;
    private Instant appliedFrom;
    private Instant appliedTo;
    private Instant reviewedFrom;
    private Instant reviewedTo;
    private Instant paidFrom;
    private Instant paidTo;
}
