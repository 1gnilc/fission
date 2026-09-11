package com.gnilc.fission.deposit.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.deposit.entity.bo.DepositAmountOptionBo;
import com.gnilc.fission.deposit.entity.dto.DepositAmountOptionDto;
import com.gnilc.fission.deposit.service.impl.DepositAmountOptionServiceImpl;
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

class DepositAmountOptionServiceTest {
    private DepositAmountOptionServiceImpl amountOptions;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        amountOptions = spy(new DepositAmountOptionServiceImpl(
                new I18nMessageService(source, "en-US")));
        doReturn(0L).when(amountOptions).count(any());
    }

    @Test
    void createPersistsCanonicalPrincipalAndGift() {
        doAnswer(invocation -> {
            DepositAmountOptionBo option = invocation.getArgument(0);
            option.setId(7L);
            return true;
        }).when(amountOptions).save(any(DepositAmountOptionBo.class));
        DepositAmountOptionDto dto = new DepositAmountOptionDto();
        dto.setAmount("3000.00");
        dto.setGift("200.00");

        Long id = amountOptions.create(dto);

        assertThat(id).isEqualTo(7L);
        verify(amountOptions).save(org.mockito.ArgumentMatchers.argThat(option ->
                new BigDecimal("3000.000000").compareTo(option.getAmount()) == 0
                        && new BigDecimal("200.000000").compareTo(option.getGift()) == 0));
    }

    @Test
    void createAcceptsTrailingZerosBeyondTwoDecimalPlaces() {
        doAnswer(invocation -> {
            DepositAmountOptionBo option = invocation.getArgument(0);
            option.setId(7L);
            return true;
        }).when(amountOptions).save(any(DepositAmountOptionBo.class));
        DepositAmountOptionDto dto = new DepositAmountOptionDto();
        dto.setAmount("12.12000");
        dto.setGift("0.01000");

        assertThat(amountOptions.create(dto)).isEqualTo(7L);
        verify(amountOptions).save(org.mockito.ArgumentMatchers.argThat(option ->
                new BigDecimal("12.120000").compareTo(option.getAmount()) == 0
                        && new BigDecimal("0.010000").compareTo(option.getGift()) == 0));

        dto.setAmount("12.12100");
        assertThatThrownBy(() -> amountOptions.create(dto))
                .isInstanceOf(InvalidArgumentException.class);
    }

    @Test
    void createRejectsZeroPrincipalAndNegativeGift() {
        DepositAmountOptionDto zero = new DepositAmountOptionDto();
        zero.setAmount("0.00");
        zero.setGift("0.00");
        assertThatThrownBy(() -> amountOptions.create(zero))
                .isInstanceOf(InvalidArgumentException.class);

        DepositAmountOptionDto negativeGift = new DepositAmountOptionDto();
        negativeGift.setAmount("1000.00");
        negativeGift.setGift("-0.01");
        assertThatThrownBy(() -> amountOptions.create(negativeGift))
                .isInstanceOf(InvalidArgumentException.class);
    }

    @Test
    void listAscendingAndRemovalUseThePhysicalResourceIdentity() {
        DepositAmountOptionBo high = option(2L, "3000.00");
        DepositAmountOptionBo low = option(1L, "1000.00");
        doReturn(List.of(low, high)).when(amountOptions).list(any(Wrapper.class));
        doReturn(low).when(amountOptions).getById(1L);
        doReturn(true).when(amountOptions).removeById(1L);

        assertThat(amountOptions.listAscending())
                .extracting(DepositAmountOptionBo::getAmount)
                .containsExactly(new BigDecimal("1000.00"), new BigDecimal("3000.00"));
        amountOptions.remove(1L);
        verify(amountOptions).removeById(1L);
    }

    private DepositAmountOptionBo option(Long id, String amount) {
        DepositAmountOptionBo option = new DepositAmountOptionBo();
        option.setId(id);
        option.setAmount(new BigDecimal(amount));
        option.setGift(BigDecimal.ZERO.setScale(2));
        return option;
    }
}
