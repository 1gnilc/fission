package com.gnilc.fission.payment.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.payment.entity.dto.PaymentBankPageDto;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.vo.PaymentBankImportVo;
import com.gnilc.fission.payment.entity.vo.PaymentBankOptionVo;
import com.gnilc.fission.payment.entity.vo.PaymentBankVo;
import com.gnilc.fission.payment.entity.vo.PaymentProviderBankCodeVo;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.support.ControllerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaymentBankControllerTest {
    private final PaymentBankService paymentBankService =
            mock(PaymentBankService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                        new PaymentBankController(paymentBankService))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void listPageCreateUpdateAndImportRoutesDelegateTheirContracts()
            throws Exception {
        PaymentBankVo bank = new PaymentBankVo();
        bank.setId(9L);
        bank.setName("Access Bank");
        bank.setSymbol("ACCESSBANK");
        PaymentProviderBankCodeVo providerCode =
                new PaymentProviderBankCodeVo();
        providerCode.setProvider(PaymentProvider.NEKPAY);
        providerCode.setBankCode("NGR044");
        bank.setProviderBankCodes(List.of(providerCode));
        when(paymentBankService.getList()).thenReturn(List.of(bank));
        when(paymentBankService.getPage(any(PaymentBankPageDto.class)))
                .thenReturn(new PageResult<>(List.of(bank), 1, 20, 1));
        PaymentBankOptionVo option = new PaymentBankOptionVo();
        option.setId(9L);
        option.setName("Access Bank");
        when(paymentBankService.getEnabledOptionsPage(
                any(PaymentBankPageDto.class)))
                .thenReturn(new PageResult<>(List.of(option), 1, 20, 1));
        when(paymentBankService.create(any())).thenReturn(10L);
        when(paymentBankService.importBanks(any()))
                .thenReturn(new PaymentBankImportVo(1, 2, 3));
        String body = """
                {"name":"Access Bank","providerBankCodes":[\
                {"provider":"nekpay","bankCode":"NGR044"}],"enabled":true}
                """;

        mvc.perform(post("/payment-bank/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].symbol").value("ACCESSBANK"));
        mvc.perform(post("/payment-bank/page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPage\":1,\"pageSize\":20,"
                                + "\"name\":\"Access\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.list[0].symbol")
                        .value("ACCESSBANK"));
        mvc.perform(post("/payment-bank/enabled/page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPage\":1,\"pageSize\":20}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].name")
                        .value("Access Bank"))
                .andExpect(jsonPath("$.data.list[0].symbol").doesNotExist())
                .andExpect(jsonPath("$.data.list[0].providerBankCodes")
                        .doesNotExist());
        mvc.perform(post("/payment-bank/create")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(10));
        mvc.perform(post("/payment-bank/update/{id}", 9)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        mvc.perform(post("/payment-bank/import")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"provider":"suppay","banks":[
                                  {"name":"Access Bank","bankCode":"NGR044"}
                                ]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mergedCount").value(2));

        verify(paymentBankService).getList();
        verify(paymentBankService).getPage(any(PaymentBankPageDto.class));
        verify(paymentBankService).getEnabledOptionsPage(
                any(PaymentBankPageDto.class));
        verify(paymentBankService).create(any());
        verify(paymentBankService).update(
                org.mockito.ArgumentMatchers.eq(9L), any());
        verify(paymentBankService).importBanks(any());
    }

    @Test
    void malformedJsonUsesTheErrorEnvelope() throws Exception {
        mvc.perform(post("/payment-bank/create")
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }
}
