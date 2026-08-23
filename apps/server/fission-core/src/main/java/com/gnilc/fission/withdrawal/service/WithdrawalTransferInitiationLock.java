package com.gnilc.fission.withdrawal.service;

import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

@Service
public class WithdrawalTransferInitiationLock {
    private static final String KEY_PREFIX =
            "fission:withdrawal:transfer:initiation:";

    private final RedissonClient redissonClient;

    public WithdrawalTransferInitiationLock(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
    }

    public RLock get(String transactionNo) {
        return redissonClient.getLock(KEY_PREFIX + transactionNo);
    }
}
