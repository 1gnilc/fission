package com.gnilc.novum.referral.service;

import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.referral.entity.bo.ReferralTierBo;
import com.gnilc.novum.setting.service.ReferralLevelRates;
import com.gnilc.novum.setting.service.SettingService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Deposit Completion 内资格化与两类 Referral Reward 的单一路径。 */
@Service
public class ReferralSettlementService {
    private final SettingService settings;
    private final ReferralTierService tiers;
    private final ReferralQualificationService qualification;
    private final ReferralRewardService rewards;

    public ReferralSettlementService(
            SettingService settings,
            ReferralTierService tiers,
            ReferralQualificationService qualification,
            ReferralRewardService rewards) {
        this.settings = settings;
        this.tiers = tiers;
        this.qualification = qualification;
        this.rewards = rewards;
    }

    @Transactional
    public void settle(
            CustomerBo depositor,
            BigDecimal principal,
            String transactionNo) {
        ReferralLevelRates levelRates = settings.getReferralLevelRates();
        List<ReferralTierBo> managedTiers = tiers.getManagedTiers();
        qualification.qualify(depositor, managedTiers);
        rewards.reward(
                depositor.getId(), principal, transactionNo, levelRates, managedTiers);
    }
}
