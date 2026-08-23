package com.gnilc.fission.finance.entity.vo;

import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import lombok.Data;

import java.time.Instant;

/** Customer 隐私最小化 Customer Balance Ledger 行。 */
@Data
public class CustomerLedgerVo {
    private LedgerType type;
    private LedgerDirection direction;
    private String amount;
    private String balanceBefore;
    private String balanceAfter;
    private Instant createTime;
}
