package com.gnilc.fission.customer.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.common.config.LongNumberJacksonConfiguration;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.entity.dto.TeamCustomerPageDto;
import com.gnilc.fission.customer.entity.vo.CustomerTeamVo;
import com.gnilc.fission.customer.entity.vo.TeamCustomerVo;
import com.gnilc.fission.customer.entity.vo.TeamOverviewVo;
import com.gnilc.fission.customer.service.TeamCustomerService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CustomerTeamControllerTest {
    private final TeamCustomerService teamCustomerService = mock(TeamCustomerService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        new LongNumberJacksonConfiguration().longNumberJacksonCustomizer().customize(builder);
        ObjectMapper objectMapper = builder.build();
        mvc = MockMvcBuilders.standaloneSetup(new CustomerTeamController(teamCustomerService))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    /** Team Customer 路由委托给独立领域服务。 */
    @Test
    void routesDelegateToTeamCustomerService() throws Exception {
        TeamOverviewVo overview = new TeamOverviewVo();
        overview.setInvitationCode("123456");
        TeamCustomerVo teamCustomer = new TeamCustomerVo();
        teamCustomer.setNickname("A****");
        when(teamCustomerService.getTeamOverview(argThat(
                dto -> dto != null
                        && Integer.valueOf(480).equals(dto.getTimezoneOffsetMinutes()))))
                .thenReturn(overview);
        when(teamCustomerService.getTeamCustomerPage(argThat(
                dto -> dto != null && Integer.valueOf(2).equals(dto.getLevel()))))
                .thenReturn(new PageResult<>(java.util.List.of(teamCustomer), 1, 20, 1));

        mvc.perform(post("/team-customer/overview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"timezoneOffsetMinutes":480}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.invitationCode").value("123456"));
        mvc.perform(post("/team-customer/page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPage":1,"pageSize":20,"level":2}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].nickname").value("A****"));

        verify(teamCustomerService).getTeamOverview(argThat(
                dto -> dto != null
                        && Integer.valueOf(480).equals(dto.getTimezoneOffsetMinutes())));
        verify(teamCustomerService).getTeamCustomerPage(argThat(
                dto -> dto != null && Integer.valueOf(2).equals(dto.getLevel())));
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
