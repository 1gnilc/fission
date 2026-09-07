package com.gnilc.fission.statistics.dao;

import com.gnilc.fission.statistics.model.StatisticsOverview;
import com.gnilc.fission.statistics.model.StatisticsRangeSummary;
import com.gnilc.fission.statistics.model.StatisticsTrendPoint;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.util.List;

/** 运营统计聚合查询。 */
@Mapper
public interface StatisticsDao {
    StatisticsOverview selectOverview(
            @Param("from") Instant from,
            @Param("to") Instant to);

    StatisticsRangeSummary selectRangeSummary(
            @Param("from") Instant from,
            @Param("to") Instant to);

    List<StatisticsTrendPoint> selectTrend(
            @Param("buckets") List<StatisticsBucket> buckets);

    /** 当前启用且参与运营统计的 Customer IDs。 */
    List<Long> selectOnlineCustomerIds();
}
