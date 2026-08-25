package com.gnilc.fission.payment.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.fission.payment.dao.PaymentProviderBankCodeDao;
import com.gnilc.fission.payment.entity.bo.PaymentProviderBankCodeBo;
import com.gnilc.fission.payment.service.PaymentProviderBankCodeService;
import org.springframework.stereotype.Service;

@Service
public class PaymentProviderBankCodeServiceImpl
        extends ServiceImpl<PaymentProviderBankCodeDao, PaymentProviderBankCodeBo>
        implements PaymentProviderBankCodeService {
}
