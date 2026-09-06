package com.gnilc.fission.finance.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.finance.entity.vo.AdminLedgerVo;
import com.gnilc.fission.finance.service.CustomerLedgerQueryService;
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

class AdminLedgerControllerTest {
    private final CustomerLedgerQueryService queries = mock(CustomerLedgerQueryService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new AdminLedgerController(queries))
                .build();
    }

    @Test
    void adminPageAcceptsTheCompleteIdentityAndReferenceFilters() throws Exception {
        AdminLedgerVo row = new AdminLedgerVo();
        row.setId(9L);
        row.setRef("PAY-1");
        when(queries.getAdminPage(any()))
                .thenReturn(new PageResult<>(List.of(row), 1, 20, 1));

        mvc.perform(post("/customer-ledger-admin/page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dialCode":"234","phone":"8012345678","ref":"PAY-1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].ref").value("PAY-1"));

        verify(queries).getAdminPage(org.mockito.ArgumentMatchers.argThat(dto ->
                "234".equals(dto.getDialCode())
                        && "8012345678".equals(dto.getPhone())
                        && "PAY-1".equals(dto.getRef())));
    }

}
