package com.gnilc.novum.withdrawal.service;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.context.UserContextService;
import com.gnilc.novum.withdrawal.dao.WithdrawalDao;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.novum.withdrawal.entity.dto.TransferReconciliationDto;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalRejectionDto;
import com.gnilc.novum.withdrawal.entity.enums.WithdrawalStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WithdrawalAdministrationServiceTest {
    private final WithdrawalDao withdrawalDao = mock(WithdrawalDao.class);
    private final WithdrawalReleaseService release =
            mock(WithdrawalReleaseService.class);
    private final WithdrawalTransferService transfers =
            mock(WithdrawalTransferService.class);
    private final WithdrawalCompletionService completion =
            mock(WithdrawalCompletionService.class);
    private final UserContextService userContext = mock(UserContextService.class);
    private WithdrawalAdministrationService operations;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        operations = new WithdrawalAdministrationService(
                withdrawalDao,
                release,
                transfers,
                completion,
                userContext,
                Clock.fixed(Instant.parse("2026-08-18T01:02:03Z"), ZoneOffset.UTC),
                new I18nMessageService(source, "en-US"));
    }

    @Test
    void rejectReleasesAnApprovedWithdrawalBeforeTheFinalTransition() {
        WithdrawalBo withdrawal = withdrawal(WithdrawalStatus.APPROVED);
        when(withdrawalDao.selectByIdForUpdate(9L)).thenReturn(withdrawal);
        when(withdrawalDao.transitionStatus(
                9L,
                WithdrawalStatus.APPROVED,
                WithdrawalStatus.REJECTED,
                Instant.parse("2026-08-18T01:02:03Z"),
                null,
                "Risk review"))
                .thenReturn(1);
        WithdrawalRejectionDto dto = new WithdrawalRejectionDto();
        dto.setReason("Risk review");

        operations.reject(9L, dto);

        verify(release).release(withdrawal);
        verify(withdrawalDao).transitionStatus(
                9L,
                WithdrawalStatus.APPROVED,
                WithdrawalStatus.REJECTED,
                Instant.parse("2026-08-18T01:02:03Z"),
                null,
                "Risk review");
    }

    @Test
    void rejectDoesNotAllowATransferringWithdrawal() {
        WithdrawalBo withdrawal = withdrawal(WithdrawalStatus.TRANSFERRING);
        when(withdrawalDao.selectByIdForUpdate(9L)).thenReturn(withdrawal);
        WithdrawalRejectionDto dto = new WithdrawalRejectionDto();
        dto.setReason("Risk review");

        assertThatThrownBy(() -> operations.reject(9L, dto))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Withdrawal state has changed.");

        verify(release, never()).release(withdrawal);
    }

    @Test
    void reconciliationDelegatesOneFinalOutcomeWithTheCurrentAdmin() {
        when(userContext.getUserId()).thenReturn(77L);
        TransferReconciliationDto dto = new TransferReconciliationDto();
        dto.setReason("Provider portal confirmed");

        operations.confirmTransferSucceeded(9L, dto);
        operations.confirmTransferFailed(10L, dto);

        verify(completion).confirmSucceeded(
                9L, 77L, "Provider portal confirmed");
        verify(completion).confirmFailed(
                10L, 77L, "Provider portal confirmed");
    }

    private WithdrawalBo withdrawal(WithdrawalStatus status) {
        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setId(9L);
        withdrawal.setStatus(status);
        return withdrawal;
    }
}
