package com.gnilc.novum.deposit.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.novum.deposit.entity.enums.DepositStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** Customer Deposit 状态分页输入。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DepositPageDto extends PageParams {
    private DepositStatus status;
}
