package com.gnilc.fission.deposit.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.deposit.entity.dto.AdminDepositPageDto;
import com.gnilc.fission.deposit.entity.dto.DepositCompletionDto;
import com.gnilc.fission.deposit.entity.vo.AdminDepositDetailVo;
import com.gnilc.fission.deposit.entity.vo.AdminDepositVo;
import com.gnilc.fission.deposit.service.DepositAdministrationService;
import com.gnilc.fission.payment.entity.vo.CollectionOrderQueryVo;
import com.gnilc.fission.payment.service.PaymentQueryService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin Deposit 只读查询与手工完成 API。 */
@RestController
@RequestMapping("/deposit-admin")
public class DepositOperationController {
    private final DepositAdministrationService depositAdministrationService;
    private final PaymentQueryService paymentQueryService;

    public DepositOperationController(
            DepositAdministrationService depositAdministrationService,
            PaymentQueryService paymentQueryService) {
        this.depositAdministrationService = depositAdministrationService;
        this.paymentQueryService = paymentQueryService;
    }

    @PostMapping("/page")
    public R<PageResult<AdminDepositVo>> getPage(@RequestBody AdminDepositPageDto dto) {
        return R.success(depositAdministrationService.getPage(dto));
    }

    @PostMapping("/info/{transactionNo}")
    public R<AdminDepositDetailVo> getDetail(
            @PathVariable("transactionNo") String transactionNo) {
        return R.success(depositAdministrationService.getDetail(transactionNo));
    }

    @PostMapping("/complete/{transactionNo}")
    public R<?> complete(
            @PathVariable("transactionNo") String transactionNo,
            @RequestBody DepositCompletionDto dto) {
        depositAdministrationService.complete(transactionNo, dto);
        return R.success();
    }

    @PostMapping("/query-order/{transactionNo}")
    public R<CollectionOrderQueryVo> queryOrder(
            @PathVariable("transactionNo") String transactionNo) {
        return R.success(
                paymentQueryService.queryCollectionOrder(transactionNo));
    }
}
