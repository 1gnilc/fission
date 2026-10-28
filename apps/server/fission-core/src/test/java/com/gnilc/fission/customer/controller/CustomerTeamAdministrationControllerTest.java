package com.gnilc.fission.customer.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.config.LongNumberJacksonConfiguration;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.entity.vo.CustomerDescendantVo;
import com.gnilc.fission.customer.service.CustomerDescendantService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Customer Team Administration 传输合同测试。 */
class CustomerTeamAdministrationControllerTest {
    private final CustomerDescendantService customerDescendantService = mock(CustomerDescendantService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        new LongNumberJacksonConfiguration().longNumberJacksonCustomizer().customize(builder);
        ObjectMapper objectMapper = builder.build();
        mvc = MockMvcBuilders.standaloneSetup(
                        new CustomerTeamAdministrationController(customerDescendantService))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    void pageBindsSelectedCustomerAndSerializesDescendants() throws Exception {
        CustomerDescendantVo row = new CustomerDescendantVo();
        row.setId(52L);
        row.setDepth(4);
        row.setBalance(new BigDecimal("12345678901234567.123456"));
        row.setComputeWalletBalance(new BigDecimal("23456789012345678.234567"));
        row.setComputeEarningTotal(new BigDecimal("34567890123456789.345678"));
        row.setActiveTime(Instant.parse("2026-10-02T13:14:15.234567Z"));
        row.setDepositTotal(new BigDecimal("123.45"));
        row.setPhone("8051234582");
        CustomerDescendantVo unknownActivity = new CustomerDescendantVo();
        unknownActivity.setId(53L);
        unknownActivity.setBalance(BigDecimal.ZERO);
        unknownActivity.setComputeWalletBalance(BigDecimal.ZERO);
        unknownActivity.setComputeEarningTotal(BigDecimal.ZERO);
        Page<CustomerDescendantVo> page = new Page<>(1, 20, 2);
        page.setRecords(List.of(row, unknownActivity));
        when(customerDescendantService.getPage(argThat(dto ->
                Long.valueOf(41L).equals(dto.getCustomerId())
                        && Long.valueOf(20L).equals(dto.getPageSize()))))
                .thenReturn(PageResult.of(page, page.getRecords()));

        mvc.perform(post("/customer/team/page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":"41","currentPage":1,"pageSize":20}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].id").value("52"))
                .andExpect(jsonPath("$.data.list[0].phone").value("8051234582"))
                .andExpect(jsonPath("$.data.list[0].depth").value(4))
                .andExpect(jsonPath("$.data.list[0].balance").value("12345678901234567.123456"))
                .andExpect(jsonPath("$.data.list[0].computeWalletBalance").value("23456789012345678.234567"))
                .andExpect(jsonPath("$.data.list[0].computeEarningTotal").value("34567890123456789.345678"))
                .andExpect(jsonPath("$.data.list[0].activeTime").value("2026-10-02T13:14:15.234567Z"))
                .andExpect(jsonPath("$.data.list[0].nickname").doesNotExist())
                .andExpect(jsonPath("$.data.list[0].status").doesNotExist())
                .andExpect(jsonPath("$.data.list[1].activeTime").doesNotExist())
                .andExpect(jsonPath("$.data.list[1].balance").value("0.00"))
                .andExpect(jsonPath("$.data.list[1].computeWalletBalance").value("0.00"))
                .andExpect(jsonPath("$.data.list[1].computeEarningTotal").value("0.00"))
                .andExpect(jsonPath("$.data.list[0].depositTotal").value("123.45"))
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.pageSize").value(20));

        verify(customerDescendantService).getPage(argThat(dto ->
                Long.valueOf(41L).equals(dto.getCustomerId())
                        && Long.valueOf(20L).equals(dto.getPageSize())));
    }

}
