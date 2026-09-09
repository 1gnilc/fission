package com.gnilc.fission.customer.service;

import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.entity.dto.CustomerTeamPageDto;
import com.gnilc.fission.customer.entity.dto.TeamCustomerPageDto;
import com.gnilc.fission.customer.entity.dto.TeamOverviewQueryDto;
import com.gnilc.fission.customer.entity.vo.CustomerTeamVo;
import com.gnilc.fission.customer.entity.vo.CustomerTeamInfoVo;
import com.gnilc.fission.customer.entity.vo.TeamCustomerVo;
import com.gnilc.fission.customer.entity.vo.TeamOverviewVo;

import java.util.List;
import java.util.Map;

/** 管理 Team Customer 关系及当前 Customer 的团队查询。 */
public interface TeamCustomerService {
    /** 将有序祖先持久化为指定 Customer 的 L1-L3 Referral Relationships。 */
    void createRelationships(List<Long> ancestorCustomerIds, Long referredCustomerId);

    /** 查询当前 Customer 的 Team Overview。 */
    TeamOverviewVo getTeamOverview(TeamOverviewQueryDto dto);

    /** 分页查询当前 Customer 指定层级的 Team Customers。 */
    PageResult<TeamCustomerVo> getTeamCustomerPage(TeamCustomerPageDto dto);

    /** 分页查询 Customer Administration 使用的指定层级 Team Customers。 */
    PageResult<CustomerTeamVo> getCustomerTeamPage(CustomerTeamPageDto dto);

    /** 查询 Customer Administration 使用的 Team Info。 */
    CustomerTeamInfoVo getCustomerTeamInfo(Long customerId);

    /** 查询指定 Customer 某一层级的 Team Customer 数量。 */
    long getTeamCustomerCount(Long customerId, Integer level);

    /** 批量查询指定 Customers 的 L1 直接注册人数。 */
    Map<Long, Long> getDirectRegistrationCounts(List<Long> customerIds);

    boolean qualifyDirect(Long customerId, Long teamCustomerId);
}
