package com.gnilc.fission.customer.entity.dto;

import lombok.Data;

/** 当前客户团队概览的设备本地日期查询参数。 */
@Data
public class TeamOverviewQueryDto {
    /** 设备当地时间相对 UTC 的偏移分钟数，范围 -720 至 840，东区为正；用于计算本地今日的半开日区间。 */
    private Integer timezoneOffsetMinutes;
}
