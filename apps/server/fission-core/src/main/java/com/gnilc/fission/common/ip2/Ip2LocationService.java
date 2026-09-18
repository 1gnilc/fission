package com.gnilc.fission.common.ip2;

import com.google.common.net.InetAddresses;
import com.ip2location.IP2Location;
import com.ip2location.IPResult;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** 从当前 Servlet 请求解析 Client IP，并使用离线 IP2Location 数据库查询位置。 */
@Slf4j
public class Ip2LocationService {
    private static final String FORWARDED_FOR_HEADER = "X-Forwarded-For";
    private static final String LOOKUP_SUCCESS = "OK";

    private final IP2Location database;

    /** 使用配置的 IP2Location 数据库创建位置查询服务。 */
    @Autowired
    public Ip2LocationService(Ip2LocationProperties properties) {
        this(load(properties.getDatabase()));
    }

    /** 使用指定 IP2Location 实例创建位置查询服务。 */
    Ip2LocationService(IP2Location database) {
        this.database = database;
    }

    /** 查询当前请求的 Client IP 及位置；不可用的值返回 {@code unknown}。 */
    public Ip2LocationResult getLocation() {
        String ip = getRequestIp();
        IPResult location = query(ip);
        if (location == null) {
            return new Ip2LocationResult(
                    ip,
                    Ip2LocationResult.UNKNOWN,
                    Ip2LocationResult.UNKNOWN,
                    Ip2LocationResult.UNKNOWN);
        }
        return new Ip2LocationResult(
                ip,
                valueOrUnknown(location.getCountryShort()),
                valueOrUnknown(location.getRegion()),
                valueOrUnknown(location.getCity()));
    }

    /** 查询当前请求 Client IP 对应的地区。 */
    public String getRegion() {
        return getRegion(getRequestIp());
    }

    /** 查询指定 IP Literal 对应的地区。 */
    public String getRegion(String ip) {
        IPResult location = query(ip);
        return location == null
                ? Ip2LocationResult.UNKNOWN
                : valueOrUnknown(location.getRegion());
    }

    /** 从请求解析第一个有效 Client IP Literal，优先使用 X-Forwarded-For；本方法不验证代理来源。 */
    public String getRequestIp() {
        HttpServletRequest request = currentRequest();
        if (request == null) {
            return Ip2LocationResult.UNKNOWN;
        }
        String forwardedFor = request.getHeader(FORWARDED_FOR_HEADER);
        if (StringUtils.isNotBlank(forwardedFor)) {
            for (String candidate : forwardedFor.split(",")) {
                String address = candidate.trim();
                if (InetAddresses.isInetAddress(address)) {
                    return address;
                }
            }
        }
        String remoteAddress = StringUtils.trimToNull(request.getRemoteAddr());
        return remoteAddress != null && InetAddresses.isInetAddress(remoteAddress)
                ? remoteAddress
                : Ip2LocationResult.UNKNOWN;
    }

    /** 关闭离线 IP2Location 数据库。 */
    @PreDestroy
    void close() {
        if (database != null) {
            database.Close();
        }
    }

    /** 读取当前 Web 请求；非 Web 执行环境返回 {@code null}。 */
    private HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes()
                instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest();
        }
        return null;
    }

    /** 使用离线数据库查询有效 IP Literal。 */
    private IPResult query(String ip) {
        if (database == null || !InetAddresses.isInetAddress(ip)) {
            return null;
        }
        try {
            IPResult result = database.IPQuery(ip);
            if (result == null || !LOOKUP_SUCCESS.equals(result.getStatus())) {
                log.warn("IP2Location lookup returned status {} for IP {}",
                        result == null ? null : result.getStatus(), ip);
                return null;
            }
            return result;
        } catch (IOException exception) {
            log.warn("IP2Location lookup failed for IP {}", ip, exception);
            return null;
        }
    }

    /** 将空白位置值转换为稳定的 unknown 输出。 */
    private String valueOrUnknown(String value) {
        return StringUtils.defaultIfBlank(
                StringUtils.trim(value), Ip2LocationResult.UNKNOWN);
    }

    /** 加载可选的 IP2Location 离线数据库。 */
    private static IP2Location load(Path databasePath) {
        if (databasePath == null) {
            return null;
        }
        if (!Files.isRegularFile(databasePath) || !Files.isReadable(databasePath)) {
            log.warn("IP2Location database is not readable: {}", databasePath);
            return null;
        }
        IP2Location database = new IP2Location();
        try {
            database.Open(databasePath.toString(), true);
            return database;
        } catch (IOException exception) {
            log.warn("IP2Location database could not be loaded: {}", databasePath, exception);
            return null;
        }
    }
}
