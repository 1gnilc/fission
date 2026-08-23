package com.gnilc.fission.customer.service;

import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.entity.dto.TeamCustomerPageDto;
import com.gnilc.fission.customer.entity.dto.TeamOverviewDto;
import com.gnilc.fission.customer.entity.vo.TeamCustomerVo;
import com.gnilc.fission.customer.entity.vo.TeamOverviewVo;

import java.util.List;

/** 管理 Team Customer 关系及当前 Customer 的团队查询。 */
public interface TeamCustomerService {
    /** 将有序祖先持久化为指定 Customer 的 L1-L3 Referral Relationships。 */
    void createRelationships(List<Long> ancestorCustomerIds, Long referredCustomerId);

    /** 查询当前 Customer 的 Team Overview。 */
    TeamOverviewVo getTeamOverview(TeamOverviewDto dto);

    /** 分页查询当前 Customer 指定层级的 Team Customers。 */
    PageResult<TeamCustomerVo> getTeamCustomerPage(TeamCustomerPageDto dto);

    boolean qualifyDirect(Long customerId, Long teamCustomerId);
}
