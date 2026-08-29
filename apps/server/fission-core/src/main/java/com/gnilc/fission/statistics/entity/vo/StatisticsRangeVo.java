package com.gnilc.fission.statistics.entity.vo;

import lombok.Data;

import java.util.List;

/** 区间汇总和趋势。 */
@Data
public class StatisticsRangeVo {
    private StatisticsRangeSummaryVo summary;
    private List<StatisticsTrendPointVo> points;
}
