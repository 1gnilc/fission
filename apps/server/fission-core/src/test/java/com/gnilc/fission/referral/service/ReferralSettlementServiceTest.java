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

class ReferralSettlementServiceTest {
    private final SettingService settingService = mock(SettingService.class);
    private final ReferralTierService referralTierService = mock(ReferralTierService.class);
    private final ReferralQualificationService qualification =
            mock(ReferralQualificationService.class);
    private final ReferralRewardService referralRewardService = mock(ReferralRewardService.class);
    private final ReferralSettlementService settlement = new ReferralSettlementService(
            settingService, referralTierService, qualification, referralRewardService);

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
        when(settingService.getReferralLevelRates()).thenReturn(rates);
        when(referralTierService.getManagedTiers()).thenReturn(managedTiers);

        settlement.settle(depositor, principal, "PT20260814010203004000000");

        verify(qualification).qualify(depositor, managedTiers);
        verify(referralRewardService).reward(
                41L, principal, "PT20260814010203004000000", rates, managedTiers);
    }

    @Test
    void settleStopsBeforeSideEffectsWhenConfigurationCannotBeRead() {
        when(settingService.getReferralLevelRates()).thenThrow(new IllegalStateException("unavailable"));

        assertThatThrownBy(() -> settlement.settle(
                new CustomerBo(),
                new BigDecimal("3000.00"),
                "PT20260814010203004000000"))
                .isInstanceOf(IllegalStateException.class);

        verify(qualification, never()).qualify(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyList());
        verify(referralRewardService, never()).reward(
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyList());
    }
}
