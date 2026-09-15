package com.gnilc.fission.statistics.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;

/** 经营概览。 */
@Data
public class StatisticsOverviewVo {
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
    @FormatBigDecimal
    private BigDecimal todayDepositAmount;
    @FormatBigDecimal
    private BigDecimal totalDepositAmount;
    @FormatBigDecimal
    private BigDecimal todayWithdrawalAmount;
    @FormatBigDecimal
    private BigDecimal totalWithdrawalAmount;
    private Long currentOnlineCustomerCount;
    private Long todayActiveCustomerCount;
    @FormatBigDecimal
    private BigDecimal todayWorkEarningAmount;
    @FormatBigDecimal
    private BigDecimal totalWorkEarningAmount;
}
