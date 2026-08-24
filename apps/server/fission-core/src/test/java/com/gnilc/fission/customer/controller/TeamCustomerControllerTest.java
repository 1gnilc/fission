package com.gnilc.fission.customer.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.entity.dto.TeamCustomerPageDto;
import com.gnilc.fission.customer.entity.dto.TeamOverviewDto;
import com.gnilc.fission.customer.entity.vo.TeamCustomerVo;
import com.gnilc.fission.customer.entity.vo.TeamOverviewVo;
import com.gnilc.fission.customer.service.TeamCustomerService;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Team Customer API 传输合同测试。 */
class TeamCustomerControllerTest {
    private final TeamCustomerService teamCustomerService = mock(TeamCustomerService.class);
    private MockMvc mvc;

    /** 创建独立的 Controller 测试环境。 */
    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(
                new TeamCustomerController(teamCustomerService)).build();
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
}
