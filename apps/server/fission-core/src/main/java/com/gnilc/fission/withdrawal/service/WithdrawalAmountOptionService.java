package com.gnilc.fission.withdrawal.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAmountOptionBo;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalAmountOptionDto;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalAmountOptionVo;

import java.math.BigDecimal;
import java.util.List;

/** Withdrawal Amount Option 管理服务。 */
public interface WithdrawalAmountOptionService extends IService<WithdrawalAmountOptionBo> {
    Long create(WithdrawalAmountOptionDto dto);

    void update(Long optionId, WithdrawalAmountOptionDto dto);

    void remove(Long optionId);

    List<WithdrawalAmountOptionVo> getList();

    WithdrawalAmountOptionBo getByAmount(BigDecimal amount);
}
