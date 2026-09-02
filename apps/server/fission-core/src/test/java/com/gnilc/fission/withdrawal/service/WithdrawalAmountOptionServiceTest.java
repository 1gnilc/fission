package com.gnilc.fission.withdrawal.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.setting.service.SettingService;
import com.gnilc.fission.setting.service.WithdrawalSubmissionWindow;
import com.gnilc.fission.setting.service.WithdrawalSettings;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAmountOptionBo;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalAmountOptionDto;
import com.gnilc.fission.withdrawal.service.impl.WithdrawalAmountOptionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WithdrawalAmountOptionServiceTest {
    private final SettingService settingService = mock(SettingService.class);
    private WithdrawalAmountOptionServiceImpl withdrawalAmountOptionService;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        withdrawalAmountOptionService = spy(new WithdrawalAmountOptionServiceImpl(
                settingService, new I18nMessageService(source, "en-US")));
        when(settingService.getWithdrawalSettings()).thenReturn(new WithdrawalSettings(
                new BigDecimal("1.00"),
                new BigDecimal("1000.00"),
                new BigDecimal("5000.00"),
                new WithdrawalSubmissionWindow(
                        true,
                        EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                        LocalTime.of(9, 0),
                        LocalTime.of(12, 0),
                        ZoneId.of("Africa/Lagos"))));
        doReturn(0L).when(withdrawalAmountOptionService).count(any());
    }

    @Test
    void createPersistsOnlyCanonicalAmountsInsideTheCommittedRange() {
        doAnswer(invocation -> {
            WithdrawalAmountOptionBo option = invocation.getArgument(0);
            option.setId(7L);
            return true;
        }).when(withdrawalAmountOptionService).save(any(WithdrawalAmountOptionBo.class));
        WithdrawalAmountOptionDto dto = new WithdrawalAmountOptionDto();
        dto.setAmount("3000.00");

        assertThat(withdrawalAmountOptionService.create(dto)).isEqualTo(7L);
        verify(withdrawalAmountOptionService).save(org.mockito.ArgumentMatchers.argThat(option ->
                new BigDecimal("3000").equals(option.getAmount())));

        dto.setAmount("3000.00000");
        assertThat(withdrawalAmountOptionService.create(dto)).isEqualTo(7L);
        dto.setAmount("3000.01");
        assertThatThrownBy(() -> withdrawalAmountOptionService.create(dto))
                .isInstanceOf(InvalidArgumentException.class);
        dto.setAmount("6000.00");
        assertThatThrownBy(() -> withdrawalAmountOptionService.create(dto))
                .isInstanceOf(InvalidArgumentException.class);
    }

    @Test
    void listAndRemovalUseAscendingPhysicalResources() {
        WithdrawalAmountOptionBo low = option(1L, "1000.00");
        WithdrawalAmountOptionBo high = option(2L, "3000.00");
        doReturn(List.of(low, high)).when(withdrawalAmountOptionService).list(any(Wrapper.class));
        doReturn(low).when(withdrawalAmountOptionService).getById(1L);
        doReturn(true).when(withdrawalAmountOptionService).removeById(1L);

        assertThat(withdrawalAmountOptionService.getList())
                .extracting(value -> value.getAmount())
                .containsExactly(
                        new BigDecimal("1000.00"),
                        new BigDecimal("3000.00"));
        withdrawalAmountOptionService.remove(1L);

        verify(withdrawalAmountOptionService).removeById(1L);
    }

    private WithdrawalAmountOptionBo option(Long id, String amount) {
        WithdrawalAmountOptionBo option = new WithdrawalAmountOptionBo();
        option.setId(id);
        option.setAmount(new BigDecimal(amount));
        return option;
    }
}
