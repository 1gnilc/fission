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
    private PaymentBankDao paymentBanks;
    @Autowired
    private PaymentProviderBankCodeDao providerBankCodes;

    @Test
    void adminPageCombinesNameSymbolProviderAndBankCodeFilters() {
        PaymentBankBo match = bank("Access Bank", "ACCESSBANK");
        PaymentBankBo other = bank("Access Bank Premium", "ACCESSBANKPREMIUM");
        paymentBanks.insert(match);
        paymentBanks.insert(other);
        providerBankCodes.insert(providerCode(
                match.getId(), PaymentProvider.NEKPAY, "NGR044"));
        providerBankCodes.insert(providerCode(
                other.getId(), PaymentProvider.SUPPAY, "044"));
        PaymentBankPageDto query = new PaymentBankPageDto();
        query.setName("Access Bank");
        query.setSymbol("ACCESSBANK");
        query.setProvider(PaymentProvider.NEKPAY);
        query.setBankCode("NGR044");

        IPage<PaymentBankBo> page = paymentBanks.selectAdminPage(
                Page.of(1, 20), query);

        assertThat(page.getRecords()).singleElement()
                .extracting(PaymentBankBo::getId)
                .isEqualTo(match.getId());
    }

    @Test
    void adminPageFiltersBothStatusesAndCountsTheFilteredPage() {
        PaymentBankBo enabled = bank("Status Bank A", "STATUSBANKA");
        PaymentBankBo disabledFirst = bank("Status Bank B", "STATUSBANKB");
        PaymentBankBo disabledSecond = bank("Status Bank C", "STATUSBANKC");
        PaymentBankBo other = bank("Other Bank", "OTHERBANK");
        disabledFirst.setEnabled(false);
        disabledSecond.setEnabled(false);
        other.setEnabled(false);
        paymentBanks.insert(enabled);
        paymentBanks.insert(disabledFirst);
        paymentBanks.insert(disabledSecond);
        paymentBanks.insert(other);
        PaymentBankPageDto query = new PaymentBankPageDto();
        query.setName("Status Bank");
        query.setEnabled(false);
        IPage<PaymentBankBo> disabledPage = paymentBanks.selectAdminPage(Page.of(2, 1), query);
        assertThat(disabledPage.getTotal()).isEqualTo(2);
        assertThat(disabledPage.getRecords()).extracting(PaymentBankBo::getId)
                .containsExactly(disabledSecond.getId());
        query.setEnabled(true);
        IPage<PaymentBankBo> enabledPage = paymentBanks.selectAdminPage(Page.of(1, 20), query);
        assertThat(enabledPage.getTotal()).isEqualTo(1);
        assertThat(enabledPage.getRecords()).extracting(PaymentBankBo::getId)
                .containsExactly(enabled.getId());
        query.setEnabled(null);
        IPage<PaymentBankBo> all = paymentBanks.selectAdminPage(Page.of(1, 20), query);
        assertThat(all.getTotal()).isEqualTo(3);
        assertThat(all.getRecords()).extracting(PaymentBankBo::getId)
                .containsExactly(enabled.getId(), disabledFirst.getId(), disabledSecond.getId());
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
