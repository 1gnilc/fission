package com.gnilc.fission.withdrawal.service;

import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 在所属提现工作流事务中返还申请全额，不独立拥有状态转换或幂等判断。 */
@Service
public class WithdrawalReleaseService {
    private final CustomerBalanceMovementService balanceMovements;

    public WithdrawalReleaseService(CustomerBalanceMovementService balanceMovements) {
        this.balanceMovements = balanceMovements;
    }

    /**
     * 返还提现占用的申请全额，并以提现 ID 留存余额流水。
     * <p>调用方必须已锁定提现并确认本次释放尚未应用；本方法不按引用去重，资金与终态更新共同提交。</p>
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void release(WithdrawalBo withdrawal) {
        balanceMovements.apply(
                withdrawal.getCustomerId(),
                LedgerType.WITHDRAWAL_RELEASE,
                withdrawal.getAmount(),
                withdrawal.getId().toString());
    }
}
