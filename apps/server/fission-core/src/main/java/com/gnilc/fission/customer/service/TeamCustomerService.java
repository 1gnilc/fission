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
    /** 按从直接推荐人到远端祖先的顺序写入最多三层关系；完整邀请链检查由注册入口负责。 */
    void createRelationships(List<Long> ancestorCustomerIds, Long referredCustomerId);

    /** 按请求的固定 UTC 偏移计算本地今日并查询当前客户的团队概览，不套用运营统计的真实客户筛选。 */
    TeamOverviewVo getTeamOverview(TeamOverviewQueryDto dto);

    /** 查询当前客户的指定层级成员并脱敏联系方式；直接资格仅对第一层有意义。 */
    PageResult<TeamCustomerVo> getTeamCustomerPage(TeamCustomerPageDto dto);

    /** 分页查询指定 Customer 的某层 Team Customers。 */
    PageResult<CustomerTeamVo> getCustomerTeamPage(CustomerTeamPageDto dto);

    /** 查询指定 Customer 的 Team Info。 */
    CustomerTeamInfoVo getCustomerTeamInfo(Long customerId);

    /** 查询指定 Customer 某一层级的 Team Customer 数量。 */
    long getTeamCustomerCount(Long customerId, Integer level);

    /** 批量查询指定 Customers 的 L1 直接注册人数。 */
    Map<Long, Long> getDirectRegistrationCounts(List<Long> customerIds);

    /** 仅将指定第一层关系从未达标改为达标；返回本次是否改变，供调用方一次性推进人数和档位。 */
    boolean qualifyDirect(Long customerId, Long teamCustomerId);
}
