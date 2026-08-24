package com.gnilc.fission.deposit.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.fission.deposit.entity.bo.DepositAmountOptionBo;
import com.gnilc.fission.deposit.entity.dto.DepositAmountOptionDto;
import com.gnilc.fission.deposit.entity.vo.DepositAmountOptionVo;

import java.util.List;
import java.math.BigDecimal;

/** Deposit Amount Option 管理服务。 */
public interface DepositAmountOptionService extends IService<DepositAmountOptionBo> {
    Long create(DepositAmountOptionDto dto);

    void update(Long optionId, DepositAmountOptionDto dto);

    void remove(Long optionId);

    List<DepositAmountOptionBo> listAscending();

    List<DepositAmountOptionVo> getList();

    DepositAmountOptionBo getByAmount(BigDecimal amount);
}
