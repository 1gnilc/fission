package com.gnilc.fission.market.service.impl;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.customer.service.CustomerService;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

/** 通过明确的客户、产品和时间夹具验证订单操作的业务决策；事务替身不证明真实提交或回滚。 */
class ProductOrderServiceImplTest {
    private ProductOrderDao orderDao;
    private ProductService productService;
    private ProductLedgerService productLedgerService;
    private CustomerContextService customerContextService;
    private CustomerPaymentPasswordService paymentPasswordService;
    private CustomerService customerService;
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
        customerService = mock(CustomerService.class);
        balanceMovements = mock(CustomerBalanceMovementService.class);
        settingService = mock(SettingService.class);
        transactionTemplate = mock(TransactionTemplate.class);
        service = spy(new ProductOrderServiceImpl(
                productService,
                productLedgerService,
                customerContextService,
                paymentPasswordService,
                customerService,
                balanceMovements,
                settingService,
                transactionTemplate,
                messages(),
                Clock.fixed(Instant.parse("2026-08-14T12:00:00Z"), ZoneOffset.UTC)));
        ReflectionTestUtils.setField(service, "baseMapper", orderDao);
        when(settingService.getWorkSchedule()).thenReturn(new WorkSchedule(
                EnumSet.allOf(DayOfWeek.class), ZoneOffset.UTC));
        // 事务替身仅执行回调，用来核对业务分支与协作；数据库原子性由 Mapper/API 集成测试验证。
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
    void purchaseMarksTheCustomerAsHavingPurchasedAProduct() {
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
        when(paymentPasswordService.verifyPaymentPassword(7L, "123456"))
                .thenReturn(PasswordVerifyResult.CORRECT);

        ProductBo product = new ProductBo();
        product.setId(13L);
        product.setLevel(1);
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

        service.purchase(dto);

        verify(balanceMovements).apply(
                7L,
                LedgerType.PRODUCT_PURCHASE,
                new BigDecimal("100.00"),
                "17");
        verify(customerService).markEverPurchasedProduct(7L);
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
        ProductBo product = new ProductBo();
        product.setId(13L);
        product.setLevel(1);
        when(productService.require(13L)).thenReturn(product);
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

    /** 本场景把工作时区配置为 UTC；微小收益按工作专属最低值补到 0.01，不代表所有资金入账都有该下限。 */
    @Test
    void completeWorkUsesUtcDateAndAppliesMinimumEarning() {
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
        when(customerService.getCustomer(7L)).thenReturn(customer);

        ProductOrderBo current = order(0, "0.00", null);
        ProductOrderBo updated = order(1, "0.01", LocalDate.parse("2026-08-14"));
        doReturn(current, updated).when(service).getById(11L);

        ProductBo product = new ProductBo();
        product.setId(13L);
        product.setLevel(1);
        product.setDailyEarningRate(new BigDecimal("0.01"));
        when(productService.require(13L)).thenReturn(product);
        when(productService.toVo(product)).thenReturn(new ProductVo());
        when(orderDao.addEarning(
                11L, LocalDate.parse("2026-08-14"), new BigDecimal("0.01")))
                .thenReturn(1);
        when(productLedgerService.save(any(ProductLedgerBo.class))).thenReturn(true);

        ProductCompleteWorkDto dto = new ProductCompleteWorkDto();
        dto.setOrderId(11L);

        var result = service.completeWork(dto);

        assertThat(result.getCompletedDays()).isEqualTo(1);
        assertThat(result.getLastEarning()).isEqualByComparingTo("0.01");
        var ledger = org.mockito.ArgumentCaptor.forClass(ProductLedgerBo.class);
        verify(productLedgerService).save(ledger.capture());
        assertThat(ledger.getValue().getType()).isEqualTo(ProductLedgerType.EARNING);
        assertThat(ledger.getValue().getAmount()).isEqualByComparingTo("0.01");
        assertThat(ledger.getValue().getWorkDate()).isEqualTo(LocalDate.parse("2026-08-14"));
        verify(orderDao).addEarning(
                11L, LocalDate.parse("2026-08-14"), new BigDecimal("0.01"));
    }

    @Test
    void completeWorkUsesTheCustomerRateOverrideForEveryProduct() {
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        customer.setDailyEarningRateOverride(new BigDecimal("2.50"));
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
        when(customerService.getCustomer(7L)).thenReturn(customer);
        ProductOrderBo current = order(0, "0.00", null);
        current.setAmount(new BigDecimal("100.00"));
        ProductOrderBo updated = order(1, "2.50", LocalDate.parse("2026-08-14"));
        doReturn(current, updated).when(service).getById(11L);
        ProductBo product = new ProductBo();
        product.setId(13L);
        product.setLevel(1);
        product.setDailyEarningRate(new BigDecimal("1.00"));
        when(productService.require(13L)).thenReturn(product);
        when(productService.toVo(product)).thenReturn(new ProductVo());
        when(orderDao.addEarning(
                11L, LocalDate.parse("2026-08-14"), new BigDecimal("2.50")))
                .thenReturn(1);
        when(productLedgerService.save(any(ProductLedgerBo.class))).thenReturn(true);
        ProductCompleteWorkDto dto = new ProductCompleteWorkDto();
        dto.setOrderId(11L);

        service.completeWork(dto);

        verify(orderDao).addEarning(
                11L, LocalDate.parse("2026-08-14"), new BigDecimal("2.50"));
    }

    @Test
    void completeWorkRejectsAWeekdayOutsideTheConfiguredWorkSchedule() {
        when(settingService.getWorkSchedule()).thenReturn(new WorkSchedule(
                EnumSet.of(DayOfWeek.MONDAY), ZoneOffset.UTC));
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
        doReturn(order(0, "0.00", null)).when(service).getById(11L);
        ProductCompleteWorkDto dto = new ProductCompleteWorkDto();
        dto.setOrderId(11L);

        assertThatThrownBy(() -> service.completeWork(dto))
                .isInstanceOf(com.gnilc.common.exception.IllegalConditionException.class)
                .hasMessage("Work is not available for this order today.");

        verify(orderDao, never()).addEarning(any(), any(), any());
        verify(productLedgerService, never()).save(any(ProductLedgerBo.class));
    }

    /** 上次工作日期故意晚于当前配置日历日，验证时区回退不能绕过领取日期严格递增的限制。 */
    @Test
    void completeWorkRejectsAnEarlierWorkDateAfterATimeZoneChange() {
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
        doReturn(order(1, "0.01", LocalDate.parse("2026-08-15")))
                .when(service).getById(11L);
        ProductCompleteWorkDto dto = new ProductCompleteWorkDto();
        dto.setOrderId(11L);

        assertThatThrownBy(() -> service.completeWork(dto))
                .isInstanceOf(com.gnilc.common.exception.IllegalConditionException.class)
                .hasMessage("Today's work task has already been completed.");

        verify(orderDao, never()).addEarning(any(), any(), any());
        verify(productLedgerService, never()).save(any(ProductLedgerBo.class));
    }

    @Test
    void completeWorkRejectsMissingOrderBeforeStartingATransaction() {
        assertThatThrownBy(() -> service.completeWork(new ProductCompleteWorkDto()))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Select a product order.");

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
