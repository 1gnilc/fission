package com.gnilc.novum.deposit.controller;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.novum.deposit.entity.dto.DepositAmountOptionDto;
import com.gnilc.novum.deposit.entity.dto.DepositChannelDto;
import com.gnilc.novum.deposit.entity.vo.DepositChannelVo;
import com.gnilc.novum.deposit.service.DepositAmountOptionService;
import com.gnilc.novum.deposit.service.DepositChannelService;
import com.gnilc.novum.support.ControllerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DepositAdministrationControllerTest {
    private final DepositChannelService channels = mock(DepositChannelService.class);
    private final DepositAmountOptionService amountOptions = mock(DepositAmountOptionService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                new DepositAdministrationController(channels, amountOptions))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void channelListOmitsSecretAndDetailReturnsAuthorizedSecret() throws Exception {
        DepositChannelVo listRow = new DepositChannelVo();
        listRow.setId(9L);
        listRow.setTitle("Mobile Pay");
        DepositChannelVo detail = new DepositChannelVo();
        detail.setId(9L);
        detail.setTitle("Mobile Pay");
        detail.setSecret("provider-secret");
        when(channels.getList()).thenReturn(List.of(listRow));
        when(channels.getDetail(9L)).thenReturn(detail);

        mvc.perform(post("/deposit-channel/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].secret").doesNotExist());
        mvc.perform(post("/deposit-channel/info/9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.secret").value("provider-secret"));
    }

    @Test
    void managementRoutesDelegateTypedInputsToTheirResourceServices() throws Exception {
        when(channels.create(argThat(dto -> "MOCK".equals(dto.getCode())))).thenReturn(9L);
        when(amountOptions.create(argThat(dto -> "3000.00".equals(dto.getAmount()))))
                .thenReturn(7L);

        mvc.perform(post("/deposit-channel/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Mobile Pay","name":"Primary","gateway":"https://provider.test",
                                 "code":"MOCK","secret":"secret","minAmount":"1000.00",
                                 "maxAmount":"5000.00","status":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(9));
        mvc.perform(post("/deposit-amount-option/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":"3000.00","gift":"200.00"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(7));

        verify(channels).create(org.mockito.ArgumentMatchers.any(DepositChannelDto.class));
        verify(amountOptions).create(
                org.mockito.ArgumentMatchers.any(DepositAmountOptionDto.class));
    }

    @Test
    void malformedAndBusinessInvalidRequestsUseTheErrorEnvelope() throws Exception {
        mvc.perform(post("/deposit-channel/create")
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        when(channels.create(any()))
                .thenThrow(new InvalidArgumentException("Invalid channel."));
        mvc.perform(post("/deposit-channel/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("Invalid channel."));
    }
}
