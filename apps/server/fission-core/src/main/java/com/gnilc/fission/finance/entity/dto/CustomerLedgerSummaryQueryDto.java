package com.gnilc.fission.finance.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 当前客户余额流水摘要的分页条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CustomerLedgerSummaryQueryDto extends PageParams {
    /** 可选的余额变动方向；与业务类型同时提供时必须匹配。 */
    private LedgerDirection direction;
    /** 可选的余额变动业务类型。 */
    private LedgerType type;
}
