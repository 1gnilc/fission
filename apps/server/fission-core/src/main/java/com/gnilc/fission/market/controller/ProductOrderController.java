package com.gnilc.fission.market.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.market.entity.dto.ProductCompleteWorkDto;
import com.gnilc.fission.market.entity.dto.ProductOrderPageDto;
import com.gnilc.fission.market.entity.dto.ProductPurchaseDto;
import com.gnilc.fission.market.entity.dto.ProductTransferOutDto;
import com.gnilc.fission.market.entity.vo.ProductCustomerSummaryVo;
import com.gnilc.fission.market.entity.vo.ProductOrderVo;
import com.gnilc.fission.market.entity.vo.ProductPurchaseVo;
import com.gnilc.fission.market.entity.vo.ProductWorkResultVo;
import com.gnilc.fission.market.entity.vo.WorkConfigVo;
import com.gnilc.fission.market.service.ProductOrderService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/market")
public class ProductOrderController {
    private final ProductOrderService productOrderService;

    public ProductOrderController(ProductOrderService productOrderService) {
        this.productOrderService = productOrderService;
    }

    @PostMapping("/product/summary")
    public R<List<ProductCustomerSummaryVo>> getProductSummaries() {
        return R.success(productOrderService.getProductSummaries());
    }

    /** 查询允许工作的星期和后端当前判断结果。 */
    @PostMapping("/work/config")
    public R<WorkConfigVo> getWorkConfig() {
        return R.success(productOrderService.getWorkConfig());
    }

    @PostMapping("/order/purchase")
    public R<ProductPurchaseVo> purchase(@RequestBody ProductPurchaseDto dto) {
        return R.success(productOrderService.purchase(dto));
    }

    @PostMapping("/product/complete-work")
    public R<ProductWorkResultVo> completeWork(@RequestBody ProductCompleteWorkDto dto) {
        return R.success(productOrderService.completeWork(dto));
    }

    @PostMapping("/order/transfer-out")
    public R<?> transferOut(@RequestBody ProductTransferOutDto dto) {
        productOrderService.transferOut(dto);
        return R.success();
    }

    @PostMapping("/order/page")
    public R<PageResult<ProductOrderVo>> page(@RequestBody ProductOrderPageDto dto) {
        return R.success(productOrderService.pageOrders(dto));
    }
}
