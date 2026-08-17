package com.gnilc.novum.payment.http;

import java.net.URI;
import java.util.Map;

public interface PaymentProviderHttpClient {
    ProviderHttpResponse postForm(URI endpoint, Map<String, String> fields);
}
