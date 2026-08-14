package com.gnilc.novum.customer.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.novum.customer.entity.dto.TeamCustomerPageDto;
import com.gnilc.novum.customer.entity.vo.TeamCustomerVo;
import com.gnilc.novum.customer.entity.vo.TeamOverviewVo;
import com.gnilc.novum.customer.service.TeamCustomerService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Team Customer 查询 API。 */
@RestController
@RequestMapping("/team-customer")
public class TeamCustomerController {
    private final TeamCustomerService teamCustomerService;

    /** 创建 Team Customer API Controller。 */
    public TeamCustomerController(TeamCustomerService teamCustomerService) {
        this.teamCustomerService = teamCustomerService;
    }

    /** 查询当前 Customer 的 Team Overview。 */
    @GetMapping("/overview")
    public R<TeamOverviewVo> getTeamOverview() {
        return R.success(teamCustomerService.getTeamOverview());
    }

    /** 分页查询当前 Customer 指定层级的 Team Customers。 */
    @PostMapping("/page")
    public R<PageResult<TeamCustomerVo>> getTeamCustomerPage(
            @RequestBody TeamCustomerPageDto dto) {
        return R.success(teamCustomerService.getTeamCustomerPage(dto));
    }
}
