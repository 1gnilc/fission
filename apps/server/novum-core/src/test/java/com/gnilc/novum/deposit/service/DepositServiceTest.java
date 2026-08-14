package com.gnilc.novum.deposit.service;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.service.CustomerContextService;
import com.gnilc.novum.deposit.config.PaymentProperties;
import com.gnilc.novum.deposit.entity.bo.DepositAmountOptionBo;
import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.gnilc.novum.deposit.entity.bo.DepositChannelBo;
import com.gnilc.novum.deposit.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.deposit.entity.dto.DepositInitiateDto;
import com.gnilc.novum.deposit.entity.dto.DepositPageDto;
import com.gnilc.novum.deposit.entity.enums.DepositStatus;
import com.gnilc.novum.deposit.entity.enums.PaymentTransactionStatus;
import com.gnilc.novum.deposit.entity.vo.DepositInitiateVo;
import com.gnilc.novum.deposit.entity.vo.CustomerDepositVo;
import com.gnilc.novum.deposit.entity.vo.DepositContinueVo;
import com.gnilc.novum.deposit.strategy.DepositChannelStrategy;
import com.gnilc.novum.deposit.strategy.DepositInitiateResult;
import com.gnilc.novum.setting.SettingKeys;
import com.gnilc.novum.setting.service.SettingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.utils.PageResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DepositServiceTest {
    private final CustomerContextService customerContext = mock(CustomerContextService.class);
    private final DepositAmountOptionService amountOptions = mock(DepositAmountOptionService.class);
    private final DepositChannelService depositChannels = mock(DepositChannelService.class);
    private final DepositPersistenceService persistence = mock(DepositPersistenceService.class);
    private final DepositRecordService records = mock(DepositRecordService.class);
    private final PaymentTransactionService transactions = mock(PaymentTransactionService.class);
    private final SettingService settings = mock(SettingService.class);
    private final DepositChannelStrategy strategy = mock(DepositChannelStrategy.class);
    private DepositService deposits;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        PaymentProperties properties = new PaymentProperties();
        properties.setCallbackBaseUrl(URI.create("https://api.example.test/api"));
        deposits = new DepositService(
                customerContext,
                amountOptions,
                depositChannels,
                persistence,
                records,
                transactions,
                settings,
                List.of(strategy),
                properties,
                new I18nMessageService(source, "en-US"));
        CustomerBo customer = new CustomerBo();
        customer.setId(41L);
        when(customerContext.requireCurrentCustomer()).thenReturn(customer);
        when(amountOptions.getByAmount(new BigDecimal("3000.00")))
                .thenReturn(option());
        when(depositChannels.getAvailable(9L, new BigDecimal("3000.00")))
                .thenReturn(channel());
        when(settings.get(SettingKeys.PAYMENT_REDIRECT_ORIGINS))
                .thenReturn(List.of(URI.create("https://mobile.example.test")));
        when(strategy.supportsInitiate(any(), any())).thenReturn(true);
        when(persistence.create(any(), any())).thenAnswer(invocation ->
                new DepositRecords(invocation.getArgument(0), invocation.getArgument(1)));
    }

    @Test
    void initiateCommitsRecordsBeforeCallingProviderAndThenPersistsPaymentUrl() {
        when(strategy.initiate(any(), any(), any())).thenReturn(
                new DepositInitiateResult("https://provider.test/pay/123"));
        when(persistence.completeInitiation(any(), any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DepositInitiateVo result = deposits.initiate(request());

        assertThat(result.getStatus()).isEqualTo(DepositStatus.PENDING);
        assertThat(result.getPayUrl()).isEqualTo("https://provider.test/pay/123");
        assertThat(result.getTxnId()).startsWith("PT");
        InOrder order = inOrder(persistence, strategy);
        order.verify(persistence).create(any(DepositBo.class), any(PaymentTransactionBo.class));
        order.verify(strategy).initiate(any(), any(), any());
        order.verify(persistence).completeInitiation(any(),
                org.mockito.ArgumentMatchers.eq("https://provider.test/pay/123"));
        verify(strategy).supportsInitiate(any(), any());
    }

    @Test
    void providerFailureClosesTheCommittedPairWithoutRetry() {
        when(strategy.initiate(any(), any(), any()))
                .thenThrow(new IllegalStateException("provider unavailable"));
        when(persistence.closeInitiation(any())).thenReturn(true);

        assertThatThrownBy(() -> deposits.initiate(request()))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage("Deposit initiation failed. Create a new Deposit and try again.");

        verify(strategy).initiate(any(), any(), any());
        verify(persistence).closeInitiation(any());
        verify(persistence, never()).completeInitiation(any(), any());
    }

    @Test
    void invalidRedirectOriginFailsBeforePersistenceOrProviderCalls() {
        DepositInitiateDto request = request();
        request.setRedirectUrl("https://attacker.example/return");

        assertThatThrownBy(() -> deposits.initiate(request))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Payment Redirect URL is not allowed.");

        verify(persistence, never()).create(any(), any());
        verify(strategy, never()).initiate(any(), any(), any());
    }

    @Test
    void redirectUrlRejectsBoundaryWhitespaceInsteadOfTrimmingIt() {
        DepositInitiateDto request = request();
        request.setRedirectUrl(" https://mobile.example.test/fund/deposit/result#paid ");

        assertThatThrownBy(() -> deposits.initiate(request))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Payment Redirect URL is invalid.");

        verify(persistence, never()).create(any(), any());
    }

    @Test
    void customerHistoryIsNewestFirstAndExposesOnlyContinueAvailability() {
        DepositBo deposit = pendingDeposit();
        Page<DepositBo> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(deposit));
        when(records.getCustomerPage(41L, DepositStatus.PENDING, 1L, 10L))
                .thenReturn(page);
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setTxnId(deposit.getTxnId());
        transaction.setStatus(PaymentTransactionStatus.IN_PROGRESS);
        transaction.setPayUrl("https://provider.test/pay/7");
        when(transactions.getByTxnIds(List.of(deposit.getTxnId())))
                .thenReturn(List.of(transaction));

        DepositPageDto request = new DepositPageDto();
        request.setCurrentPage(1L);
        request.setPageSize(10L);
        request.setStatus(DepositStatus.PENDING);
        PageResult<CustomerDepositVo> result = deposits.getPage(request);

        assertThat(result.getTotalCount()).isEqualTo(1);
        assertThat(result.getList()).singleElement().satisfies(item -> {
            assertThat(item.getTxnId()).isEqualTo(deposit.getTxnId());
            assertThat(item.getPrincipal()).isEqualTo("3000.00");
            assertThat(item.getGift()).isEqualTo("200.00");
            assertThat(item.getCredit()).isEqualTo("3200.00");
            assertThat(item.getCanContinue()).isTrue();
        });
    }

    @Test
    void continuePaymentRequiresAnOwnedPendingRecordWithPersistedUrl() {
        DepositBo deposit = pendingDeposit();
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setDepositId(deposit.getId());
        transaction.setTxnId(deposit.getTxnId());
        transaction.setStatus(PaymentTransactionStatus.IN_PROGRESS);
        transaction.setPayUrl("https://provider.test/pay/7");
        when(records.getCustomerDeposit(deposit.getTxnId(), 41L)).thenReturn(deposit);
        when(transactions.getByTxnId(deposit.getTxnId(), false)).thenReturn(transaction);

        DepositContinueVo result = deposits.continuePayment(deposit.getTxnId());

        assertThat(result.getPayUrl()).isEqualTo("https://provider.test/pay/7");
    }

    private DepositInitiateDto request() {
        DepositInitiateDto request = new DepositInitiateDto();
        request.setAmount("3000.00");
        request.setChannelId(9L);
        request.setRedirectUrl("https://mobile.example.test/fund/deposit/result#paid");
        return request;
    }

    private DepositAmountOptionBo option() {
        DepositAmountOptionBo option = new DepositAmountOptionBo();
        option.setAmount(new BigDecimal("3000.00"));
        option.setGift(new BigDecimal("200.00"));
        return option;
    }

    private DepositChannelBo channel() {
        DepositChannelBo channel = new DepositChannelBo();
        channel.setId(9L);
        channel.setTitle("Mobile Pay");
        channel.setName("Primary Mock");
        channel.setGateway("https://provider.test/initiate");
        channel.setCode("MOCK");
        channel.setSecret("provider-secret");
        channel.setMinAmount(new BigDecimal("1000.00"));
        channel.setMaxAmount(new BigDecimal("5000.00"));
        channel.setStatus(true);
        return channel;
    }

    private DepositBo pendingDeposit() {
        DepositBo deposit = new DepositBo();
        deposit.setId(5L);
        deposit.setCustomerId(41L);
        deposit.setTxnId("PT20260814010203004000000");
        deposit.setChannelTitle("Mobile Pay");
        deposit.setPrincipal(new BigDecimal("3000.00"));
        deposit.setGift(new BigDecimal("200.00"));
        deposit.setCredit(new BigDecimal("3200.00"));
        deposit.setStatus(DepositStatus.PENDING);
        deposit.setCreateTime(Instant.parse("2026-08-14T04:00:00Z"));
        return deposit;
    }
}
