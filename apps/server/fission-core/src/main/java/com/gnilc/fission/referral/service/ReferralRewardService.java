package com.gnilc.fission.referral.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerLedgerService;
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
    private final CustomerLedgerService customerLedgerService;
    private final I18nMessageService i18nMessageService;

    public ReferralRewardService(
            CustomerService customerService,
            CustomerLedgerService customerLedgerService,
            I18nMessageService i18nMessageService) {
        this.customerService = customerService;
        this.customerLedgerService = customerLedgerService;
        this.i18nMessageService = i18nMessageService;
    }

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
            CustomerBo recipient = customerService.getCustomer(ancestors.get(level).getId(), true);
            Preconditions.checkError(recipient != null && recipient.getBalance() != null,
                    i18nMessageService.get("system.referral.reward.recipient.unavailable"));
            credit(recipient, rewardAmount(paidAmount, rates.get(level)),
                    LedgerType.REFERRAL_LEVEL_REWARD, depositReference);
            if (level == 0) {
                ReferralTierBo tier = tierByName.get(recipient.getReferralTier());
                if (tier != null) {
                    credit(recipient, rewardAmount(paidAmount, tier.getRate()),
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
            CustomerBo customer,
            BigDecimal amount,
            LedgerType type,
            String depositReference) {
        if (amount.signum() == 0) {
            return;
        }
        BigDecimal before = customer.getBalance();
        BigDecimal after = before.add(amount);
        Preconditions.checkError(customerService.increaseBalance(customer.getId(), amount),
                i18nMessageService.get("system.referral.reward.balance.failed"));
        CustomerLedgerBo entry = new CustomerLedgerBo();
        entry.setCustomerId(customer.getId());
        entry.setAmount(amount);
        entry.setDirection(LedgerDirection.INCOME);
        entry.setType(type);
        entry.setRef(depositReference);
        entry.setBalanceBefore(before);
        entry.setBalanceAfter(after);
        Preconditions.checkError(customerLedgerService.append(entry),
                i18nMessageService.get("system.referral.reward.ledger.failed"));
        customer.setBalance(after);
    }
}
