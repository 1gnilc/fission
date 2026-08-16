package com.gnilc.novum.deposit.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.novum.deposit.entity.bo.DepositChannelBo;
import com.gnilc.novum.deposit.entity.dto.DepositChannelDto;
import com.gnilc.novum.deposit.entity.vo.DepositChannelVo;

import java.util.List;
import java.math.BigDecimal;

/** Deposit Channel 管理服务。 */
public interface DepositChannelService extends IService<DepositChannelBo> {
    Long create(DepositChannelDto dto);

    void update(Long channelId, DepositChannelDto dto);

    void remove(Long channelId);

    List<DepositChannelVo> getList();

    DepositChannelVo getDetail(Long channelId);

    List<DepositChannelBo> listEnabled();

    DepositChannelBo getAvailable(Long channelId, BigDecimal amount);
}
