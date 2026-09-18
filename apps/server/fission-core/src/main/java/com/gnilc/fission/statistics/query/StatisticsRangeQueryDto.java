package com.gnilc.fission.statistics.query;

import lombok.Data;

import java.time.Instant;

/** 区间运营统计的 UTC 时间范围、趋势粒度与分桶时区输入。 */
@Data
public class StatisticsRangeQueryDto {
    /** 统计范围开始的 UTC 时间点，必填且包含该时刻。 */
    private Instant from;

    /** 统计范围结束的 UTC 时间点，必填且包含该时刻，不得早于开始时间。 */
    private Instant to;

    /** 必填趋势粒度：HOUR 最长查询七天，DAY 最长查询指定时区的九十个自然日。 */
    private StatisticsGranularity granularity;

    /** 必填且可解析的 IANA 时区标识，用于按自然小时或自然日分桶，传入时间点仍为 UTC。 */
    private String timezone;
}
