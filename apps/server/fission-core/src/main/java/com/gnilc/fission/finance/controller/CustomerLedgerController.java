package com.gnilc.fission.finance.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.finance.entity.dto.CustomerLedgerQueryDto;
import com.gnilc.fission.finance.entity.dto.CustomerLedgerSummaryQueryDto;
import com.gnilc.fission.finance.entity.vo.CustomerLedgerSummaryVo;
import com.gnilc.fission.finance.entity.vo.CustomerLedgerVo;
import com.gnilc.fission.finance.service.CustomerLedgerQueryService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping
public class CustomerLedgerController {
    private final CustomerLedgerQueryService customerLedgerQueryService;

    public CustomerLedgerController(
            CustomerLedgerQueryService customerLedgerQueryService) {
        this.customerLedgerQueryService = customerLedgerQueryService;
    }

    @PostMapping("/customer-ledger/page")
    public R<PageResult<CustomerLedgerSummaryVo>> getSummaryPage(
            @RequestBody CustomerLedgerSummaryQueryDto dto) {
        return R.success(customerLedgerQueryService.getSummaryPage(dto));
    }

    @PostMapping("/customer-ledger-admin/page")
    public R<PageResult<CustomerLedgerVo>> getPage(@RequestBody CustomerLedgerQueryDto dto) {
        return R.success(customerLedgerQueryService.getPage(dto));
    }
}
