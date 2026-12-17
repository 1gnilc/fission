package com.gnilc.fission.cashbonus.entity.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.gnilc.fission.utils.ExactIntegerConverter;
import lombok.Data;

@Data
public class CashBonusSettingsDto {
    private Boolean enabled;
    private String rewardAmount;
    @JsonDeserialize(converter = ExactIntegerConverter.class)
    private Integer requiredVipLevel;
    @JsonDeserialize(converter = ExactIntegerConverter.class)
    private Integer inviteVipLevel;
    @JsonDeserialize(converter = ExactIntegerConverter.class)
    private Integer inviteCount;
    private String requiredReferralTier;
    @JsonDeserialize(converter = ExactIntegerConverter.class)
    private Integer finalVipLevel;
    @JsonDeserialize(converter = ExactIntegerConverter.class)
    private Integer finalInviteCount;
}
