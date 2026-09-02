package com.gnilc.fission.session;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class SessionManagerTest {

    @Test
    void domainSessionManagersImplementTheCommonContract() {
        assertThat(AdminSessionManager.class).isAssignableTo(SessionManager.class);
        assertThat(CustomerSessionManager.class).isAssignableTo(SessionManager.class);
    }

    @Test
    void customerSessionRevocationRunsOnlyAfterTheOwningTransactionCommits() {
        SessionEngine engine = mock(SessionEngine.class);
        CustomerSessionManager customerSessionManager = new CustomerSessionManager(engine);
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            customerSessionManager.cleanupUserSessionsAfterCommit(42L);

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

    @Test
    void postCommitRevocationFailureDoesNotReportTheCommittedWriteAsRolledBack() {
        SessionEngine engine = mock(SessionEngine.class);
        CustomerSessionManager customerSessionManager = new CustomerSessionManager(engine);
        doThrow(new IllegalStateException("Redis unavailable"))
                .when(engine).cleanupUserSessions(42L);
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            customerSessionManager.cleanupUserSessionsAfterCommit(42L);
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
