package com.gnilc.fission.referral.controller;

import com.gnilc.fission.setting.entity.vo.ReferralLevelSettingVo;
import com.gnilc.fission.setting.service.SettingService;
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
    private final SettingService settings = mock(SettingService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ReferralLevelController(settings))
                .build();
    }

    @Test
    void customerRatesReturnOnlyTheReferralLevelSettingContract() throws Exception {
        ReferralLevelSettingVo rates = new ReferralLevelSettingVo();
        rates.setLevel1Rate(new java.math.BigDecimal("10.00"));
        when(settings.getReferralLevelSetting()).thenReturn(rates);

        mvc.perform(post("/referral-level/rates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.level1Rate").value("10.00"));

        verify(settings).getReferralLevelSetting();
    }

}
