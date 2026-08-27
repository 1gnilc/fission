package com.gnilc.fission.payment.strategy;

import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** 按 Provider 建立唯一 Strategy 索引，启动阶段即拒绝重复实现。 */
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

    /** 获取指定 Provider 的实现；缺失实现属于配置或程序错误。 */
    public PaymentChannelStrategy require(PaymentProvider provider) {
        PaymentChannelStrategy strategy = strategies.get(provider);
        if (strategy == null) {
            throw new IllegalArgumentException("Unsupported Payment Provider");
        }
        return strategy;
    }

    /** 判断 Provider 是否已有可执行 Strategy。 */
    public boolean supports(PaymentProvider provider) {
        return strategies.containsKey(provider);
    }
}
