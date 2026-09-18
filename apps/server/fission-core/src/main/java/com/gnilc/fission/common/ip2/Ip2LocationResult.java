package com.gnilc.fission.common.ip2;

import lombok.Value;

/** 客户端 IP 及其离线地理位置查询结果，无法取得的值使用 unknown。 */
@Value
public class Ip2LocationResult {
    /** IP 或位置值不可用时使用的稳定输出。 */
    public static final String UNKNOWN = "unknown";

    /** 本次查询使用的客户端 IP；无法取得有效地址时为 unknown。 */
    String ip;
    /** IP 所属国家或地区的两位代码；无法解析时为 unknown。 */
    String countryCode;
    /** IP 所属地区；无法解析时为 unknown。 */
    String region;
    /** IP 所属城市；无法解析时为 unknown。 */
    String city;
}
