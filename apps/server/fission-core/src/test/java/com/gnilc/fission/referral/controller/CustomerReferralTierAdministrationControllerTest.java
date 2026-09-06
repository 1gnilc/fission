package com.gnilc.fission.referral.controller;

import com.gnilc.fission.referral.service.ReferralTierService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CustomerReferralTierAdministrationControllerTest {
    private final ReferralTierService tiers = mock(ReferralTierService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                        new CustomerReferralTierAdministrationController(tiers))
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

        verify(tiers).setCustomerTier(
                org.mockito.ArgumentMatchers.eq(41L),
                org.mockito.ArgumentMatchers.argThat(dto ->
                        "GOLD".equals(dto.getTier())));
        verify(tiers).enableAutomaticTier(41L);
    }

}
