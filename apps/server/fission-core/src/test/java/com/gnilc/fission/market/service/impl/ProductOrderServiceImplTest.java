package com.gnilc.fission.market.service.impl;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.entity.VipPurchaseResult;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.customer.service.VipLevelService;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.market.dao.ProductOrderDao;
import com.gnilc.fission.market.entity.bo.ProductBo;
import com.gnilc.fission.market.entity.bo.ProductLedgerBo;
import com.gnilc.fission.market.entity.bo.ProductOrderBo;
import com.gnilc.fission.market.entity.dto.ProductCompleteWorkDto;
import com.gnilc.fission.market.entity.dto.ProductPurchaseDto;
import com.gnilc.fission.market.entity.dto.ProductTransferOutDto;
import com.gnilc.fission.market.entity.enums.ProductLedgerType;
import com.gnilc.fission.market.entity.enums.ProductStatus;
import com.gnilc.fission.market.entity.vo.ProductVo;
import com.gnilc.fission.market.service.ProductLedgerService;
import com.gnilc.fission.market.service.ProductService;
import com.gnilc.fission.setting.service.SettingService;
import com.gnilc.fission.setting.service.WorkSchedule;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.function.Consumer;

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

class ProductOrderServiceImplTest {
    private ProductOrderDao orderDao;
    private ProductService productService;
    private ProductLedgerService productLedgerService;
    private CustomerContextService customerContextService;
    private CustomerPaymentPasswordService paymentPasswordService;
    private VipLevelService vipLevelService;
    private CustomerBalanceMovementService balanceMovements;
    private SettingService settingService;
    private TransactionTemplate transactionTemplate;
    private ProductOrderServiceImpl service;

