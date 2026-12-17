package com.gnilc.fission.cashbonus.entity.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.customer.constant.TeamCustomerConstant;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@AllArgsConstructor
public class CashBonusSettingsVo {
    private boolean enabled;
    @FormatBigDecimal
    private BigDecimal rewardAmount;
    private int requiredVipLevel;
    private int inviteVipLevel;
    private int inviteCount;
    private String requiredReferralTier;
    private int finalVipLevel;
    private int finalInviteCount;

    @JsonIgnore
    public List<String> getEligibleTiers() {
        List<String> tiers = TeamCustomerConstant.MANAGED_TIERS;
        return tiers.subList(tiers.indexOf(requiredReferralTier), tiers.size());
    }
}
