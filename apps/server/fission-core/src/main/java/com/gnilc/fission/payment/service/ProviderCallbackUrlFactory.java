package com.gnilc.fission.payment.service;

import com.gnilc.fission.payment.config.PaymentProperties;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

@Component
public class ProviderCallbackUrlFactory {
    private final PaymentProperties properties;

    public ProviderCallbackUrlFactory(PaymentProperties properties) {
        this.properties = properties;
    }

    /** 按操作和交易号生成冻结回调地址；仅本机回环允许 HTTP，浏览器片段不参与服务端路由。 */
    public URI create(PaymentOperation operation, String transactionNo) {
        URI base = properties.getCallbackBaseUrl();
        if (!isAllowedBase(base)) {
            throw new IllegalStateException("Provider callback base URL is invalid");
        }
        String operationPath = operation == PaymentOperation.COLLECTION
                ? "collection"
                : "transfer";
        URI callback = callbackUri(base, operationPath, transactionNo);
        if (callback.getRawUserInfo() != null) {
            throw new IllegalStateException("Provider callback URL is invalid");
        }
        return callback;
    }

    private boolean isAllowedBase(URI base) {
        if (base == null
                || !base.isAbsolute()
                || base.getHost() == null
                || base.getRawUserInfo() != null) {
            return false;
        }
        if ("https".equalsIgnoreCase(base.getScheme())) {
            return true;
        }
        return "http".equalsIgnoreCase(base.getScheme())
                && isLoopback(base.getHost());
    }

    private boolean isLoopback(String host) {
        String normalized = host.toLowerCase(Locale.ROOT);
        return "localhost".equals(normalized)
                || "127.0.0.1".equals(normalized)
                || "::1".equals(normalized)
                || "[::1]".equals(normalized);
    }

    private URI callbackUri(
            URI base,
            String operationPath,
            String transactionNo) {
        String basePath = base.getPath() == null
                ? "" : base.getPath().replaceAll("/+$", "");
        String callbackPath = basePath + "/provider-callback/"
                + operationPath + "/" + transactionNo;
        try {
            // Fragment 不参与服务端 HTTP 路由，生成 Callback 地址时直接忽略。
            return new URI(
                    base.getScheme(),
                    base.getAuthority(),
                    callbackPath,
                    base.getQuery(),
                    null);
        } catch (URISyntaxException exception) {
            throw new IllegalStateException(
                    "Provider callback URL is invalid", exception);
        }
    }
}
