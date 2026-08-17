package com.gnilc.novum.payment.strategy;

import com.gnilc.novum.payment.entity.enums.PaymentProvider;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public final class PaymentChannelStrategyRegistry {
    private final Map<PaymentProvider, PaymentChannelStrategy> strategies;

    public PaymentChannelStrategyRegistry(List<PaymentChannelStrategy> values) {
        EnumMap<PaymentProvider, PaymentChannelStrategy> indexed =
                new EnumMap<>(PaymentProvider.class);
        for (PaymentChannelStrategy strategy : values) {
            PaymentChannelStrategy previous = indexed.put(strategy.provider(), strategy);
            if (previous != null) {
                throw new IllegalStateException(
                        "Multiple Payment Channel Strategies for " + strategy.provider());
            }
        }
        this.strategies = Map.copyOf(indexed);
    }

    public PaymentChannelStrategy require(PaymentProvider provider) {
        PaymentChannelStrategy strategy = strategies.get(provider);
        if (strategy == null) {
            throw new IllegalArgumentException("Unsupported Payment Provider");
        }
        return strategy;
    }
}
