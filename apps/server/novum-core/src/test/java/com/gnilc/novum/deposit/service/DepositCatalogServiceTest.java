package com.gnilc.novum.deposit.service;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.deposit.entity.bo.DepositAmountOptionBo;
import com.gnilc.novum.deposit.entity.bo.DepositChannelBo;
import com.gnilc.novum.deposit.entity.vo.DepositCatalogVo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DepositCatalogServiceTest {
    private final DepositAmountOptionService amountOptions = mock(DepositAmountOptionService.class);
    private final DepositChannelService depositChannels = mock(DepositChannelService.class);
    private DepositCatalogService catalog;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        catalog = new DepositCatalogService(
                amountOptions,
                depositChannels,
                new I18nMessageService(source, "en-US"));
    }

    @Test
    void catalogKeepsOnlyAmountsSupportedByAnEnabledChannel() {
        when(amountOptions.listAscending()).thenReturn(List.of(
                option(1L, "1000.00", "0.00"),
                option(2L, "3000.00", "200.00"),
                option(3L, "9000.00", "0.00")));
        when(depositChannels.listEnabled()).thenReturn(List.of(
                channel(11L, "Pay One", "1000.00", "5000.00"),
                channel(12L, "Pay Two", "3000.00", "6000.00")));

        DepositCatalogVo result = catalog.getCatalog();

        assertThat(result.getAmounts()).extracting(DepositCatalogVo.Amount::getAmount)
                .containsExactly("1000.00", "3000.00");
        assertThat(result.getAmounts().get(0).getChannels())
                .extracting(DepositCatalogVo.Channel::getTitle)
                .containsExactly("Pay One");
        assertThat(result.getAmounts().get(1).getChannels())
                .extracting(DepositCatalogVo.Channel::getTitle)
                .containsExactly("Pay One", "Pay Two");
    }

    @Test
    void catalogRejectsAnAmountThatIsNotAnAdministeredOption() {
        when(amountOptions.listAscending()).thenReturn(List.of(
                option(1L, "1000.00", "0.00")));
        when(depositChannels.listEnabled()).thenReturn(List.of(
                channel(11L, "Pay One", "1000.00", "5000.00")));

        assertThatThrownBy(() -> catalog.getChannels("2000.00"))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Select an available Deposit amount.");
    }

    private DepositAmountOptionBo option(Long id, String amount, String gift) {
        DepositAmountOptionBo option = new DepositAmountOptionBo();
        option.setId(id);
        option.setAmount(new BigDecimal(amount));
        option.setGift(new BigDecimal(gift));
        return option;
    }

    private DepositChannelBo channel(
            Long id,
            String title,
            String minAmount,
            String maxAmount) {
        DepositChannelBo channel = new DepositChannelBo();
        channel.setId(id);
        channel.setTitle(title);
        channel.setMinAmount(new BigDecimal(minAmount));
        channel.setMaxAmount(new BigDecimal(maxAmount));
        channel.setStatus(true);
        return channel;
    }
}
