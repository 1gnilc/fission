package com.gnilc.fission.market.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.market.entity.dto.ProductPageDto;
import com.gnilc.fission.market.entity.vo.ProductVo;
import com.gnilc.fission.market.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductControllerTest {
    private final ProductService service = mock(ProductService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ProductController(service)).build();
    }

    @Test
    void productListAndPageRoutesUsePost() throws Exception {
        ProductVo product = new ProductVo();
        product.setId(8L);
        product.setName("Solar One");
        when(service.listProducts()).thenReturn(List.of(product));
        when(service.page(any(ProductPageDto.class)))
                .thenReturn(new PageResult<>());

        mvc.perform(post("/market/product/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("Solar One"));
        mvc.perform(post("/market/product/page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPage\":2,\"pageSize\":20}"))
                .andExpect(status().isOk());

        var query = org.mockito.ArgumentCaptor.forClass(ProductPageDto.class);
        verify(service).page(query.capture());
        assertThat(query.getValue().getPage().getCurrent()).isEqualTo(2L);
        assertThat(query.getValue().getPage().getSize()).isEqualTo(20L);
    }
}
