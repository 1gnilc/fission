package com.gnilc.fission.market.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.fission.market.entity.bo.ProductLedgerBo;

/** 产品流水持久化协作；业务在订单事务内追加记录，通用 ORM 能力不代表业务允许修改历史流水。 */
public interface ProductLedgerService extends IService<ProductLedgerBo> {
}
