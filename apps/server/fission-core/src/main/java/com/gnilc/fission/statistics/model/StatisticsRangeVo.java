package com.gnilc.fission.statistics.model;

import lombok.Data;

import java.util.List;

/** 查询区间的运营汇总与按时间桶排列的趋势点。 */
@Data
public class StatisticsRangeVo {
    /** 整个查询闭区间的汇总结果，人数跨桶去重。 */
    private StatisticsRangeSummaryVo summary;
    /** 按自然时间桶起点升序排列的趋势结果，空桶指标补零。 */
    private List<StatisticsTrendPointVo> points;
}
