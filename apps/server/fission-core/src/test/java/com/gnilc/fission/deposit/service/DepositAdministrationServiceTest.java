package com.gnilc.fission.deposit.service;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.context.UserContextService;
import com.gnilc.fission.deposit.dao.DepositDao;
import com.gnilc.fission.deposit.entity.dto.AdminDepositPageDto;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DepositAdministrationServiceTest {
    private final DepositDao depositDao = mock(DepositDao.class);
    private final I18nMessageService i18nMessageService = mock(I18nMessageService.class);
    private final DepositAdministrationService service =
            new DepositAdministrationService(
                    depositDao,
                    mock(DepositRecordService.class),
                    mock(PaymentTransactionService.class),
                    mock(PaymentSubTransactionApplication.class),
                    mock(UserContextService.class),
                    i18nMessageService);

    @Test
    void pageRejectsAReversedTimeRangeBeforeDatabaseAccess() {
        when(i18nMessageService.get("system.deposit.time.range.invalid"))
                .thenReturn("Deposit start time cannot be after end time.");
        AdminDepositPageDto query = new AdminDepositPageDto();
        query.setCreatedFrom(Instant.parse("2026-08-28T02:00:00Z"));
        query.setCreatedTo(Instant.parse("2026-08-28T01:00:00Z"));

        assertThatThrownBy(() -> service.getPage(query))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Deposit start time cannot be after end time.");

        verifyNoInteractions(depositDao);
    }
}
