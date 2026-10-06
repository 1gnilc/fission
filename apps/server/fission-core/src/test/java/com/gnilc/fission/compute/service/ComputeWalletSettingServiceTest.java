package com.gnilc.fission.compute.service;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.compute.entity.ComputeWalletEarningTier;
import com.gnilc.fission.compute.entity.dto.ComputeWalletSettingDto;
import com.gnilc.fission.setting.service.SettingService;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import java.util.stream.IntStream;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
class ComputeWalletSettingServiceTest {
    @Test void oversizedTiersFailBeforeWritingSettings() {
        SettingService store = mock(SettingService.class);
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages"); source.setDefaultEncoding("UTF-8");
        ComputeWalletSettingService settings = new ComputeWalletSettingService(store, new I18nMessageService(source, "en-US"));
        ComputeWalletSettingDto dto = new ComputeWalletSettingDto();
        dto.setEarningTiers(IntStream.range(0, 100).mapToObj(index -> new ComputeWalletEarningTier(Integer.toString(index), "1.00")).toList());
        assertThatThrownBy(() -> settings.updateComputeWalletSetting(dto)).isInstanceOf(InvalidArgumentException.class)
                .hasMessage("The tier configuration is too large. Remove some tiers and try again.");
        verifyNoInteractions(store);
    }
}
