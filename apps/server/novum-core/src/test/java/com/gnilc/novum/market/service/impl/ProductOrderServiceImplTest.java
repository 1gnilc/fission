package com.gnilc.novum.market.service.impl;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.service.CustomerContextService;
import com.gnilc.novum.customer.service.CustomerPaymentPasswordService;
import com.gnilc.novum.customer.service.CustomerService;
import com.gnilc.novum.finance.service.CustomerLedgerService;
import com.gnilc.novum.market.dao.ProductOrderDao;
import com.gnilc.novum.market.entity.bo.ProductBo;
import com.gnilc.novum.market.entity.bo.ProductLedgerBo;
import com.gnilc.novum.market.entity.bo.ProductOrderBo;
import com.gnilc.novum.market.entity.dto.ProductCompleteWorkDto;
import com.gnilc.novum.market.entity.enums.ProductLedgerType;
import com.gnilc.novum.market.entity.vo.ProductVo;
import com.gnilc.novum.market.service.ProductLedgerService;
import com.gnilc.novum.market.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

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
    private TransactionTemplate transactionTemplate;
    private ProductOrderServiceImpl service;

    @BeforeEach
    void setUp() {
        orderDao = mock(ProductOrderDao.class);
        productService = mock(ProductService.class);
        productLedgerService = mock(ProductLedgerService.class);
        customerContextService = mock(CustomerContextService.class);
        transactionTemplate = mock(TransactionTemplate.class);
        service = spy(new ProductOrderServiceImpl(
                productService,
                productLedgerService,
                customerContextService,
                mock(CustomerPaymentPasswordService.class),
                mock(CustomerService.class),
                mock(CustomerLedgerService.class),
                transactionTemplate,
                messages(),
                Clock.fixed(Instant.parse("2026-08-14T12:00:00Z"), ZoneOffset.UTC)));
        ReflectionTestUtils.setField(service, "baseMapper", orderDao);
        doAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(mock(TransactionStatus.class));
        }).when(transactionTemplate).execute(any());
    }

    @Test
    void completeWorkUsesUtcDateAndAppliesMinimumEarning() {
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);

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
