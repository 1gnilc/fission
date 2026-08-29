package com.gnilc.fission.statistics.entity.bo;

import lombok.Value;

import java.time.Instant;

/** 传给 Mapper 的一个趋势时间桶边界。 */
@Value
public class StatisticsBucketBoundary {
    Integer index;
    Instant label;
    Instant start;
    Instant end;
    Boolean last;
}
