package com.gnilc.fission.deposit.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.deposit.entity.dto.DepositCompletionDto;
import com.gnilc.fission.deposit.entity.dto.DepositInitiateDto;
import com.gnilc.fission.deposit.entity.dto.DepositQueryDto;
import com.gnilc.fission.deposit.entity.dto.DepositSummaryQueryDto;
import com.gnilc.fission.deposit.entity.vo.DepositCatalogVo;
import com.gnilc.fission.deposit.entity.vo.DepositContinueVo;
import com.gnilc.fission.deposit.entity.vo.DepositDetailVo;
import com.gnilc.fission.deposit.entity.vo.DepositInitiateVo;
import com.gnilc.fission.deposit.entity.vo.DepositSummaryVo;
import com.gnilc.fission.deposit.entity.vo.DepositVo;
import com.gnilc.fission.deposit.service.DepositCatalogService;
import com.gnilc.fission.deposit.service.DepositService;
import com.gnilc.fission.payment.entity.vo.CollectionOrderQueryVo;
import com.gnilc.fission.payment.service.PaymentQueryService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping
public class DepositController {
    private final DepositCatalogService depositCatalogService;
    private final DepositService depositService;
    private final PaymentQueryService paymentQueryService;

    public DepositController(
            DepositCatalogService depositCatalogService,
            DepositService depositService,
            PaymentQueryService paymentQueryService) {
        this.depositCatalogService = depositCatalogService;
        this.depositService = depositService;
        this.paymentQueryService = paymentQueryService;
    }

    @PostMapping("/deposit/catalog")
    public R<DepositCatalogVo> getCatalog() {
        return R.success(depositCatalogService.getCatalog());
    }

    @PostMapping("/deposit/initiate")
    public R<DepositInitiateVo> initiate(@RequestBody DepositInitiateDto dto) {
        return R.success(depositService.initiate(dto));
    }

    @PostMapping("/deposit/page")
    public R<PageResult<DepositSummaryVo>> getSummaryPage(@RequestBody DepositSummaryQueryDto dto) {
        return R.success(depositService.getSummaryPage(dto));
    }

    @PostMapping("/deposit/info/{transactionNo}")
    public R<DepositSummaryVo> getSummary(
            @PathVariable("transactionNo") String transactionNo) {
        return R.success(depositService.getSummary(transactionNo));
    }

    @PostMapping("/deposit/continue/{transactionNo}")
    public R<DepositContinueVo> continuePayment(
            @PathVariable("transactionNo") String transactionNo) {
        return R.success(depositService.continuePayment(transactionNo));
    }

    @PostMapping("/deposit-admin/page")
    public R<PageResult<DepositVo>> getPage(@RequestBody DepositQueryDto dto) {
        return R.success(depositService.getPage(dto));
    }

    @PostMapping("/deposit-admin/info/{transactionNo}")
    public R<DepositDetailVo> getDetail(
            @PathVariable("transactionNo") String transactionNo) {
        return R.success(depositService.getDetail(transactionNo));
    }

    @PostMapping("/deposit-admin/complete/{transactionNo}")
    public R<?> complete(
            @PathVariable("transactionNo") String transactionNo,
            @RequestBody DepositCompletionDto dto) {
        depositService.complete(transactionNo, dto);
        return R.success();
    }

    @PostMapping("/deposit-admin/query-order/{transactionNo}")
    public R<CollectionOrderQueryVo> queryOrder(
            @PathVariable("transactionNo") String transactionNo) {
        return R.success(
                paymentQueryService.queryCollectionOrder(transactionNo));
    }
}
