package com.gnilc.novum.finance.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.novum.finance.entity.enums.LedgerDirection;
import com.gnilc.novum.finance.entity.enums.LedgerType;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** Customer Balance Ledger 分页筛选。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CustomerLedgerPageDto extends PageParams {
    private LedgerDirection direction;
    private LedgerType type;
}
