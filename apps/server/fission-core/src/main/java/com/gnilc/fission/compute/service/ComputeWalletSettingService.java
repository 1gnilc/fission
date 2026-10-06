package com.gnilc.fission.compute.service;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.compute.ComputeWalletSettingKeys;
import com.gnilc.fission.compute.entity.ComputeWalletEarningTier;
import com.gnilc.fission.compute.entity.dto.ComputeWalletSettingDto;
import com.gnilc.fission.compute.entity.vo.ComputeWalletSettingVo;
import com.gnilc.fission.setting.service.SettingService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
@Service
public class ComputeWalletSettingService {
    private final SettingService settings;
    private final I18nMessageService messages;
    public ComputeWalletSettingService(SettingService settings, I18nMessageService messages) { this.settings = settings; this.messages = messages; }
    public List<ComputeWalletEarningTier> getTiers() { return settings.get(ComputeWalletSettingKeys.EARNING_TIERS); }
    public ComputeWalletSettingVo getComputeWalletSetting() {
        ComputeWalletSettingVo result = new ComputeWalletSettingVo();
        result.setEarningTiers(getTiers());
        return result;
    }

    @Transactional
    public void updateComputeWalletSetting(ComputeWalletSettingDto dto) {
        Preconditions.checkArgument(dto != null, messages.get("system.computeWallet.settings.required"));
        String value;
        try {
            value = ComputeWalletSettingKeys.EARNING_TIERS.format(dto.getEarningTiers());
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(messages.get("system.computeWallet.settings.tiers.invalid"), exception);
        }
        Preconditions.checkArgument(value.length() <= 4000,
                messages.get("system.computeWallet.settings.tiers.tooLarge"));
        settings.update(ComputeWalletSettingKeys.EARNING_TIERS, value);
    }

}
