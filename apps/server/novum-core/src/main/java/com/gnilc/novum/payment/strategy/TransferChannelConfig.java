package com.gnilc.novum.payment.strategy;

import java.net.URI;

public record TransferChannelConfig(
        String mchId,
        String providerChannelCode,
        URI endpoint,
        String secret) {
    @Override
    public String toString() {
        return "TransferChannelConfig[mchId=" + mchId
                + ", providerChannelCode=" + providerChannelCode
                + ", endpoint=" + endpoint
                + ", secret=[REDACTED]]";
    }
}
