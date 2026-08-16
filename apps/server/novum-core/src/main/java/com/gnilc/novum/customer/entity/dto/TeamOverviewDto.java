package com.gnilc.novum.customer.entity.dto;

import lombok.Data;

/** 当前 Customer 所在设备的本地日界线输入。 */
@Data
public class TeamOverviewDto {
    private Integer timezoneOffsetMinutes;
}
