package com.gnilc.fission.customer.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.dto.CustomerPaymentPasswordChangeDto;
import com.gnilc.fission.customer.entity.dto.CustomerPaymentPasswordResetDto;
import com.gnilc.fission.customer.entity.enums.PasswordVerifyResult;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Customer 支付密码工作流业务分支测试。 */
class CustomerPaymentPasswordServiceTest {
    private static final long CUSTOMER_ID = 41L;
    private static final long USER_ID = 84L;

    private CustomerDao customerDao;
    private CustomerLoginPasswordService customerLoginPasswordService;
    private CustomerContextService customerContextService;
    private StringRedisTemplate redisTemplate;
    private CustomerPaymentPasswordService customerPaymentPasswordService;

    @BeforeEach
    void setUp() {
        customerDao = mock(CustomerDao.class);
        customerLoginPasswordService = mock(CustomerLoginPasswordService.class);
        customerContextService = mock(CustomerContextService.class);
        redisTemplate = mock(StringRedisTemplate.class);
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        customerPaymentPasswordService = new CustomerPaymentPasswordService(
                customerDao,
                customerLoginPasswordService,
                customerContextService,
                redisTemplate,
                new I18nMessageService(source, "en-US"));
        if (TableInfoHelper.getTableInfo(CustomerBo.class) == null) {
            TableInfoHelper.initTableInfo(
                    new MapperBuilderAssistant(
                            new MybatisConfiguration(), "payment-password-service-test"),
                    CustomerBo.class);
        }
    }

    @Test
    void changeTreatsBlankStoredPasswordAsUnsetAndWritesFreshHash() {
        CustomerBo customer = enabledCustomer();
        customer.setPaymentPassword(" ");
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
        when(customerLoginPasswordService.encode("654321")).thenReturn("fresh-bcrypt-hash");
        when(customerDao.update(isNull(), any())).thenReturn(1);

        customerPaymentPasswordService.changePaymentPassword(change(null, "654321"));

        ArgumentCaptor<Wrapper<CustomerBo>> update = wrapperCaptor();
        verify(customerDao).update(isNull(), update.capture());
        LambdaUpdateWrapper<CustomerBo> wrapper = asLambdaUpdate(update.getValue());
        assertThat(wrapper.getSqlSegment()).contains("id");
        assertThat(wrapper.getParamNameValuePairs().values())
                .contains("fresh-bcrypt-hash", CUSTOMER_ID);
        verify(customerLoginPasswordService, never()).matches(any(), any());
        verify(redisTemplate).delete(List.of(failureKey(), lockKey()));
    }

    @Test
    void changeRejectsInvalidNewPasswordBeforeLoadingCustomer() {
        for (String password : new String[]{null, "", "12345", "1234567", "１２３４５６"}) {
            assertThatThrownBy(() -> customerPaymentPasswordService.changePaymentPassword(
                    change(null, password)))
                    .isInstanceOf(InvalidArgumentException.class)
                    .hasMessage("Payment password must contain exactly six digits.");
        }

        verify(customerContextService, never()).requireCurrentCustomer();
        verify(customerDao, never()).update(isNull(), any());
    }

    @Test
    void changeRequiresCurrentPasswordWhenOneIsSet() {
        CustomerBo customer = enabledCustomer();
        customer.setPaymentPassword("stored-hash");
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);

        assertThatThrownBy(() -> customerPaymentPasswordService.changePaymentPassword(
                change(null, "654321")))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Current payment password is required.");

