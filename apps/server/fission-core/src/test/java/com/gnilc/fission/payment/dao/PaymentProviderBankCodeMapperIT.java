package com.gnilc.fission.payment.dao;

import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.entity.bo.PaymentProviderBankCodeBo;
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
class PaymentProviderBankCodeMapperIT {
    @Autowired
    private PaymentBankDao paymentBanks;
    @Autowired
    private PaymentProviderBankCodeDao providerBankCodes;

    @Test
    void persistsTheProviderSpecificRoutingCode() {
        PaymentBankBo bank = new PaymentBankBo();
        bank.setName("Access Bank");
        bank.setSymbol("ACCESSBANK");
        bank.setEnabled(Boolean.TRUE);
        paymentBanks.insert(bank);
        PaymentProviderBankCodeBo providerCode =
                new PaymentProviderBankCodeBo();
        providerCode.setPaymentBankId(bank.getId());
        providerCode.setProvider(PaymentProvider.SUPPAY);
        providerCode.setBankCode("044");

        providerBankCodes.insert(providerCode);

        PaymentProviderBankCodeBo created =
                providerBankCodes.selectById(providerCode.getId());
        assertThat(created.getPaymentBankId()).isEqualTo(bank.getId());
        assertThat(created.getProvider()).isEqualTo(PaymentProvider.SUPPAY);
        assertThat(created.getBankCode()).isEqualTo("044");
    }
}
