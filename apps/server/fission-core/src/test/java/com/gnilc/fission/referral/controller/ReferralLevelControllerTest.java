package com.gnilc.fission.referral.controller;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.fission.setting.entity.vo.ReferralLevelSettingVo;
import com.gnilc.fission.setting.service.SettingService;
import com.gnilc.fission.support.ControllerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReferralLevelControllerTest {
    private final SettingService settingService = mock(SettingService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ReferralLevelController(settingService))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void customerRatesReturnOnlyTheReferralLevelSettingContract() throws Exception {
        ReferralLevelSettingVo rates = new ReferralLevelSettingVo();
        rates.setLevel1Rate("10.00");
        when(settingService.getReferralLevelSetting()).thenReturn(rates);

        mvc.perform(post("/referral-level/rates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.level1Rate").value("10.00"));

        verify(settingService).getReferralLevelSetting();
    }

    @Test
    void businessInvalidRequestUsesTheErrorEnvelope() throws Exception {
        when(settingService.getReferralLevelSetting())
                .thenThrow(new InvalidArgumentException("Referral rates unavailable."));

        mvc.perform(post("/referral-level/rates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("Referral rates unavailable."));
    }
}
