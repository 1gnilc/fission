package com.gnilc.fission.referral.service;

import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.referral.entity.bo.ReferralTierBo;
import com.gnilc.fission.setting.service.ReferralLevelRates;
import com.gnilc.fission.setting.service.SettingService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Deposit Payment Application 内资格化与两类 Referral Reward 的单一路径。 */
@Service
public class ReferralSettlementService {
    private final SettingService settingService;
    private final ReferralTierService referralTierService;
    private final ReferralQualificationService referralQualificationService;
    private final ReferralRewardService referralRewardService;

    public ReferralSettlementService(
            SettingService settingService,
            ReferralTierService referralTierService,
            ReferralQualificationService referralQualificationService,
            ReferralRewardService referralRewardService) {
        this.settingService = settingService;
        this.referralTierService = referralTierService;
        this.referralQualificationService = referralQualificationService;
        this.referralRewardService = referralRewardService;
    }

    /**
     * 在所属付款事务内先读取一组配置，处理资格后再计算两类推荐奖励。
     * <p>配置读取失败必须先于任何资格或奖励写入；奖励采用资格处理后可见的当前档位。</p>
     */
    @Transactional
    public void settle(
            CustomerBo depositor,
            BigDecimal paidAmount,
            String depositReference) {
        ReferralLevelRates levelRates = settingService.getReferralLevelRates();
        List<ReferralTierBo> managedTiers = referralTierService.getManagedTiers();
        referralQualificationService.qualify(depositor, managedTiers);
        referralRewardService.reward(
                depositor.getId(), paidAmount, depositReference, levelRates, managedTiers);
    }
}
