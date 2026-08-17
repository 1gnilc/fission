package com.gnilc.novum.payment.service;

import com.gnilc.novum.payment.config.PaymentProperties;
import com.gnilc.novum.payment.entity.enums.PaymentOperation;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Locale;

@Component
public class ProviderCallbackUrlFactory {
    private final PaymentProperties properties;

    public ProviderCallbackUrlFactory(PaymentProperties properties) {
        this.properties = properties;
    }

    public URI create(PaymentOperation operation, String transactionNo) {
        URI base = properties.getCallbackBaseUrl();
        if (!isAllowedBase(base)) {
            throw new IllegalStateException("Provider callback base URL is invalid");
        }
        String operationPath = operation == PaymentOperation.COLLECTION
                ? "collection"
                : "transfer";
        String prefix = base.toString().replaceAll("/+$", "");
        URI callback = URI.create(prefix + "/provider-callback/"
                + operationPath + "/" + transactionNo);
        if (callback.getFragment() != null || callback.getRawUserInfo() != null) {
            throw new IllegalStateException("Provider callback URL is invalid");
        }
        return callback;
    }

    private boolean isAllowedBase(URI base) {
        if (base == null
                || !base.isAbsolute()
                || base.getHost() == null
                || base.getRawUserInfo() != null
                || base.getFragment() != null) {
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
}
