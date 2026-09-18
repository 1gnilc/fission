package com.gnilc.fission.withdrawal.entity.vo;

import lombok.Data;

/** 仍需运营处理的提现数量。 */
@Data
public class WithdrawalPendingCountVo {
    /** 处于待审核、已通过、发起中、转账中或等待重试状态的提现总数。 */
    private Long count;
}
