package com.gnilc.fission.customer.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.customer.entity.dto.CustomerTeamPageDto;
import com.gnilc.fission.customer.entity.dto.TeamCustomerPageDto;
import com.gnilc.fission.customer.entity.dto.TeamOverviewQueryDto;
import com.gnilc.fission.customer.entity.vo.CustomerTeamInfoVo;
import com.gnilc.fission.customer.entity.vo.CustomerTeamVo;
import com.gnilc.fission.customer.entity.vo.TeamCustomerVo;
import com.gnilc.fission.customer.entity.vo.TeamOverviewVo;
import com.gnilc.fission.customer.service.TeamCustomerService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping
public class CustomerTeamController {
    private final TeamCustomerService teamCustomerService;

    public CustomerTeamController(
            TeamCustomerService teamCustomerService) {
        this.teamCustomerService = teamCustomerService;
    }

    /** 查询当前 Customer 的 Team Overview。 */
    @PostMapping("/team-customer/overview")
    public R<TeamOverviewVo> getTeamOverview(@RequestBody TeamOverviewQueryDto dto) {
        return R.success(teamCustomerService.getTeamOverview(dto));
    }

    /** 分页查询当前 Customer 指定层级的 Team Customers。 */
    @PostMapping("/team-customer/page")
    public R<PageResult<TeamCustomerVo>> getTeamCustomerPage(
            @RequestBody TeamCustomerPageDto dto) {
        return R.success(teamCustomerService.getTeamCustomerPage(dto));
    }

    /** 分页查询指定 Customer 某一层级的 Team Customers。 */
    @PostMapping("/customer/team/page")
    public R<PageResult<CustomerTeamVo>> getCustomerTeamPage(
            @RequestBody CustomerTeamPageDto dto) {
        return R.success(teamCustomerService.getCustomerTeamPage(dto));
    }

    /** 查询指定 Customer 的 Team Info。 */
    @GetMapping("/customer/team-info/{id}")
    public R<CustomerTeamInfoVo> getCustomerTeamInfo(@PathVariable("id") Long id) {
        return R.success(teamCustomerService.getCustomerTeamInfo(id));
    }
}
