package com.gnilc.fission.payment.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.fission.payment.entity.vo.ProviderCallbackLogVo;
import com.gnilc.fission.payment.entity.vo.ProviderCallbackPayloadVo;
import com.gnilc.fission.payment.service.ProviderCallbackLogService;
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

/** 验证日志分页摘要与脱敏报文详情分开返回，不将完整审计内容混入普通列表。 */
class ProviderCallbackLogControllerTest {
    private final ProviderCallbackLogService logs =
            mock(ProviderCallbackLogService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                        new ProviderCallbackLogController(logs))
                .build();
    }

    @Test
    void pageAndPayloadRoutesReturnSeparatedAuditContracts() throws Exception {
        ProviderCallbackLogVo row = new ProviderCallbackLogVo();
        row.setId(9L);
        row.setResult(ProviderCallbackLogResult.INVALID);
        when(logs.getPage(any()))
                .thenReturn(new PageResult<>(List.of(row), 1, 20, 1));
        ProviderCallbackPayloadVo payload = new ProviderCallbackPayloadVo();
        payload.setId(9L);
        payload.setPayload("sign=callback-signature");
        when(logs.getPayload(9L)).thenReturn(payload);

        mvc.perform(post("/provider-callback-log/page")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].result").value("INVALID"))
                .andExpect(jsonPath("$.data.list[0].amount").hasJsonPath())
                .andExpect(jsonPath("$.data.list[0].amount").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.data.list[0].providerAmount").hasJsonPath())
                .andExpect(jsonPath("$.data.list[0].providerAmount").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.data.list[0].paymentNo").hasJsonPath())
                .andExpect(jsonPath("$.data.list[0].paymentNo").value(org.hamcrest.Matchers.nullValue()))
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

}
