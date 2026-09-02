package com.gnilc.fission.referral.controller;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.fission.referral.entity.vo.ReferralTierVo;
import com.gnilc.fission.referral.service.ReferralTierService;
import com.gnilc.fission.support.ControllerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReferralTierControllerTest {
    private final ReferralTierService referralTierService = mock(ReferralTierService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ReferralTierController(referralTierService))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void rulesAndAdminGroupUpdateUseTheFixedTierResource() throws Exception {
        ReferralTierVo regular = new ReferralTierVo();
        regular.setTier("REGULAR");
        regular.setThreshold(0L);
        regular.setRate("0.00");
        when(referralTierService.getTierRules()).thenReturn(List.of(regular));

        mvc.perform(post("/referral-tier/rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].tier").value("REGULAR"));
        mvc.perform(post("/referral-tier/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tiers":[
                                  {"tier":"GOLD","threshold":3,"rate":"13.00"},
                                  {"tier":"PLATINUM","threshold":10,"rate":"16.00"},
                                  {"tier":"DIAMOND","threshold":20,"rate":"20.00"}
                                ]}
                                """))
                .andExpect(status().isOk());

        verify(referralTierService).updateGroup(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void malformedAndBusinessInvalidRequestsUseTheErrorEnvelope() throws Exception {
        mvc.perform(post("/referral-tier/update")
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());

        doThrow(new InvalidArgumentException("Invalid referral tier group."))
                .when(referralTierService).updateGroup(any());
        mvc.perform(post("/referral-tier/update")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("Invalid referral tier group."));
    }
}
