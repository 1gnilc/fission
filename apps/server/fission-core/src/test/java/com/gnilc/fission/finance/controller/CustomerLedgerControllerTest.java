package com.gnilc.fission.finance.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.finance.entity.vo.CustomerLedgerSummaryVo;
import com.gnilc.fission.finance.entity.vo.CustomerLedgerVo;
import com.gnilc.fission.finance.service.CustomerLedgerQueryService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CustomerLedgerControllerTest {
    private final CustomerLedgerQueryService queries = mock(CustomerLedgerQueryService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new CustomerLedgerController(queries)).build();
    }

    @Test
    void customerPageAcceptsOnlyTheCustomerFilterContract() throws Exception {
        CustomerLedgerSummaryVo row = new CustomerLedgerSummaryVo();
        row.setAmount(new BigDecimal("10.000000"));
        when(queries.getSummaryPage(any()))
                .thenReturn(new PageResult<>(List.of(row), 1, 10, 1));

        mvc.perform(post("/customer-ledger/page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"direction\":\"INCOME\",\"type\":\"DEPOSIT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].amount").value("10.00"));

        verify(queries).getSummaryPage(org.mockito.ArgumentMatchers.argThat(dto ->
                dto.getDirection().name().equals("INCOME")
                        && dto.getType().name().equals("DEPOSIT")));
    }

    @Test
    void pageAcceptsTheCompleteIdentityAndReferenceFilters() throws Exception {
        CustomerLedgerVo row = new CustomerLedgerVo();
        row.setId(9L);
        row.setRef("PAY-1");
        when(queries.getPage(any()))
                .thenReturn(new PageResult<>(List.of(row), 1, 20, 1));

        mvc.perform(post("/customer-ledger-admin/page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dialCode":"234","phone":"8012345678","ref":"PAY-1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].ref").value("PAY-1"));

        verify(queries).getPage(org.mockito.ArgumentMatchers.argThat(dto ->
                "234".equals(dto.getDialCode())
                        && "8012345678".equals(dto.getPhone())
                        && "PAY-1".equals(dto.getRef())));
    }
}
