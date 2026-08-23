package com.gnilc.fission.payment.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.entity.dto.PaymentBankDto;
import com.gnilc.fission.payment.entity.dto.PaymentBankImportDto;
import com.gnilc.fission.payment.entity.vo.PaymentBankImportVo;
import com.gnilc.fission.payment.entity.vo.PaymentBankVo;

import java.util.List;

public interface PaymentBankService extends IService<PaymentBankBo> {
    Long create(PaymentBankDto dto);

    void update(Long id, PaymentBankDto dto);

    PaymentBankImportVo importBanks(PaymentBankImportDto dto);

    List<PaymentBankVo> getList(boolean enabledOnly);

    PaymentBankBo getEnabled(Long id);

    PaymentBankBo getByBankCode(String bankCode);
}
