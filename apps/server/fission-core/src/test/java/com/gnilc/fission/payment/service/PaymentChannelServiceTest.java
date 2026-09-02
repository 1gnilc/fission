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
                        && "https://provider.test/collection".equals(
                        saved.getCollectionEndpoint())
                        && "collection-secret".equals(saved.getCollectionSecret())
                        && "https://provider.test/transfer".equals(
                        saved.getTransferEndpoint())
                        && "transfer-secret".equals(saved.getTransferSecret())));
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
        dto.setCollectionOrderQueryEndpoint(
                "https://provider.test/query/collection");
        dto.setCollectionOrderQuerySecret("collection-query-secret");
        dto.setTransferOrderQueryEndpoint(
                "https://provider.test/query/transfer");
        dto.setTransferOrderQuerySecret("transfer-query-secret");
        dto.setMchBalanceQueryEndpoint(
                "https://provider.test/query/balance");
        dto.setMchBalanceQuerySecret("balance-query-secret");

        Long id = channels.create(dto);

        assertThat(id).isEqualTo(9L);
        verify(channels).save(org.mockito.ArgumentMatchers.argThat(saved ->
                "https://provider.test/query/collection".equals(
                        saved.getCollectionOrderQueryEndpoint())
                        && "collection-query-secret".equals(
                        saved.getCollectionOrderQuerySecret())
                        && "https://provider.test/query/transfer".equals(
                        saved.getTransferOrderQueryEndpoint())
                        && "transfer-query-secret".equals(
                        saved.getTransferOrderQuerySecret())
                        && "https://provider.test/query/balance".equals(
                        saved.getMchBalanceQueryEndpoint())
                        && "balance-query-secret".equals(
                        saved.getMchBalanceQuerySecret())
                        && Integer.valueOf(0).equals(saved.getPriority())));
    }

    @Test
    void createRejectsAQueryEndpointWithoutItsSecret() {
        PaymentChannelDto dto = channel(true);
        dto.setCollectionOrderQueryEndpoint(
                "https://provider.test/query/collection");

        assertThatThrownBy(() -> channels.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid Collection Order Query Secret.");

        verify(channels, never()).save(any());
    }

    @Test
    void createRejectsAQuerySecretWithoutItsEndpoint() {
        PaymentChannelDto dto = channel(true);
        dto.setCollectionOrderQuerySecret("collection-query-secret");

        assertThatThrownBy(() -> channels.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid Collection Order Query Endpoint.");

        verify(channels, never()).save(any());
    }

    @Test
    void createQualifiesTransferOrderQueryEndpointAndSecretFailures() {
        PaymentChannelDto missingSecret = channel(true);
        missingSecret.setTransferOrderQueryEndpoint(
                "https://provider.test/query/transfer");
        PaymentChannelDto missingEndpoint = channel(true);
        missingEndpoint.setTransferOrderQuerySecret("transfer-query-secret");

        assertThatThrownBy(() -> channels.create(missingSecret))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid Transfer Order Query Secret.");
        assertThatThrownBy(() -> channels.create(missingEndpoint))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid Transfer Order Query Endpoint.");

        verify(channels, never()).save(any());
    }

    @Test
    void createQualifiesMchBalanceQueryEndpointAndSecretFailures() {
        PaymentChannelDto missingSecret = channel(true);
        missingSecret.setMchBalanceQueryEndpoint(
                "https://provider.test/query/balance");
        PaymentChannelDto missingEndpoint = channel(true);
        missingEndpoint.setMchBalanceQuerySecret("balance-query-secret");

        assertThatThrownBy(() -> channels.create(missingSecret))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid Mch Balance Query Secret.");
        assertThatThrownBy(() -> channels.create(missingEndpoint))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid Mch Balance Query Endpoint.");

        verify(channels, never()).save(any());
    }

    @Test
    void createAcceptsExactQueryCapabilityLimitsIncludingSupplementaryUnicode() {
        doAnswer(invocation -> {
            PaymentChannelBo channel = invocation.getArgument(0);
            channel.setId(9L);
            return true;
        }).when(channels).save(any(PaymentChannelBo.class));
        PaymentChannelDto dto = channel(true);
        dto.setCollectionOrderQueryEndpoint(queryEndpoint(512));
        dto.setCollectionOrderQuerySecret("𐐀".repeat(512));

        assertThat(channels.create(dto)).isEqualTo(9L);

        verify(channels).save(any(PaymentChannelBo.class));
    }

    @Test
    void createRejectsOverlongQueryCapabilityValuesWithoutWriting() {
        PaymentChannelDto overlongEndpoint = channel(true);
        overlongEndpoint.setCollectionOrderQueryEndpoint(queryEndpoint(513));
        overlongEndpoint.setCollectionOrderQuerySecret("query-secret");
        PaymentChannelDto overlongSecret = channel(true);
        overlongSecret.setCollectionOrderQueryEndpoint(
                "https://provider.test/query/collection");
        overlongSecret.setCollectionOrderQuerySecret("s".repeat(513));

        assertThatThrownBy(() -> channels.create(overlongEndpoint))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid Collection Order Query Endpoint.");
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
    void createRejectsAnHttpProviderEndpoint() {
        PaymentChannelDto dto = channel(true);
        dto.setCollectionEndpoint("http://provider.test/collection");

        assertThatThrownBy(() -> channels.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid HTTPS address.");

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
        dto.setCollectionEndpoint(queryEndpoint(512));
        dto.setCollectionSecret("𐐀".repeat(512));
        dto.setTransferEndpoint(queryEndpoint(512));
        dto.setTransferSecret("𐐀".repeat(512));

        assertThat(channels.create(dto)).isEqualTo(9L);

        verify(channels).save(any(PaymentChannelBo.class));
    }

    @Test
    void createRejectsOverlongOperationConfigurationValuesWithoutWriting() {
        PaymentChannelDto overlongEndpoint = channel(true);
        overlongEndpoint.setCollectionEndpoint(queryEndpoint(513));
        PaymentChannelDto overlongSecret = channel(true);
        overlongSecret.setTransferSecret("s".repeat(513));

        assertThatThrownBy(() -> channels.create(overlongEndpoint))
                .isInstanceOf(InvalidArgumentException.class);
        assertThatThrownBy(() -> channels.create(overlongSecret))
                .isInstanceOf(InvalidArgumentException.class);

        verify(channels, never()).save(any());
    }

    @Test
    void createAcceptsProviderEndpointsWithFragments() {
        doAnswer(invocation -> {
            PaymentChannelBo channel = invocation.getArgument(0);
            channel.setId(9L);
            return true;
        }).when(channels).save(any(PaymentChannelBo.class));
        PaymentChannelDto dto = channel(true);
        dto.setCollectionEndpoint(
                "https://provider.test/collection#/collection-route");
        dto.setTransferEndpoint(
                "https://provider.test/transfer#/transfer-route");

        assertThat(channels.create(dto)).isEqualTo(9L);

        verify(channels).save(org.mockito.ArgumentMatchers.argThat(saved ->
                dto.getCollectionEndpoint().equals(saved.getCollectionEndpoint())
                        && dto.getTransferEndpoint().equals(
                        saved.getTransferEndpoint())));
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
    void updatePreservesAnExistingQuerySecretAndChangesItsEndpointAndPriority() {
        PaymentChannelBo current = persistedChannel();
        current.setTransferOrderQueryEndpoint(
                "https://provider.test/query/transfer-old");
        current.setTransferOrderQuerySecret("transfer-query-secret");
        doReturn(current).when(channels).getById(9L);
        doReturn(true).when(channels).updateById(any(PaymentChannelBo.class));
        PaymentChannelDto dto = channel(true);
        dto.setTransferOrderQueryEndpoint(
                "https://provider.test/query/transfer-new");
        dto.setTransferOrderQuerySecret("");
        dto.setPriority(12);

        channels.update(9L, dto);

        assertThat(current.getTransferOrderQueryEndpoint())
                .isEqualTo("https://provider.test/query/transfer-new");
        assertThat(current.getTransferOrderQuerySecret())
                .isEqualTo("transfer-query-secret");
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
    void outputNeverContainsSecrets() {
        PaymentChannelBo channel = persistedChannel();
        channel.setCollectionOrderQueryEndpoint(
                "https://provider.test/query/collection");
        channel.setCollectionOrderQuerySecret("collection-query-secret");
        channel.setTransferOrderQueryEndpoint(
                "https://provider.test/query/transfer");
        channel.setTransferOrderQuerySecret("transfer-query-secret");
        channel.setMchBalanceQueryEndpoint(
                "https://provider.test/query/balance");
        channel.setMchBalanceQuerySecret("balance-query-secret");
        channel.setPriority(6);
        doReturn(channel).when(channels).getById(9L);
        PaymentChannelDto input = channel(true);
        input.setCollectionOrderQuerySecret("collection-query-secret");
        input.setTransferOrderQuerySecret("transfer-query-secret");
        input.setMchBalanceQuerySecret("balance-query-secret");

        PaymentChannelVo result = channels.getDetail(9L);
        String inputString = input.toString();

        assertThat(result)
                .hasNoNullFieldsOrPropertiesExcept("appId", "availableBalance");
        assertThat(result.getCollectionOrderQueryEndpoint())
                .isEqualTo("https://provider.test/query/collection");
        assertThat(result.getTransferOrderQueryEndpoint())
                .isEqualTo("https://provider.test/query/transfer");
        assertThat(result.getMchBalanceQueryEndpoint())
                .isEqualTo("https://provider.test/query/balance");
        assertThat(result.getPriority()).isEqualTo(6);
        assertThat(PaymentChannelVo.class.getDeclaredFields())
                .noneMatch(field -> field.getName().toLowerCase().contains("secret"));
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
        dto.setCollectionEndpoint("https://provider.test/collection");
        dto.setCollectionSecret("collection-secret");
        dto.setTransferEndpoint("https://provider.test/transfer");
        dto.setTransferSecret("transfer-secret");
        dto.setEnabled(enabled);
        return dto;
    }

    private String queryEndpoint(int length) {
        String prefix = "https://provider.test/";
        return prefix + "q".repeat(length - prefix.length());
    }

    private PaymentChannelBo persistedChannel() {
        PaymentChannelBo channel = new PaymentChannelBo();
        channel.setId(9L);
        channel.setTitle("NekPay Nigeria");
        channel.setProvider(PaymentProvider.NEKPAY);
        channel.setProviderChannelCode("520");
        channel.setMchId("merchant-1");
        channel.setCollectionEndpoint("https://provider.test/collection");
        channel.setCollectionSecret("collection-secret");
        channel.setTransferEndpoint("https://provider.test/transfer");
        channel.setTransferSecret("transfer-secret");
        channel.setEnabled(true);
        return channel;
    }
}
