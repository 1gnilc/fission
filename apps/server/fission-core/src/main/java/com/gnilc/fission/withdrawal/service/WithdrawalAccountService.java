package com.gnilc.fission.withdrawal.service;

import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAccountBo;
import com.gnilc.fission.withdrawal.entity.dto.CustomerWithdrawalAccountDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalAccountDto;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalAccountVo;

/** Customer Withdrawal Account 管理。 */
public interface WithdrawalAccountService {
    /** 查询当前 Customer 唯一的 Withdrawal Account；未绑定时返回 {@code null}。 */
    WithdrawalAccountVo getCurrent();

    /** Customer 首次绑定自己的唯一 Withdrawal Account。 */
    void bindCurrent(WithdrawalAccountDto dto);

    /** 查询指定 Customer 唯一的 Withdrawal Account；未绑定时返回 {@code null}。 */
    WithdrawalAccountVo getForCustomer(Long customerId);

    /** Admin 创建或原地更新指定 Customer 的唯一 Withdrawal Account。 */
    WithdrawalAccountVo saveForCustomer(CustomerWithdrawalAccountDto dto);

    /** 按 Customer ID 读取权威 Withdrawal Account 持久化对象。 */
    WithdrawalAccountBo getByCustomerId(Long customerId);
}
