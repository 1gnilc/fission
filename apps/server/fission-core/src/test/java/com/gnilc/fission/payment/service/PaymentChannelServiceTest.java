package com.gnilc.fission.payment.service;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.dto.PaymentChannelDto;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.vo.PaymentChannelVo;
import com.gnilc.fission.payment.service.impl.PaymentChannelServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

class PaymentChannelServiceTest {
    private PaymentChannelServiceImpl channels;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        channels = spy(new PaymentChannelServiceImpl(
                new I18nMessageService(source, "en-US")));
        doReturn(0L).when(channels).count(any());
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
    void createRejectsAnHttpProviderEndpoint() {
        PaymentChannelDto dto = channel(true);
        dto.setCollectionEndpoint("http://provider.test/collection");

        assertThatThrownBy(() -> channels.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid HTTPS Payment Channel Endpoint.");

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
    void updateRejectsAChangedProviderChannelCode() {
        PaymentChannelBo current = persistedChannel();
        doReturn(current).when(channels).getById(9L);
        PaymentChannelDto dto = channel(true);
        dto.setProviderChannelCode("523");

        assertThatThrownBy(() -> channels.update(9L, dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Payment channel type and channel code cannot be changed.");
    }

    @Test
    void outputNeverContainsSecrets() {
        doReturn(persistedChannel()).when(channels).getById(9L);

        PaymentChannelVo result = channels.getDetail(9L);
        String inputString = channel(true).toString();

        assertThat(result)
                .hasNoNullFieldsOrPropertiesExcept("availableBalance");
        assertThat(PaymentChannelVo.class.getDeclaredFields())
                .noneMatch(field -> field.getName().toLowerCase().contains("secret"));
        assertThat(inputString)
                .doesNotContain("collection-secret")
                .doesNotContain("transfer-secret");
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
