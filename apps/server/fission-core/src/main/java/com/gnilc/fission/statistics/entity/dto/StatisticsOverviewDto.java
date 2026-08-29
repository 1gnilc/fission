package com.gnilc.fission.statistics.entity.dto;

import lombok.Data;

import java.time.Instant;

/** 经营概览中“今日”的 UTC 闭区间。 */
@Data
public class StatisticsOverviewDto {
    /** 今日开始时刻，包含。 */
    private Instant from;

    /** 当前查询时刻，包含。 */
    private Instant to;
}
