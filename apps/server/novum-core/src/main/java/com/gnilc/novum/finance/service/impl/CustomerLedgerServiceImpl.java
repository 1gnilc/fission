package com.gnilc.novum.finance.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.novum.finance.dao.CustomerLedgerDao;
import com.gnilc.novum.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.novum.finance.service.CustomerLedgerService;
import org.springframework.stereotype.Service;

/** Customer Ledger 持久化服务实现。 */
@Service
public class CustomerLedgerServiceImpl extends ServiceImpl<CustomerLedgerDao, CustomerLedgerBo>
        implements CustomerLedgerService {
}
