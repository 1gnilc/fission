package com.gnilc.fission.customer.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.customer.entity.dto.CustomerTeamPageDto;
import com.gnilc.fission.customer.entity.vo.CustomerTeamVo;
import com.gnilc.fission.customer.service.TeamCustomerService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Customer Team Administration API。 */
@RestController
@RequestMapping("/customer/team")
public class CustomerTeamAdministrationController {
    private final TeamCustomerService teamCustomerService;

    /** 创建 Customer Team Administration Controller。 */
    public CustomerTeamAdministrationController(TeamCustomerService teamCustomerService) {
        this.teamCustomerService = teamCustomerService;
    }

    /** 分页查询指定 Customer 某一层级的 Team Customers。 */
    @PostMapping("/page")
    public R<PageResult<CustomerTeamVo>> getCustomerTeamPage(
            @RequestBody CustomerTeamPageDto dto) {
        return R.success(teamCustomerService.getCustomerTeamPage(dto));
    }
}
