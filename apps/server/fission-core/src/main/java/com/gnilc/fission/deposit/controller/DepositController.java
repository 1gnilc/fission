package com.gnilc.fission.deposit.controller;

import com.gnilc.common.utils.R;
import com.gnilc.fission.deposit.entity.vo.DepositCatalogVo;
import com.gnilc.fission.deposit.entity.dto.DepositInitiateDto;
import com.gnilc.fission.deposit.entity.dto.DepositPageDto;
import com.gnilc.fission.deposit.entity.vo.DepositInitiateVo;
import com.gnilc.fission.deposit.entity.vo.CustomerDepositVo;
import com.gnilc.fission.deposit.entity.vo.DepositContinueVo;
import com.gnilc.fission.deposit.service.DepositCatalogService;
import com.gnilc.fission.deposit.service.DepositService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import com.gnilc.common.utils.PageResult;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Customer Deposit API。 */
@RestController
@RequestMapping("/deposit")
public class DepositController {
    private final DepositCatalogService depositCatalogService;
    private final DepositService depositService;

    public DepositController(
            DepositCatalogService depositCatalogService,
            DepositService depositService) {
        this.depositCatalogService = depositCatalogService;
        this.depositService = depositService;
    }

    @PostMapping("/catalog")
    public R<DepositCatalogVo> getCatalog() {
        return R.success(depositCatalogService.getCatalog());
    }

    @PostMapping("/initiate")
    public R<DepositInitiateVo> initiate(@RequestBody DepositInitiateDto dto) {
        return R.success(depositService.initiate(dto));
    }

    @PostMapping("/page")
    public R<PageResult<CustomerDepositVo>> getPage(@RequestBody DepositPageDto dto) {
        return R.success(depositService.getPage(dto));
    }

    @PostMapping("/info/{transactionNo}")
    public R<CustomerDepositVo> getDetail(
            @PathVariable("transactionNo") String transactionNo) {
        return R.success(depositService.getDetail(transactionNo));
    }

    @PostMapping("/continue/{transactionNo}")
    public R<DepositContinueVo> continuePayment(
            @PathVariable("transactionNo") String transactionNo) {
        return R.success(depositService.continuePayment(transactionNo));
    }
}
