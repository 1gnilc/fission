package com.gnilc.novum.withdrawal.entity.dto;

import lombok.Data;

import java.util.List;

/** Admin 原子 batch paid 输入。 */
@Data
public class WithdrawalBatchPaidDto {
    private List<Long> ids;
}
