package com.gnilc.fission.statistics.model;

import lombok.Data;

import java.util.List;

/** 区间汇总和趋势。 */
@Data
public class StatisticsRange {
    private StatisticsRangeSummary summary;
    private List<StatisticsTrendPoint> points;
}
