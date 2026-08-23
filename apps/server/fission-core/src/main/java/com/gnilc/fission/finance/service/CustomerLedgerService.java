package com.gnilc.fission.finance.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.fission.finance.entity.bo.CustomerLedgerBo;

/** Customer Balance Ledger 持久化服务。 */
public interface CustomerLedgerService extends IService<CustomerLedgerBo> {
    /** 在调用方事务中追加一条规范 Customer Balance Ledger Entry。 */
    boolean append(CustomerLedgerBo entry);
}
