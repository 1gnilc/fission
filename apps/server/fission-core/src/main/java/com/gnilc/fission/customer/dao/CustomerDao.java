package com.gnilc.fission.customer.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Customer Mapper。
 */
@Mapper
public interface CustomerDao extends BaseMapper<CustomerBo> {
    /** 原子增加 Customer Deposit Total，不改变 Customer Balance。 */
    int increaseDepositTotal(
            @Param("customerId") Long customerId,
            @Param("paidAmount") BigDecimal paidAmount);

    int markEverDeposited(@Param("customerId") Long customerId);

    int incrementQualifiedCount(@Param("customerId") Long customerId);

    int updateAutomaticTier(
            @Param("customerId") Long customerId,
            @Param("currentTier") String currentTier,
            @Param("nextTier") String nextTier);

    int increaseWithdrawTotal(
            @Param("customerId") Long customerId,
            @Param("amount") BigDecimal amount);

    /** 更新 Customer Active Network 元数据。 */
    int updateActiveNetwork(
            @Param("customerId") Long customerId,
            @Param("activeIp") String activeIp,
            @Param("activeCountryCode") String activeCountryCode,
            @Param("activeRegion") String activeRegion,
            @Param("activeCity") String activeCity);

    /** 持久记录 Customer Last Active Time。 */
    int updateLastActiveTime(
            @Param("customerId") Long customerId,
            @Param("lastActiveTime") Instant lastActiveTime);

    List<CustomerBo> selectReferralAncestors(
            @Param("teamCustomerId") Long teamCustomerId);
}
