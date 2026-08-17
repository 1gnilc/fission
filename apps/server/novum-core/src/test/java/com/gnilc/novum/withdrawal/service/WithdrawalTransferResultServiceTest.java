package com.gnilc.novum.withdrawal.service;

import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.payment.service.PaymentTransactionService;
import com.gnilc.novum.withdrawal.dao.WithdrawalDao;
import com.gnilc.novum.withdrawal.entity.enums.WithdrawalStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class WithdrawalTransferResultServiceTest {
    @Test
    void redactsSensitiveValuesBeforePersistingAPreClaimError() {
        WithdrawalDao withdrawals = mock(WithdrawalDao.class);
        WithdrawalTransferResultService service =
                new WithdrawalTransferResultService(
                        withdrawals,
                        mock(PaymentTransactionService.class),
                        mock(I18nMessageService.class));

        service.recordPreClaimError(
                7L,
                "account=1234567890 secret=merchant-secret sign=callback-signature");

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(withdrawals).updateTransferError(
                eq(7L), eq(WithdrawalStatus.APPROVED), error.capture());
        assertThat(error.getValue())
                .contains("account=[REDACTED]")
                .contains("secret=[REDACTED]")
                .contains("sign=[REDACTED]")
                .doesNotContain("1234567890")
                .doesNotContain("merchant-secret")
                .doesNotContain("callback-signature");
    }
}
