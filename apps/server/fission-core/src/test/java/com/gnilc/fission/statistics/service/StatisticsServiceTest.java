package com.gnilc.fission.statistics.service;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.service.CustomerPresenceService;
import com.gnilc.fission.statistics.dao.StatisticsDao;
import com.gnilc.fission.statistics.entity.bo.StatisticsBucketBoundary;
import com.gnilc.fission.statistics.entity.bo.StatisticsOverviewBo;
import com.gnilc.fission.statistics.entity.bo.StatisticsRangeSummaryBo;
import com.gnilc.fission.statistics.entity.bo.StatisticsTrendPointBo;
import com.gnilc.fission.statistics.entity.dto.StatisticsOverviewDto;
import com.gnilc.fission.statistics.entity.dto.StatisticsRangeDto;
import com.gnilc.fission.statistics.entity.enums.StatisticsGranularity;
import com.gnilc.fission.statistics.entity.vo.StatisticsOverviewVo;
import com.gnilc.fission.statistics.entity.vo.StatisticsRangeVo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 运营统计查询行为测试。 */
class StatisticsServiceTest {
    private final StatisticsDao statisticsDao = mock(StatisticsDao.class);
    private final CustomerPresenceService presenceService = mock(CustomerPresenceService.class);
    private StatisticsService statisticsService;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        statisticsService = new StatisticsService(
                statisticsDao,
                presenceService,
                new I18nMessageService(source, "en-US"));
    }

    @Test
    void overviewUsesTheClosedTodayRangeAndCountsOnlyEligibleOnlineCustomers() {
        Instant from = Instant.parse("2026-08-27T23:00:00Z");
        Instant to = Instant.parse("2026-08-28T03:47:19Z");
        StatisticsOverviewBo stored = new StatisticsOverviewBo();
        stored.setTodayNewCustomerCount(3L);
        stored.setTotalCustomerCount(30L);
        stored.setTodayInvitedRegistrationCustomerCount(5L);
        stored.setTotalInvitedRegistrationCustomerCount(25L);
        stored.setTodayInvitedEverDepositedCustomerCount(2L);
        stored.setTotalInvitedEverDepositedCustomerCount(11L);
        stored.setTodayDepositCustomerCount(2L);
        stored.setTotalDepositCustomerCount(12L);
        stored.setTodayFirstDepositCustomerCount(1L);
        stored.setTodayDepositAmount(new BigDecimal("150.25"));
        stored.setTotalDepositAmount(new BigDecimal("900.50"));
        stored.setTodayWithdrawalAmount(new BigDecimal("80.00"));
        stored.setTotalWithdrawalAmount(new BigDecimal("400.00"));
        stored.setTodayActiveCustomerCount(4L);
        stored.setTodayWorkEarningAmount(new BigDecimal("12.50"));
        stored.setTotalWorkEarningAmount(new BigDecimal("120.00"));
        when(statisticsDao.selectOverview(from, to)).thenReturn(stored);
        when(statisticsDao.selectOnlineCustomerIds()).thenReturn(List.of(1L, 2L, 3L));
        when(presenceService.countOnline(List.of(1L, 2L, 3L))).thenReturn(2L);
        StatisticsOverviewDto dto = new StatisticsOverviewDto();
        dto.setFrom(from);
        dto.setTo(to);

        StatisticsOverviewVo result = statisticsService.getOverview(dto);

        assertThat(result.getTodayNewCustomerCount()).isEqualTo(3L);
        assertThat(result.getTodayInvitedRegistrationCustomerCount()).isEqualTo(5L);
        assertThat(result.getTotalInvitedRegistrationCustomerCount()).isEqualTo(25L);
        assertThat(result.getTodayInvitedEverDepositedCustomerCount()).isEqualTo(2L);
        assertThat(result.getTotalInvitedEverDepositedCustomerCount()).isEqualTo(11L);
        assertThat(result.getTodayFirstDepositCustomerCount()).isEqualTo(1L);
        assertThat(result.getTodayDepositAmount()).isEqualByComparingTo("150.25");
        assertThat(result.getCurrentOnlineCustomerCount()).isEqualTo(2L);
        verify(statisticsDao).selectOverview(from, to);
        verify(presenceService).countOnline(List.of(1L, 2L, 3L));
    }

    @Test
    void overviewNormalizesMissingInvitedRegistrationCountsToZero() {
        Instant from = Instant.parse("2026-08-27T23:00:00Z");
        Instant to = Instant.parse("2026-08-28T03:47:19Z");
        when(statisticsDao.selectOverview(from, to)).thenReturn(new StatisticsOverviewBo());
        when(statisticsDao.selectOnlineCustomerIds()).thenReturn(List.of());
        StatisticsOverviewDto dto = new StatisticsOverviewDto();
        dto.setFrom(from);
        dto.setTo(to);

        StatisticsOverviewVo result = statisticsService.getOverview(dto);

        assertThat(result.getTodayInvitedRegistrationCustomerCount()).isZero();
        assertThat(result.getTotalInvitedRegistrationCustomerCount()).isZero();
        assertThat(result.getTodayInvitedEverDepositedCustomerCount()).isZero();
        assertThat(result.getTotalInvitedEverDepositedCustomerCount()).isZero();
    }

    @Test
    void rangeRejectsDurationsBeyondTheSelectedGranularityLimit() {
        StatisticsRangeDto hours = range(
                "2026-08-01T00:00:00Z", "2026-08-08T00:00:00.000001Z",
                StatisticsGranularity.HOUR);
        StatisticsRangeDto days = range(
                "2026-01-01T00:00:00Z", "2026-04-01T00:00:00.000001Z",
                StatisticsGranularity.DAY);

        assertThatThrownBy(() -> statisticsService.getRange(hours))
                .isInstanceOf(InvalidArgumentException.class);
        assertThatThrownBy(() -> statisticsService.getRange(days))
                .isInstanceOf(InvalidArgumentException.class);

        verify(statisticsDao, never()).selectRangeSummary(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
        verify(statisticsDao, never()).selectTrend(anyList());
    }

    @Test
    void rangeKeepsTheClosedEndInstantInItsOwnFinalBucket() {
        StatisticsRangeDto dto = range(
                "2026-08-01T00:00:00Z", "2026-08-01T01:00:00Z",
                StatisticsGranularity.HOUR);
        StatisticsRangeSummaryBo summary = new StatisticsRangeSummaryBo();
        when(statisticsDao.selectRangeSummary(dto.getFrom(), dto.getTo()))
                .thenReturn(summary);
        when(statisticsDao.selectTrend(anyList())).thenAnswer(invocation -> {
            List<com.gnilc.fission.statistics.entity.bo.StatisticsBucketBoundary> buckets =
                    invocation.getArgument(0);
            return buckets.stream().map(bucket -> {
                StatisticsTrendPointBo point = new StatisticsTrendPointBo();
                point.setBucketStart(bucket.getLabel());
                return point;
            }).toList();
        });

        StatisticsRangeVo result = statisticsService.getRange(dto);

        assertThat(result.getPoints()).extracting(point -> point.getBucketStart())
                .containsExactly(
                        Instant.parse("2026-08-01T00:00:00Z"),
                        Instant.parse("2026-08-01T01:00:00Z"));
    }

    @Test
    void rangeAlignsPartialBucketsToNaturalLocalHourBoundaries() {
        StatisticsRangeDto dto = range(
                "2026-08-01T09:37:00Z", "2026-08-01T11:12:00Z",
                StatisticsGranularity.HOUR);
        dto.setTimezone("Africa/Lagos");
        List<StatisticsBucketBoundary> captured = new ArrayList<>();
        when(statisticsDao.selectRangeSummary(dto.getFrom(), dto.getTo()))
                .thenReturn(new StatisticsRangeSummaryBo());
        when(statisticsDao.selectTrend(anyList())).thenAnswer(invocation -> {
            captured.addAll(invocation.getArgument(0));
            return List.of();
        });

        statisticsService.getRange(dto);

        assertThat(captured).extracting(StatisticsBucketBoundary::getLabel)
                .containsExactly(
                        Instant.parse("2026-08-01T09:00:00Z"),
                        Instant.parse("2026-08-01T10:00:00Z"),
                        Instant.parse("2026-08-01T11:00:00Z"));
        assertThat(captured).extracting(StatisticsBucketBoundary::getStart)
                .containsExactly(
                        Instant.parse("2026-08-01T09:37:00Z"),
                        Instant.parse("2026-08-01T10:00:00Z"),
                        Instant.parse("2026-08-01T11:00:00Z"));
        assertThat(captured).extracting(StatisticsBucketBoundary::getEnd)
                .containsExactly(
                        Instant.parse("2026-08-01T10:00:00Z"),
                        Instant.parse("2026-08-01T11:00:00Z"),
                        Instant.parse("2026-08-01T11:12:00Z"));
    }

    @Test
    void dailyRangeLimitUsesLocalCalendarDaysAcrossDstFallback() {
        StatisticsRangeDto dto = range(
                "2026-08-04T04:00:00Z", "2026-11-02T05:00:00Z",
                StatisticsGranularity.DAY);
        dto.setTimezone("America/New_York");
        when(statisticsDao.selectRangeSummary(dto.getFrom(), dto.getTo()))
                .thenReturn(new StatisticsRangeSummaryBo());
        when(statisticsDao.selectTrend(anyList())).thenReturn(List.of());

        statisticsService.getRange(dto);

        verify(statisticsDao).selectRangeSummary(dto.getFrom(), dto.getTo());
    }

    @Test
    void rangeRejectsAnInvalidIanaTimezoneBeforeQuerying() {
        StatisticsRangeDto dto = range(
                "2026-08-01T00:00:00Z", "2026-08-02T00:00:00Z",
                StatisticsGranularity.DAY);
        dto.setTimezone("Not/A Timezone");

        assertThatThrownBy(() -> statisticsService.getRange(dto))
                .isInstanceOf(InvalidArgumentException.class);

        verify(statisticsDao, never()).selectRangeSummary(
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    private StatisticsRangeDto range(
            String from,
            String to,
            StatisticsGranularity granularity) {
        StatisticsRangeDto dto = new StatisticsRangeDto();
        dto.setFrom(Instant.parse(from));
        dto.setTo(Instant.parse(to));
        dto.setTimezone("UTC");
        dto.setGranularity(granularity);
        return dto;
    }
}
