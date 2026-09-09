package com.gnilc.fission.statistics.query;

import lombok.Data;

import java.time.Instant;

/** 区间运营统计输入。 */
@Data
public class StatisticsRangeQueryDto {
    /** 区间开始时刻，包含。 */
    private Instant from;

    /** 区间结束时刻，包含。 */
    private Instant to;

    /** 趋势时间粒度。 */
    private StatisticsGranularity granularity;

    /** 用于推进自然小时或自然日的 IANA Time Zone ID。 */
    private String timezone;
}
