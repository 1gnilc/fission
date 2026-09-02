package com.gnilc.fission.payment.service.impl;

import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.payment.entity.bo.ProviderCallbackLogBo;
import com.gnilc.fission.payment.entity.dto.ProviderCallbackLogPageDto;
import com.gnilc.fission.payment.entity.enums.ProviderCallbackLogResult;
import com.gnilc.fission.payment.entity.vo.ProviderCallbackLogVo;
import com.gnilc.fission.payment.service.PaymentSubTransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_SELF;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verifyNoInteractions;

class ProviderCallbackLogServiceImplTest {
    private static final String TRANSACTION_NO =
            "PT20260826010203000000001";

    private final I18nMessageService i18nMessageService =
            mock(I18nMessageService.class);
    private final PaymentSubTransactionService paymentSubTransactionService =
            mock(PaymentSubTransactionService.class);
    private ProviderCallbackLogServiceImpl providerCallbackLogService;

    @BeforeEach
    void setUp() {
        providerCallbackLogService = spy(new ProviderCallbackLogServiceImpl(
                i18nMessageService, paymentSubTransactionService));
    }

    @Test
    void pageIncludesDiagnosticLogWithoutSubTransaction() {
        ProviderCallbackLogBo log = new ProviderCallbackLogBo();
        log.setId(9L);
        log.setPaymentTransactionId(45L);
        log.setTransactionNo(TRANSACTION_NO);
        log.setResult(ProviderCallbackLogResult.INVALID);
        log.setMessage("CALLBACK_PROTOCOL_INVALID");
        log.setHttpStatus(400);
        log.setTruncated(false);
        Page<ProviderCallbackLogBo> page = new Page<>(1, 20, 1);
        page.setRecords(List.of(log));
        @SuppressWarnings("unchecked")
        LambdaQueryChainWrapper<ProviderCallbackLogBo> query = mock(
                LambdaQueryChainWrapper.class, RETURNS_SELF);
        doReturn(query).when(providerCallbackLogService).lambdaQuery();
        doReturn(query).when(query).eq(any(SFunction.class), any());
        doReturn(query).when(query).orderByDesc(any(SFunction.class));
        doReturn(page).when(query).page(any());
        ProviderCallbackLogPageDto dto = new ProviderCallbackLogPageDto();
        dto.setTransactionNo(TRANSACTION_NO);
        dto.setCurrentPage(1L);
        dto.setPageSize(20L);

        PageResult<ProviderCallbackLogVo> result = providerCallbackLogService.getPage(dto);

        assertThat(result.getList()).singleElement().satisfies(row -> {
            assertThat(row.getId()).isEqualTo(9L);
            assertThat(row.getPaymentSubTransactionId()).isNull();
            assertThat(row.getPaymentType()).isNull();
            assertThat(row.getOutcome()).isNull();
            assertThat(row.getPaymentNo()).isNull();
            assertThat(row.getAmount()).isNull();
            assertThat(row.getResult())
                    .isEqualTo(ProviderCallbackLogResult.INVALID);
        });
        verifyNoInteractions(paymentSubTransactionService);
    }
}
