package com.gnilc.fission.payment.dao;

import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.vo.PaymentChannelVo;
import com.gnilc.fission.payment.service.PaymentChannelService;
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
class PaymentChannelMapperIT {
    @Autowired
    private PaymentChannelDao paymentChannels;
    @Autowired
    private PaymentChannelService paymentChannelService;

    @Test
    void mappingAppliesTheDefaultPriorityAndClearsAQueryCapability() {
        PaymentChannelBo channel = channel();
        channel.setCollectionOrderQueryEndpoint(
                "https://provider.test/query/collection");
        channel.setCollectionOrderQuerySecret("collection-query-secret");
        channel.setBankListQueryEndpoint("https://provider.test/banks");
        channel.setBankListQuerySecret("bank-query-secret");
        paymentChannels.insert(channel);

        PaymentChannelBo created = paymentChannels.selectById(channel.getId());
        assertThat(created.getPriority()).isZero();
        assertThat(created.getCollectionOrderQueryEndpoint())
                .isEqualTo("https://provider.test/query/collection");

        created.setBankListQueryEndpoint(null);
        created.setBankListQuerySecret(null);
        created.setCollectionOrderQueryEndpoint(null);
        created.setCollectionOrderQuerySecret(null);
        paymentChannels.updateById(created);

        PaymentChannelBo cleared = paymentChannels.selectById(channel.getId());
        assertThat(cleared.getBankListQueryEndpoint()).isNull();
        assertThat(cleared.getBankListQuerySecret()).isNull();
        assertThat(cleared.getCollectionOrderQueryEndpoint()).isNull();
        assertThat(cleared.getCollectionOrderQuerySecret()).isNull();
    }

    @Test
    void queriesOrderByPriorityDescendingThenIdAscending() {
        PaymentChannelBo low = channel("501", "Low", 1, true);
        PaymentChannelBo highFirst = channel("502", "High First", 8, true);
        PaymentChannelBo highSecond = channel("503", "High Second", 8, true);
        PaymentChannelBo disabledTop = channel("504", "Disabled Top", 99, false);
        paymentChannels.insert(low);
        paymentChannels.insert(highFirst);
        paymentChannels.insert(highSecond);
        paymentChannels.insert(disabledTop);

        assertThat(paymentChannelService.getList())
                .extracting(PaymentChannelVo::getId)
                .containsExactly(
                        disabledTop.getId(),
                        highFirst.getId(),
                        highSecond.getId(),
                        low.getId());
        assertThat(paymentChannelService.listEnabled())
                .extracting(PaymentChannelBo::getId)
                .containsExactly(
                        highFirst.getId(),
                        highSecond.getId(),
                        low.getId());
    }

    private PaymentChannelBo channel() {
        return channel("520", "NekPay Nigeria", null, true);
    }

    private PaymentChannelBo channel(
            String providerChannelCode,
            String title,
            Integer priority,
            boolean enabled) {
        PaymentChannelBo channel = new PaymentChannelBo();
        channel.setTitle(title);
        channel.setProvider(PaymentProvider.NEKPAY);
        channel.setProviderChannelCode(providerChannelCode);
        channel.setMchId("merchant-1");
        channel.setCollectionEndpoint("https://provider.test/collection");
        channel.setCollectionSecret("collection-secret");
        channel.setTransferEndpoint("https://provider.test/transfer");
        channel.setTransferSecret("transfer-secret");
        channel.setPriority(priority);
        channel.setEnabled(enabled);
        return channel;
    }
}
