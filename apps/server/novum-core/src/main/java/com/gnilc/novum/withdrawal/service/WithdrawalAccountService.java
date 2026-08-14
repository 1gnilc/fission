package com.gnilc.novum.withdrawal.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalAccountBo;
import com.gnilc.novum.withdrawal.entity.dto.PaymentPasswordDto;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalAccountDto;
import com.gnilc.novum.withdrawal.entity.vo.WithdrawalAccountVo;

import java.util.List;

/** Customer Withdrawal Account 管理。 */
public interface WithdrawalAccountService extends IService<WithdrawalAccountBo> {
    Long create(WithdrawalAccountDto dto);

    void update(Long accountId, WithdrawalAccountDto dto);

    void remove(Long accountId, PaymentPasswordDto dto);

    List<WithdrawalAccountVo> getList();

    WithdrawalAccountBo getOwned(Long accountId, Long customerId);
}
