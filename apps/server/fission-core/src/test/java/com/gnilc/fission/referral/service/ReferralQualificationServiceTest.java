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

class ReferralQualificationServiceTest {
    @Test
    void firstDepositQualifiesTheDirectReferralAndAdvancesAtMostOneTier() {
        CustomerService customerService = mock(CustomerService.class);
        TeamCustomerService team = mock(TeamCustomerService.class);
        ReferralQualificationService service = new ReferralQualificationService(customerService, team);
        CustomerBo depositor = new CustomerBo();
        depositor.setId(41L);
        depositor.setReferrerId(7L);
        CustomerBo referrer = new CustomerBo();
        referrer.setId(7L);
        referrer.setQualifiedCount(3L);
        referrer.setReferralTier(TeamCustomerConstant.REFERRAL_TIER_REGULAR);
        referrer.setAutoTier(true);
        when(customerService.markEverDeposited(41L)).thenReturn(true);
        when(team.qualifyDirect(7L, 41L)).thenReturn(true);
        when(customerService.incrementQualifiedCount(7L)).thenReturn(true);
        when(customerService.getCustomer(7L, true)).thenReturn(referrer);
        when(customerService.updateAutomaticTier(
                7L,
                TeamCustomerConstant.REFERRAL_TIER_REGULAR,
                TeamCustomerConstant.REFERRAL_TIER_GOLD)).thenReturn(true);

        service.qualify(depositor, List.of(
                tier(TeamCustomerConstant.REFERRAL_TIER_GOLD, 3L, "13.00"),
                tier(TeamCustomerConstant.REFERRAL_TIER_PLATINUM, 10L, "16.00"),
                tier(TeamCustomerConstant.REFERRAL_TIER_DIAMOND, 20L, "20.00")));

        verify(customerService).updateAutomaticTier(
                7L,
                TeamCustomerConstant.REFERRAL_TIER_REGULAR,
                TeamCustomerConstant.REFERRAL_TIER_GOLD);
    }

    @Test
    void laterDepositsDoNotRepeatQualification() {
        CustomerService customerService = mock(CustomerService.class);
        TeamCustomerService team = mock(TeamCustomerService.class);
        ReferralQualificationService service = new ReferralQualificationService(customerService, team);
        CustomerBo depositor = new CustomerBo();
        depositor.setId(41L);
        depositor.setReferrerId(7L);
        when(customerService.markEverDeposited(41L)).thenReturn(false);

        service.qualify(depositor, List.of());

        verify(team, never()).qualifyDirect(7L, 41L);
        verify(customerService, never()).incrementQualifiedCount(7L);
    }

    @Test
    void disabledAutomaticTierStillCountsQualificationWithoutAdvancingTier() {
        CustomerService customerService = mock(CustomerService.class);
        TeamCustomerService team = mock(TeamCustomerService.class);
        ReferralQualificationService service = new ReferralQualificationService(customerService, team);
        CustomerBo depositor = new CustomerBo();
        depositor.setId(41L);
        depositor.setReferrerId(7L);
        CustomerBo referrer = new CustomerBo();
        referrer.setId(7L);
        referrer.setQualifiedCount(3L);
        referrer.setReferralTier(TeamCustomerConstant.REFERRAL_TIER_REGULAR);
        referrer.setAutoTier(false);
        when(customerService.markEverDeposited(41L)).thenReturn(true);
        when(team.qualifyDirect(7L, 41L)).thenReturn(true);
        when(customerService.incrementQualifiedCount(7L)).thenReturn(true);
        when(customerService.getCustomer(7L, true)).thenReturn(referrer);

        service.qualify(depositor, List.of(
                tier(TeamCustomerConstant.REFERRAL_TIER_GOLD, 3L, "13.00"),
                tier(TeamCustomerConstant.REFERRAL_TIER_PLATINUM, 10L, "16.00"),
                tier(TeamCustomerConstant.REFERRAL_TIER_DIAMOND, 20L, "20.00")));

        verify(customerService).incrementQualifiedCount(7L);
        verify(customerService, never()).updateAutomaticTier(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    private ReferralTierBo tier(String tier, long threshold, String rate) {
        ReferralTierBo result = new ReferralTierBo();
        result.setTier(tier);
        result.setThreshold(threshold);
        result.setRate(new BigDecimal(rate));
        return result;
    }
}
