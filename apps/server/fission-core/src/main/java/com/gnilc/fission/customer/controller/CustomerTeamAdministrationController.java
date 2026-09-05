package com.gnilc.fission.customer.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.customer.entity.dto.CustomerTeamPageDto;
import com.gnilc.fission.customer.entity.vo.CustomerTeamVo;
import com.gnilc.fission.customer.entity.vo.CustomerTeamInfoVo;
import com.gnilc.fission.customer.service.TeamCustomerService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Customer Team Administration API。 */
@RestController
@RequestMapping("/customer")
public class CustomerTeamAdministrationController {
    private final TeamCustomerService teamCustomerService;

    /** 创建 Customer Team Administration Controller。 */
    public CustomerTeamAdministrationController(TeamCustomerService teamCustomerService) {
        this.teamCustomerService = teamCustomerService;
    }

    /** 分页查询指定 Customer 某一层级的 Team Customers。 */
    @PostMapping("/team/page")
    public R<PageResult<CustomerTeamVo>> getCustomerTeamPage(
            @RequestBody CustomerTeamPageDto dto) {
        return R.success(teamCustomerService.getCustomerTeamPage(dto));
    }

    /** 查询指定 Customer 的 Team Info。 */
    @GetMapping("/team-info/{id}")
    public R<CustomerTeamInfoVo> getCustomerTeamInfo(@PathVariable("id") Long id) {
        return R.success(teamCustomerService.getCustomerTeamInfo(id));
    }
}
