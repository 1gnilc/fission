package com.gnilc.fission.statistics.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.service.CustomerPresenceService;
import com.gnilc.fission.statistics.dao.StatisticsBucket;
import com.gnilc.fission.statistics.dao.StatisticsDao;
import com.gnilc.fission.statistics.model.StatisticsOverviewVo;
import com.gnilc.fission.statistics.model.StatisticsRangeVo;
import com.gnilc.fission.statistics.query.StatisticsGranularity;
import com.gnilc.fission.statistics.query.StatisticsOverviewQueryDto;
import com.gnilc.fission.statistics.query.StatisticsRangeQueryDto;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.time.DateTimeException;
import java.time.Duration;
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

    /** 查询闭区间内的经营概览；在线人数另取当前真实且启用客户的 Redis 在线状态。 */
    public StatisticsOverviewVo getOverview(StatisticsOverviewQueryDto query) {
        validateRange(query == null ? null : query.getFrom(), query == null ? null : query.getTo());
        StatisticsOverviewVo overview = statisticsDao.selectOverview(query.getFrom(), query.getTo());
        overview.setCurrentOnlineCustomerCount(presenceService.countOnline(
                statisticsDao.selectOnlineCustomerIds()));
        return overview;
    }

    /**
     * 查询闭区间的汇总和按展示时区划分的趋势；当前真实客户分类影响历史统计贡献。
     * 汇总与每个分桶独立去重，因此客户人数不能通过各分桶直接相加得到。
     */
    public StatisticsRangeVo getRange(StatisticsRangeQueryDto query) {
        Preconditions.checkArgument(query != null,
                i18nMessageService.get("system.statistics.query.required"));
        validateRange(query.getFrom(), query.getTo());
        Preconditions.checkArgument(query.getGranularity() != null,
                i18nMessageService.get("system.statistics.granularity.required"));
        ZoneId timezone = parseTimezone(query.getTimezone());
        Preconditions.checkArgument(isWithinRangeLimit(query, timezone),
                i18nMessageService.get(query.getGranularity() == StatisticsGranularity.HOUR
                        ? "system.statistics.hour.range.exceeded"
                        : "system.statistics.day.range.exceeded"));

        List<StatisticsBucket> buckets = createBuckets(query, timezone);
        StatisticsRangeVo result = new StatisticsRangeVo();
        result.setSummary(statisticsDao.selectRangeSummary(query.getFrom(), query.getTo()));
        result.setPoints(statisticsDao.selectTrend(buckets));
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

    /** 保留自然分桶的标识，只裁剪实际查询区间；最后的闭区间端点不能遗漏或在相邻桶重复计入。 */
    private List<StatisticsBucket> createBuckets(
            StatisticsRangeQueryDto query,
            ZoneId timezone) {
        List<StatisticsBucket> buckets = new ArrayList<>();
        ZonedDateTime from = query.getFrom().atZone(timezone);
        ZonedDateTime current = query.getGranularity() == StatisticsGranularity.HOUR
                ? from.withMinute(0).withSecond(0).withNano(0)
                : from.toLocalDate().atStartOfDay(timezone);
        int index = 0;
        while (!current.toInstant().isAfter(query.getTo())) {
            ZonedDateTime next = query.getGranularity() == StatisticsGranularity.HOUR
                    ? current.plusHours(1) : current.plusDays(1);
            Instant start = current.toInstant().isBefore(query.getFrom())
                    ? query.getFrom() : current.toInstant();
            Instant end = next.toInstant().isAfter(query.getTo())
                    ? query.getTo() : next.toInstant();
            // 普通桶为前闭后开；查询终点恰落在自然边界时，仍生成包含该瞬间的末桶。
            boolean endInclusive = next.toInstant().isAfter(query.getTo())
                    || current.toInstant().equals(query.getTo());
            buckets.add(new StatisticsBucket(
                    index++, current.toInstant(), start, end, endInclusive));
            if (endInclusive) {
                break;
            }
            current = next;
        }
        return buckets;
    }

    /** 小时范围按实际经过时长限制；日范围按当地日历推进，避免 DST 把一天固定当作 24 小时。 */
    private boolean isWithinRangeLimit(
            StatisticsRangeQueryDto query,
            ZoneId timezone) {
        if (query.getGranularity() == StatisticsGranularity.HOUR) {
            return Duration.between(query.getFrom(), query.getTo())
                    .compareTo(MAX_HOUR_RANGE) <= 0;
        }
        return !query.getTo().atZone(timezone).isAfter(
                query.getFrom().atZone(timezone).plusDays(MAX_DAY_RANGE));
    }
}
