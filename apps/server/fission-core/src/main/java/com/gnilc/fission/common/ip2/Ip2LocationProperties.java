package com.gnilc.fission.common.ip2;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

/** IP2Location 离线数据库配置。 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.ip2-location")
public class Ip2LocationProperties {
    /** IP2Location 离线数据库文件在当前服务器上的路径。 */
    private Path database;
}
