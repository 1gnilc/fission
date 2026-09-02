package com.gnilc.fission.session;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 管理后台管理员会话。
 */
@Service
public class AdminSessionManager implements SessionManager {
    private static final SessionPolicy POLICY = new SessionPolicy(
            "sys_admin", "sys:admin", Duration.ofDays(7), Duration.ofDays(30));

    private final SessionEngine sessionEngine;

    @Autowired
    public AdminSessionManager(StringRedisTemplate redis) {
        this(new SessionEngine(POLICY, new SessionRedisStore(redis)));
    }

    AdminSessionManager(SessionEngine sessionEngine) {
        this.sessionEngine = sessionEngine;
    }

    @Override
    public boolean supportsAccessToken(String token) {
        return sessionEngine.supportsAccessToken(token);
    }

    @Override
    public SessionTokenPair createSession(Long userId) {
        return sessionEngine.createSession(userId);
    }

    @Override
    public Long validateAccessToken(String accessToken) {
        return sessionEngine.validateAccessToken(accessToken);
    }

    @Override
    public SessionTokenPair refreshSession(String refreshToken) {
        return sessionEngine.refreshSession(refreshToken);
    }

    @Override
    public boolean logout(String refreshToken) {
        return sessionEngine.logout(refreshToken);
    }

    @Override
    public void cleanupUserSessions(Long userId) {
        sessionEngine.cleanupUserSessions(userId);
    }
}
