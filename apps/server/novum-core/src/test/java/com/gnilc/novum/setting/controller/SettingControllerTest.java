package com.gnilc.novum.setting.controller;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.novum.setting.entity.vo.ReferralLevelSettingVo;
import com.gnilc.novum.setting.entity.vo.WithdrawalSettingVo;
import com.gnilc.novum.setting.service.SettingService;
import com.gnilc.novum.support.ControllerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SettingControllerTest {
    private final SettingService settings = mock(SettingService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new SettingController(settings))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void financeSettingRoutesExposeTypedGroupsAndDelegateWholeUpdates() throws Exception {
        WithdrawalSettingVo withdrawal = new WithdrawalSettingVo();
        withdrawal.setFeeRate("1.50");
        withdrawal.setMinAmount("1000.00");
        withdrawal.setMaxAmount("5000.00");
        withdrawal.setProcessingStart("09:00");
        withdrawal.setProcessingEnd("18:30");
        when(settings.getWithdrawalSetting()).thenReturn(withdrawal);
        ReferralLevelSettingVo referral = new ReferralLevelSettingVo();
        referral.setLevel1Rate("10.00");
        when(settings.getReferralLevelSetting()).thenReturn(referral);

        mvc.perform(post("/setting/withdrawal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.processingEnd").value("18:30"));
        mvc.perform(post("/setting/referral-level"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.level1Rate").value("10.00"));
        mvc.perform(post("/setting/withdrawal/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"feeRate":"1.50","minAmount":"1000.00",
                                 "maxAmount":"5000.00","processingStart":"09:00",
                                 "processingEnd":"18:30"}
                                """))
                .andExpect(status().isOk());

        verify(settings).updateWithdrawalSetting(
                org.mockito.ArgumentMatchers.argThat(value ->
                        "18:30".equals(value.getProcessingEnd())));
    }

    @Test
    void malformedAndBusinessInvalidRequestsUseTheErrorEnvelope() throws Exception {
        mvc.perform(post("/setting/withdrawal/update")
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());

        doThrow(new InvalidArgumentException("Invalid withdrawal setting."))
                .when(settings).updateWithdrawalSetting(any());
        mvc.perform(post("/setting/withdrawal/update")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("Invalid withdrawal setting."));
    }
}
