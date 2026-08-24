package com.gnilc.fission.market.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.market.entity.dto.ProductLedgerPageDto;
import com.gnilc.fission.market.entity.vo.ProductLedgerVo;
import com.gnilc.fission.market.service.ProductOrderService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/market/ledger")
public class ProductLedgerController {
    private final ProductOrderService productOrderService;

    public ProductLedgerController(ProductOrderService productOrderService) {
        this.productOrderService = productOrderService;
    }

    @PostMapping("/page")
    public R<PageResult<ProductLedgerVo>> page(@RequestBody ProductLedgerPageDto dto) {
        return R.success(productOrderService.pageLedgers(dto));
    }
}
