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
    /** 按 UTC 闭区间查询概览，累计指标和当前真实客户分类由查询自身确定。 */
    StatisticsOverviewVo selectOverview(
            @Param("from") Instant from,
            @Param("to") Instant to);

    /** 对完整区间独立去重并聚合，结果不由趋势桶求和得出。 */
    StatisticsRangeSummaryVo selectRangeSummary(
            @Param("from") Instant from,
            @Param("to") Instant to);

    /** 按调用方已构造的非空桶列表查询；每桶携带实际截取区间和右端点是否包含的规则。 */
    List<StatisticsTrendPointVo> selectTrend(
            @Param("buckets") List<StatisticsBucket> buckets);

    /** 当前启用且参与运营统计的 Customer IDs。 */
    List<Long> selectOnlineCustomerIds();
}
