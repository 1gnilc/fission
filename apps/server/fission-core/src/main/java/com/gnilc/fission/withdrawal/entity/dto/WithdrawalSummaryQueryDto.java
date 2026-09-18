package com.gnilc.fission.withdrawal.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Set;

/** 当前客户提现摘要的分页条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class WithdrawalSummaryQueryDto extends PageParams {
    /** 可选的提现业务状态集合；为 {@code null} 或空集合时不限制状态。 */
    private Set<WithdrawalStatus> statuses;
}
