package com.gnilc.fission.finance.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.finance.entity.dto.AdminLedgerPageDto;
import com.gnilc.fission.finance.entity.vo.AdminLedgerVo;
import com.gnilc.fission.finance.service.CustomerLedgerQueryService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin 完整只读 Customer Balance Ledger API。 */
@RestController
@RequestMapping("/customer-ledger-admin")
public class AdminLedgerController {
    private final CustomerLedgerQueryService customerLedgerQueryService;

    public AdminLedgerController(CustomerLedgerQueryService customerLedgerQueryService) {
        this.customerLedgerQueryService = customerLedgerQueryService;
    }

    @PostMapping("/page")
    public R<PageResult<AdminLedgerVo>> getPage(@RequestBody AdminLedgerPageDto dto) {
        return R.success(customerLedgerQueryService.getAdminPage(dto));
    }
}
