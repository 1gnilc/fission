package com.gnilc.fission.customer.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.fission.customer.entity.bo.TeamCustomerBo;
import com.gnilc.fission.customer.entity.vo.CustomerTeamInfoVo;
import com.gnilc.fission.customer.entity.vo.CustomerTeamVo;
import com.gnilc.fission.customer.entity.vo.TeamCustomerVo;
import com.gnilc.fission.customer.entity.vo.TeamOverviewVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.util.List;

/**
 * Team Customer 持久化。
 */
@Mapper
public interface TeamCustomerDao extends BaseMapper<TeamCustomerBo> {
    /** 查询指定 Customer 的 Team Overview。 */
    TeamOverviewVo selectOverview(
            @Param("customerId") Long customerId,
            @Param("todayStart") Instant todayStart,
            @Param("tomorrowStart") Instant tomorrowStart);

    /** 查询指定 Customer 的 Team Info。 */
    CustomerTeamInfoVo selectCustomerTeamInfo(@Param("customerId") Long customerId);

    /** 分页查询指定 Customer 和层级的 Team Customers。 */
    IPage<TeamCustomerVo> getTeamCustomerPage(
            IPage<TeamCustomerVo> page,
            @Param("customerId") Long customerId,
            @Param("level") Integer level);

    /** 分页查询 Customer Administration 使用的完整 Team Customer 信息。 */
    IPage<CustomerTeamVo> getCustomerTeamPage(
            IPage<CustomerTeamVo> page,
            @Param("customerId") Long customerId,
            @Param("level") Integer level);

    /** 批量聚合指定 Customers 的 L1 直接注册人数。 */
    List<CustomerDirectRegistrationCount> getDirectRegistrationCounts(
            @Param("customerIds") List<Long> customerIds);

    int qualifyDirect(
            @Param("customerId") Long customerId,
            @Param("teamCustomerId") Long teamCustomerId);
}
