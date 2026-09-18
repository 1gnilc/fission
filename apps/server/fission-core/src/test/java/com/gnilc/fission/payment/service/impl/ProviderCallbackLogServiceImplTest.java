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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_SELF;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verifyNoInteractions;

/** 验证回调诊断与子交易事实的可选关联；没有子交易的投递日志仍应可查询。 */
class ProviderCallbackLogServiceImplTest {
    private static final String TRANSACTION_NO =
            "PT20260826010203000000001";

    private final I18nMessageService messages =
            mock(I18nMessageService.class);
    private final PaymentSubTransactionService subTransactions =
            mock(PaymentSubTransactionService.class);
    private ProviderCallbackLogServiceImpl callbackLogs;

    @BeforeEach
    void setUp() {
        callbackLogs = spy(new ProviderCallbackLogServiceImpl(
                messages, subTransactions));
    }

    @ParameterizedTest
    @CsvSource({"150, 150", "200, 200", "201, 200"})
    void pageUsesSharedPageSizeLimit(long requestedSize, long expectedSize) {
        @SuppressWarnings("unchecked")
        LambdaQueryChainWrapper<ProviderCallbackLogBo> query = mock(
                LambdaQueryChainWrapper.class, RETURNS_SELF);
        doReturn(query).when(callbackLogs).lambdaQuery();
        doReturn(query).when(query).eq(any(SFunction.class), any());
        doReturn(query).when(query).orderByDesc(any(SFunction.class));
        doAnswer(invocation -> invocation.getArgument(0)).when(query).page(any());
        ProviderCallbackLogPageDto dto = new ProviderCallbackLogPageDto();
        dto.setTransactionNo(TRANSACTION_NO);
        dto.setCurrentPage(2L);
        dto.setPageSize(requestedSize);

        PageResult<ProviderCallbackLogVo> result = callbackLogs.getPage(dto);

        assertThat(result.getCurrentPage()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(expectedSize);
        verifyNoInteractions(subTransactions);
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
        doReturn(query).when(callbackLogs).lambdaQuery();
        doReturn(query).when(query).eq(any(SFunction.class), any());
        doReturn(query).when(query).orderByDesc(any(SFunction.class));
        doReturn(page).when(query).page(any());
        ProviderCallbackLogPageDto dto = new ProviderCallbackLogPageDto();
        dto.setTransactionNo(TRANSACTION_NO);
        dto.setCurrentPage(1L);
        dto.setPageSize(20L);

        PageResult<ProviderCallbackLogVo> result = callbackLogs.getPage(dto);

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
        verifyNoInteractions(subTransactions);
    }
}
