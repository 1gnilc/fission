package com.gnilc.fission.statistics.entity.bo;

import lombok.Data;

import java.math.BigDecimal;

/** 经营概览的数据库聚合结果。 */
@Data
public class StatisticsOverviewBo {
    private Long todayNewCustomerCount;
    private Long totalCustomerCount;
    private Long todayInvitedRegistrationCustomerCount;
    private Long totalInvitedRegistrationCustomerCount;
    private Long todayInvitedEverDepositedCustomerCount;
    private Long totalInvitedEverDepositedCustomerCount;
    private Long todayDirectRegistrationCustomerCount;
    private Long totalDirectRegistrationCustomerCount;
    private Long todayDirectEverDepositedCustomerCount;
    private Long totalDirectEverDepositedCustomerCount;
    private Long todayDepositCustomerCount;
    private Long totalDepositCustomerCount;
    private Long todayFirstDepositCustomerCount;
    private BigDecimal todayDepositAmount;
    private BigDecimal totalDepositAmount;
    private BigDecimal todayWithdrawalAmount;
    private BigDecimal totalWithdrawalAmount;
    private Long todayActiveCustomerCount;
    private BigDecimal todayWorkEarningAmount;
    private BigDecimal totalWorkEarningAmount;
}
