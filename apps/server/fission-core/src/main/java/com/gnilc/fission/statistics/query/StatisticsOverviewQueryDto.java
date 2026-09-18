package com.gnilc.fission.statistics.query;

import lombok.Data;

import java.time.Instant;

/** 经营概览中“今日”的客户端指定 UTC 闭区间。 */
@Data
public class StatisticsOverviewQueryDto {
    /** 统计范围开始的 UTC 时间点，必填且包含该时刻。 */
    private Instant from;

    /** 统计范围结束的 UTC 时间点，必填且包含该时刻，不得早于开始时间。 */
    private Instant to;
}
