package com.gnilc.fission.payment.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.dto.PaymentChannelDto;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.vo.PaymentChannelVo;

import java.math.BigDecimal;
import java.util.List;

public interface PaymentChannelService extends IService<PaymentChannelBo> {
    Long create(PaymentChannelDto dto);

    void update(Long id, PaymentChannelDto dto);

    List<PaymentChannelVo> getList();

    PaymentChannelVo getDetail(Long id);

    List<PaymentChannelBo> listEnabled();

    PaymentChannelBo getEnabled(Long id);

    PaymentChannelBo getEnabled(PaymentProvider provider, String providerChannelCode);

    PaymentChannelBo getForMchBalanceQuery(Long id);

    void updateAvailableBalance(Long id, BigDecimal availableBalance);
}
