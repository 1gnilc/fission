package com.gnilc.novum.common.ip2;

/**
 * 一次 Client IP 的 IP2Location 查询结果。
 *
 * @param ip 已查询的 Client IP Literal，无法解析请求 IP 时为 {@code unknown}
 * @param countryCode IP2Location 返回的国家代码，不可用时为 {@code unknown}
 * @param region IP2Location 返回的地区，不可用时为 {@code unknown}
 * @param city IP2Location 返回的城市，不可用时为 {@code unknown}
 */
public record Ip2LocationResult(
        String ip,
        String countryCode,
        String region,
        String city) {
    /** IP 或位置值不可用时使用的稳定输出。 */
    public static final String UNKNOWN = "unknown";

}
