package com.gnilc.fission.market.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.fission.market.dao.ProductLedgerDao;
import com.gnilc.fission.market.entity.bo.ProductLedgerBo;
import com.gnilc.fission.market.service.ProductLedgerService;
import org.springframework.stereotype.Service;

@Service
public class ProductLedgerServiceImpl extends ServiceImpl<ProductLedgerDao, ProductLedgerBo>
        implements ProductLedgerService {
}
