package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.context.UserContextService;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.payment.service.PaymentBankRouting;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.withdrawal.dao.WithdrawalDao;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.dto.AdminWithdrawalPageDto;
import com.gnilc.fission.withdrawal.entity.dto.TransferReconciliationDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalRejectionDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalRecipientDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalTerminationDto;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalPendingCountVo;
import com.gnilc.fission.withdrawal.entity.vo.TransferChannelOptionVo;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WithdrawalAdministrationServiceTest {
    private final WithdrawalDao withdrawalDao = mock(WithdrawalDao.class);
    private final WithdrawalRecordService withdrawalRecordService =
            mock(WithdrawalRecordService.class);
    private final WithdrawalReleaseService release =
            mock(WithdrawalReleaseService.class);
    private final WithdrawalTransferInitiationExecutor transferInitiationExecutor =
            mock(WithdrawalTransferInitiationExecutor.class);
    private final WithdrawalTransferService withdrawalTransferService =
            mock(WithdrawalTransferService.class);
    private final PaymentTransactionService paymentTransactionService =
            mock(PaymentTransactionService.class);
    private final PaymentBankService paymentBankService =
            mock(PaymentBankService.class);
    private final PaymentChannelService paymentChannelService =
            mock(PaymentChannelService.class);
    private final UserContextService userContext = mock(UserContextService.class);
    private WithdrawalAdministrationService withdrawalAdministrationService;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        withdrawalAdministrationService = new WithdrawalAdministrationService(
                withdrawalDao,
                withdrawalRecordService,
                release,
                transferInitiationExecutor,
                withdrawalTransferService,
                paymentTransactionService,
                paymentBankService,
                paymentChannelService,
                userContext,
                Clock.fixed(Instant.parse("2026-08-18T01:02:03Z"), ZoneOffset.UTC),
                new I18nMessageService(source, "en-US"));
    }

    @Test
    void pendingCountIncludesEveryReviewAndTransferInProgressStatus() {
        Set<WithdrawalStatus> pendingStatuses = Set.of(
                WithdrawalStatus.PENDING,
                WithdrawalStatus.APPROVED,
                WithdrawalStatus.TRANSFER_INITIATING,
                WithdrawalStatus.TRANSFERRING,
                WithdrawalStatus.TRANSFER_RETRY_PENDING);
        when(withdrawalRecordService.countByStatuses(pendingStatuses))
                .thenReturn(7L);

        WithdrawalPendingCountVo result = withdrawalAdministrationService.getPendingCount();

        assertThat(result.getCount()).isEqualTo(7L);
        verify(withdrawalRecordService).countByStatuses(pendingStatuses);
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

        withdrawalAdministrationService.reject(9L, dto);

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
    void queryRejectsFractionalWithdrawalAmountBoundsBeforeDatabaseAccess() {
        AdminWithdrawalPageDto dto = new AdminWithdrawalPageDto();
        dto.setAmountMin(new BigDecimal("1000.01"));

        assertThatThrownBy(() -> withdrawalAdministrationService.getPage(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Withdrawal amount must be inside the configured range.");

        verifyNoInteractions(withdrawalDao);
    }

    @Test
    void rejectDoesNotAllowATransferringWithdrawal() {
        WithdrawalBo withdrawal = withdrawal(WithdrawalStatus.TRANSFERRING);
        when(withdrawalDao.selectByIdForUpdate(9L)).thenReturn(withdrawal);
        WithdrawalRejectionDto dto = new WithdrawalRejectionDto();
        dto.setReason("Risk review");

        assertThatThrownBy(() -> withdrawalAdministrationService.reject(9L, dto))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Withdrawal state has changed.");

        verify(release, never()).release(withdrawal);
    }

    @Test
    void reconciliationDelegatesOneFinalOutcomeWithTheCurrentAdmin() {
        when(userContext.getUserId()).thenReturn(77L);
        when(withdrawalTransferService.reconcileOutcome(
                9L,
                PaymentSubTransactionOutcome.SUCCEEDED,
                77L,
                "Provider portal confirmed")).thenReturn(
                new PaymentSubTransactionResult(
                        PaymentSubTransactionStatus.APPLIED, 88L));
        when(withdrawalTransferService.reconcileOutcome(
                10L,
                PaymentSubTransactionOutcome.FAILED,
                77L,
                "Provider portal confirmed")).thenReturn(
                new PaymentSubTransactionResult(
                        PaymentSubTransactionStatus.APPLIED, 88L));
        TransferReconciliationDto dto = new TransferReconciliationDto();
        dto.setReason("Provider portal confirmed");

        withdrawalAdministrationService.confirmTransferSucceeded(9L, dto);
        withdrawalAdministrationService.confirmTransferFailed(10L, dto);

        verify(withdrawalTransferService).reconcileOutcome(
                9L,
                PaymentSubTransactionOutcome.SUCCEEDED,
                77L,
                "Provider portal confirmed");
        verify(withdrawalTransferService).reconcileOutcome(
                10L,
                PaymentSubTransactionOutcome.FAILED,
                77L,
                "Provider portal confirmed");
        verifyNoInteractions(paymentTransactionService);
    }

    @Test
    void acknowledgementValidatesTheCurrentAdminIntentBeforeDelegating() {
        when(userContext.getUserId()).thenReturn(77L);
        TransferReconciliationDto dto = new TransferReconciliationDto();
        dto.setReason("Provider portal confirmed");

        withdrawalAdministrationService.confirmTransferAcknowledged(9L, dto);

        verify(withdrawalTransferService).acknowledge(9L);
        verifyNoInteractions(paymentTransactionService);
    }

    @Test
    void repeatedAdminFinalOutcomeReturnsOrdinarySuccess() {
        when(userContext.getUserId()).thenReturn(77L);
        when(withdrawalTransferService.reconcileOutcome(
                9L,
                PaymentSubTransactionOutcome.SUCCEEDED,
                77L,
                "Provider portal confirmed")).thenReturn(
                new PaymentSubTransactionResult(
                        PaymentSubTransactionStatus.DUPLICATE, 88L));
        TransferReconciliationDto dto = new TransferReconciliationDto();
        dto.setReason("Provider portal confirmed");

        withdrawalAdministrationService.confirmTransferSucceeded(9L, dto);

        verify(withdrawalTransferService).reconcileOutcome(
                9L,
                PaymentSubTransactionOutcome.SUCCEEDED,
                77L,
                "Provider portal confirmed");
    }

    @Test
    void terminationDelegatesValidatedIntentToTheTransferModule() {
        WithdrawalTerminationDto dto = new WithdrawalTerminationDto();
        dto.setReason("No supported channel remains");

        withdrawalAdministrationService.terminateTransfer(9L, dto);

        verify(withdrawalTransferService).terminate(9L, "No supported channel remains");
        verifyNoInteractions(withdrawalDao, release, paymentTransactionService);
    }

    @Test
    void terminationAcceptsExactlyFiveHundredSupplementaryCodePoints() {
        String reason = "🚀".repeat(500);
        WithdrawalTerminationDto dto = new WithdrawalTerminationDto();
        dto.setReason(reason);

        withdrawalAdministrationService.terminateTransfer(9L, dto);

        verify(withdrawalTransferService).terminate(9L, reason);
    }

    @Test
    void terminationRejectsWhitespaceAndSupplementaryOverlimitsBeforeWriting() {
        WithdrawalTerminationDto whitespace = new WithdrawalTerminationDto();
        whitespace.setReason(" ");
        assertThatThrownBy(() -> withdrawalAdministrationService.terminateTransfer(9L, whitespace))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Termination reason must contain 1 to 500 characters.");

        WithdrawalTerminationDto leadingWhitespace =
                new WithdrawalTerminationDto();
        leadingWhitespace.setReason(" invalid");
        assertThatThrownBy(() -> withdrawalAdministrationService.terminateTransfer(
                9L, leadingWhitespace))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Termination reason must contain 1 to 500 characters.");

        WithdrawalTerminationDto oversized = new WithdrawalTerminationDto();
        oversized.setReason("🚀".repeat(501));
        assertThatThrownBy(() -> withdrawalAdministrationService.terminateTransfer(9L, oversized))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Termination reason must contain 1 to 500 characters.");

        verifyNoInteractions(
                withdrawalDao,
                release,
                paymentTransactionService,
                withdrawalTransferService);
    }

    @Test
    void transferChannelsOnlyReturnMappedProvidersOrderedByPriorityThenId() {
        WithdrawalBo withdrawal = withdrawal(WithdrawalStatus.APPROVED);
        withdrawal.setPaymentBankId(44L);
        PaymentChannelBo supportedLow = channel(
                1L, "Supported Low", PaymentProvider.NEKPAY, 1);
        PaymentChannelBo supportedHighSecond = channel(
                9L, "Supported High Second", PaymentProvider.NEKPAY, 8);
        PaymentChannelBo supportedHighFirst = channel(
                4L, "Supported High First", PaymentProvider.NEKPAY, 8);
        PaymentChannelBo unsupportedTop = channel(
                2L, "Unsupported Top", PaymentProvider.WATCHPAY, 99);
        when(withdrawalDao.selectById(9L)).thenReturn(withdrawal);
        when(paymentTransactionService.getTransferHistory(9L))
                .thenReturn(List.of());
        when(paymentTransactionService.getActiveTransfer(9L, false))
                .thenReturn(null);
        when(paymentBankService.requireRouting(44L)).thenReturn(
                new PaymentBankRouting(
                        44L,
                        "Access Bank",
                        Map.of(PaymentProvider.NEKPAY, "NGR044")));
        when(paymentChannelService.listEnabled()).thenReturn(List.of(
                unsupportedTop,
                supportedHighSecond,
                supportedLow,
                supportedHighFirst));

        List<TransferChannelOptionVo> channels =
                withdrawalAdministrationService.getTransferChannels(9L);

        assertThat(channels).extracting(TransferChannelOptionVo::getId)
                .containsExactly(4L, 9L, 1L);
    }

    @Test
    void recipientUpdateDelegatesValidatedIntentAndCurrentAdmin() {
        when(userContext.getUserId()).thenReturn(77L);
        WithdrawalRecipientDto dto = new WithdrawalRecipientDto();
        dto.setPaymentBankId(22L);
        dto.setAccountHolder("Ada After");
        dto.setAccountNumber("9998887776");
        dto.setReason("Recipient corrected after bank verification");

        withdrawalAdministrationService.updateRecipient(9L, dto);

        verify(withdrawalTransferService).replaceRecipient(
                9L,
                22L,
                "Ada After",
                "9998887776",
                "Recipient corrected after bank verification",
                77L);
        verifyNoInteractions(
                withdrawalDao, paymentTransactionService, paymentBankService);
    }

    @Test
    void recipientUpdateAcceptsExactSupplementaryCodePointLimits() {
        when(userContext.getUserId()).thenReturn(77L);
        String protocolValue = "🚀".repeat(191);
        String displayName = "🚀".repeat(100);
        String reason = "🚀".repeat(500);
        WithdrawalRecipientDto dto = recipient(
                22L,
                displayName,
                protocolValue,
                reason);

        withdrawalAdministrationService.updateRecipient(9L, dto);

        verify(withdrawalTransferService).replaceRecipient(
                9L, 22L, displayName, protocolValue, reason, 77L);
    }

    @Test
    void recipientUpdateRejectsWhitespaceAndSupplementaryOverlimitsBeforeWriting() {
        WithdrawalRecipientDto missingPaymentBank = validRecipient();
        missingPaymentBank.setPaymentBankId(null);
        assertThatThrownBy(() -> withdrawalAdministrationService.updateRecipient(
                9L, missingPaymentBank))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Select a bank and enter a valid account holder and account number.");

        WithdrawalRecipientDto oversizedHolder = validRecipient();
        oversizedHolder.setAccountHolder("🚀".repeat(101));
        assertThatThrownBy(() -> withdrawalAdministrationService.updateRecipient(9L, oversizedHolder))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Select a bank and enter a valid account holder and account number.");

        WithdrawalRecipientDto whitespaceReason = validRecipient();
        whitespaceReason.setReason(" ");
        assertThatThrownBy(() -> withdrawalAdministrationService.updateRecipient(
                9L, whitespaceReason))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Change reason must contain 1 to 500 characters.");

        WithdrawalRecipientDto oversizedReason = validRecipient();
        oversizedReason.setReason("🚀".repeat(501));
        assertThatThrownBy(() -> withdrawalAdministrationService.updateRecipient(
                9L, oversizedReason))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Change reason must contain 1 to 500 characters.");

        verifyNoInteractions(withdrawalDao, withdrawalTransferService);
    }

    private WithdrawalBo withdrawal(WithdrawalStatus status) {
        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setId(9L);
        withdrawal.setStatus(status);
        return withdrawal;
    }

    private WithdrawalRecipientDto validRecipient() {
        return recipient(
                22L,
                "Ada After",
                "9998887776",
                "Recipient corrected after bank verification");
    }

    private WithdrawalRecipientDto recipient(
            Long paymentBankId,
            String accountHolder,
            String accountNumber,
            String reason) {
        WithdrawalRecipientDto dto = new WithdrawalRecipientDto();
        dto.setPaymentBankId(paymentBankId);
        dto.setAccountHolder(accountHolder);
        dto.setAccountNumber(accountNumber);
        dto.setReason(reason);
        return dto;
    }

    private PaymentTransactionBo failedAttempt() {
        PaymentTransactionBo attempt = new PaymentTransactionBo();
        attempt.setId(20L);
        attempt.setType(PaymentTransactionType.WITHDRAWAL);
        attempt.setOperation(PaymentOperation.TRANSFER);
        attempt.setRefId(9L);
        attempt.setStatus(PaymentTransactionStatus.FAILED);
        return attempt;
    }

    private PaymentChannelBo channel(Long id, String title) {
        return channel(id, title, 0);
    }

    private PaymentChannelBo channel(Long id, String title, Integer priority) {
        return channel(id, title, PaymentProvider.NEKPAY, priority);
    }

    private PaymentChannelBo channel(
            Long id,
            String title,
            PaymentProvider provider,
            Integer priority) {
        PaymentChannelBo channel = new PaymentChannelBo();
        channel.setId(id);
        channel.setTitle(title);
        channel.setProvider(provider);
        channel.setProviderChannelCode("520");
        channel.setPriority(priority);
        channel.setEnabled(Boolean.TRUE);
        return channel;
    }
}
