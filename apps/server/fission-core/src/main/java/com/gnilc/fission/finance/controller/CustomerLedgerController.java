package com.gnilc.fission.finance.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.finance.entity.dto.CustomerLedgerPageDto;
import com.gnilc.fission.finance.entity.vo.CustomerLedgerVo;
import com.gnilc.fission.finance.service.CustomerLedgerQueryService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Customer Session-scoped Customer Balance Ledger API。 */
@RestController
@RequestMapping("/customer-ledger")
public class CustomerLedgerController {
    private final CustomerLedgerQueryService customerLedgerQueryService;

    public CustomerLedgerController(CustomerLedgerQueryService customerLedgerQueryService) {
        this.customerLedgerQueryService = customerLedgerQueryService;
    }

    @PostMapping("/page")
    public R<PageResult<CustomerLedgerVo>> getPage(
            @RequestBody CustomerLedgerPageDto dto) {
        return R.success(customerLedgerQueryService.getCustomerPage(dto));
    }
}
