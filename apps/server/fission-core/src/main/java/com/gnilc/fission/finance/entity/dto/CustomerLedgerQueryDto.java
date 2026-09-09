package com.gnilc.fission.finance.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.Instant;

/** Customer Balance Ledger 完整记录的分页筛选。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CustomerLedgerQueryDto extends PageParams {
    private String dialCode;
    private String phone;
    private LedgerDirection direction;
    private LedgerType type;
    private String ref;
    private BigDecimal amountMin;
    private BigDecimal amountMax;
    private Instant createdFrom;
    private Instant createdTo;
}
