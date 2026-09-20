package com.gnilc.fission.payment.service;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.dto.PaymentChannelDto;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.vo.PaymentChannelVo;
import com.gnilc.fission.payment.service.impl.PaymentChannelServiceImpl;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentChannelServiceTest {
    private PaymentChannelServiceImpl channels;
    private final PaymentChannelStrategyRegistry strategies =
            mock(PaymentChannelStrategyRegistry.class);

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        channels = spy(new PaymentChannelServiceImpl(
                new I18nMessageService(source, "en-US"), strategies));
        when(strategies.supports(any())).thenReturn(true);
        doReturn(0L).when(channels).count(any());
    }

    @Test
    void createRejectsAProviderWithoutAStrategy() {
        PaymentChannelDto dto = channel(true);
        dto.setProvider(PaymentProvider.SUPPAY);
        when(strategies.supports(PaymentProvider.SUPPAY)).thenReturn(false);

        assertThatThrownBy(() -> channels.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Select a supported Payment Provider.");

        verify(channels, never()).save(any());
    }

    @Test
    void createPersistsBothOperationConfigurations() {
        doAnswer(invocation -> {
            PaymentChannelBo channel = invocation.getArgument(0);
            channel.setId(9L);
            return true;
        }).when(channels).save(any(PaymentChannelBo.class));

        Long id = channels.create(channel(true));

        assertThat(id).isEqualTo(9L);
        verify(channels).save(org.mockito.ArgumentMatchers.argThat(saved ->
                saved.getProvider() == PaymentProvider.NEKPAY
                        && "520".equals(saved.getProviderChannelCode())
                        && "merchant-1".equals(saved.getMchId())
                        && "collection-secret".equals(saved.getCollectionSecret())
                        && "transfer-secret".equals(saved.getTransferSecret())
                        && saved.getCollectionOrderQuerySecret() == null
                        && saved.getTransferOrderQuerySecret() == null
                        && saved.getMchBalanceQuerySecret() == null
                        && saved.getBankListQuerySecret() == null));
    }

    @Test
    void createDistinguishesAMissingCollectionSecret() {
        PaymentChannelDto dto = channel(true);
        dto.setCollectionSecret(null);

        assertThatThrownBy(() -> channels.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid Collection Secret.");

        verify(channels, never()).save(any());
    }

    @Test
    void createDistinguishesAMissingTransferSecret() {
        PaymentChannelDto dto = channel(true);
        dto.setTransferSecret(null);

        assertThatThrownBy(() -> channels.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid Transfer Secret.");

        verify(channels, never()).save(any());
    }

    @Test
    void shpayUsesMerchantAndAppWithoutAProviderChannelCode() {
        doAnswer(invocation -> {
            PaymentChannelBo channel = invocation.getArgument(0);
            channel.setId(10L);
            return true;
        }).when(channels).save(any(PaymentChannelBo.class));
        PaymentChannelDto dto = channel(true);
        dto.setProvider(PaymentProvider.SHPAY);
        dto.setProviderChannelCode(null);
        dto.setMchId("6292584686667904");
        dto.setAppId("6293704266165152");

        assertThat(channels.create(dto)).isEqualTo(10L);

        verify(channels).save(org.mockito.ArgumentMatchers.argThat(saved ->
                saved.getProvider() == PaymentProvider.SHPAY
                        && saved.getProviderChannelCode() == null
                        && "6292584686667904".equals(saved.getMchId())
                        && "6293704266165152".equals(saved.getAppId())));
    }

    @Test
    void xingQiuPayStoresStringApplicationIdentityAndRejectsConfiguredChannelCodes() {
        doAnswer(invocation -> {
            PaymentChannelBo saved = invocation.getArgument(0);
            saved.setId(11L);
            return true;
        }).when(channels).save(any(PaymentChannelBo.class));
        PaymentChannelDto dto = channel(true);
        dto.setProvider(PaymentProvider.XINGQIUPAY);
        dto.setMchId("M-test");
        dto.setAppId("app_test");
        dto.setProviderChannelCode(null);
        assertThat(channels.create(dto)).isEqualTo(11L);
        verify(channels).save(org.mockito.ArgumentMatchers.argThat(saved ->
                saved.getProvider() == PaymentProvider.XINGQIUPAY
                        && saved.getProviderChannelCode() == null
                        && "app_test".equals(saved.getAppId())));
        dto.setProviderChannelCode("fixed-code");
        assertThatThrownBy(() -> channels.create(dto)).isInstanceOf(InvalidArgumentException.class);
    }

    @Test
    void shpayRejectsNonCanonicalLongIdentifiers() {
        PaymentChannelDto invalidMerchant = channel(true);
        invalidMerchant.setProvider(PaymentProvider.SHPAY);
        invalidMerchant.setProviderChannelCode(null);
        invalidMerchant.setMchId("merchant-1");
        invalidMerchant.setAppId("6293704266165152");
        PaymentChannelDto invalidApp = channel(true);
        invalidApp.setProvider(PaymentProvider.SHPAY);
        invalidApp.setProviderChannelCode(null);
        invalidApp.setMchId("6292584686667904");
        invalidApp.setAppId("06293704266165152");

        assertThatThrownBy(() -> channels.create(invalidMerchant))
                .isInstanceOf(InvalidArgumentException.class);
        assertThatThrownBy(() -> channels.create(invalidApp))
                .isInstanceOf(InvalidArgumentException.class);

        verify(channels, never()).save(any());
    }

    @Test
    void createPersistsQueryCapabilitiesAndDefaultsPriority() {
        doAnswer(invocation -> {
            PaymentChannelBo channel = invocation.getArgument(0);
            channel.setId(9L);
            return true;
        }).when(channels).save(any(PaymentChannelBo.class));
        PaymentChannelDto dto = channel(true);
        dto.setCollectionOrderQuerySecret("collection-query-secret");
        dto.setTransferOrderQuerySecret("transfer-query-secret");
        dto.setMchBalanceQuerySecret("balance-query-secret");
        dto.setBankListQuerySecret("bank-query-secret");

        Long id = channels.create(dto);

        assertThat(id).isEqualTo(9L);
        verify(channels).save(org.mockito.ArgumentMatchers.argThat(saved ->
                "collection-query-secret".equals(
                        saved.getCollectionOrderQuerySecret())
                        && "transfer-query-secret".equals(
                        saved.getTransferOrderQuerySecret())
                        && "balance-query-secret".equals(
                        saved.getMchBalanceQuerySecret())
                        && "bank-query-secret".equals(saved.getBankListQuerySecret())
                        && Integer.valueOf(0).equals(saved.getPriority())));
    }

    @Test
    void createAcceptsExactQueryCapabilityLimitsIncludingSupplementaryUnicode() {
        doAnswer(invocation -> {
            PaymentChannelBo channel = invocation.getArgument(0);
            channel.setId(9L);
            return true;
        }).when(channels).save(any(PaymentChannelBo.class));
        PaymentChannelDto dto = channel(true);
        dto.setCollectionOrderQuerySecret("𐐀".repeat(512));

        assertThat(channels.create(dto)).isEqualTo(9L);

        verify(channels).save(any(PaymentChannelBo.class));
    }

    @Test
    void createRejectsOverlongQueryCapabilityValuesWithoutWriting() {
        PaymentChannelDto overlongSecret = channel(true);
        overlongSecret.setCollectionOrderQuerySecret("s".repeat(513));

        assertThatThrownBy(() -> channels.create(overlongSecret))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid Collection Order Query Secret.");

        verify(channels, never()).save(any());
    }

    @Test
    void createRejectsANegativePriority() {
        PaymentChannelDto dto = channel(true);
        dto.setPriority(-1);

        assertThatThrownBy(() -> channels.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Payment Channel configuration is invalid.");

        verify(channels, never()).save(any());
    }

    @Test
    void createAcceptsExactOperationConfigurationLimitsIncludingSupplementaryUnicode() {
        doAnswer(invocation -> {
            PaymentChannelBo channel = invocation.getArgument(0);
            channel.setId(9L);
            return true;
        }).when(channels).save(any(PaymentChannelBo.class));
        PaymentChannelDto dto = channel(true);
        dto.setCollectionSecret("𐐀".repeat(512));
        dto.setTransferSecret("𐐀".repeat(512));

        assertThat(channels.create(dto)).isEqualTo(9L);

        verify(channels).save(any(PaymentChannelBo.class));
    }

    @Test
    void createRejectsOverlongOperationConfigurationValuesWithoutWriting() {
        PaymentChannelDto overlongSecret = channel(true);
        overlongSecret.setTransferSecret("s".repeat(513));

        assertThatThrownBy(() -> channels.create(overlongSecret))
                .isInstanceOf(InvalidArgumentException.class);

        verify(channels, never()).save(any());
    }

    @Test
    void createAcceptsExactCodePointLimitsIncludingSupplementaryUnicode() {
        doAnswer(invocation -> {
            PaymentChannelBo channel = invocation.getArgument(0);
            channel.setId(9L);
            return true;
        }).when(channels).save(any(PaymentChannelBo.class));
        PaymentChannelDto dto = channel(true);
        dto.setTitle("𐐀".repeat(100));
        dto.setProviderChannelCode("c".repeat(191));
        dto.setMchId("𐐀".repeat(191));

        assertThat(channels.create(dto)).isEqualTo(9L);

        verify(channels).save(any(PaymentChannelBo.class));
    }

    @Test
    void createRejectsWhitespaceAndOverlongValuesWithoutWriting() {
        PaymentChannelDto whitespace = channel(true);
        whitespace.setMchId(" ");
        PaymentChannelDto overlong = channel(true);
        overlong.setProviderChannelCode("c".repeat(192));

        assertThatThrownBy(() -> channels.create(whitespace))
                .isInstanceOf(InvalidArgumentException.class);
        assertThatThrownBy(() -> channels.create(overlong))
                .isInstanceOf(InvalidArgumentException.class);

        verify(channels, never()).save(any());
    }

    @Test
    void updatePreservesBlankSecretsAndTheRouteIdentity() {
        PaymentChannelBo current = persistedChannel();
        doReturn(current).when(channels).getById(9L);
        doReturn(true).when(channels).updateById(any(PaymentChannelBo.class));
        PaymentChannelDto dto = channel(false);
        dto.setCollectionSecret(" ");
        dto.setTransferSecret(null);

        channels.update(9L, dto);

        assertThat(current.getCollectionSecret()).isEqualTo("collection-secret");
        assertThat(current.getTransferSecret()).isEqualTo("transfer-secret");
        assertThat(current.getEnabled()).isFalse();
        assertThat(current.getProvider()).isEqualTo(PaymentProvider.NEKPAY);
        assertThat(current.getProviderChannelCode()).isEqualTo("520");
    }

    @Test
    void updatePreservesAnExistingQuerySecretAndChangesItsPriority() {
        PaymentChannelBo current = persistedChannel();
        current.setTransferOrderQuerySecret("transfer-query-secret");
        current.setCollectionOrderQuerySecret("collection-query-secret");
        current.setMchBalanceQuerySecret("balance-query-secret");
        current.setBankListQuerySecret("bank-query-secret");
        doReturn(current).when(channels).getById(9L);
        doReturn(true).when(channels).updateById(any(PaymentChannelBo.class));
        PaymentChannelDto dto = channel(true);
        dto.setTransferOrderQuerySecret("");
        dto.setPriority(12);

        channels.update(9L, dto);

        assertThat(current.getTransferOrderQuerySecret())
                .isEqualTo("transfer-query-secret");
        assertThat(current.getCollectionOrderQuerySecret()).isEqualTo("collection-query-secret");
        assertThat(current.getMchBalanceQuerySecret()).isEqualTo("balance-query-secret");
        assertThat(current.getBankListQuerySecret()).isEqualTo("bank-query-secret");
        assertThat(current.getPriority()).isEqualTo(12);
    }

    @Test
    void updateRejectsAChangedProviderChannelCode() {
        PaymentChannelBo current = persistedChannel();
        doReturn(current).when(channels).getById(9L);
        PaymentChannelDto dto = channel(true);
        dto.setProviderChannelCode("523");

        assertThatThrownBy(() -> channels.update(9L, dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Payment provider and provider identity cannot be changed.");
    }

    @Test
    void queryConfigurationIsMappedWithoutEchoingInputSecrets() {
        PaymentChannelBo channel = persistedChannel();
        channel.setCollectionOrderQuerySecret("collection-query-secret");
        channel.setTransferOrderQuerySecret("transfer-query-secret");
        channel.setMchBalanceQuerySecret("balance-query-secret");
        channel.setPriority(6);
        doReturn(channel).when(channels).getById(9L);
        PaymentChannelDto input = channel(true);
        input.setCollectionOrderQuerySecret("collection-query-secret");
        input.setTransferOrderQuerySecret("transfer-query-secret");
        input.setMchBalanceQuerySecret("balance-query-secret");

        PaymentChannelVo result = channels.getDetail(9L);
        String inputString = input.toString();

        assertThat(result.getPriority()).isEqualTo(6);
        assertThat(inputString)
                .doesNotContain("collection-secret")
                .doesNotContain("transfer-secret")
                .doesNotContain("collection-query-secret")
                .doesNotContain("transfer-query-secret")
                .doesNotContain("balance-query-secret");
    }

    private PaymentChannelDto channel(Boolean enabled) {
        PaymentChannelDto dto = new PaymentChannelDto();
        dto.setTitle("NekPay Nigeria");
        dto.setProvider(PaymentProvider.NEKPAY);
        dto.setProviderChannelCode("520");
        dto.setMchId("merchant-1");
        dto.setCollectionSecret("collection-secret");
        dto.setTransferSecret("transfer-secret");
        dto.setEnabled(enabled);
        return dto;
    }


    private PaymentChannelBo persistedChannel() {
        PaymentChannelBo channel = new PaymentChannelBo();
        channel.setId(9L);
        channel.setTitle("NekPay Nigeria");
        channel.setProvider(PaymentProvider.NEKPAY);
        channel.setProviderChannelCode("520");
        channel.setMchId("merchant-1");
        channel.setCollectionSecret("collection-secret");
        channel.setTransferSecret("transfer-secret");
        channel.setEnabled(true);
        return channel;
    }
}
