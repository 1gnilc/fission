package com.gnilc.fission.payment.dao;

import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.dto.PaymentChannelDto;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
        channel.setCollectionOrderQuerySecret("collection-query-secret");
        channel.setBankListQuerySecret("bank-query-secret");
        paymentChannels.insert(channel);

        PaymentChannelBo created = paymentChannels.selectById(channel.getId());
        assertThat(created.getPriority()).isZero();

        created.setBankListQuerySecret(null);
        created.setCollectionOrderQuerySecret(null);
        paymentChannels.updateById(created);

        PaymentChannelBo cleared = paymentChannels.selectById(channel.getId());
        assertThat(cleared.getBankListQuerySecret()).isNull();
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

    @Test
    void channelIdentityUsesThePairOfCodesInServiceAndDatabase() {
        PaymentChannelDto dto = new PaymentChannelDto();
        dto.setTitle("Independent codes");
        dto.setProvider(PaymentProvider.NEKPAY);
        dto.setCollectionChannelCode("COLLECTION");
        dto.setTransferChannelCode("TRANSFER-A");
        dto.setMchId("merchant");
        dto.setCollectionSecret("collection-secret");
        dto.setTransferSecret("transfer-secret");
        dto.setEnabled(true);
        Long first = paymentChannelService.create(dto);
        dto.setTransferChannelCode("TRANSFER-B");
        Long second = paymentChannelService.create(dto);
        assertThat(second).isNotEqualTo(first);
        assertThat(paymentChannelService.getDetail(second).getCollectionChannelCode()).isEqualTo("COLLECTION");
        assertThat(paymentChannelService.getDetail(second).getTransferChannelCode()).isEqualTo("TRANSFER-B");
        assertThatThrownBy(() -> paymentChannelService.create(dto))
                .isInstanceOf(com.gnilc.common.exception.IllegalConditionException.class);
        PaymentChannelBo duplicate = channel();
        duplicate.setCollectionChannelCode("COLLECTION");
        duplicate.setTransferChannelCode("TRANSFER-B");
        assertThatThrownBy(() -> paymentChannels.insert(duplicate))
                .isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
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
        channel.setCollectionChannelCode(providerChannelCode);
        channel.setTransferChannelCode(providerChannelCode);
        channel.setMchId("merchant-1");
        channel.setCollectionSecret("collection-secret");
        channel.setTransferSecret("transfer-secret");
        channel.setPriority(priority);
        channel.setEnabled(enabled);
        return channel;
    }
}
