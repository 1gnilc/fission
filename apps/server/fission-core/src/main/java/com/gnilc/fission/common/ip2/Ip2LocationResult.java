package com.gnilc.fission.common.ip2;

import lombok.Value;

/**
 * 一次 Client IP 的 IP2Location 查询结果。
 *
 */
@Value
public class Ip2LocationResult {
    /** IP 或位置值不可用时使用的稳定输出。 */
    public static final String UNKNOWN = "unknown";

    String ip;
    String countryCode;
    String region;
    String city;
}
