package com.gnilc.fission.statistics.dao;

import com.gnilc.fission.statistics.entity.bo.StatisticsBucketBoundary;
import com.gnilc.fission.statistics.entity.bo.StatisticsOverviewBo;
import com.gnilc.fission.statistics.entity.bo.StatisticsRangeSummaryBo;
import com.gnilc.fission.statistics.entity.bo.StatisticsTrendPointBo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.util.List;

/** 运营统计聚合查询。 */
@Mapper
public interface StatisticsDao {
    StatisticsOverviewBo selectOverview(
            @Param("from") Instant from,
            @Param("to") Instant to);

    StatisticsRangeSummaryBo selectRangeSummary(
            @Param("from") Instant from,
            @Param("to") Instant to);

    List<StatisticsTrendPointBo> selectTrend(
            @Param("buckets") List<StatisticsBucketBoundary> buckets);

    /** 当前启用且参与运营统计的 Customer IDs。 */
    List<Long> selectOnlineCustomerIds();
}
