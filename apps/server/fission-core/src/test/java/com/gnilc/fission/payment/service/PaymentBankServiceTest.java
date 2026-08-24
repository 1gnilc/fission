package com.gnilc.fission.payment.service;

import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.entity.dto.PaymentBankDto;
import com.gnilc.fission.payment.entity.dto.PaymentBankImportDto;
import com.gnilc.fission.payment.entity.dto.PaymentBankImportRowDto;
import com.gnilc.fission.payment.service.impl.PaymentBankServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Answers.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

class PaymentBankServiceTest {
    private PaymentBankServiceImpl paymentBankService;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        paymentBankService = spy(new PaymentBankServiceImpl(
                new I18nMessageService(source, "en-US")));
        doReturn(0L).when(paymentBankService).count(any());
    }

    @Test
    void createPersistsCanonicalChannelTagsAndBankIdentity() {
        doAnswer(invocation -> {
            PaymentBankBo bank = invocation.getArgument(0);
            bank.setId(9L);
            return true;
        }).when(paymentBankService).save(any(PaymentBankBo.class));

        Long id = paymentBankService.create(bank("Access Bank", true));

        assertThat(id).isEqualTo(9L);
        verify(paymentBankService).save(
                org.mockito.ArgumentMatchers.argThat(saved ->
                        "NGR044".equals(saved.getBankCode())
                                && "Access Bank".equals(saved.getName())
                                && "1,3".equals(saved.getChannelTags())
                                && Boolean.TRUE.equals(saved.getEnabled())));
    }

    @Test
    void createRejectsBoundaryWhitespaceWithoutWriting() {
        PaymentBankDto dto = bank("Access Bank", true);
        dto.setBankCode(" NGR044");

        assertThatThrownBy(() -> paymentBankService.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid Bank Code.");

        verify(paymentBankService, never()).save(any());
    }

    @Test
    void createRejectsMissingOrNonPositiveChannelTagsWithoutWriting() {
        PaymentBankDto missing = bank("Access Bank", true);
        missing.setChannelTags(null);
        PaymentBankDto invalid = bank("Access Bank", true);
        invalid.setChannelTags(List.of(0L));

        assertThatThrownBy(() -> paymentBankService.create(missing))
                .isInstanceOf(InvalidArgumentException.class);
        assertThatThrownBy(() -> paymentBankService.create(invalid))
                .isInstanceOf(InvalidArgumentException.class);

        verify(paymentBankService, never()).save(any());
    }

    @Test
    void createAcceptsExactCodePointLimitsIncludingSupplementaryUnicode() {
        doAnswer(invocation -> {
            PaymentBankBo bank = invocation.getArgument(0);
            bank.setId(9L);
            return true;
        }).when(paymentBankService).save(any(PaymentBankBo.class));
        PaymentBankDto dto = bank("𐐀".repeat(100), true);
        dto.setBankCode("𐐀".repeat(191));

        assertThat(paymentBankService.create(dto)).isEqualTo(9L);

        verify(paymentBankService).save(any(PaymentBankBo.class));
    }

    @Test
    void createRejectsOverlongNameAndBankCodeWithoutWriting() {
        PaymentBankDto overlongName = bank("𐐀".repeat(101), true);
        PaymentBankDto overlongCode = bank("Access Bank", true);
        overlongCode.setBankCode("b".repeat(192));

        assertThatThrownBy(() -> paymentBankService.create(overlongName))
                .isInstanceOf(InvalidArgumentException.class);
        assertThatThrownBy(() -> paymentBankService.create(overlongCode))
                .isInstanceOf(InvalidArgumentException.class);

        verify(paymentBankService, never()).save(any());
    }

    @Test
    void importRejectsRowsWithAMissingBankCodeOrNameWithoutWriting() {
        PaymentBankImportRowDto missingName = new PaymentBankImportRowDto();
        missingName.setBankCode("NGR044");
        PaymentBankImportDto dto = new PaymentBankImportDto();
        dto.setChannelTags(List.of(1L));
        dto.setBanks(List.of(missingName));

        assertThatThrownBy(() -> paymentBankService.importBanks(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessageContaining("row 1")
                .hasMessageContaining("NGR044");

        PaymentBankImportRowDto missingCode = new PaymentBankImportRowDto();
        missingCode.setName("Access Bank");
        dto.setBanks(List.of(missingCode));

        assertThatThrownBy(() -> paymentBankService.importBanks(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessageContaining("row 1")
                .hasMessageContaining("<missing>");

        verify(paymentBankService, never()).save(any());
        verify(paymentBankService, never()).updateById(any());
    }

    @Test
    void updateKeepsBankCodeAndReplacesOnlyMutableFields() {
        PaymentBankBo current = persistedBank();
        arrangeExisting(current);
        doReturn(true).when(paymentBankService)
                .updateById(any(PaymentBankBo.class));
        PaymentBankDto dto = bank("Access Bank Nigeria", false);
        dto.setChannelTags(List.of(9L, 2L));

        paymentBankService.update(9L, dto);

        assertThat(current.getBankCode()).isEqualTo("NGR044");
        assertThat(current.getName()).isEqualTo("Access Bank Nigeria");
        assertThat(current.getEnabled()).isFalse();
        assertThat(current.getChannelTags()).isEqualTo("2,9");
        verify(paymentBankService).updateById(current);
    }

    @Test
    void updateRejectsAChangedBankCodeWithoutWriting() {
        PaymentBankBo current = persistedBank();
        arrangeExisting(current);
        PaymentBankDto dto = bank("Access Bank", true);
        dto.setBankCode("NGR999");

        assertThatThrownBy(() -> paymentBankService.update(9L, dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Bank Code cannot be changed.");

        verify(paymentBankService, never()).updateById(any());
    }

    private PaymentBankDto bank(String name, Boolean enabled) {
        PaymentBankDto dto = new PaymentBankDto();
        dto.setName(name);
        dto.setBankCode("NGR044");
        dto.setChannelTags(List.of(3L, 1L, 3L));
        dto.setEnabled(enabled);
        return dto;
    }

    private PaymentBankBo persistedBank() {
        PaymentBankBo bank = new PaymentBankBo();
        bank.setId(9L);
        bank.setName("Access Bank");
        bank.setBankCode("NGR044");
        bank.setChannelTags("1,3");
        bank.setEnabled(Boolean.TRUE);
        return bank;
    }

    @SuppressWarnings("unchecked")
    private void arrangeExisting(PaymentBankBo bank) {
        LambdaQueryChainWrapper<PaymentBankBo> query = mock(
                LambdaQueryChainWrapper.class, RETURNS_SELF);
        doReturn(query).when(query).eq(any(), any());
        doReturn(query).when(query).last("FOR UPDATE");
        doReturn(bank).when(query).one();
        doReturn(query).when(paymentBankService).lambdaQuery();
    }
}
