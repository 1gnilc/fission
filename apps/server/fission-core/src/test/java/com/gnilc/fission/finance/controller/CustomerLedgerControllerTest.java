package com.gnilc.fission.finance.controller;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.support.ControllerTestSupport;
import com.gnilc.fission.finance.entity.vo.CustomerLedgerVo;
import com.gnilc.fission.finance.service.CustomerLedgerQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CustomerLedgerControllerTest {
    private final CustomerLedgerQueryService customerLedgerQueryService = mock(CustomerLedgerQueryService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new CustomerLedgerController(customerLedgerQueryService))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .build();
    }

    @Test
    void customerPageAcceptsOnlyTheCustomerFilterContract() throws Exception {
        CustomerLedgerVo row = new CustomerLedgerVo();
        row.setAmount(new BigDecimal("10.000000"));
        when(customerLedgerQueryService.getCustomerPage(any()))
                .thenReturn(new PageResult<>(List.of(row), 1, 10, 1));

        mvc.perform(post("/customer-ledger/page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"direction\":\"INCOME\",\"type\":\"DEPOSIT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].amount").value("10.00"));

        verify(customerLedgerQueryService).getCustomerPage(org.mockito.ArgumentMatchers.argThat(dto ->
                dto.getDirection().name().equals("INCOME")
                        && dto.getType().name().equals("DEPOSIT")));
    }

    @Test
    void malformedAndBusinessInvalidRequestsUseTheErrorEnvelope() throws Exception {
        mvc.perform(post("/customer-ledger/page")
                        .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        when(customerLedgerQueryService.getCustomerPage(any()))
                .thenThrow(new InvalidArgumentException("Invalid ledger query."));
        mvc.perform(post("/customer-ledger/page")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("Invalid ledger query."));
    }
}
