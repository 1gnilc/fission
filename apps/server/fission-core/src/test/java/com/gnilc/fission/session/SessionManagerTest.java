package com.gnilc.fission.session;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 手动推进事务同步阶段，验证客户会话撤销只在提交后执行，后置失败不声称业务事务已回滚。 */
class SessionManagerTest {

    /** 先只注册事务同步，再手动推进 afterCommit，验证撤销绝不发生在业务提交之前。 */
    @Test
    void customerSessionRevocationRunsOnlyAfterTheOwningTransactionCommits() {
        SessionEngine engine = mock(SessionEngine.class);
        CustomerSessionManager sessions = new CustomerSessionManager(engine);
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            sessions.cleanupUserSessionsAfterCommit(42L);

            verify(engine, never()).cleanupUserSessions(42L);
            for (TransactionSynchronization synchronization
                    : TransactionSynchronizationManager.getSynchronizations()) {
                synchronization.afterCommit();
            }
            verify(engine).cleanupUserSessions(42L);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    /** 业务已提交后模拟 Redis 失败；断言后置回调不把已成立写入报告为回滚失败。 */
    @Test
    void postCommitRevocationFailureDoesNotReportTheCommittedWriteAsRolledBack() {
        SessionEngine engine = mock(SessionEngine.class);
        CustomerSessionManager sessions = new CustomerSessionManager(engine);
        doThrow(new IllegalStateException("Redis unavailable"))
                .when(engine).cleanupUserSessions(42L);
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            sessions.cleanupUserSessionsAfterCommit(42L);
            TransactionSynchronization synchronization =
                    TransactionSynchronizationManager.getSynchronizations().get(0);

            assertThatCode(synchronization::afterCommit).doesNotThrowAnyException();
            verify(engine).cleanupUserSessions(42L);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }
}
