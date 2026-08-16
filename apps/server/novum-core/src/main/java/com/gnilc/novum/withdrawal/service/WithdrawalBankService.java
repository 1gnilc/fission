package com.gnilc.novum.withdrawal.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBankBo;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalBankDto;
import com.gnilc.novum.withdrawal.entity.vo.WithdrawalBankVo;

import java.util.List;

/** Admin Withdrawal Bank 管理与 Customer enabled catalog。 */
public interface WithdrawalBankService extends IService<WithdrawalBankBo> {
    WithdrawalBankBo getEnabledByCode(String code);

    List<WithdrawalBankVo> getList(boolean enabledOnly);

    Long create(WithdrawalBankDto dto);

    void update(Long id, WithdrawalBankDto dto);

    void remove(Long id);
}
