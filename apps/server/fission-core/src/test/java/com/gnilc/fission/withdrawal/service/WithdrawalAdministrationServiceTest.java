package com.gnilc.fission.withdrawal.service;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.context.UserContextService;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.payment.service.PaymentBankRouting;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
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
    private final WithdrawalTransferService transfers =
            mock(WithdrawalTransferService.class);
    private final WithdrawalCompletionService completion =
            mock(WithdrawalCompletionService.class);
    private final PaymentSubTransactionApplication subTransactions =
            mock(PaymentSubTransactionApplication.class);
    private final WithdrawalRecipientChangeLogService withdrawalRecipientChangeLogService =
            mock(WithdrawalRecipientChangeLogService.class);
    private final PaymentTransactionService paymentTransactionService =
            mock(PaymentTransactionService.class);
    private final PaymentBankService paymentBankService =
            mock(PaymentBankService.class);
    private final PaymentChannelService paymentChannelService =
            mock(PaymentChannelService.class);
    private final UserContextService userContext = mock(UserContextService.class);
    private WithdrawalAdministrationService operations;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        operations = new WithdrawalAdministrationService(
                withdrawalDao,
                withdrawalRecordService,
                release,
                transfers,
                completion,
                subTransactions,
                withdrawalRecipientChangeLogService,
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

        WithdrawalPendingCountVo result = operations.getPendingCount();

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
    void queryRejectsFractionalWithdrawalAmountBoundsBeforeDatabaseAccess() {
        AdminWithdrawalPageDto dto = new AdminWithdrawalPageDto();
        dto.setAmountMin(new BigDecimal("1000.01"));

        assertThatThrownBy(() -> operations.getPage(dto))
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

        assertThatThrownBy(() -> operations.reject(9L, dto))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Withdrawal state has changed.");

        verify(release, never()).release(withdrawal);
    }

    @Test
    void reconciliationDelegatesOneFinalOutcomeWithTheCurrentAdmin() {
        when(userContext.getUserId()).thenReturn(77L);
        PaymentTransactionBo succeeded = activeAttempt("PT-SUCCESS");
        PaymentTransactionBo failed = activeAttempt("PT-FAILED");
        when(paymentTransactionService.getActiveTransfer(9L, false))
                .thenReturn(succeeded);
        when(paymentTransactionService.getActiveTransfer(10L, false))
                .thenReturn(failed);
        when(subTransactions.apply(any())).thenReturn(
                new PaymentSubTransactionResult(
                        PaymentSubTransactionStatus.APPLIED, 88L));
        TransferReconciliationDto dto = new TransferReconciliationDto();
        dto.setReason("Provider portal confirmed");

        operations.confirmTransferSucceeded(9L, dto);
        operations.confirmTransferFailed(10L, dto);

        org.mockito.ArgumentCaptor<VerifiedPaymentSubTransaction> commands =
                org.mockito.ArgumentCaptor.forClass(
                        VerifiedPaymentSubTransaction.class);
        verify(subTransactions, org.mockito.Mockito.times(2))
                .apply(commands.capture());
        assertThat(commands.getAllValues())
                .extracting(VerifiedPaymentSubTransaction::getTransactionNo)
                .containsExactly("PT-SUCCESS", "PT-FAILED");
    }

    private PaymentTransactionBo activeAttempt(String transactionNo) {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setTransactionNo(transactionNo);
        transaction.setAmount(new BigDecimal("100"));
        transaction.setStatus(PaymentTransactionStatus.IN_PROGRESS);
        transaction.setProviderTransactionNo("PROVIDER-" + transactionNo);
        return transaction;
    }

    @Test
    void terminationReleasesTheHoldAndPersistsTheReason() {
        WithdrawalBo withdrawal = withdrawal(
                WithdrawalStatus.TRANSFER_RETRY_PENDING);
        PaymentTransactionBo failed = failedAttempt();
        when(withdrawalDao.selectByIdForUpdate(9L)).thenReturn(withdrawal);
        when(paymentTransactionService.getTransferHistory(9L))
                .thenReturn(List.of(failed));
        when(paymentTransactionService.getActiveTransfer(9L, true))
                .thenReturn(null);
        when(paymentTransactionService.getLatestTransfer(9L, true))
                .thenReturn(failed);
        when(withdrawalDao.terminate(9L, "No supported channel remains"))
                .thenReturn(1);
        WithdrawalTerminationDto dto = new WithdrawalTerminationDto();
        dto.setReason("No supported channel remains");

        operations.terminateTransfer(9L, dto);

        verify(release).release(withdrawal);
        verify(withdrawalDao).terminate(9L, "No supported channel remains");
    }

    @Test
    void terminationAcceptsExactlyFiveHundredSupplementaryCodePoints() {
        WithdrawalBo withdrawal = withdrawal(
                WithdrawalStatus.TRANSFER_RETRY_PENDING);
        PaymentTransactionBo failed = failedAttempt();
        String reason = "🚀".repeat(500);
        when(withdrawalDao.selectByIdForUpdate(9L)).thenReturn(withdrawal);
        when(paymentTransactionService.getTransferHistory(9L))
                .thenReturn(List.of(failed));
        when(paymentTransactionService.getLatestTransfer(9L, true))
                .thenReturn(failed);
        when(withdrawalDao.terminate(9L, reason)).thenReturn(1);
        WithdrawalTerminationDto dto = new WithdrawalTerminationDto();
        dto.setReason(reason);

        operations.terminateTransfer(9L, dto);

        verify(release).release(withdrawal);
        verify(withdrawalDao).terminate(9L, reason);
    }

    @Test
    void terminationRejectsWhitespaceAndSupplementaryOverlimitsBeforeWriting() {
        WithdrawalTerminationDto whitespace = new WithdrawalTerminationDto();
        whitespace.setReason(" ");
        assertThatThrownBy(() -> operations.terminateTransfer(9L, whitespace))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Termination reason must contain 1 to 500 characters.");

        WithdrawalTerminationDto leadingWhitespace =
                new WithdrawalTerminationDto();
        leadingWhitespace.setReason(" invalid");
        assertThatThrownBy(() -> operations.terminateTransfer(
                9L, leadingWhitespace))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Termination reason must contain 1 to 500 characters.");

        WithdrawalTerminationDto oversized = new WithdrawalTerminationDto();
        oversized.setReason("🚀".repeat(501));
        assertThatThrownBy(() -> operations.terminateTransfer(9L, oversized))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Termination reason must contain 1 to 500 characters.");

        verifyNoInteractions(
                withdrawalDao,
                release,
                paymentTransactionService);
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
                operations.getTransferChannels(9L);

        assertThat(channels).extracting(TransferChannelOptionVo::getId)
                .containsExactly(4L, 9L, 1L);
    }

    @Test
    void recipientUpdateWritesTheChangeLogBeforeReplacingTheSnapshot() {
        WithdrawalBo withdrawal = withdrawal(WithdrawalStatus.APPROVED);
        withdrawal.setCustomerId(6L);
        withdrawal.setPaymentBankId(11L);
        withdrawal.setBankName("Old Bank");
        withdrawal.setAccountHolder("Ada Before");
        withdrawal.setAccountNumber("0001112223");
        PaymentBankBo newBank = new PaymentBankBo();
        newBank.setId(22L);
        newBank.setName("New Bank");
        newBank.setEnabled(Boolean.TRUE);
        when(withdrawalDao.selectByIdForUpdate(9L)).thenReturn(withdrawal);
        when(paymentTransactionService.getTransferHistory(9L))
                .thenReturn(List.of());
        when(paymentTransactionService.getActiveTransfer(9L, true))
                .thenReturn(null);
        when(userContext.getUserId()).thenReturn(77L);
        when(paymentBankService.getEnabled(22L)).thenReturn(newBank);
        when(withdrawalRecipientChangeLogService.save(any())).thenReturn(true);
        when(withdrawalDao.updateRecipient(
                9L, 22L, "New Bank", "Ada After", "9998887776"))
                .thenReturn(1);
        WithdrawalRecipientDto dto = new WithdrawalRecipientDto();
        dto.setPaymentBankId(22L);
        dto.setAccountHolder("Ada After");
        dto.setAccountNumber("9998887776");
        dto.setReason("Recipient corrected after bank verification");

        operations.updateRecipient(9L, dto);

        verify(withdrawalRecipientChangeLogService).save(
                org.mockito.ArgumentMatchers.argThat(change ->
                        change.getWithdrawalId().equals(9L)
                                && change.getAdminId().equals(77L)
                                && change.getBeforePaymentBankId().equals(11L)
                                && change.getAfterPaymentBankId().equals(22L)
                                && change.getAfterBankName().equals("New Bank")
                                && change.getReason().equals(
                                "Recipient corrected after bank verification")));
        verify(withdrawalDao).updateRecipient(
                9L, 22L, "New Bank", "Ada After", "9998887776");
    }

    @Test
    void recipientUpdateAcceptsExactSupplementaryCodePointLimits() {
        WithdrawalBo withdrawal = withdrawal(WithdrawalStatus.APPROVED);
        withdrawal.setCustomerId(6L);
        withdrawal.setPaymentBankId(11L);
        withdrawal.setBankName("Old Bank");
        withdrawal.setAccountHolder("Ada Before");
        withdrawal.setAccountNumber("0001112223");
        when(withdrawalDao.selectByIdForUpdate(9L)).thenReturn(withdrawal);
        when(paymentTransactionService.getTransferHistory(9L))
                .thenReturn(List.of());
        when(userContext.getUserId()).thenReturn(77L);
        PaymentBankBo newBank = new PaymentBankBo();
        newBank.setId(22L);
        newBank.setName("New Bank");
        newBank.setEnabled(Boolean.TRUE);
        when(paymentBankService.getEnabled(22L)).thenReturn(newBank);
        when(withdrawalRecipientChangeLogService.save(any())).thenReturn(true);
        String protocolValue = "🚀".repeat(191);
        String displayName = "🚀".repeat(100);
        String reason = "🚀".repeat(500);
        when(withdrawalDao.updateRecipient(
                9L, 22L, "New Bank", displayName, protocolValue))
                .thenReturn(1);
        WithdrawalRecipientDto dto = recipient(
                22L,
                displayName,
                protocolValue,
                reason);

        operations.updateRecipient(9L, dto);

        verify(withdrawalDao).updateRecipient(
                9L, 22L, "New Bank", displayName, protocolValue);
        verify(withdrawalRecipientChangeLogService).save(
                org.mockito.ArgumentMatchers.argThat(change ->
                        reason.equals(change.getReason())));
    }

    @Test
    void recipientUpdateRejectsWhitespaceAndSupplementaryOverlimitsBeforeWriting() {
        WithdrawalRecipientDto missingPaymentBank = validRecipient();
        missingPaymentBank.setPaymentBankId(null);
        assertThatThrownBy(() -> operations.updateRecipient(
                9L, missingPaymentBank))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Select a bank and enter a valid account holder and account number.");

        WithdrawalRecipientDto oversizedHolder = validRecipient();
        oversizedHolder.setAccountHolder("🚀".repeat(101));
        assertThatThrownBy(() -> operations.updateRecipient(9L, oversizedHolder))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Select a bank and enter a valid account holder and account number.");

        WithdrawalRecipientDto whitespaceReason = validRecipient();
        whitespaceReason.setReason(" ");
        assertThatThrownBy(() -> operations.updateRecipient(
                9L, whitespaceReason))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Change reason must contain 1 to 500 characters.");

        WithdrawalRecipientDto oversizedReason = validRecipient();
        oversizedReason.setReason("🚀".repeat(501));
        assertThatThrownBy(() -> operations.updateRecipient(
                9L, oversizedReason))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Change reason must contain 1 to 500 characters.");

        verifyNoInteractions(withdrawalDao, withdrawalRecipientChangeLogService);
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
