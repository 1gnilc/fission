package com.gnilc.fission.cashbonus.entity.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class CashBonusParticipantVo extends CashBonusRewardVo {
    private int vipLevel;
    private String referralTier;
    private int qualifiedFriendCount;
    private int finalQualifiedFriendCount;
    private int inviteCount;
    private int finalInviteCount;
    private int requiredVipLevel;
    private int inviteVipLevel;
    private int finalVipLevel;
    private String requiredReferralTier;
    private String status;
    private int progress;
    private boolean meetsReferralTier;
}
