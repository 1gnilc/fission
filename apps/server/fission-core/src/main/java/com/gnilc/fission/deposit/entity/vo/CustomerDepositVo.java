package com.gnilc.fission.deposit.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** Customer 可见的 Deposit 快照。 */
@Data
public class CustomerDepositVo {
    private String transactionNo;
    private String channelTitle;
    @FormatBigDecimal
    private BigDecimal principal;
    @FormatBigDecimal
    private BigDecimal gift;
    @FormatBigDecimal
    private BigDecimal paidAmount;
    @FormatBigDecimal
    private BigDecimal credit;
    private DepositStatus status;
    private Instant createTime;
    private Instant paidTime;
    private Boolean canContinue;
}
