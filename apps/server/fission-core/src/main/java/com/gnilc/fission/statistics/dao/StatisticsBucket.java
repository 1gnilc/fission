package com.gnilc.fission.statistics.dao;

import lombok.Value;

import java.time.Instant;

/** 统计趋势查询的时间桶边界，保持自然时间桶与实际查询范围分离。 */
@Value
public class StatisticsBucket {
    /** 从零开始的桶序号，用于保持趋势输出顺序。 */
    int index;
    /** 所属自然时间桶起点的 UTC 时间点，可能早于查询范围开始时刻。 */
    Instant bucketStart;
    /** 时间桶与查询范围交集的 UTC 下界，包含。 */
    Instant from;
    /** 时间桶与查询范围交集的 UTC 上界，是否包含由 endInclusive 决定。 */
    Instant to;
    /** 是否包含桶上界；普通桶右侧开放，覆盖查询终点的最后一桶右侧闭合。 */
    boolean endInclusive;
}
