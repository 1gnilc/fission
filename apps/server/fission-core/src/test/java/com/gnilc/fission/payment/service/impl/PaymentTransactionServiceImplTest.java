package com.gnilc.fission.payment.service.impl;

import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.dao.PaymentTransactionDao;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.vo.PaymentTransactionDataVo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PaymentTransactionServiceImplTest {
    private final PaymentTransactionDao paymentTransactionDao =
            mock(PaymentTransactionDao.class);
    private PaymentTransactionServiceImpl paymentTransactionService;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        paymentTransactionService = new PaymentTransactionServiceImpl(
                new I18nMessageService(source, "en-US"));
        ReflectionTestUtils.setField(
                paymentTransactionService,
                "baseMapper",
                paymentTransactionDao);
    }

    @Test
    void getDataReturnsTheStoredRequestAndResponse() {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setId(9L);
        transaction.setRequestData(
                "account=1234567890&sign=request-signature");
        transaction.setResponseData(
                "respCode=SUCCESS&sign=response-signature");
        when(paymentTransactionDao.selectById(9L)).thenReturn(transaction);

        PaymentTransactionDataVo result =
                paymentTransactionService.getData(9L);

        assertThat(result.getRequestData()).isEqualTo(
                "account=1234567890&sign=request-signature");
        assertThat(result.getResponseData()).isEqualTo(
                "respCode=SUCCESS&sign=response-signature");
    }
}
