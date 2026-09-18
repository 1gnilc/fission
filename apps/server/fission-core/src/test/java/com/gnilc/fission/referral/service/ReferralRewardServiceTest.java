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

/** 验证同一平台入账金额产生的层级奖励与档位奖励可叠加，且分别追加流水。 */
class ReferralRewardServiceTest {
    /** 传入的 3000.00 是本笔平台入账基数；直接推荐人的层级奖励和档位奖励各自计算并追加。 */
    @Test
    void directReferrerReceivesStackedLevelAndTierRewardsFromPrincipal() {
        CustomerService customers = mock(CustomerService.class);
        CustomerBalanceMovementService movements =
                mock(CustomerBalanceMovementService.class);
        ReferralRewardService rewards = new ReferralRewardService(customers, movements);
        CustomerBo direct = new CustomerBo();
        direct.setId(7L);
        direct.setReferralTier(TeamCustomerConstant.REFERRAL_TIER_GOLD);
        when(customers.getReferralAncestors(41L)).thenReturn(List.of(direct));

        rewards.reward(
                41L,
                new BigDecimal("3000.00"),
                "84",
                new ReferralLevelRates(
                        new BigDecimal("10.00"),
                        new BigDecimal("2.00"),
                        new BigDecimal("1.00")),
                List.of(tier("GOLD", "13.00")));

        org.mockito.InOrder order = inOrder(movements);
        order.verify(movements).apply(
                7L,
                LedgerType.REFERRAL_LEVEL_REWARD,
                new BigDecimal("300.00"),
                "84");
        order.verify(movements).apply(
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
