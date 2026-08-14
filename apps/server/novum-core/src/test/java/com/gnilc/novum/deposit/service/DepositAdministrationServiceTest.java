package com.gnilc.novum.deposit.service;

import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.deposit.dao.DepositDao;
import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.gnilc.novum.deposit.entity.dto.DepositCompletionDto;
import com.gnilc.novum.deposit.entity.enums.DepositCompletionSource;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DepositAdministrationServiceTest {
    @Test
    void manualCompletionDerivesPrincipalAndUsesTheSharedWorkflow() {
        DepositDao depositDao = mock(DepositDao.class);
        DepositRecordService records = mock(DepositRecordService.class);
        DepositCompletionService completion = mock(DepositCompletionService.class);
        PaymentCallbackLogService callbackLogs = mock(PaymentCallbackLogService.class);
        DepositAdministrationService service = new DepositAdministrationService(
                depositDao, records, completion, callbackLogs,
                mock(I18nMessageService.class));
        DepositBo deposit = new DepositBo();
        deposit.setTxnId("PT20260814010203004000000");
        deposit.setPrincipal(new BigDecimal("3000.00"));
        when(records.getByTxnId(deposit.getTxnId(), false)).thenReturn(deposit);
        DepositCompletionDto request = new DepositCompletionDto();
        request.setReason("Bank confirmation received");

        service.complete(deposit.getTxnId(), request);

        verify(completion).complete(argThat(command ->
                command.txnId().equals(deposit.getTxnId())
                        && command.amount().compareTo(deposit.getPrincipal()) == 0
                        && command.source() == DepositCompletionSource.ADMIN
                        && command.reason().equals("Bank confirmation received")
                        && command.callbackLog() == null));
    }
}
