package com.gnilc.fission.payment.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.entity.bo.PaymentProviderBankCodeBo;
import com.gnilc.fission.payment.entity.dto.PaymentBankDto;
import com.gnilc.fission.payment.entity.dto.PaymentBankImportDto;
import com.gnilc.fission.payment.entity.dto.PaymentBankImportRowDto;
import com.gnilc.fission.payment.entity.dto.PaymentBankPageDto;
import com.gnilc.fission.payment.entity.dto.PaymentProviderBankCodeDto;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.vo.PaymentBankOptionVo;
import com.gnilc.fission.payment.entity.vo.PaymentBankVo;
import com.gnilc.fission.payment.dao.PaymentBankDao;
import com.gnilc.fission.payment.service.impl.PaymentBankServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Answers.RETURNS_SELF;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 验证银行合并身份、完整路由替换与批量导入冲突，不把 Provider 银行代码当作全局银行身份。 */
class PaymentBankServiceTest {
    private final PaymentProviderBankCodeService providerCodes =
            mock(PaymentProviderBankCodeService.class);
    private final PaymentBankDao paymentBanks = mock(PaymentBankDao.class);
    private PaymentBankServiceImpl paymentBankService;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        paymentBankService = org.mockito.Mockito.spy(new PaymentBankServiceImpl(
                providerCodes, new I18nMessageService(source, "en-US")));
        ReflectionTestUtils.setField(
                paymentBankService, "baseMapper", paymentBanks);
        doReturn(0L).when(paymentBankService).count(any());
        when(providerCodes.count(any())).thenReturn(0L);
        when(providerCodes.save(any(PaymentProviderBankCodeBo.class)))
                .thenReturn(true);
    }

    @Test
    void createPreservesNameAndDerivesSymbolWithProviderCodes() {
        doAnswer(invocation -> {
            PaymentBankBo bank = invocation.getArgument(0);
            bank.setId(9L);
            return true;
        }).when(paymentBankService).save(any(PaymentBankBo.class));

        Long id = paymentBankService.create(bank(
                "Patrick   Gold", true,
                providerCode(PaymentProvider.NEKPAY, "NGR044"),
                providerCode(PaymentProvider.SUPPAY, "044")));

        assertThat(id).isEqualTo(9L);
        verify(paymentBankService).save(
                org.mockito.ArgumentMatchers.argThat(saved ->
                        "Patrick   Gold".equals(saved.getName())
                                && "PATRICKGOLD".equals(saved.getSymbol())
                                && Boolean.TRUE.equals(saved.getEnabled())));
        ArgumentCaptor<PaymentProviderBankCodeBo> mapping =
                ArgumentCaptor.forClass(PaymentProviderBankCodeBo.class);
        verify(providerCodes, org.mockito.Mockito.times(2))
                .save(mapping.capture());
        assertThat(mapping.getAllValues())
                .extracting(PaymentProviderBankCodeBo::getPaymentBankId,
                        PaymentProviderBankCodeBo::getProvider,
                        PaymentProviderBankCodeBo::getBankCode)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(
                                9L, PaymentProvider.NEKPAY, "NGR044"),
                        org.assertj.core.groups.Tuple.tuple(
                                9L, PaymentProvider.SUPPAY, "044"));
    }

    @Test
    void createRejectsAnEnabledBankWithoutProviderRouting() {
        PaymentBankDto dto = bank("Access Bank", true);

        assertThatThrownBy(() -> paymentBankService.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("An enabled Payment Bank requires a Provider Bank Code.");

        verify(paymentBankService, never()).save(any());
        verify(providerCodes, never()).save(
                any(PaymentProviderBankCodeBo.class));
    }

    @Test
    void createAllowsADisabledBankWithoutProviderRouting() {
        doAnswer(invocation -> {
            PaymentBankBo bank = invocation.getArgument(0);
            bank.setId(9L);
            return true;
        }).when(paymentBankService).save(any(PaymentBankBo.class));

        assertThat(paymentBankService.create(bank("Future Bank", false)))
                .isEqualTo(9L);

        verify(providerCodes, never()).save(
                any(PaymentProviderBankCodeBo.class));
    }

    @Test
    void createRejectsDuplicateProvidersBeforeWriting() {
        PaymentBankDto dto = bank(
                "Access Bank", true,
                providerCode(PaymentProvider.NEKPAY, "NGR044"),
                providerCode(PaymentProvider.NEKPAY, "NGR999"));

        assertThatThrownBy(() -> paymentBankService.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Payment Provider is duplicated at mapping 2.");

        verify(paymentBankService, never()).save(any());
        verify(providerCodes, never()).save(
                any(PaymentProviderBankCodeBo.class));
    }

    @Test
    void createRejectsAMissingProviderMappingBeforeWriting() {
        PaymentBankDto dto = bank("Access Bank", true);
        dto.setProviderBankCodes(java.util.Collections.singletonList(null));

        assertThatThrownBy(() -> paymentBankService.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Provider Bank Code mapping 1 is required.");

        verify(paymentBankService, never()).save(any());
        verify(providerCodes, never()).save(any(PaymentProviderBankCodeBo.class));
    }

    @Test
    void createRejectsAMappingWithoutAProviderBeforeWriting() {
        PaymentBankDto dto = bank(
                "Access Bank", true,
                providerCode(null, "NGR044"));

        assertThatThrownBy(() -> paymentBankService.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Select a Payment Provider for mapping 1.");

        verify(paymentBankService, never()).save(any());
        verify(providerCodes, never()).save(any(PaymentProviderBankCodeBo.class));
    }

    @Test
    void createRejectsAnInvalidProviderBankCodeWithoutEchoingIt() {
        PaymentBankDto dto = bank(
                "Access Bank", true,
                providerCode(PaymentProvider.NEKPAY, " secret-bank-code "));

        assertThatThrownBy(() -> paymentBankService.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid Bank Code for mapping 1.")
                .hasMessageNotContaining("secret-bank-code");

        verify(paymentBankService, never()).save(any());
        verify(providerCodes, never()).save(any(PaymentProviderBankCodeBo.class));
    }

    @Test
    void updateRecomputesSymbolAndCompletelyReplacesProviderCodes() {
        PaymentBankBo current = persistedBank();
        arrangeExisting(current);
        doReturn(true).when(paymentBankService)
                .updateById(any(PaymentBankBo.class));
        when(providerCodes.remove(any())).thenReturn(true);
        PaymentBankDto dto = bank(
                "Patrick   Gold", true,
                providerCode(PaymentProvider.SUPPAY, "044"));

        paymentBankService.update(9L, dto);

        assertThat(current.getName()).isEqualTo("Patrick   Gold");
        assertThat(current.getSymbol()).isEqualTo("PATRICKGOLD");
        assertThat(current.getEnabled()).isTrue();
        verify(providerCodes).remove(any());
        verify(providerCodes).save(
                org.mockito.ArgumentMatchers.<PaymentProviderBankCodeBo>argThat(saved ->
                        Long.valueOf(9L).equals(saved.getPaymentBankId())
                                && saved.getProvider() == PaymentProvider.SUPPAY
                                && "044".equals(saved.getBankCode())));
    }

    @Test
    void importRequiresProviderAndRejectsConflictingCodesForOneSymbol() {
        PaymentBankImportDto missingProvider = imported(null,
                row("Access Bank", "044"));
        PaymentBankImportDto conflicting = imported(PaymentProvider.SUPPAY,
                row("Patrick Gold", "044"),
                row("PATRICK   GOLD", "999"));

        assertThatThrownBy(() -> paymentBankService.importBanks(missingProvider))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Select a Payment Provider for the import.");
        assertThatThrownBy(() -> paymentBankService.importBanks(conflicting))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Payment Bank Import row 2 conflicts with another Bank Name mapping.")
                .hasMessageNotContaining("PATRICKGOLD");

        verify(paymentBankService, never()).save(any());
        verify(providerCodes, never()).save(
                any(PaymentProviderBankCodeBo.class));
    }

    @Test
    void importRejectsAMissingRowBeforeWriting() {
        PaymentBankImportDto dto = imported(PaymentProvider.NEKPAY);
        dto.setBanks(java.util.Collections.singletonList(null));

        assertThatThrownBy(() -> paymentBankService.importBanks(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Payment Bank Import row 1 is required.");

        verify(paymentBankService, never()).save(any());
        verify(providerCodes, never()).save(any(PaymentProviderBankCodeBo.class));
    }

    @Test
    void importRejectsAnInvalidBankNameWithoutEchoingIt() {
        PaymentBankImportDto dto = imported(
                PaymentProvider.NEKPAY,
                row(" secret-bank-name ", "044"));

        assertThatThrownBy(() -> paymentBankService.importBanks(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid Bank Name for import row 1.")
                .hasMessageNotContaining("secret-bank-name");

        verify(paymentBankService, never()).save(any());
        verify(providerCodes, never()).save(any(PaymentProviderBankCodeBo.class));
    }

    @Test
    void importRejectsAnInvalidBankCodeWithoutEchoingIt() {
        PaymentBankImportDto dto = imported(
                PaymentProvider.NEKPAY,
                row("Access Bank", " secret-bank-code "));

        assertThatThrownBy(() -> paymentBankService.importBanks(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a valid Bank Code for import row 1.")
                .hasMessageNotContaining("secret-bank-code");

        verify(paymentBankService, never()).save(any());
        verify(providerCodes, never()).save(any(PaymentProviderBankCodeBo.class));
    }

    @Test
    void adminPagePreservesPaginationAndLoadsRoutingForReturnedBanks() {
        PaymentBankBo bank = persistedBank();
        Page<PaymentBankBo> bankPage = new Page<>(2, 1, 3);
        bankPage.setRecords(List.of(bank));
        when(providerCodes.list(
                org.mockito.ArgumentMatchers
                        .<Wrapper<PaymentProviderBankCodeBo>>any()))
                .thenReturn(List.of(persistedProviderCode(
                        9L, PaymentProvider.NEKPAY, "NGR044")));
        PaymentBankPageDto dto = new PaymentBankPageDto();
        dto.setCurrentPage(2L);
        dto.setPageSize(1L);
        dto.setName(" Access ");
        when(paymentBanks.selectAdminPage(any(), eq(dto)))
                .thenReturn(bankPage);

        PageResult<PaymentBankVo> result = paymentBankService.getPage(dto);

        assertThat(result.getTotalCount()).isEqualTo(3L);
        assertThat(result.getCurrentPage()).isEqualTo(2L);
        assertThat(result.getPageSize()).isEqualTo(1L);
        assertThat(result.getList()).singleElement().satisfies(item -> {
            assertThat(item.getId()).isEqualTo(9L);
            assertThat(item.getProviderBankCodes()).singleElement()
                    .satisfies(code -> {
                        assertThat(code.getProvider())
                                .isEqualTo(PaymentProvider.NEKPAY);
                        assertThat(code.getBankCode()).isEqualTo("NGR044");
                    });
        });
        verify(paymentBanks).selectAdminPage(any(), eq(dto));
        verify(providerCodes).list(
                org.mockito.ArgumentMatchers
                        .<Wrapper<PaymentProviderBankCodeBo>>any());
    }

    @Test
    void customerPageReturnsOnlyEnabledBankOptions() {
        PaymentBankBo bank = persistedBank();
        Page<PaymentBankBo> bankPage = new Page<>(1, 20, 1);
        bankPage.setRecords(List.of(bank));
        @SuppressWarnings("unchecked")
        LambdaQueryChainWrapper<PaymentBankBo> query = mock(
                LambdaQueryChainWrapper.class, RETURNS_SELF);
        doReturn(query).when(paymentBankService).lambdaQuery();
        doReturn(query).when(query).eq(any(SFunction.class), any());
        doReturn(query).when(query).orderByAsc(any(SFunction.class));
        doReturn(bankPage).when(query).page(any());
        PaymentBankPageDto dto = new PaymentBankPageDto();
        dto.setCurrentPage(1L);
        dto.setPageSize(20L);
        dto.setName("Access");

        PageResult<PaymentBankOptionVo> result =
                paymentBankService.getEnabledOptionsPage(dto);

        assertThat(result.getTotalCount()).isEqualTo(1L);
        assertThat(result.getList()).singleElement().satisfies(item -> {
            assertThat(item.getId()).isEqualTo(9L);
            assertThat(item.getName()).isEqualTo("Access Bank");
        });
        verify(query).eq(any(SFunction.class), eq(true));
        verify(query).like(eq(true), any(SFunction.class), eq("Access"));
        verify(query, times(2)).orderByAsc(any(SFunction.class));
        verify(providerCodes, never()).list(
                org.mockito.ArgumentMatchers
                        .<Wrapper<PaymentProviderBankCodeBo>>any());
    }

    @Test
    void requireRoutingReturnsProviderCodesForTheBankIdentity() {
        PaymentBankBo current = persistedBank();
        doReturn(current).when(paymentBankService).getById(9L);
        when(providerCodes.list(
                org.mockito.ArgumentMatchers.<Wrapper<PaymentProviderBankCodeBo>>any()))
                .thenReturn(List.of(
                persistedProviderCode(9L, PaymentProvider.NEKPAY, "NGR044"),
                persistedProviderCode(9L, PaymentProvider.SUPPAY, "044")));

        PaymentBankRouting routing = paymentBankService.requireRouting(9L);

        assertThat(routing.getBankName()).isEqualTo("Access Bank");
        assertThat(routing.requireProviderBankCode(PaymentProvider.NEKPAY))
                .isEqualTo("NGR044");
        assertThat(routing.requireProviderBankCode(PaymentProvider.SUPPAY))
                .isEqualTo("044");
    }

    @Test
    void requireRoutingRejectsAMissingBank() {
        doReturn(null).when(paymentBankService).getById(999L);

        assertThatThrownBy(() -> paymentBankService.requireRouting(999L))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Payment Bank was not found.");
    }

    private PaymentBankDto bank(
            String name,
            boolean enabled,
            PaymentProviderBankCodeDto... providerBankCodes) {
        PaymentBankDto dto = new PaymentBankDto();
        dto.setName(name);
        dto.setEnabled(enabled);
        dto.setProviderBankCodes(List.of(providerBankCodes));
        return dto;
    }

    private PaymentProviderBankCodeDto providerCode(
            PaymentProvider provider, String bankCode) {
        PaymentProviderBankCodeDto dto = new PaymentProviderBankCodeDto();
        dto.setProvider(provider);
        dto.setBankCode(bankCode);
        return dto;
    }

    private PaymentBankImportDto imported(
            PaymentProvider provider, PaymentBankImportRowDto... rows) {
        PaymentBankImportDto dto = new PaymentBankImportDto();
        dto.setProvider(provider);
        dto.setBanks(List.of(rows));
        return dto;
    }

    private PaymentBankImportRowDto row(String name, String bankCode) {
        PaymentBankImportRowDto row = new PaymentBankImportRowDto();
        row.setName(name);
        row.setBankCode(bankCode);
        return row;
    }

    private PaymentBankBo persistedBank() {
        PaymentBankBo bank = new PaymentBankBo();
        bank.setId(9L);
        bank.setName("Access Bank");
        bank.setSymbol("ACCESSBANK");
        bank.setEnabled(Boolean.TRUE);
        return bank;
    }

    private PaymentProviderBankCodeBo persistedProviderCode(
            Long bankId, PaymentProvider provider, String bankCode) {
        PaymentProviderBankCodeBo result = new PaymentProviderBankCodeBo();
        result.setPaymentBankId(bankId);
        result.setProvider(provider);
        result.setBankCode(bankCode);
        return result;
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
