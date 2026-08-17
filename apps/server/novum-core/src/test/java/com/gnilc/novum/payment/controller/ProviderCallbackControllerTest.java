package com.gnilc.novum.payment.controller;

import com.gnilc.novum.payment.service.ProviderCallbackDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProviderCallbackControllerTest {
    private static final String TRANSACTION_NO = "PT20260814010203004000000";
    private final ProviderCallbackDispatcher callbacks =
            mock(ProviderCallbackDispatcher.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                new ProviderCallbackController(callbacks)).build();
    }

    @Test
    void collectionAndTransferRoutesPassTheRawServletExchange() throws Exception {
        mvc.perform(post("/provider-callback/collection/{transactionNo}",
                        TRANSACTION_NO))
                .andExpect(status().isOk());
        mvc.perform(post("/provider-callback/transfer/{transactionNo}",
                        TRANSACTION_NO))
                .andExpect(status().isOk());

        verify(callbacks).handleCollection(
                eq(TRANSACTION_NO),
                any(HttpServletRequest.class),
                any(HttpServletResponse.class));
        verify(callbacks).handleTransfer(
                eq(TRANSACTION_NO),
                any(HttpServletRequest.class),
                any(HttpServletResponse.class));
    }
}
