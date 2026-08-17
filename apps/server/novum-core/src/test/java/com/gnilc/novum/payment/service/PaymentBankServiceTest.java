package com.gnilc.novum.payment.service;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.payment.entity.bo.PaymentBankBo;
import com.gnilc.novum.payment.entity.dto.PaymentBankDto;
import com.gnilc.novum.payment.entity.enums.PaymentProvider;
import com.gnilc.novum.payment.service.impl.PaymentBankServiceImpl;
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

class PaymentBankServiceTest {
    private PaymentBankServiceImpl banks;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        banks = spy(new PaymentBankServiceImpl(
                new I18nMessageService(source, "en-US")));
        doReturn(0L).when(banks).count(any());
    }

    @Test
    void createPersistsTheCompleteRouteIdentity() {
        doAnswer(invocation -> {
            PaymentBankBo bank = invocation.getArgument(0);
            bank.setId(9L);
            return true;
        }).when(banks).save(any(PaymentBankBo.class));

        Long id = banks.create(bank("Access Bank", true));

        assertThat(id).isEqualTo(9L);
        verify(banks).save(org.mockito.ArgumentMatchers.argThat(saved ->
                saved.getProvider() == PaymentProvider.NEKPAY
                        && "520".equals(saved.getProviderChannelCode())
                        && "NGR044".equals(saved.getBankCode())
                        && "Access Bank".equals(saved.getName())
                        && Boolean.TRUE.equals(saved.getEnabled())));
    }

    @Test
    void createRejectsBoundaryWhitespaceWithoutWriting() {
        PaymentBankDto dto = bank("Access Bank", true);
        dto.setBankCode(" NGR044");

        assertThatThrownBy(() -> banks.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid Provider Channel Code and Bank Code.");

        verify(banks, never()).save(any());
    }

    @Test
    void createAcceptsExactCodePointLimitsIncludingSupplementaryUnicode() {
        doAnswer(invocation -> {
            PaymentBankBo bank = invocation.getArgument(0);
            bank.setId(9L);
            return true;
        }).when(banks).save(any(PaymentBankBo.class));
        PaymentBankDto dto = bank("𐐀".repeat(100), true);
        dto.setProviderChannelCode("c".repeat(191));
        dto.setBankCode("𐐀".repeat(191));

        assertThat(banks.create(dto)).isEqualTo(9L);

        verify(banks).save(any(PaymentBankBo.class));
    }

    @Test
    void createRejectsWhitespaceAndOverlongValuesWithoutWriting() {
        PaymentBankDto whitespace = bank("Access Bank", true);
        whitespace.setProviderChannelCode(" ");
        PaymentBankDto overlong = bank("Access Bank", true);
        overlong.setBankCode("b".repeat(192));

        assertThatThrownBy(() -> banks.create(whitespace))
                .isInstanceOf(InvalidArgumentException.class);
        assertThatThrownBy(() -> banks.create(overlong))
                .isInstanceOf(InvalidArgumentException.class);

        verify(banks, never()).save(any());
    }

    @Test
    void updateKeepsTheRouteIdentityAndChangesOnlyMutableFields() {
        PaymentBankBo current = persistedBank();
        doReturn(current).when(banks).getById(9L);
        doReturn(true).when(banks).updateById(any(PaymentBankBo.class));
        PaymentBankDto dto = bank("Access Bank Nigeria", false);

        banks.update(9L, dto);

        assertThat(current.getName()).isEqualTo("Access Bank Nigeria");
        assertThat(current.getEnabled()).isFalse();
        assertThat(current.getProvider()).isEqualTo(PaymentProvider.NEKPAY);
        assertThat(current.getProviderChannelCode()).isEqualTo("520");
        assertThat(current.getBankCode()).isEqualTo("NGR044");
    }

    @Test
    void updateRejectsAChangedRouteIdentity() {
        PaymentBankBo current = persistedBank();
        doReturn(current).when(banks).getById(9L);
        PaymentBankDto dto = bank("Access Bank", true);
        dto.setProviderChannelCode("523");

        assertThatThrownBy(() -> banks.update(9L, dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Payment Provider, Provider Channel Code, and Bank Code cannot be changed.");

        verify(banks, never()).updateById(any());
    }

    private PaymentBankDto bank(String name, Boolean enabled) {
        PaymentBankDto dto = new PaymentBankDto();
        dto.setProvider(PaymentProvider.NEKPAY);
        dto.setProviderChannelCode("520");
        dto.setName(name);
        dto.setBankCode("NGR044");
        dto.setEnabled(enabled);
        return dto;
    }

    private PaymentBankBo persistedBank() {
        PaymentBankBo bank = new PaymentBankBo();
        bank.setId(9L);
        bank.setProvider(PaymentProvider.NEKPAY);
        bank.setProviderChannelCode("520");
        bank.setName("Access Bank");
        bank.setBankCode("NGR044");
        bank.setEnabled(true);
        return bank;
    }
}
