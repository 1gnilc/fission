package com.gnilc.fission.customer.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.customer.entity.dto.CustomerDescendantPageDto;
import com.gnilc.fission.customer.entity.vo.CustomerDescendantVo;
import com.gnilc.fission.customer.service.CustomerDescendantService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Customer Team Administration API。 */
@RestController
@RequestMapping("/customer")
public class CustomerTeamAdministrationController {
    private final CustomerDescendantService customerDescendantService;

    /** 创建 Customer Team Administration Controller。 */
    public CustomerTeamAdministrationController(
            CustomerDescendantService customerDescendantService) {
        this.customerDescendantService = customerDescendantService;
    }

    /** 分页查询指定 Customer 的所有 Customer Descendants。 */
    @PostMapping("/team/page")
    public R<PageResult<CustomerDescendantVo>> getCustomerDescendantPage(
            @RequestBody CustomerDescendantPageDto dto) {
        return R.success(customerDescendantService.getPage(dto));
    }
}
