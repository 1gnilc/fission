package com.gnilc.fission.referral.service;

import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.constant.TeamCustomerConstant;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerLedgerService;
import com.gnilc.fission.referral.entity.bo.ReferralTierBo;
import com.gnilc.fission.setting.service.ReferralLevelRates;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReferralRewardServiceTest {
    @Test
    void directReferrerReceivesStackedLevelAndTierRewardsFromPrincipal() {
        CustomerService customers = mock(CustomerService.class);
        CustomerLedgerService ledger = mock(CustomerLedgerService.class);
        ReferralRewardService rewards = new ReferralRewardService(
                customers, ledger, mock(I18nMessageService.class));
        CustomerBo direct = new CustomerBo();
        direct.setId(7L);
        direct.setBalance(new BigDecimal("1000.00"));
        direct.setReferralTier(TeamCustomerConstant.REFERRAL_TIER_GOLD);
        when(customers.getReferralAncestors(41L)).thenReturn(List.of(direct));
        when(customers.getCustomer(7L, true)).thenReturn(direct);
        when(customers.increaseBalance(any(), any())).thenReturn(true);
        when(ledger.append(any())).thenReturn(true);

        rewards.reward(
                41L,
                new BigDecimal("3000.00"),
                "PT20260814010203004000000",
                new ReferralLevelRates(
                        new BigDecimal("10.00"),
                        new BigDecimal("2.00"),
                        new BigDecimal("1.00")),
                List.of(tier("GOLD", "13.00")));

        verify(ledger).append(org.mockito.ArgumentMatchers.argThat(entry ->
                entry.getType() == LedgerType.REFERRAL_LEVEL_REWARD
                        && entry.getAmount().compareTo(new BigDecimal("300.00")) == 0
                        && entry.getBalanceBefore().compareTo(new BigDecimal("1000.00")) == 0
                        && entry.getBalanceAfter().compareTo(new BigDecimal("1300.00")) == 0));
        verify(ledger).append(org.mockito.ArgumentMatchers.argThat(entry ->
                entry.getType() == LedgerType.REFERRAL_TIER_REWARD
                        && entry.getAmount().compareTo(new BigDecimal("390.00")) == 0
                        && entry.getBalanceBefore().compareTo(new BigDecimal("1300.00")) == 0
                        && entry.getBalanceAfter().compareTo(new BigDecimal("1690.00")) == 0));
    }

    private ReferralTierBo tier(String tier, String rate) {
        ReferralTierBo result = new ReferralTierBo();
        result.setTier(tier);
        result.setRate(new BigDecimal(rate));
        return result;
    }
}
