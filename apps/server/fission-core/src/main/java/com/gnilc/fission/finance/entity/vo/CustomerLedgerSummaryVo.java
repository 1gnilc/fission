package com.gnilc.fission.finance.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** Customer 隐私最小化 Customer Balance Ledger 行。 */
@Data
public class CustomerLedgerSummaryVo {
    private LedgerType type;
    private LedgerDirection direction;
    @FormatBigDecimal
    private BigDecimal amount;
    @FormatBigDecimal
    private BigDecimal balanceBefore;
    @FormatBigDecimal
    private BigDecimal balanceAfter;
    private Instant createTime;
}
