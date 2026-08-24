package com.gnilc.fission.referral.service;

import com.gnilc.fission.customer.constant.TeamCustomerConstant;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.customer.service.TeamCustomerService;
import com.gnilc.fission.referral.entity.bo.ReferralTierBo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 首次 Deposit 的直接 Referral Qualification 与一步 Tier progression。 */
@Service
public class ReferralQualificationService {
    private final CustomerService customerService;
    private final TeamCustomerService teamCustomerService;

    public ReferralQualificationService(
            CustomerService customerService,
            TeamCustomerService teamCustomerService) {
        this.customerService = customerService;
        this.teamCustomerService = teamCustomerService;
    }

    @Transactional
    public void qualify(CustomerBo depositor, List<ReferralTierBo> managedTiers) {
        if (!customerService.markEverDeposited(depositor.getId())) {
            return;
        }
        Long referrerId = depositor.getReferrerId();
        if (referrerId == null || !teamCustomerService.qualifyDirect(referrerId, depositor.getId())) {
            return;
        }
        if (!customerService.incrementQualifiedCount(referrerId)) {
            throw new IllegalStateException("Qualified Direct Referral count update failed");
        }
        CustomerBo referrer = customerService.getCustomer(referrerId, true);
        if (referrer == null || !Boolean.TRUE.equals(referrer.getAutoTier())) {
            return;
        }
        ReferralTierBo next = nextTier(referrer.getReferralTier(), managedTiers);
        if (next != null && referrer.getQualifiedCount() >= next.getThreshold()
                && !customerService.updateAutomaticTier(
                referrerId, referrer.getReferralTier(), next.getTier())) {
            throw new IllegalStateException("Automatic Referral Tier update failed");
        }
    }

    private ReferralTierBo nextTier(String currentTier, List<ReferralTierBo> managedTiers) {
        int nextIndex = switch (currentTier) {
            case TeamCustomerConstant.REFERRAL_TIER_REGULAR -> 0;
            case TeamCustomerConstant.REFERRAL_TIER_GOLD -> 1;
            case TeamCustomerConstant.REFERRAL_TIER_PLATINUM -> 2;
            case TeamCustomerConstant.REFERRAL_TIER_DIAMOND -> -1;
            default -> throw new IllegalStateException("Unsupported Referral Tier");
        };
        return nextIndex >= 0 && nextIndex < managedTiers.size()
                ? managedTiers.get(nextIndex) : null;
    }
}
