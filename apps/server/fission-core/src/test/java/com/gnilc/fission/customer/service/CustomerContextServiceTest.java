package com.gnilc.fission.customer.service;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.context.UserContextService;
import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Customer 上下文查询合同测试。 */
class CustomerContextServiceTest {
    private static final long CUSTOMER_ID = 41L;
    private static final long USER_ID = 84L;

    private CustomerDao customerDao;
    private UserContextService userContextService;
    private CustomerContextService customerContextService;

    @BeforeEach
    void setUp() {
        customerDao = mock(CustomerDao.class);
        userContextService = mock(UserContextService.class);
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        customerContextService = new CustomerContextService(
                customerDao,
                userContextService,
                new I18nMessageService(source, "en-US"));
        when(userContextService.getUserId()).thenReturn(USER_ID);
    }

    @Test
    void requireCurrentCustomerReturnsTheEnabledCustomerForTheAccessIdentity() {
        CustomerBo customer = customer(true);
        when(customerDao.selectOne(any())).thenReturn(customer);

        assertThat(customerContextService.requireCurrentCustomer()).isSameAs(customer);
        verify(userContextService).getUserId();
    }

    @Test
    void requireCurrentCustomerRejectsMissingAndDisabledCustomers() {
        when(customerDao.selectOne(any())).thenReturn(null, customer(false));

        assertThatThrownBy(customerContextService::requireCurrentCustomer)
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The Customer no longer exists.");
        assertThatThrownBy(customerContextService::requireCurrentCustomer)
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("This Customer account is disabled.");
    }

    @Test
    void findCurrentCustomerReturnsNullWhenTheAccessIdentityHasNoCustomer() {
        when(customerDao.selectOne(any())).thenReturn(null);

        assertThat(customerContextService.findCurrentCustomer()).isNull();
    }

    @Test
    void optionalAuthenticatedLookupSkipsTheDatabaseForAnonymousAccess() {
        when(userContextService.findUserId()).thenReturn(null);

        assertThat(customerContextService.findCurrentCustomerIfAuthenticated()).isNull();
        verify(customerDao, never()).selectOne(any());
    }

    @Test
    void optionalAuthenticatedLookupReturnsEnabledCustomersAndRejectsDisabledOnes() {
        when(userContextService.findUserId()).thenReturn(USER_ID);
        CustomerBo enabled = customer(true);
        when(customerDao.selectOne(any())).thenReturn(enabled, customer(false));

        assertThat(customerContextService.findCurrentCustomerIfAuthenticated()).isSameAs(enabled);
        assertThatThrownBy(customerContextService::findCurrentCustomerIfAuthenticated)
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("This Customer account is disabled.");
    }

    @Test
    void requireCustomerValidatesTheIdentifierAndRejectsMissingCustomers() {
        assertThatThrownBy(() -> customerContextService.requireCustomer(null))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("A Customer must be selected.");
        assertThatThrownBy(() -> customerContextService.requireCustomer(0L))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("A Customer must be selected.");
        verify(customerDao, never()).selectById(any());

        when(customerDao.selectById(CUSTOMER_ID)).thenReturn(null, customer(false));
        assertThatThrownBy(() -> customerContextService.requireCustomer(CUSTOMER_ID))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The Customer no longer exists.");
        assertThat(customerContextService.requireCustomer(CUSTOMER_ID).getId())
                .isEqualTo(CUSTOMER_ID);
    }

    private CustomerBo customer(boolean enabled) {
        CustomerBo customer = new CustomerBo();
        customer.setId(CUSTOMER_ID);
        customer.setUserId(USER_ID);
        customer.setStatus(enabled);
        return customer;
    }
}
