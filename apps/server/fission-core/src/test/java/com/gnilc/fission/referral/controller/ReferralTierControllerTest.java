package com.gnilc.fission.referral.controller;

import com.gnilc.fission.referral.entity.vo.ReferralTierVo;
import com.gnilc.fission.referral.service.ReferralTierService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReferralTierControllerTest {
    private final ReferralTierService tiers = mock(ReferralTierService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ReferralTierController(tiers))
                .build();
    }

    @Test
    void rulesAndGroupUpdateUseIntegerThresholdsAndDecimalStrings() throws Exception {
        ReferralTierVo regular = new ReferralTierVo();
        regular.setTier("REGULAR");
        regular.setThreshold(0);
        regular.setRate(BigDecimal.ZERO);
        when(tiers.getTierRules()).thenReturn(List.of(regular));

        mvc.perform(post("/referral-tier/rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].tier").value("REGULAR"))
                .andExpect(jsonPath("$.data[0].threshold").isNumber())
                .andExpect(jsonPath("$.data[0].rate").value("0.00"))
                .andExpect(content().string(containsString("\"rate\":\"0.00\"")));
        mvc.perform(post("/referral-tier/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tiers":[
                                  {"tier":"GOLD","threshold":3,"rate":"13"},
                                  {"tier":"PLATINUM","threshold":10,"rate":"16.5"},
                                  {"tier":"DIAMOND","threshold":20,"rate":"20.00"}
                                ]}
                                """))
                .andExpect(status().isOk());

        verify(tiers).updateGroup(org.mockito.ArgumentMatchers.argThat(
                group -> group.getTiers().get(0).getThreshold().equals(3)
                        && group.getTiers().get(0).getRate()
                        .compareTo(new BigDecimal("13")) == 0
                        && group.getTiers().get(1).getRate()
                        .compareTo(new BigDecimal("16.5")) == 0));
    }

}
