package com.gnilc.fission.customer.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.config.LongNumberJacksonConfiguration;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.entity.vo.CustomerTeamVo;
import com.gnilc.fission.customer.service.TeamCustomerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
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

/** Customer Team Administration 传输合同测试。 */
class CustomerTeamAdministrationControllerTest {
    private final TeamCustomerService teamCustomerService = mock(TeamCustomerService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        new LongNumberJacksonConfiguration().longNumberJacksonCustomizer().customize(builder);
        ObjectMapper objectMapper = builder.build();
        mvc = MockMvcBuilders.standaloneSetup(
                        new CustomerTeamAdministrationController(teamCustomerService))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    void pageReturnsTheSelectedCustomerTeamLevel() throws Exception {
        CustomerTeamVo row = new CustomerTeamVo();
        row.setId(52L);
        row.setPhone("8051234582");
        Page<CustomerTeamVo> page = new Page<>(1, 20, 1);
        page.setRecords(List.of(row));
        when(teamCustomerService.getCustomerTeamPage(argThat(dto ->
                Long.valueOf(41L).equals(dto.getCustomerId())
                        && Integer.valueOf(1).equals(dto.getLevel()))))
                .thenReturn(PageResult.of(page, page.getRecords()));

        mvc.perform(post("/customer/team/page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":41,"level":1,"currentPage":1,"pageSize":20}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].id").value("52"))
                .andExpect(jsonPath("$.data.list[0].phone").value("8051234582"));

        verify(teamCustomerService).getCustomerTeamPage(argThat(dto ->
                Long.valueOf(41L).equals(dto.getCustomerId())
                        && Integer.valueOf(1).equals(dto.getLevel())));
    }

}
