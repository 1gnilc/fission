package com.gnilc.fission.cashbonus.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CashBonusProgressVo extends CashBonusOfferVo {
    private String invitationCode;
    private String status;
    private Integer progress;
    private String settingsFingerprint;
    private Integer vipLevel;
    private Integer requiredVipLevel;
    private Integer inviteVipLevel;
    private Integer inviteCount;
    private Integer qualifiedFriendCount;
    private Integer nextRequiredCount;
    private Integer nextProgress;
    private String referralTier;
    private String requiredReferralTier;
    private Boolean meetsReferralTier;
    private Integer finalVipLevel;
    private Integer finalInviteCount;
    private Integer finalQualifiedFriendCount;
    @FormatBigDecimal
    private BigDecimal paidAmount;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant paidAt;
    private Long ledgerId;
    private String outcome;
}
