package com.gnilc.fission.referral.service;

import com.gnilc.fission.customer.constant.TeamCustomerConstant;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.referral.entity.bo.ReferralTierBo;
import com.gnilc.fission.setting.service.ReferralLevelRates;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReferralRewardServiceTest {
    @Test
    void directReferrerReceivesStackedLevelAndTierRewardsFromPrincipal() {
        CustomerService customerService = mock(CustomerService.class);
        CustomerBalanceMovementService customerBalanceMovementService =
                mock(CustomerBalanceMovementService.class);
        ReferralRewardService referralRewardService = new ReferralRewardService(customerService, customerBalanceMovementService);
        CustomerBo direct = new CustomerBo();
        direct.setId(7L);
        direct.setReferralTier(TeamCustomerConstant.REFERRAL_TIER_GOLD);
        when(customerService.getReferralAncestors(41L)).thenReturn(List.of(direct));

        referralRewardService.reward(
                41L,
                new BigDecimal("3000.00"),
                "84",
                new ReferralLevelRates(
                        new BigDecimal("10.00"),
                        new BigDecimal("2.00"),
                        new BigDecimal("1.00")),
                List.of(tier("GOLD", "13.00")));

        org.mockito.InOrder order = inOrder(customerBalanceMovementService);
        order.verify(customerBalanceMovementService).apply(
                7L,
                LedgerType.REFERRAL_LEVEL_REWARD,
                new BigDecimal("300.00"),
                "84");
        order.verify(customerBalanceMovementService).apply(
                7L,
                LedgerType.REFERRAL_TIER_REWARD,
                new BigDecimal("390.00"),
                "84");
    }

    private ReferralTierBo tier(String tier, String rate) {
        ReferralTierBo result = new ReferralTierBo();
        result.setTier(tier);
        result.setRate(new BigDecimal(rate));
        return result;
    }
}
