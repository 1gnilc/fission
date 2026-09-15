package com.gnilc.fission.statistics.service;

import com.gnilc.common.base.Preconditions;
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
import com.gnilc.fission.statistics.entity.vo.StatisticsRangeSummaryVo;
import com.gnilc.fission.statistics.entity.vo.StatisticsRangeVo;
import com.gnilc.fission.statistics.entity.vo.StatisticsTrendPointVo;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/** 查询当前真实 Customer 口径下的运营统计。 */
@Service
public class StatisticsService {
    private static final Duration MAX_HOUR_RANGE = Duration.ofDays(7);
    private static final long MAX_DAY_RANGE = 90;

    private final StatisticsDao statisticsDao;
    private final CustomerPresenceService presenceService;
    private final I18nMessageService i18nMessageService;

    /** 创建运营统计服务。 */
    public StatisticsService(
            StatisticsDao statisticsDao,
            CustomerPresenceService presenceService,
            I18nMessageService i18nMessageService) {
        this.statisticsDao = statisticsDao;
        this.presenceService = presenceService;
        this.i18nMessageService = i18nMessageService;
    }

    /** 查询经营概览。 */
    public StatisticsOverviewVo getOverview(StatisticsOverviewDto dto) {
        validateRange(dto == null ? null : dto.getFrom(), dto == null ? null : dto.getTo());
        StatisticsOverviewBo stored = statisticsDao.selectOverview(dto.getFrom(), dto.getTo());
        StatisticsOverviewVo result = toOverview(stored);
        result.setCurrentOnlineCustomerCount(presenceService.countOnline(
                statisticsDao.selectOnlineCustomerIds()));
        return result;
    }

    /** 查询区间汇总及趋势。 */
    public StatisticsRangeVo getRange(StatisticsRangeDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.statistics.query.required"));
        validateRange(dto.getFrom(), dto.getTo());
        Preconditions.checkArgument(dto.getGranularity() != null,
                i18nMessageService.get("system.statistics.granularity.required"));
        ZoneId timezone = parseTimezone(dto.getTimezone());
        Preconditions.checkArgument(isWithinRangeLimit(dto, timezone),
                i18nMessageService.get(dto.getGranularity() == StatisticsGranularity.HOUR
                        ? "system.statistics.hour.range.exceeded"
                        : "system.statistics.day.range.exceeded"));

        List<StatisticsBucketBoundary> buckets = createBuckets(dto, timezone);
        StatisticsRangeVo result = new StatisticsRangeVo();
        result.setSummary(toRangeSummary(statisticsDao.selectRangeSummary(
                dto.getFrom(), dto.getTo())));
        result.setPoints(statisticsDao.selectTrend(buckets).stream()
                .map(this::toTrendPoint)
                .toList());
        return result;
    }

    private void validateRange(Instant from, Instant to) {
        Preconditions.checkArgument(from != null && to != null && !from.isAfter(to),
                i18nMessageService.get("system.statistics.range.invalid"));
    }

    private ZoneId parseTimezone(String timezone) {
        Preconditions.checkArgument(StringUtils.isNotBlank(timezone),
                i18nMessageService.get("system.statistics.timezone.invalid"));
        try {
            return ZoneId.of(timezone);
        } catch (DateTimeException exception) {
            throw new com.gnilc.common.exception.InvalidArgumentException(
                    i18nMessageService.get("system.statistics.timezone.invalid"), exception);
        }
    }

    private List<StatisticsBucketBoundary> createBuckets(
            StatisticsRangeDto dto,
            ZoneId timezone) {
        List<StatisticsBucketBoundary> buckets = new ArrayList<>();
        ZonedDateTime from = dto.getFrom().atZone(timezone);
        ZonedDateTime current = dto.getGranularity() == StatisticsGranularity.HOUR
                ? from.withMinute(0).withSecond(0).withNano(0)
                : from.toLocalDate().atStartOfDay(timezone);
        int index = 0;
        while (!current.toInstant().isAfter(dto.getTo())) {
            ZonedDateTime next = dto.getGranularity() == StatisticsGranularity.HOUR
                    ? current.plusHours(1) : current.plusDays(1);
            Instant start = current.toInstant().isBefore(dto.getFrom())
                    ? dto.getFrom() : current.toInstant();
            Instant end = next.toInstant().isAfter(dto.getTo())
                    ? dto.getTo() : next.toInstant();
            boolean last = next.toInstant().isAfter(dto.getTo())
                    || current.toInstant().equals(dto.getTo());
            buckets.add(new StatisticsBucketBoundary(
                    index++, current.toInstant(), start, end, last));
            if (last) {
                break;
            }
            current = next;
        }
        return buckets;
    }

    private boolean isWithinRangeLimit(
            StatisticsRangeDto dto,
            ZoneId timezone) {
        if (dto.getGranularity() == StatisticsGranularity.HOUR) {
            return Duration.between(dto.getFrom(), dto.getTo())
                    .compareTo(MAX_HOUR_RANGE) <= 0;
        }
        return !dto.getTo().atZone(timezone).isAfter(
                dto.getFrom().atZone(timezone).plusDays(MAX_DAY_RANGE));
    }

