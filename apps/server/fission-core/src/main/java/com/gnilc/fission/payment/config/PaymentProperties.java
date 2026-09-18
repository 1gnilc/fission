package com.gnilc.fission.payment.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;

/** 支付 Provider 外呼与回调地址生成所需的部署配置。 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.payment")
public class PaymentProperties {
    /** 生成 Provider 回调地址的公共基址；要求 HTTPS，本机回环地址可使用 HTTP，不允许用户信息。 */
    private URI callbackBaseUrl;
    /** 建立 Provider HTTP 连接的超时时长，默认十五秒。 */
    private Duration connectTimeout = Duration.ofSeconds(15);
    /** 单次 Provider HTTP 请求的超时时长，默认六十秒。 */
    private Duration responseTimeout = Duration.ofSeconds(60);
}
