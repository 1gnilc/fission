package com.gnilc.fission.statistics.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.common.config.LongNumberJacksonConfiguration;
import com.gnilc.fission.statistics.model.StatisticsOverviewVo;
import com.gnilc.fission.statistics.model.StatisticsRangeVo;
import com.gnilc.fission.statistics.model.StatisticsRangeSummaryVo;
import com.gnilc.fission.statistics.model.StatisticsTrendPointVo;
import com.gnilc.fission.statistics.service.StatisticsService;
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

/** 运营统计传输合同测试。 */
class StatisticsControllerTest {
    private final StatisticsService statisticsService = mock(StatisticsService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        new LongNumberJacksonConfiguration().longNumberJacksonCustomizer().customize(builder);
        ObjectMapper objectMapper = builder.build();
        mvc = MockMvcBuilders.standaloneSetup(new StatisticsController(statisticsService))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    void overviewAndRangeAcceptUtcClosedIntervals() throws Exception {
        StatisticsOverviewVo overview = new StatisticsOverviewVo();
        overview.setTodayNewCustomerCount(3L);
        overview.setTodayInvitedRegistrationCustomerCount(5L);
        overview.setTotalInvitedRegistrationCustomerCount(25L);
        overview.setTodayInvitedEverDepositedCustomerCount(2L);
        overview.setTotalInvitedEverDepositedCustomerCount(11L);
        overview.setTodayDepositAmount(new BigDecimal("150.25"));
        when(statisticsService.getOverview(argThat(query ->
                "2026-08-27T23:00:00Z".equals(query.getFrom().toString())
                        && "2026-08-28T03:47:19Z".equals(query.getTo().toString()))))
                .thenReturn(overview);
        StatisticsRangeSummaryVo summary = new StatisticsRangeSummaryVo();
        summary.setDepositCustomerCount(2L);
        summary.setDepositAmount(new BigDecimal("150.123400"));
        summary.setWithdrawalAmount(BigDecimal.ZERO);
        StatisticsTrendPointVo point = new StatisticsTrendPointVo();
        point.setBucketStart(Instant.parse("2026-08-27T23:00:00Z"));
        point.setDepositCustomerCount(2L);
        point.setDepositAmount(new BigDecimal("150.123456"));
        point.setWithdrawalAmount(BigDecimal.ZERO);
        StatisticsRangeVo range = new StatisticsRangeVo();
        range.setSummary(summary);
        range.setPoints(List.of(point));
        when(statisticsService.getRange(argThat(query ->
                query.getGranularity().name().equals("DAY")
                        && "Africa/Lagos".equals(query.getTimezone()))))
                .thenReturn(range);

        mvc.perform(post("/statistics/overview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"from":"2026-08-27T23:00:00Z",\
                                 "to":"2026-08-28T03:47:19Z"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.todayNewCustomerCount").value("3"))
                .andExpect(jsonPath("$.data.todayInvitedRegistrationCustomerCount")
                        .value("5"))
                .andExpect(jsonPath("$.data.totalInvitedRegistrationCustomerCount")
                        .value("25"))
                .andExpect(jsonPath("$.data.todayInvitedEverDepositedCustomerCount")
                        .value("2"))
                .andExpect(jsonPath("$.data.totalInvitedEverDepositedCustomerCount")
                        .value("11"))
                .andExpect(jsonPath("$.data.todayDepositAmount").value("150.25"));
        mvc.perform(post("/statistics/range")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"from":"2026-08-22T23:00:00Z",\
                                 "to":"2026-08-28T03:47:19Z",\
                                 "timezone":"Africa/Lagos",\
                                 "granularity":"DAY"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.depositCustomerCount").value("2"))
                .andExpect(jsonPath("$.data.summary.depositAmount").value("150.1234"))
                .andExpect(jsonPath("$.data.summary.withdrawalAmount").value("0.00"))
                .andExpect(jsonPath("$.data.points[0].bucketStart")
                        .value("2026-08-27T23:00:00Z"))
                .andExpect(jsonPath("$.data.points[0].depositCustomerCount").value("2"))
                .andExpect(jsonPath("$.data.points[0].depositAmount").value("150.123456"))
                .andExpect(jsonPath("$.data.points[0].withdrawalAmount").value("0.00"));

        verify(statisticsService).getOverview(argThat(query ->
                query.getFrom() != null && query.getTo() != null));
        verify(statisticsService).getRange(argThat(query ->
                query.getFrom() != null && query.getTo() != null));
    }

}
