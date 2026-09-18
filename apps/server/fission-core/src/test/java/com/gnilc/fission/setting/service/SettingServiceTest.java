package com.gnilc.fission.setting.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.admin.entity.bo.AdminBo;
import com.gnilc.fission.admin.service.AdminService;
import com.gnilc.fission.context.UserContextService;
import com.gnilc.fission.setting.SettingKeys;
import com.gnilc.fission.setting.dao.SettingDao;
import com.gnilc.fission.setting.dao.SettingLogDao;
import com.gnilc.fission.setting.entity.bo.SettingBo;
import com.gnilc.fission.setting.entity.bo.SettingLogBo;
import com.gnilc.fission.setting.entity.dto.CustomerSupportSettingsDto;
import com.gnilc.fission.setting.entity.dto.RegSettingDto;
import com.gnilc.fission.setting.entity.dto.PaymentSettingDto;
import com.gnilc.fission.setting.entity.dto.SettingLogPageDto;
import com.gnilc.fission.setting.entity.dto.ReferralLevelSettingDto;
import com.gnilc.fission.setting.entity.dto.WithdrawalSettingDto;
import com.gnilc.fission.setting.entity.dto.WorkSettingDto;
import com.gnilc.fission.setting.entity.vo.RegSettingVo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.ArgumentCaptor;

