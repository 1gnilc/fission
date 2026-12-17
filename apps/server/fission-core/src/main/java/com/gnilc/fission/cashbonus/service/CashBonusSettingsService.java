package com.gnilc.fission.cashbonus.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.cashbonus.entity.dto.CashBonusSettingsDto;
import com.gnilc.fission.cashbonus.entity.vo.CashBonusSettingsVo;
import com.gnilc.fission.customer.constant.TeamCustomerConstant;
import com.gnilc.fission.customer.service.VipLevelService;
import com.gnilc.fission.setting.SettingKey;
import com.gnilc.fission.setting.SettingKeys;
import com.gnilc.fission.setting.service.SettingService;
import com.google.common.hash.Hashing;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CashBonusSettingsService {
    // Writers acquire locks in the same primary-key order as the shared read at claim time.
    private static final List<SettingKey<?>> KEYS = List.of(
            SettingKeys.CASH_BONUS_AMOUNT, SettingKeys.CASH_BONUS_ENABLED,
            SettingKeys.CASH_BONUS_FINAL_INVITE_COUNT, SettingKeys.CASH_BONUS_FINAL_VIP_LEVEL,
            SettingKeys.CASH_BONUS_INVITE_COUNT, SettingKeys.CASH_BONUS_INVITE_VIP_LEVEL,
            SettingKeys.CASH_BONUS_REFERRAL_TIER, SettingKeys.CASH_BONUS_VIP_LEVEL);

    private final SettingService settings;
    private final I18nMessageService messages;

    public CashBonusSettingsVo current() {
        return read(false);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public CashBonusSettingsVo lockCurrent() {
        return read(true);
    }

    private CashBonusSettingsVo read(boolean sharedLock) {
        var group = settings.readGroup(KEYS, sharedLock);
        return new CashBonusSettingsVo(
                group.get(SettingKeys.CASH_BONUS_ENABLED),
                group.get(SettingKeys.CASH_BONUS_AMOUNT),
                group.get(SettingKeys.CASH_BONUS_VIP_LEVEL),
                group.get(SettingKeys.CASH_BONUS_INVITE_VIP_LEVEL),
                group.get(SettingKeys.CASH_BONUS_INVITE_COUNT),
                group.get(SettingKeys.CASH_BONUS_REFERRAL_TIER),
                group.get(SettingKeys.CASH_BONUS_FINAL_VIP_LEVEL),
                group.get(SettingKeys.CASH_BONUS_FINAL_INVITE_COUNT));
    }

    public CashBonusSettingsVo validate(CashBonusSettingsDto dto) {
        BigDecimal amount;
        try {
            amount = SettingKeys.CASH_BONUS_AMOUNT.parse(dto.getRewardAmount());
        } catch (IllegalArgumentException error) {
            throw new InvalidArgumentException(messages.get("system.cashBonus.settings.invalid"), error);
        }
        Preconditions.checkArgument(dto.getEnabled() != null && amount.signum() > 0
                        && validVipLevel(dto.getRequiredVipLevel())
                        && validVipLevel(dto.getInviteVipLevel())
                        && validVipLevel(dto.getFinalVipLevel())
                        && dto.getInviteCount() != null && dto.getInviteCount() > 0
                        && dto.getFinalInviteCount() != null && dto.getFinalInviteCount() > 0
                        && dto.getRequiredReferralTier() != null
                        && TeamCustomerConstant.MANAGED_TIERS.contains(dto.getRequiredReferralTier()),
                messages.get("system.cashBonus.settings.invalid"));
        return new CashBonusSettingsVo(dto.getEnabled(), amount, dto.getRequiredVipLevel(),
                dto.getInviteVipLevel(), dto.getInviteCount(), dto.getRequiredReferralTier(),
                dto.getFinalVipLevel(), dto.getFinalInviteCount());
    }

    private boolean validVipLevel(Integer level) {
        return level != null && level >= 1 && level <= VipLevelService.MAX_LEVEL;
    }

    @Transactional
    public void update(CashBonusSettingsDto dto) {
        settings.updateGroup(KEYS, values(validate(dto)));
    }

    public String fingerprint(CashBonusSettingsVo rules) {
        return Hashing.sha256().hashString(String.join("|", values(rules)), StandardCharsets.UTF_8).toString();
    }

    private List<String> values(CashBonusSettingsVo rules) {
        return List.of(
                SettingKeys.CASH_BONUS_AMOUNT.format(rules.getRewardAmount()),
                SettingKeys.CASH_BONUS_ENABLED.format(rules.isEnabled()),
                SettingKeys.CASH_BONUS_FINAL_INVITE_COUNT.format(rules.getFinalInviteCount()),
                SettingKeys.CASH_BONUS_FINAL_VIP_LEVEL.format(rules.getFinalVipLevel()),
                SettingKeys.CASH_BONUS_INVITE_COUNT.format(rules.getInviteCount()),
                SettingKeys.CASH_BONUS_INVITE_VIP_LEVEL.format(rules.getInviteVipLevel()),
                SettingKeys.CASH_BONUS_REFERRAL_TIER.format(rules.getRequiredReferralTier()),
                SettingKeys.CASH_BONUS_VIP_LEVEL.format(rules.getRequiredVipLevel()));
    }
}
