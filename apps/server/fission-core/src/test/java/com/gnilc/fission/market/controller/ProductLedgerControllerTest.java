package com.gnilc.fission.market.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.market.entity.vo.ProductLedgerVo;
import com.gnilc.fission.market.service.ProductOrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductLedgerControllerTest {
    private final ProductOrderService service = mock(ProductOrderService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ProductLedgerController(service)).build();
    }

    @Test
    void ledgerPageUsesPostAndDelegatesFilters() throws Exception {
        when(service.pageLedgers(argThat(dto -> dto.getProductId() == 12L)))
                .thenReturn(new PageResult<ProductLedgerVo>());

        mvc.perform(post("/market/ledger/page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":12,\"currentPage\":1,\"pageSize\":20}"))
                .andExpect(status().isOk());

        verify(service).pageLedgers(argThat(dto -> dto.getProductId() == 12L));
    }
}
