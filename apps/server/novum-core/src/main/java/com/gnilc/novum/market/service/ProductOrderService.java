package com.gnilc.novum.market.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.market.entity.bo.ProductOrderBo;
import com.gnilc.novum.market.entity.dto.ProductCompleteWorkDto;
import com.gnilc.novum.market.entity.dto.ProductLedgerPageDto;
import com.gnilc.novum.market.entity.dto.ProductOrderPageDto;
import com.gnilc.novum.market.entity.dto.ProductPurchaseDto;
import com.gnilc.novum.market.entity.dto.ProductTransferOutDto;
import com.gnilc.novum.market.entity.vo.ProductCustomerSummaryVo;
import com.gnilc.novum.market.entity.vo.ProductLedgerVo;
import com.gnilc.novum.market.entity.vo.ProductOrderVo;
import com.gnilc.novum.market.entity.vo.WorkConfigVo;

import java.util.List;

public interface ProductOrderService extends IService<ProductOrderBo> {
    ProductOrderVo purchase(ProductPurchaseDto dto);
    ProductOrderVo completeWork(ProductCompleteWorkDto dto);
    void transferOut(ProductTransferOutDto dto);
    PageResult<ProductOrderVo> pageOrders(ProductOrderPageDto dto);
    PageResult<ProductLedgerVo> pageLedgers(ProductLedgerPageDto dto);
    List<ProductCustomerSummaryVo> getProductSummaries();
    WorkConfigVo getWorkConfig();
}
