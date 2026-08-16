package com.gnilc.novum.deposit.service;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.deposit.entity.bo.DepositChannelBo;
import com.gnilc.novum.deposit.entity.dto.DepositChannelDto;
import com.gnilc.novum.deposit.entity.vo.DepositChannelVo;
import com.gnilc.novum.deposit.service.impl.DepositChannelServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

class DepositChannelServiceTest {
    private DepositChannelServiceImpl depositChannels;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        depositChannels = spy(new DepositChannelServiceImpl(
                new I18nMessageService(source, "en-US")));
        doReturn(0L).when(depositChannels).count(any());
    }

    @Test
    void createPersistsCanonicalClientStringsUnchanged() {
        doAnswer(invocation -> {
            DepositChannelBo channel = invocation.getArgument(0);
            channel.setId(9L);
            return true;
        }).when(depositChannels).save(any(DepositChannelBo.class));

        Long channelId = depositChannels.create(channel(
                "Mobile Pay", "Primary Mock", "https://provider.test/pay",
                "MOCK", "provider-secret", "1000.00", "5000.00", true));

        assertThat(channelId).isEqualTo(9L);
        verify(depositChannels).save(org.mockito.ArgumentMatchers.argThat(saved ->
                "Mobile Pay".equals(saved.getTitle())
                        && "Primary Mock".equals(saved.getName())
                        && "https://provider.test/pay".equals(saved.getGateway())
                        && "MOCK".equals(saved.getCode())
                        && "provider-secret".equals(saved.getSecret())
                        && new BigDecimal("1000.00").equals(saved.getMinAmount())
                        && new BigDecimal("5000.00").equals(saved.getMaxAmount())
                        && Boolean.TRUE.equals(saved.getStatus())));
    }

    @Test
    void createRejectsNonCanonicalDisplayStringsInsteadOfNormalizingThem() {
        assertThatThrownBy(() -> depositChannels.create(channel(
                "  Mobile   Pay  ", "Primary Mock", "https://provider.test/pay",
                "MOCK", "provider-secret", "1000.00", "5000.00", true)))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Deposit Channel title is invalid.");
    }

    @Test
    void updatePreservesOmittedSecretAndRejectsCodeChanges() {
        DepositChannelBo current = persistedChannel();
        doReturn(current).when(depositChannels).getById(9L);
        doReturn(true).when(depositChannels).updateById(any(DepositChannelBo.class));
        DepositChannelDto update = channel(
                "Mobile Pay", "Primary Mock", "https://provider.test/v2",
                "MOCK", null, "2000.00", "6000.00", false);

        depositChannels.update(9L, update);

        assertThat(current.getSecret()).isEqualTo("provider-secret");
        assertThat(current.getGateway()).isEqualTo("https://provider.test/v2");
        assertThat(current.getStatus()).isFalse();

        update.setCode("OTHER");
        assertThatThrownBy(() -> depositChannels.update(9L, update))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Deposit Channel code cannot be changed.");
    }

    @Test
    void listOmitsSecretWhileDetailReturnsIt() {
        DepositChannelBo current = persistedChannel();
        doReturn(List.of(current)).when(depositChannels).list();
        doReturn(current).when(depositChannels).getById(9L);

        List<DepositChannelVo> list = depositChannels.getList();
        DepositChannelVo detail = depositChannels.getDetail(9L);

        assertThat(list).singleElement().extracting(DepositChannelVo::getSecret).isNull();
        assertThat(detail.getSecret()).isEqualTo("provider-secret");
    }

    private DepositChannelDto channel(
            String title,
            String name,
            String gateway,
            String code,
            String secret,
            String minAmount,
            String maxAmount,
            Boolean status) {
        DepositChannelDto dto = new DepositChannelDto();
        dto.setTitle(title);
        dto.setName(name);
        dto.setGateway(gateway);
        dto.setCode(code);
        dto.setSecret(secret);
        dto.setMinAmount(minAmount);
        dto.setMaxAmount(maxAmount);
        dto.setStatus(status);
        return dto;
    }

    private DepositChannelBo persistedChannel() {
        DepositChannelBo channel = new DepositChannelBo();
        channel.setId(9L);
        channel.setTitle("Mobile Pay");
        channel.setName("Primary Mock");
        channel.setGateway("https://provider.test/pay");
        channel.setCode("MOCK");
        channel.setSecret("provider-secret");
        channel.setMinAmount(new BigDecimal("1000.00"));
        channel.setMaxAmount(new BigDecimal("5000.00"));
        channel.setStatus(true);
        return channel;
    }
}
