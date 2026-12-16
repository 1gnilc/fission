package com.gnilc.fission.market.controller;

import com.gnilc.fission.market.entity.vo.ProductCustomerSummaryVo;
import com.gnilc.fission.market.entity.vo.ProductPurchaseVo;
import com.gnilc.fission.market.entity.vo.WorkConfigVo;
import com.gnilc.fission.market.service.ProductOrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.time.DayOfWeek;
import java.util.EnumSet;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductOrderControllerTest {
    private final ProductOrderService service = mock(ProductOrderService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ProductOrderController(service)).build();
    }

    @Test
    void orderRoutesUsePostAndKeepPurchaseSeparateFromWork() throws Exception {
        ProductCustomerSummaryVo summary = new ProductCustomerSummaryVo();
        summary.setProductId(9L);
        when(service.getProductSummaries()).thenReturn(List.of(summary));
        ProductPurchaseVo order = new ProductPurchaseVo();
        order.setId(10L);
        when(service.purchase(argThat(dto -> dto.getProductId() == 9L))).thenReturn(order);
        WorkConfigVo work = new WorkConfigVo();
        work.setAllowedWeekdays(EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.SATURDAY));
        work.setWorkAllowed(true);
        when(service.getWorkConfig()).thenReturn(work);

        mvc.perform(post("/market/product/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].productId").value(9));
        mvc.perform(post("/market/order/purchase")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":9,\"paymentPassword\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(10));
        mvc.perform(post("/market/work/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.allowedWeekdays[0]").value("MONDAY"))
                .andExpect(jsonPath("$.data.workAllowed").value(true));

        verify(service).purchase(argThat(dto ->
                dto.getProductId() == 9L && "123456".equals(dto.getPaymentPassword())));
    }
}
