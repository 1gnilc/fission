package com.gnilc.fission.payment.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.payment")
public class PaymentProperties {
    private URI callbackBaseUrl;
    private Duration connectTimeout = Duration.ofSeconds(15);
    private Duration responseTimeout = Duration.ofSeconds(60);
}
