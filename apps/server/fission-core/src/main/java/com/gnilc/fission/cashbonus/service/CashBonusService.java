package com.gnilc.fission.cashbonus.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.cashbonus.dao.CashBonusDao;
import com.gnilc.fission.cashbonus.entity.bo.CashBonusRewardBo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusAdminFriendVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusFriendVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusOfferVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusParticipantVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusProgressVo;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusSettingsVo;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.utils.MaskUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CashBonusService {
    private final CashBonusDao bonuses;
    private final CashBonusSettingsService settings;
    private final CustomerContextService customers;
    private final CustomerBalanceMovementService movements;
    private final I18nMessageService messages;

    public CashBonusOfferVo offer() {
        CashBonusSettingsVo rules = settings.current();
        CashBonusOfferVo offer = new CashBonusOfferVo();
        offer.setEnabled(rules.isEnabled());
        offer.setRewardAmount(rules.getRewardAmount());
        return offer;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CashBonusProgressVo progress() {
        return progress(customers.requireCurrentCustomer(), settings.current());
    }

    // After a lost response, wait for the original claim to commit or roll back before offering a retry.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CashBonusProgressVo checkPayment() {
        return progress(customers.requireCurrentCustomerForUpdate(), settings.lockCurrent());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CashBonusProgressVo join() {
        CustomerBo customer = customers.requireCurrentCustomerForUpdate();
        CashBonusSettingsVo rules = settings.lockCurrent();
        if (rules.isEnabled()) {
            bonuses.join(customer.getId());
        }
        return progress(customer, rules);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CashBonusProgressVo claim(String fingerprint) {
        // Serialize claims for this customer before checking the committed receipt and current requirements.
        CustomerBo customer = customers.requireCurrentCustomerForUpdate();
        Long customerId = customer.getId();
        CashBonusSettingsVo rules = settings.lockCurrent();
        CashBonusProgressVo current = progress(customer, rules);
        if ("PAID".equals(current.getStatus()) || !rules.isEnabled()) {
            return current;
        }
        if (!settings.fingerprint(rules).equals(fingerprint)) {
            current.setOutcome("CHANGED");
            return current;
        }
        if (!"READY".equals(current.getStatus())) {
            current.setOutcome("INELIGIBLE");
            return current;
        }

        CashBonusRewardBo reward = new CashBonusRewardBo();
        reward.setCustomerId(customerId);
        reward.setAmount(rules.getRewardAmount());
        Preconditions.checkError(bonuses.insertReward(reward) == 1 && reward.getId() != null,
                messages.get("system.cashBonus.credit.failed"));
        Long ledgerId = movements.apply(customerId, LedgerType.CASH_BONUS,
                reward.getAmount(), reward.getId().toString());
        Preconditions.checkError(ledgerId != null && bonuses.recordLedger(reward.getId(), ledgerId) == 1,
                messages.get("system.cashBonus.credit.failed"));
        return progress(customer, rules);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResult<CashBonusFriendVo> friends(PageParams query) {
        Long customerId = customers.requireCurrentCustomer().getId();
        CashBonusSettingsVo rules = settings.current();
        CashBonusParticipantVo entry = bonuses.participant(customerId, rules);
        if (!rules.isEnabled() || entry == null || "VIP".equals(entry.getStatus())
                || "PAID".equals(entry.getStatus())) {
            return new PageResult<>();
        }
        boolean inviting = "INVITE".equals(entry.getStatus());
        IPage<CashBonusAdminFriendVo> page = bonuses.friends(query.getPage(), customerId, rules, true);
        return PageResult.of(page, page.getRecords().stream().map(row -> {
            CashBonusFriendVo friend = new CashBonusFriendVo();
            friend.setPhone(MaskUtils.maskPhone(row.getDialCode(), row.getPhone()));
            friend.setEnabled(row.isEnabled());
            friend.setVipLevel(row.getVipLevel());
            friend.setQualified(inviting ? row.isQualified() : row.isFinalQualified());
            return friend;
        }).toList());
    }

    private CashBonusProgressVo progress(CustomerBo customer, CashBonusSettingsVo rules) {
        CashBonusParticipantVo entry = bonuses.participant(customer.getId(), rules);
        CashBonusProgressVo result = new CashBonusProgressVo();
        result.setInvitationCode(customer.getInvitationCode());
        result.setEnabled(rules.isEnabled());
        result.setRewardAmount(rules.getRewardAmount());
        result.setStatus(entry == null ? "NEW" : entry.getStatus());
        if (entry != null && "PAID".equals(entry.getStatus())) {
            result.setProgress(100);
            result.setRewardAmount(entry.getPaidAmount());
            result.setPaidAmount(entry.getPaidAmount());
            result.setPaidAt(entry.getPaidAt());
            result.setLedgerId(entry.getLedgerId());
            return result;
        }
        if (!rules.isEnabled()) {
            result.setOutcome("CLOSED");
            return result;
        }
        if (entry == null) {
            return result;
        }
        result.setProgress(entry.getProgress());
        result.setVipLevel(entry.getVipLevel());
        result.setRequiredVipLevel(rules.getRequiredVipLevel());
        if ("VIP".equals(entry.getStatus())) {
            return result;
        }
        result.setInviteVipLevel(rules.getInviteVipLevel());
        result.setInviteCount(rules.getInviteCount());
        result.setQualifiedFriendCount(entry.getQualifiedFriendCount());
        if ("INVITE".equals(entry.getStatus())) {
            int target = rules.getInviteCount();
            long next = ((entry.getProgress() - 94L) * target + 3) / 4;
            result.setNextRequiredCount((int) next - entry.getQualifiedFriendCount());
            result.setNextProgress(95 + (int) (4 * next / target));
            return result;
        }
        result.setReferralTier(entry.getReferralTier());
        result.setRequiredReferralTier(rules.getRequiredReferralTier());
        result.setMeetsReferralTier(entry.isMeetsReferralTier());
        result.setFinalVipLevel(rules.getFinalVipLevel());
        result.setFinalInviteCount(rules.getFinalInviteCount());
        result.setFinalQualifiedFriendCount(entry.getFinalQualifiedFriendCount());
        if ("READY".equals(entry.getStatus())) {
            result.setSettingsFingerprint(settings.fingerprint(rules));
        }
        return result;
    }
}
