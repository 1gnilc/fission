package com.gnilc.novum.setting.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.admin.entity.bo.AdminBo;
import com.gnilc.novum.admin.service.AdminService;
import com.gnilc.novum.context.UserContextService;
import com.gnilc.novum.setting.SettingKeys;
import com.gnilc.novum.setting.dao.SettingDao;
import com.gnilc.novum.setting.dao.SettingLogDao;
import com.gnilc.novum.setting.entity.bo.SettingBo;
import com.gnilc.novum.setting.entity.bo.SettingLogBo;
import com.gnilc.novum.setting.entity.dto.RegSettingDto;
import com.gnilc.novum.setting.entity.dto.SettingLogPageDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SettingServiceTest {
    private final SettingDao settingDao = mock(SettingDao.class);
    private final SettingLogDao settingLogDao = mock(SettingLogDao.class);
    private final AdminService adminService = mock(AdminService.class);
    private final UserContextService userContextService = mock(UserContextService.class);
    private SettingService settings;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        settings = new SettingService(
                settingDao,
                settingLogDao,
                adminService,
                userContextService,
                new I18nMessageService(source, "en-US"));
    }

    @Test
    void updateRegSettingPersistsCanonicalInputUnchangedAndOneAuditLog() {
        SettingBo current = setting("0.00");
        AdminBo admin = new AdminBo();
        admin.setId(7L);
        when(settingDao.selectByNameForUpdate(SettingKeys.REG_GIFT_AMOUNT.getName()))
                .thenReturn(current);
        when(userContextService.getUserId()).thenReturn(84L);
        when(adminService.getAdminByUserId(84L)).thenReturn(admin);
        when(settingDao.updateById(current)).thenReturn(1);
        when(settingLogDao.insert(any(SettingLogBo.class))).thenReturn(1);
        RegSettingDto dto = new RegSettingDto();
        dto.setRegGiftAmount("12.50");

        settings.updateRegSetting(dto);

        assertThat(current.getValue()).isEqualTo("12.50");
        verify(settingLogDao).insert(any(SettingLogBo.class));
    }

    @Test
    void unchangedRegSettingDoesNotWriteOrLog() {
        when(settingDao.selectByNameForUpdate(SettingKeys.REG_GIFT_AMOUNT.getName()))
                .thenReturn(setting("12.50"));
        RegSettingDto dto = new RegSettingDto();
        dto.setRegGiftAmount("12.50");

        settings.updateRegSetting(dto);

        verify(settingDao, never()).updateById(any(SettingBo.class));
        verify(settingLogDao, never()).insert(any(SettingLogBo.class));
        verify(userContextService, never()).getUserId();
    }

    @Test
    void typedReadsTreatInvalidStoredValuesAsInternalErrorsAndRejectInvalidInputs() {
        when(settingDao.selectById(SettingKeys.REG_GIFT_AMOUNT.getName()))
                .thenReturn(setting("not-an-amount"));

        assertThatThrownBy(() -> settings.get(SettingKeys.REG_GIFT_AMOUNT))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage("The configured Setting value is invalid.");

        when(settingDao.selectById(SettingKeys.REG_GIFT_AMOUNT.getName()))
                .thenReturn(setting("12.5"));
        assertThatThrownBy(() -> settings.get(SettingKeys.REG_GIFT_AMOUNT))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage("The configured Setting value is invalid.");

        RegSettingDto dto = new RegSettingDto();
        dto.setRegGiftAmount("1.001");
        assertThatThrownBy(() -> settings.updateRegSetting(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid amount with at most two decimal places.");

        dto.setRegGiftAmount("12.5");
        assertThatThrownBy(() -> settings.updateRegSetting(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid amount with at most two decimal places.");

        dto.setRegGiftAmount(" 12.50 ");
        assertThatThrownBy(() -> settings.updateRegSetting(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid amount with at most two decimal places.");
    }

    @Test
    void typedReadsTreatMissingStoredValuesAsInternalErrors() {
        when(settingDao.selectById(SettingKeys.REG_GIFT_AMOUNT.getName()))
                .thenReturn(null);

        assertThatThrownBy(() -> settings.get(SettingKeys.REG_GIFT_AMOUNT))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage("The configured Setting is missing.");
    }

    @SuppressWarnings("unchecked")
    @Test
    void settingLogQueryRejectsUnknownNamesAndInvalidHalfOpenRanges() {
        SettingLogPageDto unknown = new SettingLogPageDto();
        unknown.setName("UNKNOWN");
        assertThatThrownBy(() -> settings.getSettingLogPage(unknown))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("The Setting name is not supported.");

        SettingLogPageDto padded = new SettingLogPageDto();
        padded.setName(" REG_GIFT_AMOUNT ");
        assertThatThrownBy(() -> settings.getSettingLogPage(padded))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("The Setting name is not supported.");

        SettingLogPageDto invalidRange = new SettingLogPageDto();
        invalidRange.setCreateTimeFrom(Instant.parse("2026-08-11T10:00:00Z"));
        invalidRange.setCreateTimeTo(Instant.parse("2026-08-11T10:00:00Z"));
        assertThatThrownBy(() -> settings.getSettingLogPage(invalidRange))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("The creation time range is invalid.");

        SettingLogPageDto valid = new SettingLogPageDto();
        valid.setName("REG_GIFT_AMOUNT");
        valid.setAdminId(7L);
        valid.setCreateTimeFrom(Instant.parse("2026-08-11T10:00:00Z"));
        valid.setCreateTimeTo(Instant.parse("2026-08-11T11:00:00Z"));
        when(settingLogDao.selectPage(any(IPage.class), any(Wrapper.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(settings.getSettingLogPage(valid).getList()).isEmpty();
        verify(settingLogDao).selectPage(any(IPage.class), any(Wrapper.class));
    }

    private SettingBo setting(String value) {
        SettingBo setting = new SettingBo();
        setting.setName(SettingKeys.REG_GIFT_AMOUNT.getName());
        setting.setValue(value);
        return setting;
    }
}
