package com.gnilc.fission.market.controller;

import com.gnilc.fission.market.entity.vo.ProductCategoryVo;
import com.gnilc.fission.market.service.ProductCategoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductCategoryControllerTest {
    private final ProductCategoryService service = mock(ProductCategoryService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ProductCategoryController(service)).build();
    }

    @Test
    void categoryRoutesUsePostAndDelegateTypedInputs() throws Exception {
        ProductCategoryVo category = new ProductCategoryVo();
        category.setId(7L);
        category.setName("Solar");
        category.setCode("SOLAR");
        when(service.listCategories()).thenReturn(List.of(category));

        mvc.perform(post("/market/category/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].code").value("SOLAR"));
        mvc.perform(post("/market/category/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Compute\",\"code\":\"COMPUTE\"}"))
                .andExpect(status().isOk());

        verify(service).create(argThat(dto ->
                "Compute".equals(dto.getName()) && "COMPUTE".equals(dto.getCode())));
    }
}
