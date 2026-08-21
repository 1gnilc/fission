package com.gnilc.novum.withdrawal.service;

import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

@Service
public class WithdrawalTransferInitiationLock {
    private static final String KEY_PREFIX =
            "novum:withdrawal:transfer:initiation:";

    private final RedissonClient redissonClient;

    public WithdrawalTransferInitiationLock(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
    }

    public RLock get(String transactionNo) {
        return redissonClient.getLock(KEY_PREFIX + transactionNo);
    }
}
