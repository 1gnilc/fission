package com.gnilc.fission.referral.service;

import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.referral.entity.bo.ReferralTierBo;
import com.gnilc.fission.setting.service.ReferralLevelRates;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Collected Amount 触发的 L1-L3 与直接 Referrer Tier 奖励。 */
@Service
public class ReferralRewardService {
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100.00");

    private final CustomerService customerService;
    private final CustomerBalanceMovementService balanceMovements;

    public ReferralRewardService(
            CustomerService customerService,
            CustomerBalanceMovementService balanceMovements) {
        this.customerService = customerService;
        this.balanceMovements = balanceMovements;
    }

    /**
     * 以本笔平台入账金额独立计算各推荐层级奖励和直接推荐人的档位奖励。
     * <p>两类奖励由平台额外出资，不扣减充值本金或赠金；计算结果为零时不追加零金额余额流水。</p>
     */
    @Transactional
    public void reward(
            Long depositorId,
            BigDecimal paidAmount,
            String depositReference,
            ReferralLevelRates levelRates,
            List<ReferralTierBo> managedTiers) {
        List<CustomerBo> ancestors = customerService.getReferralAncestors(depositorId);
        List<BigDecimal> rates = levelRates.asList();
        Map<String, ReferralTierBo> tierByName = managedTiers.stream()
                .collect(Collectors.toMap(ReferralTierBo::getTier, Function.identity()));
        for (int level = 0; level < ancestors.size() && level < rates.size(); level++) {
            CustomerBo recipient = ancestors.get(level);
            credit(recipient.getId(), rewardAmount(paidAmount, rates.get(level)),
                    LedgerType.REFERRAL_LEVEL_REWARD, depositReference);
            if (level == 0) {
                ReferralTierBo tier = tierByName.get(recipient.getReferralTier());
                if (tier != null) {
                    credit(recipient.getId(), rewardAmount(paidAmount, tier.getRate()),
                            LedgerType.REFERRAL_TIER_REWARD, depositReference);
                }
            }
        }
    }

    private BigDecimal rewardAmount(BigDecimal paidAmount, BigDecimal rate) {
        return paidAmount.multiply(rate)
                .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
    }

    private void credit(
            Long customerId,
            BigDecimal amount,
            LedgerType type,
            String depositReference) {
        if (amount.signum() == 0) {
            return;
        }
        balanceMovements.apply(customerId, type, amount, depositReference);
    }
}
