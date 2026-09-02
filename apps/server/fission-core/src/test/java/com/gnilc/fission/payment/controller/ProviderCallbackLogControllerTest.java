package com.gnilc.fission.payment.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.fission.payment.entity.vo.ProviderCallbackLogVo;
import com.gnilc.fission.payment.entity.vo.ProviderCallbackPayloadVo;
import com.gnilc.fission.payment.service.ProviderCallbackLogService;
import com.gnilc.fission.support.ControllerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProviderCallbackLogControllerTest {
    private final ProviderCallbackLogService providerCallbackLogService =
            mock(ProviderCallbackLogService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                        new ProviderCallbackLogController(providerCallbackLogService))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void pageAndPayloadRoutesReturnSeparatedAuditContracts() throws Exception {
        ProviderCallbackLogVo row = new ProviderCallbackLogVo();
        row.setId(9L);
        row.setResult(ProviderCallbackLogResult.INVALID);
        when(providerCallbackLogService.getPage(any()))
                .thenReturn(new PageResult<>(List.of(row), 1, 20, 1));
        ProviderCallbackPayloadVo payload = new ProviderCallbackPayloadVo();
        payload.setId(9L);
        payload.setPayload("sign=callback-signature");
        when(providerCallbackLogService.getPayload(9L)).thenReturn(payload);

        mvc.perform(post("/provider-callback-log/page")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].result").value("INVALID"))
                .andExpect(jsonPath("$.data.list[0].payload").doesNotExist());
        mvc.perform(post("/provider-callback-log/payload/{id}", 9))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Cache-Control",
                        "no-store, no-cache, must-revalidate, max-age=0"))
                .andExpect(header().string("Pragma", "no-cache"))
                .andExpect(jsonPath("$.data.payload")
                        .value("sign=callback-signature"));
    }

    @Test
    void malformedPageJsonUsesTheErrorEnvelope() throws Exception {
        mvc.perform(post("/provider-callback-log/page")
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }
}
