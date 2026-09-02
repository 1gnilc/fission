package com.gnilc.fission.session;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;

/**
 * 管理客户会话。
 */
@Service
@Slf4j
public class CustomerSessionManager implements SessionManager {
    private static final SessionPolicy POLICY = new SessionPolicy(
            "customer", "customer", Duration.ofDays(7), Duration.ofDays(30));

    private final SessionEngine sessionEngine;

    /** 使用 Redis 创建 Customer Session Manager。 */
    @Autowired
    public CustomerSessionManager(StringRedisTemplate redis) {
        this(new SessionEngine(POLICY, new SessionRedisStore(redis)));
    }

    /** 使用指定 Session Engine 创建 Customer Session Manager。 */
    CustomerSessionManager(SessionEngine sessionEngine) {
        this.sessionEngine = sessionEngine;
    }

    /** 判断 Token 是否属于 Customer Access Token 命名空间。 */
    @Override
    public boolean supportsAccessToken(String token) {
        return sessionEngine.supportsAccessToken(token);
    }

    /** 为 Customer 创建 Session。 */
    @Override
    public SessionTokenPair createSession(Long userId) {
        return sessionEngine.createSession(userId);
    }

    /** 校验 Customer Access Token。 */
    @Override
    public Long validateAccessToken(String accessToken) {
        return sessionEngine.validateAccessToken(accessToken);
    }

    /** 刷新 Customer Session。 */
    @Override
    public SessionTokenPair refreshSession(String refreshToken) {
        return sessionEngine.refreshSession(refreshToken);
    }

    /** 解析有效 Refresh Token 对应的 RBAC User ID。 */
    public Long resolveRefreshUserId(String refreshToken) {
        return sessionEngine.resolveRefreshUserId(refreshToken);
    }

    /** 注销 Refresh Token 对应的 Customer Session。 */
    @Override
    public boolean logout(String refreshToken) {
        return sessionEngine.logout(refreshToken);
    }

    /** 撤销 RBAC User 的全部 Customer Sessions。 */
    @Override
    public void cleanupUserSessions(Long userId) {
        sessionEngine.cleanupUserSessions(userId);
    }

    /** 在当前事务提交后撤销 RBAC User 的全部 Customer Sessions。 */
    public void cleanupUserSessionsAfterCommit(Long userId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        /** 执行提交后的 Customer Session 撤销。 */
                        @Override
                        public void afterCommit() {
                            try {
                                cleanupUserSessions(userId);
                            } catch (RuntimeException exception) {
                                log.error(
                                        "Customer Session revocation failed after commit for user {}",
                                        userId,
                                        exception);
                            }
                        }
                    });
            return;
        }
        cleanupUserSessions(userId);
    }
}
