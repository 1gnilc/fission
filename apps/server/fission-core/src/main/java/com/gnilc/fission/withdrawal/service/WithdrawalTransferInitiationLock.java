package com.gnilc.fission.withdrawal.service;

import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

/** 为一个确切代付交易号提供跨实例外呼锁，数据库状态和资金锁仍由提现流程维护。 */
@Service
public class WithdrawalTransferInitiationLock {
    private static final String KEY_PREFIX =
            "fission:withdrawal:transfer:initiation:";

    private final RedissonClient redissonClient;

    public WithdrawalTransferInitiationLock(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
    }

    /** 取得该交易号对应的锁句柄；是否等待、持有者判断及释放由外呼编排负责。 */
    public RLock get(String transactionNo) {
        return redissonClient.getLock(KEY_PREFIX + transactionNo);
    }
}
