package com.gnilc.fission.finance.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** Customer Balance Ledger 分页筛选。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CustomerLedgerSummaryQueryDto extends PageParams {
    private LedgerDirection direction;
    private LedgerType type;
}
