package com.gnilc.fission.statistics.dao;

import lombok.Value;

import java.time.Instant;

/** 传给 Mapper 的一个趋势时间桶边界。 */
@Value
public class StatisticsBucket {
    int index;
    Instant bucketStart;
    Instant from;
    Instant to;
    boolean endInclusive;
}