    @BeforeEach
    void setUp() {
        orderDao = mock(ProductOrderDao.class);
        productService = mock(ProductService.class);
        productLedgerService = mock(ProductLedgerService.class);
        customerContextService = mock(CustomerContextService.class);
        paymentPasswordService = mock(CustomerPaymentPasswordService.class);
        vipLevelService = mock(VipLevelService.class);
        balanceMovements = mock(CustomerBalanceMovementService.class);
        settingService = mock(SettingService.class);
        transactionTemplate = mock(TransactionTemplate.class);
        service = spy(new ProductOrderServiceImpl(
                productService,
                productLedgerService,
                customerContextService,
                paymentPasswordService,
                vipLevelService,
                balanceMovements,
                settingService,
                transactionTemplate,
                messages(),
                Clock.fixed(Instant.parse("2026-08-14T12:00:00Z"), ZoneOffset.UTC)));
        ReflectionTestUtils.setField(service, "baseMapper", orderDao);
        when(settingService.getWorkSchedule()).thenReturn(new WorkSchedule(
                EnumSet.allOf(DayOfWeek.class), ZoneOffset.UTC));
        doAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(mock(TransactionStatus.class));
        }).when(transactionTemplate).execute(any());
        doAnswer(invocation -> {
            invocation.<Consumer<TransactionStatus>>getArgument(0)
                    .accept(mock(TransactionStatus.class));
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());
    }

    @Test
    void purchaseReportsTheExperienceAndLevelFromTheCommittedOrder() {
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
        when(paymentPasswordService.verifyPaymentPassword(7L, "123456"))
                .thenReturn(PasswordVerifyResult.CORRECT);

        ProductBo product = new ProductBo();
        product.setId(13L);
        product.setMaxActiveOrders(1);
        product.setStatus(ProductStatus.ENABLED);
        product.setPeriodDays(30);
        product.setAmount(new BigDecimal("100.00"));
        when(productService.requireForUpdate(13L)).thenReturn(product);
        doAnswer(invocation -> {
            invocation.<ProductOrderBo>getArgument(0).setId(11L);
            return true;
        }).when(service).save(any(ProductOrderBo.class));
        doAnswer(invocation -> {
            invocation.<ProductLedgerBo>getArgument(0).setId(17L);
            return true;
        }).when(productLedgerService).save(any(ProductLedgerBo.class));
        when(productService.toVo(product)).thenReturn(new ProductVo());
        ProductPurchaseDto dto = new ProductPurchaseDto();
        dto.setProductId(13L);
        dto.setPaymentPassword("123456");

        when(vipLevelService.recordPurchase(7L, product.getAmount()))
                .thenReturn(new VipPurchaseResult(0, 1, product.getAmount()));

        var purchase = service.purchase(dto);
        assertThat(purchase.getPreviousVipLevel()).isZero();
        assertThat(purchase.getVipLevel()).isOne();
        assertThat(purchase.getEarnedExperience()).isEqualByComparingTo(product.getAmount());

        verify(balanceMovements).apply(
                7L,
                LedgerType.PRODUCT_PURCHASE,
                new BigDecimal("100.00"),
                "17");
        verify(vipLevelService).recordPurchase(7L, product.getAmount());
    }

    @Test
    void earningsTransferRequestsOneMovementUsingTheProductLedgerReference() {
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
        when(paymentPasswordService.verifyPaymentPassword(7L, "123456"))
                .thenReturn(PasswordVerifyResult.CORRECT);
        ProductOrderBo current = order(1, "25.00", LocalDate.parse("2026-08-14"));
        doReturn(current).when(service).getById(11L);
        when(orderDao.decreaseEarningBalance(
                11L, 7L, new BigDecimal("10.00"))).thenReturn(1);
        doAnswer(invocation -> {
            invocation.<ProductLedgerBo>getArgument(0).setId(17L);
            return true;
        }).when(productLedgerService).save(any(ProductLedgerBo.class));
        ProductTransferOutDto dto = new ProductTransferOutDto();
        dto.setOrderId(11L);
        dto.setAmount(new BigDecimal("10.00"));
        dto.setPaymentPassword("123456");

        service.transferOut(dto);

        verify(balanceMovements).apply(
                7L,
                LedgerType.PRODUCT_EARNING_TRANSFER,
                new BigDecimal("10.00"),
                "17");
    }

    @Test
    void completeWorkUsesUtcDateAndAppliesMinimumEarning() {
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);

        ProductOrderBo current = order(0, "0.00", null);
        when(vipLevelService.bonusRateFor(0)).thenReturn(BigDecimal.ZERO);
        when(orderDao.selectActiveOrdersForUpdate(7L, 13L, Instant.parse("2026-08-14T12:00:00Z")))
                .thenReturn(List.of(current));

        ProductBo product = new ProductBo();
        product.setId(13L);
        product.setDailyEarningRate(new BigDecimal("0.01"));
        when(productService.require(13L)).thenReturn(product);
        when(orderDao.addEarning(
                11L, LocalDate.parse("2026-08-14"), new BigDecimal("0.01")))
                .thenReturn(1);
        when(productLedgerService.save(any(ProductLedgerBo.class))).thenReturn(true);

        ProductCompleteWorkDto dto = new ProductCompleteWorkDto();
        dto.setProductId(13L);

        var result = service.completeWork(dto);

        assertThat(result.getCompletedOrderCount()).isEqualTo(1);
        assertThat(result.getTotalEarnings()).isEqualByComparingTo("0.01");
        var ledger = org.mockito.ArgumentCaptor.forClass(ProductLedgerBo.class);
        verify(productLedgerService).save(ledger.capture());
        assertThat(ledger.getValue().getType()).isEqualTo(ProductLedgerType.EARNING);
        assertThat(ledger.getValue().getAmount()).isEqualByComparingTo("0.01");
        assertThat(ledger.getValue().getWorkDate()).isEqualTo(LocalDate.parse("2026-08-14"));
        verify(orderDao).addEarning(
                11L, LocalDate.parse("2026-08-14"), new BigDecimal("0.01"));
    }

    @ParameterizedTest
    @CsvSource({
            "100.00, 2.50, 0.00, 0.00, 2.50",
            "10000.00, 3.00, 0.50, 50.00, 350.00",
            "1.50, 1.00, 0.50, 0.01, 0.03",
            "0.50, 2.00, 0.50, 0.00, 0.01",
            "10000.00, 100.00, 0.50, 50.00, 10050.00"
    })
    void completeWorkRoundsTheOverrideAndVipBonusSeparately(
            BigDecimal principal, BigDecimal override, BigDecimal bonusRate,
            BigDecimal expectedBonus, BigDecimal expectedTotal) {
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        customer.setDailyEarningRateOverride(override);
        customer.setVipLevel(3);
        when(vipLevelService.bonusRateFor(3)).thenReturn(bonusRate);
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
        ProductOrderBo current = order(0, "0.00", null);
        current.setAmount(principal);
        when(orderDao.selectActiveOrdersForUpdate(7L, 13L, Instant.parse("2026-08-14T12:00:00Z")))
                .thenReturn(List.of(current));
        ProductBo product = new ProductBo();
        product.setId(13L);
        product.setDailyEarningRate(new BigDecimal("1.00"));
        when(productService.require(13L)).thenReturn(product);
        when(orderDao.addEarning(
                11L, LocalDate.parse("2026-08-14"), expectedTotal))
                .thenReturn(1);
        when(productLedgerService.save(any(ProductLedgerBo.class))).thenReturn(true);
        ProductCompleteWorkDto dto = new ProductCompleteWorkDto();
        dto.setProductId(13L);

        assertThat(service.completeWork(dto).getTotalEarnings()).isEqualByComparingTo(expectedTotal);
        var ledger = org.mockito.ArgumentCaptor.forClass(ProductLedgerBo.class);
        verify(productLedgerService).save(ledger.capture());
        assertThat(ledger.getValue().getVipBonusAmount()).isEqualByComparingTo(expectedBonus);
        assertThat(ledger.getValue().getAmount()).isEqualByComparingTo(expectedTotal);
        verify(orderDao).addEarning(
                11L, LocalDate.parse("2026-08-14"), expectedTotal);
    }

    @Test
    void completeWorkRejectsAWeekdayOutsideTheConfiguredWorkSchedule() {
        when(settingService.getWorkSchedule()).thenReturn(new WorkSchedule(
                EnumSet.of(DayOfWeek.MONDAY), ZoneOffset.UTC));
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
        ProductCompleteWorkDto dto = new ProductCompleteWorkDto();
        dto.setProductId(13L);

        assertThatThrownBy(() -> service.completeWork(dto))
                .isInstanceOf(com.gnilc.common.exception.IllegalConditionException.class)
                .hasMessage("Work is not available for this order today.");

        verify(orderDao, never()).addEarning(any(), any(), any());
        verify(productLedgerService, never()).save(any(ProductLedgerBo.class));
    }

    @Test
    void completeWorkRejectsAnEarlierWorkDateAfterATimeZoneChange() {
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
        when(orderDao.selectActiveOrdersForUpdate(7L, 13L, Instant.parse("2026-08-14T12:00:00Z")))
                .thenReturn(List.of(order(1, "0.01", LocalDate.parse("2026-08-15"))));
        ProductCompleteWorkDto dto = new ProductCompleteWorkDto();
        dto.setProductId(13L);

        assertThatThrownBy(() -> service.completeWork(dto))
                .isInstanceOf(com.gnilc.common.exception.IllegalConditionException.class)
                .hasMessage("Today's work task has already been completed.");

        verify(orderDao, never()).addEarning(any(), any(), any());
        verify(productLedgerService, never()).save(any(ProductLedgerBo.class));
    }

    @Test
    void completeWorkRejectsMissingProductBeforeStartingATransaction() {
        assertThatThrownBy(() -> service.completeWork(new ProductCompleteWorkDto()))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Select a product.");

        verify(transactionTemplate, never()).execute(any());
    }

    private ProductOrderBo order(int completedDays, String earnings, LocalDate lastEarningDate) {
        ProductOrderBo order = new ProductOrderBo();
        order.setId(11L);
        order.setOrderNo("order-11");
        order.setCustomerId(7L);
        order.setProductId(13L);
        order.setStartTime(Instant.parse("2026-08-14T00:00:00Z"));
        order.setEndTime(Instant.parse("2026-08-15T00:00:00Z"));
        order.setCompletedDays(completedDays);
        order.setAmount(new BigDecimal("0.01"));
        order.setEarnedAmount(new BigDecimal(earnings));
        order.setEarningBalance(new BigDecimal(earnings));
        order.setLastEarning(new BigDecimal(earnings));
        order.setLastEarningDate(lastEarningDate);
        return order;
    }

    private I18nMessageService messages() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        return new I18nMessageService(source, "en-US");
    }
}
