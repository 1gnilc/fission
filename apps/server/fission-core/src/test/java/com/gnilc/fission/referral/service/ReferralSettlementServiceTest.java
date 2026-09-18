package com.gnilc.fission.referral.service;

import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.referral.entity.bo.ReferralTierBo;
import com.gnilc.fission.setting.service.ReferralLevelRates;
import com.gnilc.fission.setting.service.SettingService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 验证配置、资格与奖励的顺序，配置读取失败时不得产生后续资格或资金副作用。 */
class ReferralSettlementServiceTest {
    private final SettingService settings = mock(SettingService.class);
    private final ReferralTierService tiers = mock(ReferralTierService.class);
    private final ReferralQualificationService qualification =
            mock(ReferralQualificationService.class);
    private final ReferralRewardService rewards = mock(ReferralRewardService.class);
    private final ReferralSettlementService settlement = new ReferralSettlementService(
            settings, tiers, qualification, rewards);

    @Test
    void settleReadsOneConfigurationSetBeforeQualificationAndRewards() {
        CustomerBo depositor = new CustomerBo();
        depositor.setId(41L);
        BigDecimal principal = new BigDecimal("3000.00");
        ReferralLevelRates rates = new ReferralLevelRates(
                new BigDecimal("10.00"),
                new BigDecimal("2.00"),
                new BigDecimal("1.00"));
        List<ReferralTierBo> managedTiers = List.of(new ReferralTierBo());
        when(settings.getReferralLevelRates()).thenReturn(rates);
        when(tiers.getManagedTiers()).thenReturn(managedTiers);

        settlement.settle(depositor, principal, "PT20260814010203004000000");

        verify(qualification).qualify(depositor, managedTiers);
        verify(rewards).reward(
                41L, principal, "PT20260814010203004000000", rates, managedTiers);
    }

    @Test
    void settleStopsBeforeSideEffectsWhenConfigurationCannotBeRead() {
        when(settings.getReferralLevelRates()).thenThrow(new IllegalStateException("unavailable"));

        assertThatThrownBy(() -> settlement.settle(
                new CustomerBo(),
                new BigDecimal("3000.00"),
                "PT20260814010203004000000"))
                .isInstanceOf(IllegalStateException.class);

        verify(qualification, never()).qualify(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyList());
        verify(rewards, never()).reward(
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyList());
    }
}