        verify(customerLoginPasswordService, never()).matches(any(), any());
        verify(customerDao, never()).update(isNull(), any());
    }

    @Test
    void changeRejectsLockedAndIncorrectCurrentPasswordsWithoutWriting() {
        CustomerBo customer = enabledCustomer();
        customer.setPaymentPassword("stored-hash");
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
        when(redisTemplate.hasKey(lockKey())).thenReturn(true, false);
        when(customerLoginPasswordService.matches("123456", "stored-hash")).thenReturn(false);
        when(redisTemplate.execute(
                org.mockito.ArgumentMatchers.<DefaultRedisScript<Long>>any(),
                anyList(), any(), any()))
                .thenReturn(1L);

        assertThatThrownBy(() -> customerPaymentPasswordService.changePaymentPassword(
                change("123456", "654321")))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Payment password is locked. Try again in 30 minutes.");
        assertThatThrownBy(() -> customerPaymentPasswordService.changePaymentPassword(
                change("123456", "654321")))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Current payment password is incorrect.");

        verify(customerDao, never()).update(isNull(), any());
    }

    @Test
    void successfulVerificationClearsSharedFailureState() {
        CustomerBo customer = enabledCustomer();
        customer.setPaymentPassword("stored-hash");
        when(customerContextService.requireCustomer(CUSTOMER_ID)).thenReturn(customer);
        when(redisTemplate.hasKey(lockKey())).thenReturn(false);
        when(customerLoginPasswordService.matches("123456", "stored-hash")).thenReturn(true);
        when(redisTemplate.execute(
                org.mockito.ArgumentMatchers.<DefaultRedisScript<Long>>any(), anyList()))
                .thenReturn(1L);

        assertThat(customerPaymentPasswordService.verifyPaymentPassword(CUSTOMER_ID, "123456"))
                .isEqualTo(PasswordVerifyResult.CORRECT);
    }

    @Test
    void verificationReturnsLockedWithoutBcryptAndUnsetAsIncorrect() {
        CustomerBo customer = enabledCustomer();
        customer.setPaymentPassword("stored-hash");
        when(customerContextService.requireCustomer(CUSTOMER_ID)).thenReturn(customer);
        when(redisTemplate.hasKey(lockKey())).thenReturn(true);

        assertThat(customerPaymentPasswordService.verifyPaymentPassword(CUSTOMER_ID, "123456"))
                .isEqualTo(PasswordVerifyResult.LOCKED);
        verify(customerLoginPasswordService, never()).matches(any(), any());

        customer.setPaymentPassword(null);
        assertThat(customerPaymentPasswordService.verifyPaymentPassword(CUSTOMER_ID, "123456"))
                .isEqualTo(PasswordVerifyResult.INCORRECT);
    }

    @Test
    void verificationTreatsMissingRedisResultsAsUnlockedAndIncorrect() {
        CustomerBo customer = enabledCustomer();
        customer.setPaymentPassword("stored-hash");
        when(customerContextService.requireCustomer(CUSTOMER_ID)).thenReturn(customer);
        when(redisTemplate.hasKey(lockKey())).thenReturn(null);
        when(customerLoginPasswordService.matches("000000", "stored-hash")).thenReturn(false);
        when(redisTemplate.execute(
                org.mockito.ArgumentMatchers.<DefaultRedisScript<Long>>any(),
                anyList(), any(), any()))
                .thenReturn(null);

        assertThat(customerPaymentPasswordService.verifyPaymentPassword(CUSTOMER_ID, "000000"))
                .isEqualTo(PasswordVerifyResult.INCORRECT);
    }

    @Test
    void changeRejectsMissingAndDisabledCurrentCustomers() {
        when(customerContextService.requireCurrentCustomer())
                .thenThrow(new IllegalConditionException("The Customer no longer exists."))
                .thenThrow(new IllegalConditionException("This Customer account is disabled."));

        assertThatThrownBy(() -> customerPaymentPasswordService.changePaymentPassword(
                change(null, "654321")))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The Customer no longer exists.");
        assertThatThrownBy(() -> customerPaymentPasswordService.changePaymentPassword(
                change(null, "654321")))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("This Customer account is disabled.");

        verify(customerDao, never()).update(isNull(), any());
    }

    @Test
    void resetClearsTheStoredHashAndSharedState() {
        when(customerContextService.requireCustomer(CUSTOMER_ID)).thenReturn(enabledCustomer());
        when(customerDao.update(isNull(), any())).thenReturn(1);

        customerPaymentPasswordService.resetPaymentPassword(reset(CUSTOMER_ID));

        ArgumentCaptor<Wrapper<CustomerBo>> update = wrapperCaptor();
        verify(customerDao).update(isNull(), update.capture());
        LambdaUpdateWrapper<CustomerBo> wrapper = asLambdaUpdate(update.getValue());
        assertThat(wrapper.getSqlSet()).contains("payment_password");
        assertThat(wrapper.getSqlSegment()).contains("id");
        assertThat(wrapper.getParamNameValuePairs().values())
                .contains(CUSTOMER_ID)
                .doesNotContain("stored-hash");
        verify(redisTemplate).delete(List.of(failureKey(), lockKey()));
    }

    @Test
    void resetRejectsMissingCustomerAndPropagatesPersistenceFailure() {
        when(customerContextService.requireCustomer(CUSTOMER_ID))
                .thenThrow(new IllegalConditionException("The Customer no longer exists."))
                .thenReturn(enabledCustomer());
        when(customerDao.update(isNull(), any())).thenReturn(0);

        assertThatThrownBy(() -> customerPaymentPasswordService.resetPaymentPassword(reset(CUSTOMER_ID)))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The Customer no longer exists.");
        assertThatThrownBy(() -> customerPaymentPasswordService.resetPaymentPassword(reset(CUSTOMER_ID)))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage("Customer payment password could not be reset.");

        verify(redisTemplate, never()).delete(anyList());
    }

    private CustomerPaymentPasswordChangeDto change(
            String currentPassword,
            String newPassword) {
        CustomerPaymentPasswordChangeDto dto = new CustomerPaymentPasswordChangeDto();
        dto.setCurrentPassword(currentPassword);
        dto.setNewPassword(newPassword);
        return dto;
    }

    private CustomerPaymentPasswordResetDto reset(Long customerId) {
        CustomerPaymentPasswordResetDto dto = new CustomerPaymentPasswordResetDto();
        dto.setCustomerId(customerId);
        return dto;
    }

    private CustomerBo enabledCustomer() {
        CustomerBo customer = new CustomerBo();
        customer.setId(CUSTOMER_ID);
        customer.setUserId(USER_ID);
        customer.setStatus(true);
        return customer;
    }

    private CustomerBo disabledCustomer() {
        CustomerBo customer = enabledCustomer();
        customer.setStatus(false);
        return customer;
    }

    @SuppressWarnings("unchecked")
    private ArgumentCaptor<Wrapper<CustomerBo>> wrapperCaptor() {
        return ArgumentCaptor.forClass(Wrapper.class);
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<CustomerBo> asLambdaUpdate(Wrapper<CustomerBo> wrapper) {
        assertThat(wrapper).isInstanceOf(LambdaUpdateWrapper.class);
        return (LambdaUpdateWrapper<CustomerBo>) wrapper;
    }

    private String failureKey() {
        return "customer:payment-password:failure:" + CUSTOMER_ID;
    }

    private String lockKey() {
        return "customer:payment-password:lock:" + CUSTOMER_ID;
    }
}
