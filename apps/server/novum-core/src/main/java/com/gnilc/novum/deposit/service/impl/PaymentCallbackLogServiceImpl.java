package com.gnilc.novum.deposit.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.novum.deposit.dao.PaymentCallbackLogDao;
import com.gnilc.novum.deposit.entity.bo.PaymentCallbackLogBo;
import com.gnilc.novum.deposit.service.PaymentCallbackLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Payment Callback Log 只追加持久化实现。 */
@Service
public class PaymentCallbackLogServiceImpl
        extends ServiceImpl<PaymentCallbackLogDao, PaymentCallbackLogBo>
        implements PaymentCallbackLogService {
    @Override
    @Transactional
    public boolean append(PaymentCallbackLogBo log) {
        return save(log);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean appendIndependent(PaymentCallbackLogBo log) {
        return save(log);
    }
}
