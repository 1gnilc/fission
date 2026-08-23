package com.gnilc.novum.finance.entity.vo;

import com.gnilc.novum.finance.entity.enums.LedgerDirection;
import com.gnilc.novum.finance.entity.enums.LedgerType;
import lombok.Data;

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
    private String amount;
    private String ref;
    private String balanceBefore;
    private String balanceAfter;
    private String remark;
    private Instant createTime;
}
