package com.gnilc.fission.payment.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.entity.dto.PaymentBankDto;
import com.gnilc.fission.payment.entity.dto.PaymentBankImportDto;
import com.gnilc.fission.payment.entity.dto.PaymentBankPageDto;
import com.gnilc.fission.payment.entity.vo.PaymentBankImportVo;
import com.gnilc.fission.payment.entity.vo.PaymentBankSynchronizationVo;
import com.gnilc.fission.payment.entity.vo.PaymentBankOptionVo;
import com.gnilc.fission.payment.entity.vo.PaymentBankVo;

import java.util.List;
import java.util.Set;

public interface PaymentBankService extends IService<PaymentBankBo> {
    Long create(PaymentBankDto dto);

    void update(Long id, PaymentBankDto dto);

    PaymentBankImportVo importBanks(PaymentBankImportDto dto);

    PageResult<PaymentBankVo> getPage(PaymentBankPageDto dto);

    List<PaymentBankVo> getList();

    PageResult<PaymentBankOptionVo> getEnabledOptionsPage(PaymentBankPageDto dto);

    boolean hasProviderBankCodes(Long paymentBankId);

    boolean hasEnabledTransferChannel(Long paymentBankId);

    Set<Long> findBankIdsWithEnabledTransferChannels(Set<Long> paymentBankIds);

    PaymentBankSynchronizationVo synchronizeBanks();

    PaymentBankRouting requireRouting(Long paymentBankId);
}
