package com.gnilc.novum.market.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.novum.market.entity.dto.ProductCompleteWorkDto;
import com.gnilc.novum.market.entity.dto.ProductOrderPageDto;
import com.gnilc.novum.market.entity.dto.ProductPurchaseDto;
import com.gnilc.novum.market.entity.dto.ProductTransferOutDto;
import com.gnilc.novum.market.entity.vo.ProductCustomerSummaryVo;
import com.gnilc.novum.market.entity.vo.ProductOrderVo;
import com.gnilc.novum.market.service.ProductOrderService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/market")
public class ProductOrderController {
    private final ProductOrderService orderService;

    public ProductOrderController(ProductOrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/product/summary")
    public R<List<ProductCustomerSummaryVo>> getProductSummaries() {
        return R.success(orderService.getProductSummaries());
    }

    @PostMapping("/order/purchase")
    public R<ProductOrderVo> purchase(@RequestBody ProductPurchaseDto dto) {
        return R.success(orderService.purchase(dto));
    }

    @PostMapping("/order/complete-work")
    public R<ProductOrderVo> completeWork(@RequestBody ProductCompleteWorkDto dto) {
        return R.success(orderService.completeWork(dto));
    }

    @PostMapping("/order/transfer-out")
    public R<?> transferOut(@RequestBody ProductTransferOutDto dto) {
        orderService.transferOut(dto);
        return R.success();
    }

    @PostMapping("/order/page")
    public R<PageResult<ProductOrderVo>> page(@RequestBody ProductOrderPageDto dto) {
        return R.success(orderService.pageOrders(dto));
    }
}
