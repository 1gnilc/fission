package com.gnilc.fission.deposit.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 当前客户充值摘要的分页输入；继承通用分页参数。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DepositSummaryQueryDto extends PageParams {
    /** 可选的充值业务状态筛选；为 {@code null} 时不限制。 */
    private DepositStatus status;
}
