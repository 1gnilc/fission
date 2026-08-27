package com.gnilc.fission.finance.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** Admin 完整只读 Customer Balance Ledger 行。 */
@Data
public class AdminLedgerVo {
    private Long id;
    private Long customerId;
    private String dialCode;
    private String phone;
    private String nickname;
    private LedgerType type;
    private LedgerDirection direction;
    @FormatBigDecimal
    private BigDecimal amount;
    private String ref;
    @FormatBigDecimal
    private BigDecimal balanceBefore;
    @FormatBigDecimal
    private BigDecimal balanceAfter;
    private String remark;
    private Instant createTime;
}
