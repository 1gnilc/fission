package com.gnilc.fission.statistics.query;

/** 运营统计趋势的自然时间桶粒度。 */
public enum StatisticsGranularity {
    /** 按指定时区自然小时生成趋势桶。 */
    HOUR,

    /** 按指定时区自然日生成趋势桶。 */
    DAY
}
