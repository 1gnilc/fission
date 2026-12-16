package com.gnilc.fission.market.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.market.entity.bo.ProductOrderBo;
import com.gnilc.fission.market.entity.dto.ProductCompleteWorkDto;
import com.gnilc.fission.market.entity.dto.ProductLedgerPageDto;
import com.gnilc.fission.market.entity.dto.ProductOrderPageDto;
import com.gnilc.fission.market.entity.dto.ProductPurchaseDto;
import com.gnilc.fission.market.entity.dto.ProductTransferOutDto;
import com.gnilc.fission.market.entity.vo.ProductCustomerSummaryVo;
import com.gnilc.fission.market.entity.vo.ProductLedgerVo;
import com.gnilc.fission.market.entity.vo.ProductOrderVo;
import com.gnilc.fission.market.entity.vo.ProductPurchaseVo;
import com.gnilc.fission.market.entity.vo.ProductWorkResultVo;
import com.gnilc.fission.market.entity.vo.WorkConfigVo;

import java.util.List;

public interface ProductOrderService extends IService<ProductOrderBo> {
    ProductPurchaseVo purchase(ProductPurchaseDto dto);
    ProductWorkResultVo completeWork(ProductCompleteWorkDto dto);
    void transferOut(ProductTransferOutDto dto);
    PageResult<ProductOrderVo> pageOrders(ProductOrderPageDto dto);
    PageResult<ProductLedgerVo> pageLedgers(ProductLedgerPageDto dto);
    List<ProductCustomerSummaryVo> getProductSummaries();
    WorkConfigVo getWorkConfig();
}
