package com.gnilc.fission.referral.service;

import com.gnilc.fission.customer.constant.TeamCustomerConstant;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.customer.service.TeamCustomerService;
import com.gnilc.fission.referral.entity.bo.ReferralTierBo;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 隔离验证标记更新后的直推计数及一步晋级；付款类型的触发时机不在此替身测试范围内。 */
class ReferralQualificationServiceTest {
    @Test
    void firstDepositQualifiesTheDirectReferralAndAdvancesAtMostOneTier() {
        CustomerService customers = mock(CustomerService.class);
        TeamCustomerService team = mock(TeamCustomerService.class);
        ReferralQualificationService service = new ReferralQualificationService(customers, team);
        CustomerBo depositor = new CustomerBo();
        depositor.setId(41L);
        depositor.setReferrerId(7L);
        CustomerBo referrer = new CustomerBo();
        referrer.setId(7L);
        referrer.setQualifiedCount(3L);
        referrer.setReferralTier(TeamCustomerConstant.REFERRAL_TIER_REGULAR);
        referrer.setAutoTier(true);
        when(customers.markEverDeposited(41L)).thenReturn(true);
        when(team.qualifyDirect(7L, 41L)).thenReturn(true);
        when(customers.incrementQualifiedCount(7L)).thenReturn(true);
        when(customers.getCustomer(7L, true)).thenReturn(referrer);
        when(customers.updateAutomaticTier(
                7L,
                TeamCustomerConstant.REFERRAL_TIER_REGULAR,
                TeamCustomerConstant.REFERRAL_TIER_GOLD)).thenReturn(true);

        service.qualify(depositor, List.of(
                tier(TeamCustomerConstant.REFERRAL_TIER_GOLD, 3, "13.00"),
                tier(TeamCustomerConstant.REFERRAL_TIER_PLATINUM, 10, "16.00"),
                tier(TeamCustomerConstant.REFERRAL_TIER_DIAMOND, 20, "20.00")));

        verify(customers).updateAutomaticTier(
                7L,
                TeamCustomerConstant.REFERRAL_TIER_REGULAR,
                TeamCustomerConstant.REFERRAL_TIER_GOLD);
    }

    @Test
    void laterDepositsDoNotRepeatQualification() {
        CustomerService customers = mock(CustomerService.class);
        TeamCustomerService team = mock(TeamCustomerService.class);
        ReferralQualificationService service = new ReferralQualificationService(customers, team);
        CustomerBo depositor = new CustomerBo();
        depositor.setId(41L);
        depositor.setReferrerId(7L);
        when(customers.markEverDeposited(41L)).thenReturn(false);

        service.qualify(depositor, List.of());

        verify(team, never()).qualifyDirect(7L, 41L);
        verify(customers, never()).incrementQualifiedCount(7L);
    }

    @Test
    void disabledAutomaticTierStillCountsQualificationWithoutAdvancingTier() {
        CustomerService customers = mock(CustomerService.class);
        TeamCustomerService team = mock(TeamCustomerService.class);
        ReferralQualificationService service = new ReferralQualificationService(customers, team);
        CustomerBo depositor = new CustomerBo();
        depositor.setId(41L);
        depositor.setReferrerId(7L);
        CustomerBo referrer = new CustomerBo();
        referrer.setId(7L);
        referrer.setQualifiedCount(3L);
        referrer.setReferralTier(TeamCustomerConstant.REFERRAL_TIER_REGULAR);
        referrer.setAutoTier(false);
        when(customers.markEverDeposited(41L)).thenReturn(true);
        when(team.qualifyDirect(7L, 41L)).thenReturn(true);
        when(customers.incrementQualifiedCount(7L)).thenReturn(true);
        when(customers.getCustomer(7L, true)).thenReturn(referrer);

        service.qualify(depositor, List.of(
                tier(TeamCustomerConstant.REFERRAL_TIER_GOLD, 3, "13.00"),
                tier(TeamCustomerConstant.REFERRAL_TIER_PLATINUM, 10, "16.00"),
                tier(TeamCustomerConstant.REFERRAL_TIER_DIAMOND, 20, "20.00")));

        verify(customers).incrementQualifiedCount(7L);
        verify(customers, never()).updateAutomaticTier(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    private ReferralTierBo tier(String tier, int threshold, String rate) {
        ReferralTierBo result = new ReferralTierBo();
        result.setTier(tier);
        result.setThreshold(threshold);
        result.setRate(new BigDecimal(rate));
        return result;
    }
}
