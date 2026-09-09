package com.gnilc.fission.statistics.dao;

import com.gnilc.fission.statistics.model.StatisticsOverviewVo;
import com.gnilc.fission.statistics.model.StatisticsRangeSummaryVo;
import com.gnilc.fission.statistics.model.StatisticsTrendPointVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.util.List;

/** 运营统计聚合查询。 */
@Mapper
public interface StatisticsDao {
    StatisticsOverviewVo selectOverview(
            @Param("from") Instant from,
            @Param("to") Instant to);

    StatisticsRangeSummaryVo selectRangeSummary(
            @Param("from") Instant from,
            @Param("to") Instant to);

    List<StatisticsTrendPointVo> selectTrend(
            @Param("buckets") List<StatisticsBucket> buckets);

    /** 当前启用且参与运营统计的 Customer IDs。 */
    List<Long> selectOnlineCustomerIds();
}
