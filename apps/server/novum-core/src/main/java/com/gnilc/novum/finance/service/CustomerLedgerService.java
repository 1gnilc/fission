package com.gnilc.novum.finance.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.novum.finance.entity.bo.CustomerLedgerBo;

/** Customer Ledger 持久化服务。 */
public interface CustomerLedgerService extends IService<CustomerLedgerBo> {
    /** 在调用方事务中追加一条规范 Ledger Entry。 */
    boolean append(CustomerLedgerBo entry);
}
