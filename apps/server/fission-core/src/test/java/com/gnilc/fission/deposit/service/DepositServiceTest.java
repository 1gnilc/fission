package com.gnilc.fission.deposit.service;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.context.UserContextService;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.deposit.dao.DepositDao;
import com.gnilc.fission.deposit.entity.dto.DepositCompletionDto;
import com.gnilc.fission.deposit.entity.dto.DepositQueryDto;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.service.ProviderCallbackUrlFactory;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.fission.setting.service.SettingService;
import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DepositServiceTest {
    private final DepositDao deposits = mock(DepositDao.class);
    private final DepositRecordService depositRecords =
            mock(DepositRecordService.class);
    private final PaymentTransactionService transactions =
            mock(PaymentTransactionService.class);
    private final PaymentSubTransactionApplication subTransactions =
            mock(PaymentSubTransactionApplication.class);
    private final UserContextService userContext = mock(UserContextService.class);
    private final I18nMessageService messages = mock(I18nMessageService.class);
    private final DepositService service =
            new DepositService(
                mock(CustomerContextService.class),
                mock(DepositAmountOptionService.class),
                mock(PaymentChannelService.class),
                mock(DepositPersistenceService.class),
                depositRecords,
                transactions,
                mock(SettingService.class),
                mock(PaymentChannelStrategyRegistry.class),
                mock(ProviderCallbackUrlFactory.class),
                mock(Clock.class),
                messages,
                deposits,
                subTransactions,
                userContext);

    @Test
    void pageRejectsAReversedTimeRangeBeforeDatabaseAccess() {
        when(messages.get("system.deposit.time.range.invalid"))
                .thenReturn("Deposit start time cannot be after end time.");
        DepositQueryDto query = new DepositQueryDto();
        query.setCreatedFrom(Instant.parse("2026-08-28T02:00:00Z"));
        query.setCreatedTo(Instant.parse("2026-08-28T01:00:00Z"));

        assertThatThrownBy(() -> service.getPage(query))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Deposit start time cannot be after end time.");

        verifyNoInteractions(deposits);
    }

    @Test
    void completionRejectsInvalidAmountBeforeReadingPaymentState() {
        when(messages.get("system.deposit.completion.amount.invalid"))
                .thenReturn("Admin completion amount is invalid.");
        DepositCompletionDto command = completion("not-an-amount", "confirmed");

        assertThatThrownBy(() -> service.complete("PT-1", command))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Admin completion amount is invalid.");

        verifyNoInteractions(
                deposits,
                depositRecords,
                transactions,
                subTransactions,
                userContext);
    }

    @Test
    void completionRejectsInvalidReasonBeforeReadingPaymentState() {
        when(messages.get("system.deposit.completion.reason.invalid"))
                .thenReturn("Confirmation reason must contain 1 to 500 characters.");
        DepositCompletionDto command = completion("10.00", " confirmed");

        assertThatThrownBy(() -> service.complete("PT-1", command))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Confirmation reason must contain 1 to 500 characters.");

        verifyNoInteractions(
                deposits,
                depositRecords,
                transactions,
                subTransactions,
                userContext);
    }

    private DepositCompletionDto completion(String amount, String reason) {
        DepositCompletionDto command = new DepositCompletionDto();
        command.setProviderAmount(amount);
        command.setReason(reason);
        return command;
    }
}
