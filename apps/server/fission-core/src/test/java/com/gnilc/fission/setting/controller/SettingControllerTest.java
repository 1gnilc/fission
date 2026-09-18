package com.gnilc.fission.setting.controller;

import com.gnilc.fission.setting.entity.vo.ReferralLevelSettingVo;
import com.gnilc.fission.setting.entity.vo.WithdrawalSettingVo;
import com.gnilc.fission.setting.entity.vo.WorkSettingVo;
import com.gnilc.fission.setting.service.SettingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.EnumSet;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 验证财务、工作配置的独立查询入口和整组更新载荷，不混淆配置所属职责。 */
class SettingControllerTest {
    private final SettingService settings = mock(SettingService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new SettingController(settings))
                .build();
    }

    @Test
    void financeSettingRoutesExposeTypedGroupsAndDelegateWholeUpdates() throws Exception {
        WithdrawalSettingVo withdrawal = new WithdrawalSettingVo();
        withdrawal.setFeeRate(new java.math.BigDecimal("1.50"));
        withdrawal.setMinAmount(new BigDecimal("1000.000000"));
        withdrawal.setMaxAmount(new BigDecimal("5000.000000"));
        withdrawal.setSubmissionWindowEnabled(true);
        withdrawal.setSubmissionWeekdays(EnumSet.range(
                DayOfWeek.MONDAY, DayOfWeek.FRIDAY));
        withdrawal.setSubmissionStart("09:00");
        withdrawal.setSubmissionEnd("18:30");
        withdrawal.setSubmissionTimeZone("Africa/Lagos");
        when(settings.getWithdrawalSetting()).thenReturn(withdrawal);
        ReferralLevelSettingVo referral = new ReferralLevelSettingVo();
        referral.setLevel1Rate(new java.math.BigDecimal("10.00"));
        when(settings.getReferralLevelSetting()).thenReturn(referral);

        mvc.perform(post("/setting/withdrawal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.submissionEnd").value("18:30"));
        mvc.perform(post("/setting/referral-level"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.level1Rate").value("10.00"));
        mvc.perform(post("/setting/withdrawal/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"feeRate":"1.50","minAmount":"1000.00",
                                 "maxAmount":"5000.00","submissionWindowEnabled":true,
                                 "submissionWeekdays":["MONDAY","TUESDAY","WEDNESDAY",
                                 "THURSDAY","FRIDAY"],"submissionStart":"09:00",
                                 "submissionEnd":"18:30","submissionTimeZone":"Africa/Lagos"}
                                """))
                .andExpect(status().isOk());

        verify(settings).updateWithdrawalSetting(
                org.mockito.ArgumentMatchers.argThat(value ->
                        "18:30".equals(value.getSubmissionEnd())));
    }

    @Test
    void workSettingHasAnIndependentQueryAndUpdateContract() throws Exception {
        WorkSettingVo work = new WorkSettingVo();
        work.setAllowedWeekdays(EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.SATURDAY));
        work.setTimeZone("Africa/Lagos");
        when(settings.getWorkSetting()).thenReturn(work);

        mvc.perform(post("/setting/work"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.allowedWeekdays[0]").value("MONDAY"))
                .andExpect(jsonPath("$.data.timeZone").value("Africa/Lagos"));
        mvc.perform(post("/setting/work/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"allowedWeekdays":["MONDAY","SATURDAY"],
                                 "timeZone":"America/New_York"}
                                """))
                .andExpect(status().isOk());

        verify(settings).updateWorkSetting(org.mockito.ArgumentMatchers.argThat(value ->
                "America/New_York".equals(value.getTimeZone())
                        && value.getAllowedWeekdays().equals(EnumSet.of(
                        DayOfWeek.MONDAY, DayOfWeek.SATURDAY))));
    }

}
