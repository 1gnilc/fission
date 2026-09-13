package com.gnilc.fission.withdrawal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.context.UserContextService;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentBankRouting;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.setting.service.SettingService;
import com.gnilc.fission.setting.service.WithdrawalSettings;
import com.gnilc.fission.setting.service.WithdrawalSubmissionWindow;
import com.gnilc.fission.withdrawal.dao.WithdrawalDao;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAccountBo;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAmountOptionBo;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.fission.withdrawal.entity.dto.TransferReconciliationDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalQueryDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalRecipientDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalRejectionDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalSubmitDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalSummaryQueryDto;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalTerminationDto;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import com.gnilc.fission.withdrawal.entity.vo.TransferChannelOptionVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalPendingCountVo;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WithdrawalServiceTest {
    @Nested
    class SubmissionAndSummaries {
        private final CustomerContextService customerContextService =
                mock(CustomerContextService.class);
        private final WithdrawalRecordService withdrawalRecordService =
                mock(WithdrawalRecordService.class);
        private final CustomerService customerService = mock(CustomerService.class);
        private final CustomerPaymentPasswordService paymentPasswords =
                mock(CustomerPaymentPasswordService.class);
        private final WithdrawalAccountService accounts = mock(WithdrawalAccountService.class);
        private final PaymentBankService banks = mock(PaymentBankService.class);
        private final WithdrawalAmountOptionService amountOptions =
                mock(WithdrawalAmountOptionService.class);
        private final SettingService settings = mock(SettingService.class);
        private final CustomerBalanceMovementService balanceMovements =
                mock(CustomerBalanceMovementService.class);
        private final I18nMessageService i18nMessageService =
                mock(I18nMessageService.class);
        @SuppressWarnings("unchecked")
        private final LambdaQueryChainWrapper<WithdrawalBo> query =
                mock(LambdaQueryChainWrapper.class);
        private WithdrawalService withdrawalService;

        @BeforeEach
        void setUp() {
            withdrawalService = new WithdrawalService(
                    customerContextService,
                    customerService,
                    paymentPasswords,
                    accounts,
                    banks,
                    amountOptions,
                    settings,
                    withdrawalRecordService,
                    balanceMovements,
                    Clock.fixed(Instant.parse("2026-08-16T10:00:00Z"), ZoneId.of("UTC")),
                    i18nMessageService,
                    mock(WithdrawalDao.class),
                    mock(WithdrawalReleaseService.class),
                    mock(WithdrawalTransferInitiationExecutor.class),
                    mock(WithdrawalTransferService.class),
                    mock(PaymentTransactionService.class),
                    mock(PaymentChannelService.class),
                    mock(UserContextService.class));
            CustomerBo customer = new CustomerBo();
            customer.setId(7L);
            when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
            when(withdrawalRecordService.lambdaQuery()).thenReturn(query);
            when(query.eq(any(), any())).thenReturn(query);
            when(query.in(anyBoolean(), any(), any(Collection.class))).thenReturn(query);
            when(query.orderByDesc(any(SFunction.class))).thenReturn(query);
            when(query.page(any(IPage.class))).thenReturn(new Page<>());
        }

        @Test
        void pageFiltersByEveryRequestedStatus() {
            Set<WithdrawalStatus> statuses = EnumSet.of(
                    WithdrawalStatus.PENDING,
                    WithdrawalStatus.APPROVED,
                    WithdrawalStatus.TRANSFERRING);
            WithdrawalSummaryQueryDto dto = new WithdrawalSummaryQueryDto();
            dto.setStatuses(statuses);

            withdrawalService.getSummaryPage(dto);

            verify(query).in(eq(true), any(), eq(statuses));
        }

        @Test
        void pageDoesNotFilterWhenStatusCollectionIsEmpty() {
            WithdrawalSummaryQueryDto dto = new WithdrawalSummaryQueryDto();
            dto.setStatuses(Set.of());

            withdrawalService.getSummaryPage(dto);

            verify(query).in(eq(false), any(), eq(Set.of()));
        }

        @Test
        void pageRejectsMissingRequestBeforeResolvingCustomer() {
            when(i18nMessageService.get("system.withdrawal.query.required"))
                    .thenReturn("Withdrawal query is required.");

            assertThatThrownBy(() -> withdrawalService.getSummaryPage(null))
                    .isInstanceOf(InvalidArgumentException.class)
                    .hasMessage("Withdrawal query is required.");

            verifyNoInteractions(customerContextService, withdrawalRecordService);
        }

        @Test
        void submitRequiresAPreviousProductPurchaseBeforeResolvingWithdrawalDetails() {
            CustomerBo customer = new CustomerBo();
            customer.setId(7L);
            customer.setEverPurchasedProduct(false);
            when(customerService.getCustomer(7L, true)).thenReturn(customer);
            when(i18nMessageService.get("system.withdrawal.eligibility.required"))
                    .thenReturn("Please become a VIP before withdrawing.");
            WithdrawalSubmitDto dto = new WithdrawalSubmitDto();
            dto.setAmount("1000.00");
            dto.setPaymentPassword("123456");

            assertThatThrownBy(() -> withdrawalService.submit(dto))
                    .isInstanceOf(IllegalConditionException.class)
                    .hasMessage("Please become a VIP before withdrawing.");

            verifyNoInteractions(
                    accounts,
                    paymentPasswords,
                    banks,
                    amountOptions,
                    settings,
                    withdrawalRecordService,
                    balanceMovements);
        }

        @Test
        void submitRejectsAClosedWindowBeforeHoldingBalanceOrCreatingAWithdrawal() {
            CustomerBo customer = new CustomerBo();
            customer.setId(7L);
            customer.setBalance(new BigDecimal("5000.00"));
            customer.setPaymentPassword("encoded");
            customer.setEverPurchasedProduct(true);
            when(customerService.getCustomer(7L, true)).thenReturn(customer);
            WithdrawalAccountBo account = new WithdrawalAccountBo();
            account.setCustomerId(7L);
            account.setPaymentBankId(44L);
            account.setAccountHolder("Amina Bello");
            account.setAccountNumber("AB1234");
            when(accounts.getByCustomerId(7L)).thenReturn(account);
            when(paymentPasswords.verifyPaymentPassword(7L, "123456"))
                    .thenReturn(com.gnilc.fission.customer.entity.enums.PasswordVerifyResult.CORRECT);
            com.gnilc.fission.payment.entity.bo.PaymentBankBo bank =
                    new com.gnilc.fission.payment.entity.bo.PaymentBankBo();
            bank.setId(44L);
            bank.setName("Example Bank");
            when(banks.getEnabled(44L)).thenReturn(bank);
            WithdrawalAmountOptionBo option = new WithdrawalAmountOptionBo();
            option.setAmount(new BigDecimal("3000"));
            when(amountOptions.getByAmount(org.mockito.ArgumentMatchers.argThat(value -> value != null && value.compareTo(new BigDecimal("3000")) == 0))).thenReturn(option);
            when(settings.getWithdrawalSettings()).thenReturn(new WithdrawalSettings(
                    BigDecimal.ZERO.setScale(2),
                    new BigDecimal("1000.00"),
                    new BigDecimal("5000.00"),
                    new WithdrawalSubmissionWindow(
                            true,
                            EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                            LocalTime.of(9, 0),
                            LocalTime.of(12, 0),
                            ZoneId.of("Africa/Lagos"))));
            when(i18nMessageService.get("system.withdrawal.submissionWindow.closed"))
                    .thenReturn("Withdrawal applications are not accepted at this time.");
            WithdrawalSubmitDto dto = new WithdrawalSubmitDto();
            dto.setAmount("3000.00");
            dto.setPaymentPassword("123456");

            assertThatThrownBy(() -> withdrawalService.submit(dto))
                    .isInstanceOf(com.gnilc.common.exception.IllegalConditionException.class)
                    .hasMessage("Withdrawal applications are not accepted at this time.");

            verify(withdrawalRecordService, never()).save(any(WithdrawalBo.class));
            verifyNoInteractions(balanceMovements);
        }

        @Test
        void submitRoundsTheFeeBeforeCalculatingTheTransferAmount() {
            CustomerBo customer = new CustomerBo();
            customer.setId(7L);
            customer.setBalance(new BigDecimal("50000.00"));
            customer.setPaymentPassword("encoded");
            customer.setEverPurchasedProduct(true);
            when(customerService.getCustomer(7L, true)).thenReturn(customer);
            WithdrawalAccountBo account = new WithdrawalAccountBo();
            account.setCustomerId(7L);
            account.setPaymentBankId(44L);
            account.setAccountHolder("Amina Bello");
            account.setAccountNumber("AB1234");
            when(accounts.getByCustomerId(7L)).thenReturn(account);
            when(paymentPasswords.verifyPaymentPassword(7L, "123456"))
                    .thenReturn(com.gnilc.fission.customer.entity.enums.PasswordVerifyResult.CORRECT);
            com.gnilc.fission.payment.entity.bo.PaymentBankBo bank =
                    new com.gnilc.fission.payment.entity.bo.PaymentBankBo();
            bank.setId(44L);
            bank.setName("Example Bank");
            when(banks.getEnabled(44L)).thenReturn(bank);
            WithdrawalAmountOptionBo option = new WithdrawalAmountOptionBo();
            option.setAmount(new BigDecimal("30001"));
            when(amountOptions.getByAmount(org.mockito.ArgumentMatchers.argThat(value -> value != null && value.compareTo(new BigDecimal("30001")) == 0))).thenReturn(option);
            when(settings.getWithdrawalSettings()).thenReturn(new WithdrawalSettings(
                    new BigDecimal("1.00"),
                    new BigDecimal("1000"),
                    new BigDecimal("50000"),
                    new WithdrawalSubmissionWindow(
                            false,
                            EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                            LocalTime.of(9, 0),
                            LocalTime.of(12, 0),
                            ZoneId.of("Africa/Lagos"))));
            when(withdrawalRecordService.save(any(WithdrawalBo.class)))
                    .thenAnswer(invocation -> {
                        invocation.<WithdrawalBo>getArgument(0).setId(91L);
                        return true;
                    });
            WithdrawalSubmitDto dto = new WithdrawalSubmitDto();
            dto.setAmount("30001.00");
            dto.setPaymentPassword("123456");

            var result = withdrawalService.submit(dto);

            assertThat(result.getAmount()).isEqualByComparingTo("30001");
            assertThat(result.getPaymentBankId()).isEqualTo(44L);
            assertThat(result.getBankName()).isEqualTo("Example Bank");
            assertThat(result.getFee()).isEqualByComparingTo("300");
            assertThat(result.getNetAmount()).isEqualByComparingTo("29701");
            verify(withdrawalRecordService).save(
                    org.mockito.ArgumentMatchers.argThat(withdrawal ->
                            new BigDecimal("300").compareTo(withdrawal.getFee()) == 0
                                    && new BigDecimal("29701")
                                            .compareTo(withdrawal.getNetAmount()) == 0
                                    && Long.valueOf(44L).equals(
                                    withdrawal.getPaymentBankId())
                                    && "Example Bank".equals(
                                    withdrawal.getBankName())));
            verify(balanceMovements).apply(
                    7L,
                    LedgerType.WITHDRAWAL_HOLD,
                    new BigDecimal("30001.00"),
                    "91");
        }
    }

    @Nested
    class ReviewAndTransfers {
        private final WithdrawalDao withdrawalDao = mock(WithdrawalDao.class);
        private final WithdrawalRecordService withdrawalRecordService =
                mock(WithdrawalRecordService.class);
        private final WithdrawalReleaseService release =
                mock(WithdrawalReleaseService.class);
        private final WithdrawalTransferInitiationExecutor transferInitiationExecutor =
                mock(WithdrawalTransferInitiationExecutor.class);
        private final WithdrawalTransferService transfers =
                mock(WithdrawalTransferService.class);
        private final PaymentTransactionService paymentTransactionService =
                mock(PaymentTransactionService.class);
        private final PaymentBankService paymentBankService =
                mock(PaymentBankService.class);
        private final PaymentChannelService paymentChannelService =
                mock(PaymentChannelService.class);
        private final UserContextService userContext = mock(UserContextService.class);
        private WithdrawalService withdrawalService;

        @BeforeEach
        void setUp() {
            ResourceBundleMessageSource source = new ResourceBundleMessageSource();
            source.setBasename("i18n/system/messages");
            source.setDefaultEncoding("UTF-8");
            withdrawalService = new WithdrawalService(
                    mock(CustomerContextService.class),
                    mock(CustomerService.class),
                    mock(CustomerPaymentPasswordService.class),
                    mock(WithdrawalAccountService.class),
                    paymentBankService,
                    mock(WithdrawalAmountOptionService.class),
                    mock(SettingService.class),
                    withdrawalRecordService,
                    mock(CustomerBalanceMovementService.class),
                    Clock.fixed(Instant.parse("2026-08-18T01:02:03Z"), ZoneOffset.UTC),
                    new I18nMessageService(source, "en-US"),
                    withdrawalDao,
                    release,
                    transferInitiationExecutor,
                    transfers,
                    paymentTransactionService,
                    paymentChannelService,
                    userContext);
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

            WithdrawalPendingCountVo result = withdrawalService.getPendingCount();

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

            withdrawalService.reject(9L, dto);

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
            WithdrawalQueryDto dto = new WithdrawalQueryDto();
            dto.setAmountMin(new BigDecimal("1000.01"));

            assertThatThrownBy(() -> withdrawalService.getPage(dto))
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

            assertThatThrownBy(() -> withdrawalService.reject(9L, dto))
                    .isInstanceOf(IllegalConditionException.class)
                    .hasMessage("Withdrawal state has changed.");

            verify(release, never()).release(withdrawal);
        }

        @Test
        void reconciliationDelegatesOneFinalOutcomeWithTheCurrentAdmin() {
            when(userContext.getUserId()).thenReturn(77L);
            when(transfers.reconcileOutcome(
                    9L,
                    "PT20260814010203004000000",
                    PaymentSubTransactionOutcome.SUCCEEDED,
                    77L,
                    "Provider portal confirmed")).thenReturn(
                    new PaymentSubTransactionResult(
                            PaymentSubTransactionStatus.APPLIED, 88L));
            when(transfers.reconcileOutcome(
                    10L,
                    "PT20260814010203004000000",
                    PaymentSubTransactionOutcome.FAILED,
                    77L,
                    "Provider portal confirmed")).thenReturn(
                    new PaymentSubTransactionResult(
                            PaymentSubTransactionStatus.APPLIED, 88L));
            TransferReconciliationDto dto = new TransferReconciliationDto();
            dto.setExpectedTransactionNo("PT20260814010203004000000");
            dto.setReason("Provider portal confirmed");

            withdrawalService.confirmTransferSucceeded(9L, dto);
            withdrawalService.confirmTransferFailed(10L, dto);

            verify(transfers).reconcileOutcome(
                    9L,
                    "PT20260814010203004000000",
                    PaymentSubTransactionOutcome.SUCCEEDED,
                    77L,
                    "Provider portal confirmed");
            verify(transfers).reconcileOutcome(
                    10L,
                    "PT20260814010203004000000",
                    PaymentSubTransactionOutcome.FAILED,
                    77L,
                    "Provider portal confirmed");
            verifyNoInteractions(paymentTransactionService);
        }

        @Test
        void acknowledgementValidatesTheCurrentAdminIntentBeforeDelegating() {
            when(userContext.getUserId()).thenReturn(77L);
            TransferReconciliationDto dto = new TransferReconciliationDto();
            dto.setExpectedTransactionNo("PT20260814010203004000000");
            dto.setReason("Provider portal confirmed");

            withdrawalService.confirmTransferAcknowledged(9L, dto);

            verify(transfers).acknowledge(9L, "PT20260814010203004000000", 77L, "Provider portal confirmed");
            verifyNoInteractions(paymentTransactionService);
        }

        @Test
        void repeatedAdminFinalOutcomeReturnsOrdinarySuccess() {
            when(userContext.getUserId()).thenReturn(77L);
            when(transfers.reconcileOutcome(
                    9L,
                    "PT20260814010203004000000",
                    PaymentSubTransactionOutcome.SUCCEEDED,
                    77L,
                    "Provider portal confirmed")).thenReturn(
                    new PaymentSubTransactionResult(
                            PaymentSubTransactionStatus.DUPLICATE, 88L));
            TransferReconciliationDto dto = new TransferReconciliationDto();
            dto.setExpectedTransactionNo("PT20260814010203004000000");
            dto.setReason("Provider portal confirmed");

            withdrawalService.confirmTransferSucceeded(9L, dto);

            verify(transfers).reconcileOutcome(
                    9L,
                    "PT20260814010203004000000",
                    PaymentSubTransactionOutcome.SUCCEEDED,
                    77L,
                    "Provider portal confirmed");
        }

        @Test
        void terminationDelegatesValidatedIntentToTheTransferModule() {
            WithdrawalTerminationDto dto = new WithdrawalTerminationDto();
            dto.setReason("No supported channel remains");

            withdrawalService.terminateTransfer(9L, dto);

            verify(transfers).terminate(9L, "No supported channel remains");
            verifyNoInteractions(withdrawalDao, release, paymentTransactionService);
        }

        @Test
        void terminationAcceptsExactlyFiveHundredSupplementaryCodePoints() {
            String reason = "🚀".repeat(500);
            WithdrawalTerminationDto dto = new WithdrawalTerminationDto();
            dto.setReason(reason);

            withdrawalService.terminateTransfer(9L, dto);

            verify(transfers).terminate(9L, reason);
        }

        @Test
        void terminationRejectsWhitespaceAndSupplementaryOverlimitsBeforeWriting() {
            WithdrawalTerminationDto whitespace = new WithdrawalTerminationDto();
            whitespace.setReason(" ");
            assertThatThrownBy(() -> withdrawalService.terminateTransfer(9L, whitespace))
                    .isInstanceOf(InvalidArgumentException.class)
                    .hasMessage("Termination reason must contain 1 to 500 characters.");

            WithdrawalTerminationDto leadingWhitespace =
                    new WithdrawalTerminationDto();
            leadingWhitespace.setReason(" invalid");
            assertThatThrownBy(() -> withdrawalService.terminateTransfer(
                    9L, leadingWhitespace))
                    .isInstanceOf(InvalidArgumentException.class)
                    .hasMessage("Termination reason must contain 1 to 500 characters.");

            WithdrawalTerminationDto oversized = new WithdrawalTerminationDto();
            oversized.setReason("🚀".repeat(501));
            assertThatThrownBy(() -> withdrawalService.terminateTransfer(9L, oversized))
                    .isInstanceOf(InvalidArgumentException.class)
                    .hasMessage("Termination reason must contain 1 to 500 characters.");

            verifyNoInteractions(
                    withdrawalDao,
                    release,
                    paymentTransactionService,
                    transfers);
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
                    withdrawalService.getTransferChannels(9L);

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

            withdrawalService.updateRecipient(9L, dto);

            verify(transfers).replaceRecipient(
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

            withdrawalService.updateRecipient(9L, dto);

            verify(transfers).replaceRecipient(
                    9L, 22L, displayName, protocolValue, reason, 77L);
        }

        @Test
        void recipientUpdateTreatsMissingCurrentAdminAsAnInternalContractFailure() {
            assertThatThrownBy(() -> withdrawalService.updateRecipient(
                    9L, validRecipient()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Current Admin User is missing");

            verify(transfers, never()).replaceRecipient(
                    any(), any(), any(), any(), any(), any());
        }

        @Test
        void recipientUpdateRejectsWhitespaceAndSupplementaryOverlimitsBeforeWriting() {
            assertThatThrownBy(() -> withdrawalService.updateRecipient(9L, null))
                    .isInstanceOf(InvalidArgumentException.class)
                    .hasMessage("Enter Transfer Recipient information.");

            WithdrawalRecipientDto missingPaymentBank = validRecipient();
            missingPaymentBank.setPaymentBankId(null);
            assertThatThrownBy(() -> withdrawalService.updateRecipient(
                    9L, missingPaymentBank))
                    .isInstanceOf(InvalidArgumentException.class)
                    .hasMessage("Select a Payment Bank.");

            WithdrawalRecipientDto oversizedHolder = validRecipient();
            oversizedHolder.setAccountHolder("🚀".repeat(101));
            assertThatThrownBy(() -> withdrawalService.updateRecipient(9L, oversizedHolder))
                    .isInstanceOf(InvalidArgumentException.class)
                    .hasMessage("Enter a valid Account Holder.");

            WithdrawalRecipientDto invalidAccountNumber = validRecipient();
            invalidAccountNumber.setAccountNumber(" invalid-account-number ");
            assertThatThrownBy(() -> withdrawalService.updateRecipient(
                    9L, invalidAccountNumber))
                    .isInstanceOf(InvalidArgumentException.class)
                    .hasMessage("Enter a valid Account Number.")
                    .hasMessageNotContaining("invalid-account-number");

            WithdrawalRecipientDto oversizedReason = validRecipient();
            oversizedReason.setReason("🚀".repeat(501));
            assertThatThrownBy(() -> withdrawalService.updateRecipient(
                    9L, oversizedReason))
                    .isInstanceOf(InvalidArgumentException.class)
                    .hasMessage("Change reason is optional; when provided, use at most 500 characters without boundary whitespace.");

            verifyNoInteractions(withdrawalDao, transfers);
        }

        @Test
        void optionalRecipientReasonDoesNotRemoveTheAdminAuditIdentity() {
            when(userContext.getUserId()).thenReturn(77L);
            for (String reason : new String[] {null, "", " "}) {
                WithdrawalRecipientDto dto = validRecipient();
                dto.setReason(reason);
                withdrawalService.updateRecipient(9L, dto);
            }
            verify(transfers, org.mockito.Mockito.times(3)).replaceRecipient(
                    9L, 22L, "Ada After", "9998887776", null, 77L);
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
}
