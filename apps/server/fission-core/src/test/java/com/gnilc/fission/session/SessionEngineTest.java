package com.gnilc.fission.session;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SessionEngineTest {
    private final SessionPolicy policy = new SessionPolicy(
            "customer", "customer", Duration.ofDays(7), Duration.ofDays(30));
    private final SessionRedisStore store = mock(SessionRedisStore.class);
    private final SessionEngine sessionEngine = new SessionEngine(policy, store);

    @Test
    void createAndValidateSessionUseTheConfiguredNamespace() {
        SessionTokenPair pair = sessionEngine.createSession(5L);
        when(store.hasAccessToken(policy, 5L, pair.getAccessToken())).thenReturn(true);

        assertThat(sessionEngine.validateAccessToken(pair.getAccessToken())).isEqualTo(5L);
        verify(store).saveSession(policy, 5L, pair.getAccessToken(), pair.getRefreshToken());
    }

    @Test
    void refreshRotatesOnlyAccessToken() {
        SessionTokenCodec codec = new SessionTokenCodec("customer");
        String refresh = codec.issue(7L);
        String oldAccess = codec.issue(7L);
        when(store.hasRefreshToken(policy, 7L, refresh)).thenReturn(true);
        when(store.getPairedAccessToken(policy, 7L, refresh)).thenReturn(oldAccess);
        when(store.rotateAccessToken(
                org.mockito.ArgumentMatchers.eq(policy),
                org.mockito.ArgumentMatchers.eq(7L),
                org.mockito.ArgumentMatchers.eq(refresh),
                org.mockito.ArgumentMatchers.eq(oldAccess),
                anyString())).thenReturn(true);

        SessionTokenPair pair = sessionEngine.refreshSession(refresh);

        assertThat(pair.getRefreshToken()).isEqualTo(refresh);
        assertThat(pair.getAccessToken()).isNotEqualTo(oldAccess);
        verify(store).rotateAccessToken(policy, 7L, refresh, oldAccess, pair.getAccessToken());
    }

    @Test
    void failedRefreshAndForeignTokensAreRejected() {
        assertThat(sessionEngine.validateAccessToken("sys_admin.8.value")).isNull();
        assertThat(sessionEngine.refreshSession("sys_admin.8.value")).isNull();

        SessionTokenCodec codec = new SessionTokenCodec("customer");
        String refresh = codec.issue(8L);
        when(store.hasRefreshToken(policy, 8L, refresh)).thenReturn(true);
        when(store.getPairedAccessToken(policy, 8L, refresh)).thenReturn("old");
        assertThat(sessionEngine.refreshSession(refresh)).isNull();
    }

    @Test
    void logoutAndCleanupUseTheConfiguredNamespace() {
        SessionTokenCodec codec = new SessionTokenCodec("customer");
        String refresh = codec.issue(9L);
        when(store.deleteSession(policy, 9L, refresh)).thenReturn(true);

        assertThat(sessionEngine.logout(refresh)).isTrue();

        verify(store).deleteSession(policy, 9L, refresh);
        sessionEngine.cleanupUserSessions(9L);
        verify(store).deleteUserSessions(policy, 9L);
    }
}
