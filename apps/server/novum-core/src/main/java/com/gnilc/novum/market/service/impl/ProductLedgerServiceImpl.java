package com.gnilc.novum.market.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.novum.market.dao.ProductLedgerDao;
import com.gnilc.novum.market.entity.bo.ProductLedgerBo;
import com.gnilc.novum.market.service.ProductLedgerService;
import org.springframework.stereotype.Service;

@Service
public class ProductLedgerServiceImpl extends ServiceImpl<ProductLedgerDao, ProductLedgerBo>
        implements ProductLedgerService {
}
