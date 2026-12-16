package com.gnilc.fission.customer.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.dao.VipLevelDao;
import com.gnilc.fission.customer.entity.VipLevelRule;
import com.gnilc.fission.customer.entity.VipLevelSetting;
import com.gnilc.fission.customer.entity.VipPurchaseResult;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.vo.VipProgressVo;
import com.gnilc.fission.utils.DecimalRules;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class VipLevelService {
    public static final int MAX_LEVEL = 10;
    private static final BigDecimal MAX_BONUS_RATE = BigDecimal.valueOf(100);
    private static final BigDecimal EXPERIENCE_LIMIT = BigDecimal.TEN.pow(21);

    private final VipLevelDao vipLevelDao;
    private final CustomerContextService customerContextService;
    private final I18nMessageService messages;

    public VipLevelSetting getSetting() {
        VipLevelSetting setting = new VipLevelSetting();
        setting.setRules(vipLevelDao.selectRules());
        return setting;
    }

    @Transactional
    public void updateSetting(VipLevelSetting setting) {
        List<VipLevelRule> rules = setting == null ? null : setting.getRules();
        Preconditions.checkArgument(rules != null && rules.size() == MAX_LEVEL,
                messages.get("system.vip.rules.required"));
        BigDecimal previousThreshold = BigDecimal.ZERO;
        BigDecimal previousRate = BigDecimal.ZERO;
        for (int i = 0; i < MAX_LEVEL; i++) {
            VipLevelRule rule = rules.get(i);
            Preconditions.checkArgument(rule != null && Integer.valueOf(i + 1).equals(rule.getVipLevel()),
                    messages.get("system.vip.rules.required"));
            BigDecimal threshold = rule.getExperienceThreshold();
            Preconditions.checkArgument(DecimalRules.hasAtMostTwoDecimalPlaces(threshold)
                            && threshold.compareTo(previousThreshold) > 0 && threshold.compareTo(EXPERIENCE_LIMIT) < 0,
                    messages.get("system.vip.threshold.invalid", i + 1));
            BigDecimal rate = rule.getVipBonusRate();
            Preconditions.checkArgument(DecimalRules.hasAtMostTwoDecimalPlaces(rate)
                            && rate.compareTo(previousRate) >= 0 && rate.compareTo(MAX_BONUS_RATE) <= 0,
                    messages.get("system.vip.bonusRate.invalid", i + 1));
            previousThreshold = threshold;
            previousRate = rate;
        }
        vipLevelDao.saveRules(rules);
        vipLevelDao.promoteEligibleCustomers();
    }

    public BigDecimal bonusRateFor(int vipLevel) {
        if (vipLevel == 0) return BigDecimal.ZERO;
        return vipLevelDao.selectBonusRate(vipLevel);
    }

    @Transactional(readOnly = true)
    public VipProgressVo currentProgress() {
        return progressFor(customerContextService.requireCurrentCustomer());
    }

    public VipProgressVo progressFor(CustomerBo customer) {
        List<VipLevelRule> rules = vipLevelDao.selectRules();
        VipProgressVo progress = new VipProgressVo();
        progress.setVipLevel(customer.getVipLevel());
        progress.setVipExperience(customer.getVipExperience());
        progress.setRules(rules);
        if (customer.getVipLevel() < rules.size()) {
            VipLevelRule next = rules.get(customer.getVipLevel());
            progress.setNextVipLevel(next.getVipLevel());
            progress.setRemainingExperience(next.getExperienceThreshold().subtract(customer.getVipExperience()));
        }
        return progress;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public VipPurchaseResult recordPurchase(Long customerId, BigDecimal amount) {
        // Rule changes also lock the rules before promoting customers.
        List<VipLevelRule> rules = vipLevelDao.selectRulesForPurchase();
        CustomerBo customer = vipLevelDao.selectForPurchase(customerId);
        Preconditions.checkCondition(customer != null, messages.get("system.customer.notFound"));
        BigDecimal experience = customer.getVipExperience().add(amount);
        int level = customer.getVipLevel();
        for (VipLevelRule rule : rules) {
            if (rule.getExperienceThreshold().compareTo(experience) > 0) break;
            level = Math.max(level, rule.getVipLevel());
        }
        Preconditions.checkError(vipLevelDao.recordPurchase(customerId, level, experience) == 1,
                messages.get("system.vip.purchase.failed"));
        return new VipPurchaseResult(customer.getVipLevel(), level, experience);
    }
}
