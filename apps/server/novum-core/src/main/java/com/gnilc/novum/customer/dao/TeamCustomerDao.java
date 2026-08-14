package com.gnilc.novum.customer.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.novum.customer.entity.bo.TeamOverviewCounts;
import com.gnilc.novum.customer.entity.bo.TeamCustomerBo;
import com.gnilc.novum.customer.entity.vo.TeamCustomerVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * Team Customer 持久化。
 */
@Mapper
public interface TeamCustomerDao extends BaseMapper<TeamCustomerBo> {
    /** 聚合指定 Customer 的 Team Overview 计数。 */
    TeamOverviewCounts getOverviewCounts(
            @Param("customerId") Long customerId,
            @Param("todayStart") LocalDateTime todayStart,
            @Param("tomorrowStart") LocalDateTime tomorrowStart);

    /** 分页查询指定 Customer 和层级的 Team Customers。 */
    IPage<TeamCustomerVo> getTeamCustomerPage(
            IPage<TeamCustomerVo> page,
            @Param("customerId") Long customerId,
            @Param("level") Integer level);

    int qualifyDirect(
            @Param("customerId") Long customerId,
            @Param("teamCustomerId") Long teamCustomerId);
}
