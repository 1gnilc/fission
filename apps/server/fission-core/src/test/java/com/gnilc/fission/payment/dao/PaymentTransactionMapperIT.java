package com.gnilc.fission.payment.dao;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.dto.PaymentTransactionPageDto;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.entity.vo.PaymentTransactionVo;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class PaymentTransactionMapperIT {
    @Autowired
    private PaymentTransactionDao paymentTransactionDao;

    @Test
    void adminPageCombinesExactFiltersAndIncludesTheEndInstant() {
        Instant boundary = Instant.parse("2026-08-28T01:02:03.123456Z");
        PaymentTransactionBo match = transaction(
                "PT20260828010203004000001",
                "SHPAY-88",
                boundary,
                PaymentProvider.SHPAY);
        PaymentTransactionBo differentProvider = transaction(
                "PT20260828010203004000002",
                "NEKPAY-88",
                boundary,
                PaymentProvider.NEKPAY);
        paymentTransactionDao.insert(match);
        paymentTransactionDao.insert(differentProvider);

        PaymentTransactionPageDto query = new PaymentTransactionPageDto();
        query.setTransactionNo(match.getTransactionNo());
        query.setProviderTransactionNo(match.getProviderTransactionNo());
        query.setType(PaymentTransactionType.DEPOSIT);
        query.setStatus(PaymentTransactionStatus.COMPLETED);
        query.setProvider(PaymentProvider.SHPAY);
        query.setInitiatedFrom(boundary);
        query.setInitiatedTo(boundary);

        IPage<PaymentTransactionVo> page = paymentTransactionDao.selectAdminPage(
                Page.of(1, 20), query);

        assertThat(page.getRecords()).singleElement().satisfies(row -> {
            assertThat(row.getTransactionNo()).isEqualTo(match.getTransactionNo());
            assertThat(row.getProvider()).isEqualTo(PaymentProvider.SHPAY);
            assertThat(row.getAppId()).isEqualTo("app-7");
            assertThat(row.getInitiatedAt()).isEqualTo(boundary);
        });
    }

    private PaymentTransactionBo transaction(
            String transactionNo,
            String providerTransactionNo,
            Instant initiatedAt,
            PaymentProvider provider) {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setType(PaymentTransactionType.DEPOSIT);
        transaction.setRefId(44L);
        transaction.setOperation(PaymentOperation.COLLECTION);
        transaction.setTransactionNo(transactionNo);
        transaction.setStatus(PaymentTransactionStatus.COMPLETED);
        transaction.setAmount(new BigDecimal("100.00"));
        transaction.setInitiatedAt(initiatedAt);
        transaction.setProviderTransactionNo(providerTransactionNo);
        transaction.setCallbackUrl("https://app.test/callback/" + transactionNo);
        transaction.setPaymentChannelId(7L);
        transaction.setChannelTitle("Primary");
        transaction.setProvider(provider);
        if (provider == PaymentProvider.SHPAY) {
            transaction.setAppId("app-7");
        } else {
            transaction.setProviderChannelCode("520");
        }
        transaction.setMchId("merchant-7");
        transaction.setEndpoint("https://provider.test/collection");
        transaction.setSecret("collection-secret");
        return transaction;
    }
}
