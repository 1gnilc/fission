package com.gnilc.fission.referral.controller;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.fission.referral.service.ReferralTierService;
import com.gnilc.fission.support.ControllerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CustomerReferralTierAdministrationControllerTest {
    private final ReferralTierService referralTierService = mock(ReferralTierService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                new CustomerReferralTierAdministrationController(referralTierService))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void manualAndAutomaticTierOperationsRemainSeparate() throws Exception {
        mvc.perform(post("/customer-referral-tier/update/{customerId}", 41)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tier\":\"GOLD\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/customer-referral-tier/automatic/{customerId}", 41))
                .andExpect(status().isOk());

        verify(referralTierService).setCustomerTier(
                org.mockito.ArgumentMatchers.eq(41L),
                org.mockito.ArgumentMatchers.argThat(dto ->
                        "GOLD".equals(dto.getTier())));
        verify(referralTierService).enableAutomaticTier(41L);
    }

    @Test
    void malformedAndBusinessInvalidRequestsUseTheErrorEnvelope() throws Exception {
        mvc.perform(post("/customer-referral-tier/update/{customerId}", 41)
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());

        doThrow(new InvalidArgumentException("Invalid referral tier."))
                .when(referralTierService).setCustomerTier(eq(41L), any());
        mvc.perform(post("/customer-referral-tier/update/{customerId}", 41)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tier\":\"INVALID\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("Invalid referral tier."));
    }
}