    private StatisticsOverviewVo toOverview(StatisticsOverviewBo stored) {
        StatisticsOverviewBo source = stored == null ? new StatisticsOverviewBo() : stored;
        StatisticsOverviewVo result = new StatisticsOverviewVo();
        result.setTodayNewCustomerCount(zero(source.getTodayNewCustomerCount()));
        result.setTotalCustomerCount(zero(source.getTotalCustomerCount()));
        result.setTodayInvitedRegistrationCustomerCount(zero(
                source.getTodayInvitedRegistrationCustomerCount()));
        result.setTotalInvitedRegistrationCustomerCount(zero(
                source.getTotalInvitedRegistrationCustomerCount()));
        result.setTodayInvitedEverDepositedCustomerCount(zero(
                source.getTodayInvitedEverDepositedCustomerCount()));
        result.setTotalInvitedEverDepositedCustomerCount(zero(
                source.getTotalInvitedEverDepositedCustomerCount()));
        result.setTodayDirectRegistrationCustomerCount(zero(
                source.getTodayDirectRegistrationCustomerCount()));
        result.setTotalDirectRegistrationCustomerCount(zero(
                source.getTotalDirectRegistrationCustomerCount()));
        result.setTodayDirectEverDepositedCustomerCount(zero(
                source.getTodayDirectEverDepositedCustomerCount()));
        result.setTotalDirectEverDepositedCustomerCount(zero(
                source.getTotalDirectEverDepositedCustomerCount()));
        result.setTodayDepositCustomerCount(zero(source.getTodayDepositCustomerCount()));
        result.setTotalDepositCustomerCount(zero(source.getTotalDepositCustomerCount()));
        result.setTodayFirstDepositCustomerCount(zero(source.getTodayFirstDepositCustomerCount()));
        result.setTodayDepositAmount(zero(source.getTodayDepositAmount()));
        result.setTotalDepositAmount(zero(source.getTotalDepositAmount()));
        result.setTodayWithdrawalAmount(zero(source.getTodayWithdrawalAmount()));
        result.setTotalWithdrawalAmount(zero(source.getTotalWithdrawalAmount()));
        result.setTodayActiveCustomerCount(zero(source.getTodayActiveCustomerCount()));
        result.setTodayWorkEarningAmount(zero(source.getTodayWorkEarningAmount()));
        result.setTotalWorkEarningAmount(zero(source.getTotalWorkEarningAmount()));
        return result;
    }

    private StatisticsRangeSummaryVo toRangeSummary(StatisticsRangeSummaryBo stored) {
        StatisticsRangeSummaryBo source = stored == null
                ? new StatisticsRangeSummaryBo() : stored;
        StatisticsRangeSummaryVo result = new StatisticsRangeSummaryVo();
        result.setInvitedRegistrationCustomerCount(zero(source.getInvitedRegistrationCustomerCount()));
        result.setInvitedEverDepositedCustomerCount(zero(source.getInvitedEverDepositedCustomerCount()));
        result.setDirectRegistrationCustomerCount(zero(source.getDirectRegistrationCustomerCount()));
        result.setDirectEverDepositedCustomerCount(zero(source.getDirectEverDepositedCustomerCount()));
        result.setNewCustomerCount(zero(source.getNewCustomerCount()));
        result.setDepositCustomerCount(zero(source.getDepositCustomerCount()));
        result.setFirstDepositCustomerCount(zero(source.getFirstDepositCustomerCount()));
        result.setDepositAmount(zero(source.getDepositAmount()));
        result.setWithdrawalAmount(zero(source.getWithdrawalAmount()));
        result.setActiveCustomerCount(zero(source.getActiveCustomerCount()));
        return result;
    }

    private StatisticsTrendPointVo toTrendPoint(StatisticsTrendPointBo stored) {
        StatisticsTrendPointVo result = new StatisticsTrendPointVo();
        result.setBucketStart(stored.getBucketStart());
        result.setInvitedRegistrationCustomerCount(zero(stored.getInvitedRegistrationCustomerCount()));
        result.setInvitedEverDepositedCustomerCount(zero(stored.getInvitedEverDepositedCustomerCount()));
        result.setDirectRegistrationCustomerCount(zero(stored.getDirectRegistrationCustomerCount()));
        result.setDirectEverDepositedCustomerCount(zero(stored.getDirectEverDepositedCustomerCount()));
        result.setNewCustomerCount(zero(stored.getNewCustomerCount()));
        result.setDepositCustomerCount(zero(stored.getDepositCustomerCount()));
        result.setFirstDepositCustomerCount(zero(stored.getFirstDepositCustomerCount()));
        result.setDepositAmount(zero(stored.getDepositAmount()));
        result.setWithdrawalAmount(zero(stored.getWithdrawalAmount()));
        result.setActiveCustomerCount(zero(stored.getActiveCustomerCount()));
        return result;
    }

    private long zero(Long value) {
        return value == null ? 0L : value;
    }

    private BigDecimal zero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