/** 隔离持久化验证规范配置、可选缺失与必需配置故障、整组加锁更新及仅记录实际变化。 */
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
        I18nMessageService messages = new I18nMessageService(source, "en-US");
        SettingChangeApplication settingChangeApplication = new SettingChangeApplication(
                settingDao,
                settingLogDao,
                adminService,
                userContextService,
                messages);
        settings = new SettingService(
                settingDao,
                settingLogDao,
                settingChangeApplication,
                messages);
    }

    @Test
    void updateRegSettingAcceptsCommonDecimalInputAndPersistsCanonicalValue() {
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
        dto.setRegGiftAmount("12.5000");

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
    void regSettingReadDefaultsMissingNormalCountryCodesToAnEmptyCollection() {
        when(settingDao.selectById(SettingKeys.REG_GIFT_AMOUNT.getName()))
                .thenReturn(setting("25.00"));
        when(settingDao.selectById(SettingKeys.NORMAL_REGISTRATION_COUNTRY_CODES.getName()))
                .thenReturn(null);

        RegSettingVo result = settings.getRegSetting();

        assertThat(result.getRegGiftAmount()).isEqualByComparingTo("25.00");
        assertThat(result.getNormalRegistrationCountryCodes()).isEmpty();
    }

    @Test
    void regSettingUpdateNormalizesAndCreatesNormalCountryCodesWithAudit() {
        SettingBo gift = setting("25.00");
        when(settingDao.selectByNameForUpdate(SettingKeys.REG_GIFT_AMOUNT.getName()))
                .thenReturn(gift);
        when(settingDao.selectByNameForUpdate(
                SettingKeys.NORMAL_REGISTRATION_COUNTRY_CODES.getName()))
                .thenReturn(null);
        when(settingDao.insert(any(SettingBo.class))).thenReturn(1);
        when(settingLogDao.insert(any(SettingLogBo.class))).thenReturn(1);
        when(userContextService.getUserId()).thenReturn(84L);
        AdminBo admin = new AdminBo();
        admin.setId(7L);
        when(adminService.getAdminByUserId(84L)).thenReturn(admin);
        RegSettingDto dto = new RegSettingDto();
        dto.setRegGiftAmount("25.00");
        dto.setNormalRegistrationCountryCodes(List.of("ng", "US", "Ng"));

        settings.updateRegSetting(dto);

        verify(settingDao).insert(argThat((SettingBo setting) ->
                SettingKeys.NORMAL_REGISTRATION_COUNTRY_CODES.getName()
                        .equals(setting.getName())
                        && "[\"NG\",\"US\"]".equals(setting.getValue())));
        verify(settingDao, never()).updateById(gift);
        verify(settingLogDao).insert(argThat((SettingLogBo log) ->
                SettingKeys.NORMAL_REGISTRATION_COUNTRY_CODES.getName()
                        .equals(log.getName())
                        && "[]".equals(log.getOldValue())
                        && "[\"NG\",\"US\"]".equals(log.getNewValue())));
    }

    @Test
    void regSettingUpdateRejectsInvalidCountryCodesBeforeLockingRows() {
        RegSettingDto dto = new RegSettingDto();
        dto.setRegGiftAmount("25.00");
        dto.setNormalRegistrationCountryCodes(List.of("NGA"));

        assertThatThrownBy(() -> settings.updateRegSetting(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter unique two-letter country or region codes.");

        verify(settingDao, never()).selectByNameForUpdate(any());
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

    @Test
    void firstPaymentSettingSaveCreatesTheRegisteredKeyAndAuditsNullOldValue() {
        when(settingDao.selectByNameForUpdate(
                SettingKeys.PAYMENT_REDIRECT_ORIGINS.getName())).thenReturn(null);
        when(settingDao.insert(any(SettingBo.class))).thenReturn(1);
        when(userContextService.getUserId()).thenReturn(84L);
        AdminBo admin = new AdminBo();
        admin.setId(7L);
        when(adminService.getAdminByUserId(84L)).thenReturn(admin);
        when(settingLogDao.insert(any(SettingLogBo.class))).thenReturn(1);
        PaymentSettingDto dto = new PaymentSettingDto();
        dto.setRedirectOrigins("https://mobile.example.com,http://localhost:6088");

        settings.updatePaymentSetting(dto);

        ArgumentCaptor<SettingBo> settingCaptor = ArgumentCaptor.forClass(SettingBo.class);
        verify(settingDao).insert(settingCaptor.capture());
        assertThat(settingCaptor.getValue().getName()).isEqualTo("PAYMENT_REDIRECT_ORIGINS");
        assertThat(settingCaptor.getValue().getValue())
                .isEqualTo("https://mobile.example.com,http://localhost:6088");
        ArgumentCaptor<SettingLogBo> logCaptor = ArgumentCaptor.forClass(SettingLogBo.class);
        verify(settingLogDao).insert(logCaptor.capture());
        assertThat(logCaptor.getValue().getOldValue()).isNull();
        assertThat(logCaptor.getValue().getNewValue())
                .isEqualTo("https://mobile.example.com,http://localhost:6088");
    }

    @Test
    void paymentSettingQueryRepresentsMissingConfigurationWithoutFallback() {
        when(settingDao.selectById(SettingKeys.PAYMENT_REDIRECT_ORIGINS.getName()))
                .thenReturn(null);

        assertThat(settings.getPaymentSetting().getRedirectOrigins()).isNull();
    }

    @Test
    void referralLevelRatesUpdateAtomicallyAndLogOnlyChangedValues() {
        SettingBo l1 = setting("REFERRAL_LEVEL_REWARD_L1_RATE", "10.00");
        SettingBo l2 = setting("REFERRAL_LEVEL_REWARD_L2_RATE", "2.00");
        SettingBo l3 = setting("REFERRAL_LEVEL_REWARD_L3_RATE", "1.00");
        when(settingDao.selectByNameForUpdate(l1.getName())).thenReturn(l1);
        when(settingDao.selectByNameForUpdate(l2.getName())).thenReturn(l2);
        when(settingDao.selectByNameForUpdate(l3.getName())).thenReturn(l3);
        when(settingDao.updateById(any(SettingBo.class))).thenReturn(1);
        when(settingLogDao.insert(any(SettingLogBo.class))).thenReturn(1);
        when(userContextService.getUserId()).thenReturn(84L);
        AdminBo admin = new AdminBo();
        admin.setId(7L);
        when(adminService.getAdminByUserId(84L)).thenReturn(admin);
        ReferralLevelSettingDto dto = new ReferralLevelSettingDto();
        dto.setLevel1Rate("11.00");
        dto.setLevel2Rate("2.00");
        dto.setLevel3Rate("1.50");

        settings.updateReferralLevelSetting(dto);

        assertThat(l1.getValue()).isEqualTo("11.00");
        assertThat(l2.getValue()).isEqualTo("2.00");
        assertThat(l3.getValue()).isEqualTo("1.50");
        verify(settingLogDao, org.mockito.Mockito.times(2))
                .insert(any(SettingLogBo.class));
    }

    @Test
    void referralLevelRatesAcceptCommonDecimalFormsAndStoreCanonicalValues() {
        SettingBo l1 = setting("REFERRAL_LEVEL_REWARD_L1_RATE", "10.00");
        SettingBo l2 = setting("REFERRAL_LEVEL_REWARD_L2_RATE", "2.00");
        SettingBo l3 = setting("REFERRAL_LEVEL_REWARD_L3_RATE", "1.00");
        when(settingDao.selectByNameForUpdate(l1.getName())).thenReturn(l1);
        when(settingDao.selectByNameForUpdate(l2.getName())).thenReturn(l2);
        when(settingDao.selectByNameForUpdate(l3.getName())).thenReturn(l3);
        when(settingDao.updateById(any(SettingBo.class))).thenReturn(1);
        when(settingLogDao.insert(any(SettingLogBo.class))).thenReturn(1);
        when(userContextService.getUserId()).thenReturn(84L);
        AdminBo admin = new AdminBo();
        admin.setId(7L);
        when(adminService.getAdminByUserId(84L)).thenReturn(admin);
        ReferralLevelSettingDto dto = new ReferralLevelSettingDto();
        dto.setLevel1Rate("25");
        dto.setLevel2Rate("25.1");
        dto.setLevel3Rate("25.110000");

        settings.updateReferralLevelSetting(dto);

        assertThat(l1.getValue()).isEqualTo("25.00");
        assertThat(l2.getValue()).isEqualTo("25.10");
        assertThat(l3.getValue()).isEqualTo("25.11");
    }

    @Test
    void withdrawalSettingAllowsRangesThatExcludeExistingAmountOptions() {
        stubWithdrawalSettings();
        when(settingDao.updateById(any(SettingBo.class))).thenReturn(1);
        when(settingLogDao.insert(any(SettingLogBo.class))).thenReturn(1);
        when(userContextService.getUserId()).thenReturn(84L);
        AdminBo admin = new AdminBo();
        admin.setId(7L);
        when(adminService.getAdminByUserId(84L)).thenReturn(admin);
        WithdrawalSettingDto dto = withdrawalSetting();
        dto.setMaxAmount("4000.00");

        settings.updateWithdrawalSetting(dto);

        verify(settingDao).updateById(argThat((SettingBo setting) ->
                "WITHDRAWAL_MAX_AMOUNT".equals(setting.getName())
                        && "4000".equals(setting.getValue())));
        verify(settingLogDao).insert(any(SettingLogBo.class));
    }

    @Test
    void customerSupportReadReturnsTheOptionalBotLinkUnchanged() {
        when(settingDao.selectById(SettingKeys.TELEGRAM_SUPPORT_LINK.getName()))
                .thenReturn(setting(SettingKeys.TELEGRAM_SUPPORT_LINK.getName(),
                        "https://t.me/SupportCaseSensitive"));
        when(settingDao.selectById(SettingKeys.TELEGRAM_CHANNEL_LINK.getName()))
                .thenReturn(null);
        when(settingDao.selectById(SettingKeys.TELEGRAM_BOT_LINK.getName()))
                .thenReturn(setting(SettingKeys.TELEGRAM_BOT_LINK.getName(),
                        "https://t.me/QualitySupportBot"));
        when(settingDao.selectById(SettingKeys.SUPPORT_HOURS.getName()))
                .thenReturn(setting(SettingKeys.SUPPORT_HOURS.getName(),
                        " Mon–Fri 09:00–18:00 "));

        var result = settings.getCustomerSupportSettings();

        assertThat(result.getTelegramSupportLink())
                .isEqualTo("https://t.me/SupportCaseSensitive");
        assertThat(result.getTelegramChannelLink()).isNull();
        assertThat(result.getTelegramBotLink()).isEqualTo("https://t.me/QualitySupportBot");
        assertThat(result.getSupportHours()).isEqualTo(" Mon–Fri 09:00–18:00 ");
    }

    @Test
    void customerSupportUpdatePreservesValidatedStringsAndAuditsEachChange() {
        SettingBo channel = setting(
                SettingKeys.TELEGRAM_CHANNEL_LINK.getName(),
                "https://t.me/old_channel");
        SettingBo hours = setting(SettingKeys.SUPPORT_HOURS.getName(), "Old hours");
        when(settingDao.selectByNameForUpdate(any())).thenAnswer(invocation -> switch (
                invocation.<String>getArgument(0)) {
            case "TELEGRAM_SUPPORT_LINK" -> null;
            case "TELEGRAM_CHANNEL_LINK" -> channel;
            case "TELEGRAM_BOT_LINK" -> null;
            case "SUPPORT_HOURS" -> hours;
            default -> throw new AssertionError("Unexpected Setting name");
        });
        AdminBo admin = new AdminBo();
        admin.setId(7L);
        when(userContextService.getUserId()).thenReturn(84L);
        when(adminService.getAdminByUserId(84L)).thenReturn(admin);
        when(settingDao.insert(any(SettingBo.class))).thenReturn(1);
        when(settingDao.updateById(any(SettingBo.class))).thenReturn(1);
        when(settingLogDao.insert(any(SettingLogBo.class))).thenReturn(1);
        CustomerSupportSettingsDto dto = new CustomerSupportSettingsDto();
        dto.setTelegramSupportLink("https://t.me/SupportCaseSensitive");
        dto.setTelegramChannelLink("https://t.me/New_Channel");
        dto.setTelegramBotLink("https://t.me/QualitySupportBot");
        dto.setSupportHours(" Mon–Fri 09:00–18:00 ");

        settings.updateCustomerSupportSettings(dto);

        verify(settingDao).insert(argThat((SettingBo setting) ->
                SettingKeys.TELEGRAM_SUPPORT_LINK.getName().equals(setting.getName())
                        && dto.getTelegramSupportLink().equals(setting.getValue())));
        verify(settingDao).insert(argThat((SettingBo setting) ->
                SettingKeys.TELEGRAM_BOT_LINK.getName().equals(setting.getName())
                        && dto.getTelegramBotLink().equals(setting.getValue())));
        assertThat(channel.getValue()).isEqualTo(dto.getTelegramChannelLink());
        assertThat(hours.getValue()).isEqualTo(dto.getSupportHours());
        verify(settingLogDao, times(4)).insert(any(SettingLogBo.class));
    }

    @Test
    void customerSupportUpdateRejectsNonTelegramLinksBeforeLockingRows() {
        CustomerSupportSettingsDto dto = new CustomerSupportSettingsDto();
        dto.setTelegramSupportLink("https://example.com/support");
        dto.setSupportHours("Always open");

        assertThatThrownBy(() -> settings.updateCustomerSupportSettings(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Telegram links must use HTTPS on t.me with a destination path "
                        + "and no credentials or custom port.");

        verify(settingDao, never()).selectByNameForUpdate(any());
    }

    @Test
    void customerSupportUpdateRejectsNonTelegramBotLinksBeforeLockingRows() {
        CustomerSupportSettingsDto dto = new CustomerSupportSettingsDto();
        dto.setTelegramBotLink("https://example.com/support-bot");
        dto.setSupportHours("Always open");

        assertThatThrownBy(() -> settings.updateCustomerSupportSettings(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Telegram links must use HTTPS on t.me with a destination path "
                        + "and no credentials or custom port.");

        verify(settingDao, never()).selectByNameForUpdate(any());
    }

    @Test
    void customerSupportUpdateRejectsWhitespaceOnlySupportHoursWithoutWriting() {
        CustomerSupportSettingsDto dto = customerSupportSettings(null, null, " \t\n ");

        assertThatThrownBy(() -> settings.updateCustomerSupportSettings(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Support Hours must be a non-empty display string.");

        verify(settingDao, never()).selectByNameForUpdate(any());
        verify(settingDao, never()).insert(any(SettingBo.class));
        verify(settingDao, never()).updateById(any(SettingBo.class));
        verify(settingLogDao, never()).insert(any(SettingLogBo.class));
    }

    @Test
    void withdrawalSettingUpdatesTheGroupAndLogsOnlyChangedValues() {
        stubWithdrawalSettings();
        when(settingDao.updateById(any(SettingBo.class))).thenReturn(1);
        when(settingLogDao.insert(any(SettingLogBo.class))).thenReturn(1);
        when(userContextService.getUserId()).thenReturn(84L);
        AdminBo admin = new AdminBo();
        admin.setId(7L);
        when(adminService.getAdminByUserId(84L)).thenReturn(admin);
        WithdrawalSettingDto dto = withdrawalSetting();
        dto.setFeeRate("1.50");
        dto.setSubmissionEnd("18:30");

        settings.updateWithdrawalSetting(dto);

        ArgumentCaptor<SettingBo> settingCaptor = ArgumentCaptor.forClass(SettingBo.class);
        verify(settingDao, times(2)).updateById(settingCaptor.capture());
        assertThat(settingCaptor.getAllValues())
                .extracting(SettingBo::getName, SettingBo::getValue)
                .containsExactly(
                        tuple("WITHDRAWAL_FEE_RATE", "1.50"),
                        tuple("WITHDRAWAL_SUBMISSION_END_TIME", "18:30"));

        ArgumentCaptor<SettingLogBo> logCaptor = ArgumentCaptor.forClass(SettingLogBo.class);
        verify(settingLogDao, times(2)).insert(logCaptor.capture());
        assertThat(logCaptor.getAllValues())
                .extracting(
                        SettingLogBo::getName,
                        SettingLogBo::getOldValue,
                        SettingLogBo::getNewValue,
                        SettingLogBo::getAdminId)
                .containsExactly(
                        tuple("WITHDRAWAL_FEE_RATE", "0.00", "1.50", 7L),
                        tuple("WITHDRAWAL_SUBMISSION_END_TIME", "12:00", "18:30", 7L));
    }

    @Test
    void withdrawalSettingAcceptsZeroFractionFormsAndStoresWholeUnits() {
        stubWithdrawalSettings();
        when(settingDao.updateById(any(SettingBo.class))).thenReturn(1);
        when(settingLogDao.insert(any(SettingLogBo.class))).thenReturn(1);
        when(userContextService.getUserId()).thenReturn(84L);
        AdminBo admin = new AdminBo();
        admin.setId(7L);
        when(adminService.getAdminByUserId(84L)).thenReturn(admin);
        WithdrawalSettingDto dto = withdrawalSetting();
        dto.setFeeRate("25");
        dto.setMinAmount("25.000000");
        dto.setMaxAmount("1000000.00");

        settings.updateWithdrawalSetting(dto);

        verify(settingDao).updateById(argThat((SettingBo setting) ->
                "WITHDRAWAL_FEE_RATE".equals(setting.getName())
                        && "25.00".equals(setting.getValue())));
        verify(settingDao).updateById(argThat((SettingBo setting) ->
                "WITHDRAWAL_MIN_AMOUNT".equals(setting.getName())
                        && "25".equals(setting.getValue())));
    }

    @Test
    void withdrawalSettingRejectsFractionalAmountBoundsBeforeWriting() {
        WithdrawalSettingDto dto = withdrawalSetting();
        dto.setMinAmount("1000.01");

        assertThatThrownBy(() -> settings.updateWithdrawalSetting(dto))
                .isInstanceOf(InvalidArgumentException.class);

        verify(settingDao, never()).selectByNameForUpdate(any());
    }

    @Test
    void workSettingAllowsAnEmptyWeekdaySetAndUpdatesItsTimeZoneAtomically() {
        when(settingDao.selectByNameForUpdate("WORK_SCHEDULE_WEEKDAYS"))
                .thenReturn(setting("WORK_SCHEDULE_WEEKDAYS",
                        "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY"));
        when(settingDao.selectByNameForUpdate("WORK_SCHEDULE_TIME_ZONE"))
                .thenReturn(setting("WORK_SCHEDULE_TIME_ZONE", "Africa/Lagos"));
        when(settingDao.updateById(any(SettingBo.class))).thenReturn(1);
        when(settingLogDao.insert(any(SettingLogBo.class))).thenReturn(1);
        when(userContextService.getUserId()).thenReturn(84L);
        AdminBo admin = new AdminBo();
        admin.setId(7L);
        when(adminService.getAdminByUserId(84L)).thenReturn(admin);
        WorkSettingDto dto = new WorkSettingDto();
        dto.setAllowedWeekdays(EnumSet.noneOf(DayOfWeek.class));
        dto.setTimeZone("America/New_York");

        settings.updateWorkSetting(dto);

        verify(settingDao, times(2)).updateById(any(SettingBo.class));
        verify(settingLogDao, times(2)).insert(any(SettingLogBo.class));
    }

    @Test
    void customerSupportUpdateAcceptsExactly4000SupportHourCodePoints() {
        String supportHours = "😀".repeat(4000);
        when(settingDao.selectByNameForUpdate(any())).thenAnswer(invocation -> switch (
                invocation.<String>getArgument(0)) {
            case "SUPPORT_HOURS" -> setting(SettingKeys.SUPPORT_HOURS.getName(), supportHours);
            case "TELEGRAM_SUPPORT_LINK", "TELEGRAM_CHANNEL_LINK", "TELEGRAM_BOT_LINK" -> null;
            default -> throw new AssertionError("Unexpected Setting name");
        });
        CustomerSupportSettingsDto dto = customerSupportSettings(null, null, supportHours);

        assertThatCode(() -> settings.updateCustomerSupportSettings(dto))
                .doesNotThrowAnyException();

        verify(settingDao, never()).insert(any(SettingBo.class));
        verify(settingDao, never()).updateById(any(SettingBo.class));
        verify(settingLogDao, never()).insert(any(SettingLogBo.class));
    }

    @Test
    void customerSupportUpdateRejects4001SupportHourCodePointsWithoutWriting() {
        CustomerSupportSettingsDto dto = customerSupportSettings(
                null,
                null,
                "😀".repeat(4001));

        assertThatThrownBy(() -> settings.updateCustomerSupportSettings(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Support Hours must be a non-empty display string.");

        verify(settingDao, never()).selectByNameForUpdate(any());
        verify(settingDao, never()).insert(any(SettingBo.class));
        verify(settingDao, never()).updateById(any(SettingBo.class));
        verify(settingLogDao, never()).insert(any(SettingLogBo.class));
    }

    @Test
    void customerSupportUpdateAcceptsExactly4000TelegramLinkCodePoints() {
        String telegramLink = "https://t.me/" + "a".repeat(3987);
        when(settingDao.selectByNameForUpdate(any())).thenAnswer(invocation -> switch (
                invocation.<String>getArgument(0)) {
            case "TELEGRAM_SUPPORT_LINK" -> setting(
                    SettingKeys.TELEGRAM_SUPPORT_LINK.getName(), telegramLink);
            case "TELEGRAM_CHANNEL_LINK" -> null;
            case "TELEGRAM_BOT_LINK" -> null;
            case "SUPPORT_HOURS" -> setting(SettingKeys.SUPPORT_HOURS.getName(), "Always open");
            default -> throw new AssertionError("Unexpected Setting name");
        });
        CustomerSupportSettingsDto dto = customerSupportSettings(
                telegramLink,
                null,
                "Always open");

        assertThatCode(() -> settings.updateCustomerSupportSettings(dto))
                .doesNotThrowAnyException();

        verify(settingDao, never()).insert(any(SettingBo.class));
        verify(settingDao, never()).updateById(any(SettingBo.class));
        verify(settingLogDao, never()).insert(any(SettingLogBo.class));
    }

    @Test
    void customerSupportUpdateRejects4001TelegramLinkCodePointsWithoutWriting() {
        CustomerSupportSettingsDto dto = customerSupportSettings(
                "https://t.me/" + "a".repeat(3988),
                null,
                "Always open");

        assertThatThrownBy(() -> settings.updateCustomerSupportSettings(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Telegram links must use HTTPS on t.me with a destination path "
                        + "and no credentials or custom port.");

        verify(settingDao, never()).selectByNameForUpdate(any());
        verify(settingDao, never()).insert(any(SettingBo.class));
        verify(settingDao, never()).updateById(any(SettingBo.class));
        verify(settingLogDao, never()).insert(any(SettingLogBo.class));
    }

    @SuppressWarnings("unchecked")
    @Test
    void settingLogQueryRejectsUnknownNamesAndReversedClosedRanges() {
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
        invalidRange.setCreateTimeTo(Instant.parse("2026-08-11T09:59:59Z"));
        assertThatThrownBy(() -> settings.getSettingLogPage(invalidRange))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Start time must not be after end time.");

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

    @SuppressWarnings("unchecked")
    @Test
    void settingLogQueryAcceptsEqualClosedRangeBounds() {
        SettingLogPageDto query = new SettingLogPageDto();
        Instant boundary = Instant.parse("2026-08-11T10:00:00Z");
        query.setCreateTimeFrom(boundary);
        query.setCreateTimeTo(boundary);
        when(settingLogDao.selectPage(any(IPage.class), any(Wrapper.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(settings.getSettingLogPage(query).getList()).isEmpty();

        verify(settingLogDao).selectPage(any(IPage.class), any(Wrapper.class));
    }

    private SettingBo setting(String value) {
        return setting(SettingKeys.REG_GIFT_AMOUNT.getName(), value);
    }

    private CustomerSupportSettingsDto customerSupportSettings(
            String supportLink,
            String channelLink,
            String supportHours) {
        CustomerSupportSettingsDto result = new CustomerSupportSettingsDto();
        result.setTelegramSupportLink(supportLink);
        result.setTelegramChannelLink(channelLink);
        result.setSupportHours(supportHours);
        return result;
    }

    private SettingBo setting(String name, String value) {
        SettingBo setting = new SettingBo();
        setting.setName(name);
        setting.setValue(value);
        return setting;
    }

    private void stubWithdrawalSettings() {
        when(settingDao.selectByNameForUpdate("WITHDRAWAL_FEE_RATE"))
                .thenReturn(setting("WITHDRAWAL_FEE_RATE", "0.00"));
        when(settingDao.selectByNameForUpdate("WITHDRAWAL_MIN_AMOUNT"))
                .thenReturn(setting("WITHDRAWAL_MIN_AMOUNT", "1000"));
        when(settingDao.selectByNameForUpdate("WITHDRAWAL_MAX_AMOUNT"))
                .thenReturn(setting("WITHDRAWAL_MAX_AMOUNT", "1000000"));
        when(settingDao.selectByNameForUpdate("WITHDRAWAL_SUBMISSION_WINDOW_ENABLED"))
                .thenReturn(setting("WITHDRAWAL_SUBMISSION_WINDOW_ENABLED", "true"));
        when(settingDao.selectByNameForUpdate("WITHDRAWAL_SUBMISSION_WEEKDAYS"))
                .thenReturn(setting("WITHDRAWAL_SUBMISSION_WEEKDAYS",
                        "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY"));
        when(settingDao.selectByNameForUpdate("WITHDRAWAL_SUBMISSION_START_TIME"))
                .thenReturn(setting("WITHDRAWAL_SUBMISSION_START_TIME", "09:00"));
        when(settingDao.selectByNameForUpdate("WITHDRAWAL_SUBMISSION_END_TIME"))
                .thenReturn(setting("WITHDRAWAL_SUBMISSION_END_TIME", "12:00"));
        when(settingDao.selectByNameForUpdate("WITHDRAWAL_SUBMISSION_TIME_ZONE"))
                .thenReturn(setting("WITHDRAWAL_SUBMISSION_TIME_ZONE", "Africa/Lagos"));
    }

    private WithdrawalSettingDto withdrawalSetting() {
        WithdrawalSettingDto dto = new WithdrawalSettingDto();
        dto.setFeeRate("0.00");
        dto.setMinAmount("1000.00");
        dto.setMaxAmount("1000000.00");
        dto.setSubmissionWindowEnabled(true);
        dto.setSubmissionWeekdays(EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY));
        dto.setSubmissionStart("09:00");
        dto.setSubmissionEnd("12:00");
        dto.setSubmissionTimeZone("Africa/Lagos");
        return dto;
    }
}
