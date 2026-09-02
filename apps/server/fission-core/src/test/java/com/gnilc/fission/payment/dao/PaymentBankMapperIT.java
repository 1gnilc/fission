package com.gnilc.fission.payment.dao;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.entity.bo.PaymentProviderBankCodeBo;
import com.gnilc.fission.payment.entity.dto.PaymentBankPageDto;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class PaymentBankMapperIT {
    @Autowired
    private PaymentBankDao paymentBankDao;
    @Autowired
    private PaymentProviderBankCodeDao paymentProviderBankCodeDao;

    @Test
    void adminPageCombinesNameSymbolProviderAndBankCodeFilters() {
        PaymentBankBo match = bank("Access Bank", "ACCESSBANK");
        PaymentBankBo other = bank("Access Bank Premium", "ACCESSBANKPREMIUM");
        paymentBankDao.insert(match);
        paymentBankDao.insert(other);
        paymentProviderBankCodeDao.insert(providerCode(
                match.getId(), PaymentProvider.NEKPAY, "NGR044"));
        paymentProviderBankCodeDao.insert(providerCode(
                other.getId(), PaymentProvider.SUPPAY, "044"));
        PaymentBankPageDto query = new PaymentBankPageDto();
        query.setName("Access Bank");
        query.setSymbol("ACCESSBANK");
        query.setProvider(PaymentProvider.NEKPAY);
        query.setBankCode("NGR044");

        IPage<PaymentBankBo> page = paymentBankDao.selectAdminPage(
                Page.of(1, 20), query);

        assertThat(page.getRecords()).singleElement()
                .extracting(PaymentBankBo::getId)
                .isEqualTo(match.getId());
    }

    private PaymentBankBo bank(String name, String symbol) {
        PaymentBankBo bank = new PaymentBankBo();
        bank.setName(name);
        bank.setSymbol(symbol);
        bank.setEnabled(Boolean.TRUE);
        return bank;
    }

    private PaymentProviderBankCodeBo providerCode(
            Long bankId,
            PaymentProvider provider,
            String bankCode) {
        PaymentProviderBankCodeBo result = new PaymentProviderBankCodeBo();
        result.setPaymentBankId(bankId);
        result.setProvider(provider);
        result.setBankCode(bankCode);
        return result;
    }
}
