package com.gnilc.novum.deposit.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.novum.deposit.entity.bo.PaymentCallbackLogBo;

/** Payment Callback Log 追加与查询服务。 */
public interface PaymentCallbackLogService extends IService<PaymentCallbackLogBo> {
    boolean append(PaymentCallbackLogBo log);

    boolean appendIndependent(PaymentCallbackLogBo log);
}
