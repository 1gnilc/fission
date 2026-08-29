package com.gnilc.fission.customer.service.impl;

import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.conditions.update.LambdaUpdateChainWrapper;
import com.gnilc.auth.authz.rbac.entity.bo.RoleBo;
import com.gnilc.auth.authz.rbac.service.RoleService;
import com.gnilc.auth.authz.rbac.service.UserService;
import com.gnilc.common.exception.AuthenticationFailedException;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.UnauthorizedException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.common.ip2.Ip2LocationResult;
import com.gnilc.fission.common.ip2.Ip2LocationService;
import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.dto.CustomerBalanceAdjustmentDto;
import com.gnilc.fission.customer.entity.dto.CustomerDailyEarningRateDto;
import com.gnilc.fission.customer.entity.dto.CustomerLoginDto;
import com.gnilc.fission.customer.entity.dto.CustomerPageDto;
import com.gnilc.fission.customer.entity.dto.CustomerRegistrationDto;
import com.gnilc.fission.customer.entity.dto.CustomerRealCustomerDto;
import com.gnilc.fission.customer.entity.vo.CustomerInfoVo;
import com.gnilc.fission.customer.entity.vo.CustomerDetailVo;
import com.gnilc.fission.customer.entity.vo.CustomerSummaryVo;
import com.gnilc.fission.customer.entity.vo.CustomerTokenVo;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerLoginPasswordService;
import com.gnilc.fission.customer.service.CustomerPresenceService;
import com.gnilc.fission.customer.service.TeamCustomerService;
import com.gnilc.fission.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerLedgerService;
import com.gnilc.fission.image.service.ImageService;
import com.gnilc.fission.session.CustomerSessionManager;
import com.gnilc.fission.session.SessionTokenPair;
import com.gnilc.fission.setting.SettingKeys;
import com.gnilc.fission.setting.service.SettingService;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CustomerServiceImplTest {
    private static final long CUSTOMER_ID = 41L;
    private static final long USER_ID = 84L;
    private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    private final CustomerSessionManager customerSessions = mock(CustomerSessionManager.class);
    private final RoleService roleService = mock(RoleService.class);
    private final UserService userService = mock(UserService.class);
    private final TeamCustomerService teamCustomerService = mock(TeamCustomerService.class);
    private final SettingService settingService = mock(SettingService.class);
    private final CustomerLedgerService customerLedgerService = mock(CustomerLedgerService.class);
    private final CustomerDao customerDao = mock(CustomerDao.class);
    private final CustomerPresenceService presenceService = mock(CustomerPresenceService.class);
    private final ImageService imageService = mock(ImageService.class);
    private final Ip2LocationService ip2LocationService = mock(Ip2LocationService.class);
    private final CustomerContextService customerContextService = mock(CustomerContextService.class);
    private final Validator validator = mock(Validator.class);
    private CustomerServiceImpl customers;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.US);
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        I18nMessageService messages = new I18nMessageService(source, "en-US");
        customers = org.mockito.Mockito.spy(new CustomerServiceImpl(
                customerSessions,
                new CustomerLoginPasswordService(messages, new BCryptPasswordEncoder()),
                roleService,
                userService,
                teamCustomerService,
                settingService,
                customerLedgerService,
                customerDao,
                presenceService,
                imageService,
                ip2LocationService,
                customerContextService,
                validator,
                messages));
        when(validator.validateValue(any(), anyString(), any())).thenReturn(Set.of());
        doReturn(null).when(customers).getCustomerByPhone(anyString(), anyString());
        when(settingService.get(SettingKeys.REG_GIFT_AMOUNT))
                .thenReturn(BigDecimal.ZERO.setScale(2));
        when(ip2LocationService.getLocation()).thenReturn(
                new Ip2LocationResult("unknown", "unknown", "unknown", "unknown"));
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void loginCreatesAnIndependentCustomerSessionForValidPhoneCredentials() {
        CustomerBo customer = customer();
        doReturn(customer).when(customers)
                .getCustomerByPhone("234", "8031234567");
        when(customerSessions.createSession(USER_ID))
                .thenReturn(SessionTokenPair.of("access", "refresh"));

        CustomerTokenVo token = customers.login(login("234", "8031234567", "Strong#123"));

        assertThat(token.getAccessToken()).isEqualTo("access");
        assertThat(token.getRefreshToken()).isEqualTo("refresh");
        verify(customerSessions).createSession(USER_ID);
    }

    @Test
    void loginRejectsNonDigitPhonesBeforeQueryingCustomers() {
        assertThatThrownBy(() -> customers.login(
                login("234", "0803-CUSTOMER", "Strong#123")))
                .isInstanceOf(AuthenticationFailedException.class)
                .hasMessage("Incorrect phone number or password.");
        assertThatThrownBy(() -> customers.login(
                login("44", "2025550123", "Strong#123")))
                .isInstanceOf(AuthenticationFailedException.class)
                .hasMessage("Incorrect phone number or password.");

        verify(customers, never()).getCustomerByPhone(anyString(), anyString());
    }

    @Test
    void loginUsesOneCredentialErrorAndASeparateDisabledCustomerError() {
        assertThatThrownBy(() -> customers.login(login("44", "123", "Strong#123")))
                .isInstanceOf(AuthenticationFailedException.class)
                .hasMessage("Incorrect phone number or password.");
        assertThatThrownBy(() -> customers.login(login(null, "2025550123", "Strong#123")))
                .isInstanceOf(AuthenticationFailedException.class);
        assertThatThrownBy(() -> customers.login(login("234", "+2348031234567", "Strong#123")))
                .isInstanceOf(AuthenticationFailedException.class);
        assertThatThrownBy(() -> customers.login(login("1", "123", "Strong#123")))
                .isInstanceOf(AuthenticationFailedException.class);

        CustomerBo customer = customer();
        doReturn(customer).when(customers)
                .getCustomerByPhone("234", "8031234567");
        assertThatThrownBy(() -> customers.login(login("234", "8031234567", "wrong")))
                .isInstanceOf(AuthenticationFailedException.class)
                .hasMessage("Incorrect phone number or password.");

        customer.setStatus(false);
        assertThatThrownBy(() -> customers.login(login("234", "8031234567", "Strong#123")))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("This Customer account is disabled.");
        verify(customerSessions, never()).createSession(any());
    }

    @Test
    void registrationRejectsWeakPasswordsBeforeCreatingAnyIdentity() {
        CustomerRegistrationDto registration = new CustomerRegistrationDto();
        registration.setDialCode("234");
        registration.setPhone("8031234567");
        registration.setPassword("password");
        registration.setInvitationCode("123456");

        assertThatThrownBy(() -> customers.register(registration))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessageContaining("8 to 64 characters");
        verify(userService, never()).createUser();
        verify(ip2LocationService, never()).getLocation();
    }

    @Test
    void registrationRejectsUnsupportedCallingCodesBeforeCreatingAnyIdentity() {
        CustomerRegistrationDto registration = new CustomerRegistrationDto();
        registration.setDialCode("44");
        registration.setPhone("2025550123");
        registration.setPassword("Strong#456");
        registration.setInvitationCode("123456");

        assertThatThrownBy(() -> customers.register(registration))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Phone number must contain digits only.");

        verify(customers, never()).getCustomerByPhone(anyString(), anyString());
        verify(userService, never()).createUser();
    }

    @Test
    void customerPageRejectsUnsupportedCallingCodesBeforeQuerying() {
        CustomerPageDto query = new CustomerPageDto();
        query.setDialCode("44");

        assertThatThrownBy(() -> customers.getCustomerPage(query))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Phone number must contain digits only.");
    }

    @Test
    void customerPageIncludesTierProgressAndOnlineState() {
        CustomerBo customer = customer();
        customer.setRealCustomer(false);
        customer.setQualifiedCount(3L);
        customer.setReferralTier("GOLD");
        customer.setAutoTier(false);
        customer.setRegCountryCode("HK");
        customer.setActiveCountryCode("GH");
        Page<CustomerBo> page = new Page<>(1, 20, 1);
        page.setRecords(List.of(customer));
        @SuppressWarnings("unchecked")
        LambdaQueryChainWrapper<CustomerBo> customerQuery = mock(
                LambdaQueryChainWrapper.class, Answers.RETURNS_SELF);
        doReturn(customerQuery).when(customers).lambdaQuery();
        doReturn(customerQuery).when(customerQuery).orderByDesc(any(SFunction.class));
        doReturn(page).when(customerQuery).page(any());
        when(presenceService.isOnline(CUSTOMER_ID)).thenReturn(true);
        when(settingService.getNormalRegistrationCountryCodes()).thenReturn(List.of("NG"));
        CustomerPageDto query = new CustomerPageDto();
        query.setCurrentPage(1L);
        query.setPageSize(20L);

        PageResult<CustomerSummaryVo> result = customers.getCustomerPage(query);

        assertThat(result.getList()).singleElement().satisfies(summary -> {
            assertThat(summary.getQualifiedCount()).isEqualTo(3L);
            assertThat(summary.getReferralTier()).isEqualTo("GOLD");
            assertThat(summary.getAutoTier()).isFalse();
            assertThat(summary.getOnline()).isTrue();
            assertThat(summary.getRealCustomer()).isFalse();
            assertThat(summary.getCountryAbnormal()).isTrue();
        });
        verify(presenceService).isOnline(CUSTOMER_ID);
    }

    @Test
    void customerCountryWarningRequiresBothRegistrationAndActiveCountriesToBeAbnormal() {
        CustomerBo normalActiveCustomer = customer();
        normalActiveCustomer.setRegCountryCode("HK");
        normalActiveCustomer.setActiveCountryCode("NG");
        CustomerBo normalRegistrationCustomer = customer();
        normalRegistrationCustomer.setId(42L);
        normalRegistrationCustomer.setRegCountryCode("NG");
        normalRegistrationCustomer.setActiveCountryCode("GH");
        CustomerBo missingActiveCountry = customer();
        missingActiveCountry.setId(43L);
        missingActiveCountry.setRegCountryCode("HK");
        Page<CustomerBo> page = new Page<>(1, 20, 3);
        page.setRecords(List.of(
                normalActiveCustomer,
                normalRegistrationCustomer,
                missingActiveCountry));
        @SuppressWarnings("unchecked")
        LambdaQueryChainWrapper<CustomerBo> customerQuery = mock(
                LambdaQueryChainWrapper.class, Answers.RETURNS_SELF);
        doReturn(customerQuery).when(customers).lambdaQuery();
        doReturn(customerQuery).when(customerQuery).orderByDesc(any(SFunction.class));
        doReturn(page).when(customerQuery).page(any());
        when(settingService.getNormalRegistrationCountryCodes()).thenReturn(List.of("NG"));
        when(teamCustomerService.getDirectRegistrationCounts(List.of(41L, 42L, 43L)))
                .thenReturn(Map.of());
        CustomerPageDto query = new CustomerPageDto();
        query.setCurrentPage(1L);
        query.setPageSize(20L);

        PageResult<CustomerSummaryVo> result = customers.getCustomerPage(query);

        assertThat(result.getList())
                .extracting(CustomerSummaryVo::getCountryAbnormal)
                .containsExactly(false, false, false);
    }

    @Test
    void customerPageLoadsDirectRegistrationCountsForThePageInOneBatch() {
        CustomerBo firstCustomer = customer();
        CustomerBo secondCustomer = customer();
        secondCustomer.setId(42L);
        Page<CustomerBo> page = new Page<>(1, 20, 2);
        page.setRecords(List.of(firstCustomer, secondCustomer));
        @SuppressWarnings("unchecked")
        LambdaQueryChainWrapper<CustomerBo> customerQuery = mock(
                LambdaQueryChainWrapper.class, Answers.RETURNS_SELF);
        doReturn(customerQuery).when(customers).lambdaQuery();
        doReturn(customerQuery).when(customerQuery).orderByDesc(any(SFunction.class));
        doReturn(page).when(customerQuery).page(any());
        when(settingService.getNormalRegistrationCountryCodes()).thenReturn(List.of());
        when(teamCustomerService.getDirectRegistrationCounts(List.of(41L, 42L)))
                .thenReturn(Map.of(41L, 3L, 42L, 1L));
        CustomerPageDto query = new CustomerPageDto();
        query.setCurrentPage(1L);
        query.setPageSize(20L);

        PageResult<CustomerSummaryVo> result = customers.getCustomerPage(query);

        assertThat(result.getList())
                .extracting(
                        CustomerSummaryVo::getId,
                        CustomerSummaryVo::getDirectRegistrationCount)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(41L, 3L),
                        org.assertj.core.groups.Tuple.tuple(42L, 1L));
        verify(teamCustomerService).getDirectRegistrationCounts(List.of(41L, 42L));
    }

    @Test
    void anEmptyNormalRegistrationCountryListDisablesTheWarning() {
        CustomerBo customer = customer();
        customer.setRegCountryCode("unknown");
        Page<CustomerBo> page = new Page<>(1, 20, 1);
        page.setRecords(List.of(customer));
        @SuppressWarnings("unchecked")
        LambdaQueryChainWrapper<CustomerBo> customerQuery = mock(
                LambdaQueryChainWrapper.class, Answers.RETURNS_SELF);
        doReturn(customerQuery).when(customers).lambdaQuery();
        doReturn(customerQuery).when(customerQuery).orderByDesc(any(SFunction.class));
        doReturn(page).when(customerQuery).page(any());
        when(settingService.getNormalRegistrationCountryCodes()).thenReturn(List.of());
        CustomerPageDto query = new CustomerPageDto();
        query.setCurrentPage(1L);
        query.setPageSize(20L);

        PageResult<CustomerSummaryVo> result = customers.getCustomerPage(query);

        assertThat(result.getList()).singleElement()
                .extracting(CustomerSummaryVo::getCountryAbnormal)
                .isEqualTo(false);
    }

    @Test
    void customerDetailIncludesRealCustomerAndDirectRegistrationCount() {
        CustomerBo customer = customer();
        customer.setRealCustomer(false);
        when(customerContextService.requireCustomer(CUSTOMER_ID)).thenReturn(customer);
        when(teamCustomerService.getTeamCustomerCount(CUSTOMER_ID, 1)).thenReturn(8L);
        when(teamCustomerService.getTeamCustomerCount(CUSTOMER_ID, 2)).thenReturn(5L);
        when(teamCustomerService.getTeamCustomerCount(CUSTOMER_ID, 3)).thenReturn(3L);

        CustomerDetailVo result = customers.getCustomerInfo(CUSTOMER_ID);

        assertThat(result.getRealCustomer()).isFalse();
        assertThat(result.getDirectRegistrationCount()).isEqualTo(8L);
        assertThat(result.getLevel1TeamCount()).isEqualTo(8L);
        assertThat(result.getLevel2TeamCount()).isEqualTo(5L);
        assertThat(result.getLevel3TeamCount()).isEqualTo(3L);
    }

    @Test
    void customerPageCanFilterByRealCustomer() {
        Page<CustomerBo> page = new Page<>(1, 20, 0);
        @SuppressWarnings("unchecked")
        LambdaQueryChainWrapper<CustomerBo> customerQuery = mock(
                LambdaQueryChainWrapper.class, Answers.RETURNS_SELF);
        doReturn(customerQuery).when(customers).lambdaQuery();
        doReturn(customerQuery).when(customerQuery).orderByDesc(any(SFunction.class));
        doReturn(page).when(customerQuery).page(any());
        CustomerPageDto query = new CustomerPageDto();
        query.setCurrentPage(1L);
        query.setPageSize(20L);
        query.setRealCustomer(false);

        customers.getCustomerPage(query);

        verify(customerQuery).eq(
                org.mockito.ArgumentMatchers.eq(true),
                argThat(field -> {
                    CustomerBo probe = new CustomerBo();
                    probe.setRealCustomer(false);
                    return Boolean.FALSE.equals(field.apply(probe));
                }),
                org.mockito.ArgumentMatchers.eq(false));
    }

    @Test
    void adminCanChangeWhetherACustomerParticipatesInOperatingStatistics() {
        CustomerBo customer = customer();
        customer.setRealCustomer(true);
        when(customerContextService.requireCustomer(CUSTOMER_ID)).thenReturn(customer);
        LambdaUpdateChainWrapper<CustomerBo> update = mock(
                LambdaUpdateChainWrapper.class, Answers.RETURNS_SELF);
        doReturn(update).when(customers).lambdaUpdate();
        doReturn(update).when(update).set(any(SFunction.class), nullable(Object.class));
        doReturn(update).when(update).eq(any(SFunction.class), any());
        when(update.update()).thenReturn(true);
        CustomerRealCustomerDto dto = new CustomerRealCustomerDto();
        dto.setCustomerId(CUSTOMER_ID);
        dto.setRealCustomer(false);

        customers.updateRealCustomer(dto);

        verify(update).set(argThat(field -> {
            CustomerBo probe = new CustomerBo();
            probe.setRealCustomer(false);
            return Boolean.FALSE.equals(field.apply(probe));
        }), org.mockito.ArgumentMatchers.eq(false));
        verify(update).eq(argThat(field -> {
            CustomerBo probe = new CustomerBo();
            probe.setId(CUSTOMER_ID);
            return Long.valueOf(CUSTOMER_ID).equals(field.apply(probe));
        }), org.mockito.ArgumentMatchers.eq(CUSTOMER_ID));
        verify(update).update();
    }

    @Test
    void adminCanSetAndClearTheCustomerDailyEarningRateOverride() {
        CustomerBo customer = customer();
        when(customerContextService.requireCustomer(CUSTOMER_ID)).thenReturn(customer);
        LambdaUpdateChainWrapper<CustomerBo> update = mock(
                LambdaUpdateChainWrapper.class, Answers.RETURNS_SELF);
        doReturn(update).when(customers).lambdaUpdate();
        doReturn(update).when(update).set(any(SFunction.class), nullable(Object.class));
        doReturn(update).when(update).eq(any(SFunction.class), any());
        when(update.update()).thenReturn(true);
        CustomerDailyEarningRateDto dto = new CustomerDailyEarningRateDto();
        dto.setCustomerId(CUSTOMER_ID);
        dto.setDailyEarningRateOverride("12.5000");

        customers.updateDailyEarningRateOverride(dto);

        verify(update).set(any(SFunction.class), argThat(value ->
                value instanceof BigDecimal decimal
                        && decimal.compareTo(new BigDecimal("12.50")) == 0));
        customer.setDailyEarningRateOverride(new BigDecimal("12.50"));
        dto.setDailyEarningRateOverride(null);
        customers.updateDailyEarningRateOverride(dto);
        verify(update).set(any(SFunction.class), isNull());
        verify(update, times(2)).update();
    }

    @Test
    void customerDailyEarningRateOverrideRejectsZeroAndValuesAboveOneHundred() {
        CustomerBo customer = customer();
        when(customerContextService.requireCustomer(CUSTOMER_ID)).thenReturn(customer);
        CustomerDailyEarningRateDto dto = new CustomerDailyEarningRateDto();
        dto.setCustomerId(CUSTOMER_ID);

        dto.setDailyEarningRateOverride("0.00");
        assertThatThrownBy(() -> customers.updateDailyEarningRateOverride(dto))
                .isInstanceOf(InvalidArgumentException.class);
        dto.setDailyEarningRateOverride("100.01");
        assertThatThrownBy(() -> customers.updateDailyEarningRateOverride(dto))
                .isInstanceOf(InvalidArgumentException.class);

        verify(customers, never()).lambdaUpdate();
    }

    @Test
    void customerCredentialDtosExcludePasswordsFromStringRepresentations() {
        CustomerLoginDto login = login("234", "8031234567", "Login#Secret1");
        CustomerRegistrationDto registration = new CustomerRegistrationDto();
        registration.setPassword("Registration#Secret1");
        CustomerBo customer = new CustomerBo();
        customer.setPassword("login-password-hash");
        customer.setPaymentPassword("payment-password-hash");

        assertThat(login.toString()).doesNotContain("Login#Secret1");
        assertThat(registration.toString()).doesNotContain("Registration#Secret1");
        assertThat(customer.toString())
                .doesNotContain("login-password-hash")
                .doesNotContain("payment-password-hash");
    }

    @Test
    void registrationRetriesAnInvitationCodeCollisionBeforeCreatingTeamCustomers() {
        CustomerBo referrer = customer();
        referrer.setReferrerId(null);
        doReturn(null).when(customers)
                .getCustomerByPhone("234", "8051234567");
        doReturn(referrer).when(customers).getCustomerByInvitationCode("123456");
        doThrow(new DuplicateKeyException("invitation collision"))
                .doReturn(true)
                .when(customers).save(any(CustomerBo.class));
        when(userService.createUser()).thenReturn(99L);
        when(userService.bindRole(99L, "customer")).thenReturn(true);
        when(ip2LocationService.getLocation()).thenReturn(
                new Ip2LocationResult("203.0.113.7", "NG", "Lagos", "Lagos"));
        CustomerRegistrationDto registration = new CustomerRegistrationDto();
        registration.setDialCode("234");
        registration.setPhone("8051234567");
        registration.setPassword("Strong#456");
        registration.setInvitationCode("123456");

        customers.register(registration);

        ArgumentCaptor<CustomerBo> savedCustomer = ArgumentCaptor.forClass(CustomerBo.class);
        verify(customers, times(2)).save(savedCustomer.capture());
        assertThat(savedCustomer.getAllValues())
                .allSatisfy(value -> assertThat(value.getRealCustomer()).isTrue());
        verify(userService).bindRole(99L, "customer");
        verify(teamCustomerService).createRelationships(
                org.mockito.ArgumentMatchers.eq(List.of(CUSTOMER_ID)), any());
        verifyNoInteractions(customerLedgerService, customerDao);
    }

    @Test
    void registrationCreditsTheConfiguredGiftInsideTheRegistrationWorkflow() {
        CustomerBo referrer = customer();
        referrer.setReferrerId(null);
        doReturn(referrer).when(customers).getCustomerByInvitationCode("123456");
        doAnswer(invocation -> {
            invocation.<CustomerBo>getArgument(0).setId(99L);
            return true;
        }).when(customers).save(any(CustomerBo.class));
        when(userService.createUser()).thenReturn(99L);
        when(userService.bindRole(99L, "customer")).thenReturn(true);
        when(settingService.get(SettingKeys.REG_GIFT_AMOUNT))
                .thenReturn(new BigDecimal("25.00"));
        when(customerDao.increaseBalance(99L, new BigDecimal("25.000000"))).thenReturn(1);
        when(customerLedgerService.append(any(CustomerLedgerBo.class))).thenReturn(true);
        CustomerRegistrationDto registration = new CustomerRegistrationDto();
        registration.setDialCode("234");
        registration.setPhone("8051234567");
        registration.setPassword("Strong#456");
        registration.setInvitationCode("123456");

        customers.register(registration);

        verify(settingService).get(SettingKeys.REG_GIFT_AMOUNT);
        verify(customerDao).increaseBalance(99L, new BigDecimal("25.000000"));
        ArgumentCaptor<CustomerLedgerBo> ledger = ArgumentCaptor.forClass(CustomerLedgerBo.class);
        verify(customerLedgerService).append(ledger.capture());
        assertThat(ledger.getValue().getCustomerId()).isEqualTo(99L);
        assertThat(ledger.getValue().getAmount()).isEqualByComparingTo("25.00");
        assertThat(ledger.getValue().getDirection()).isEqualTo(LedgerDirection.INCOME);
        assertThat(ledger.getValue().getType()).isEqualTo(LedgerType.REGISTRATION_GIFT);
        assertThat(ledger.getValue().getRef()).isEqualTo("99");
        assertThat(ledger.getValue().getBalanceBefore()).isEqualByComparingTo("0.00");
        assertThat(ledger.getValue().getBalanceAfter()).isEqualByComparingTo("25.00");
    }

    @Test
    void balanceChangesFormatNonNegativeAmountsAndReturnTheirConditionalUpdateResult() {
        when(customerDao.increaseBalance(CUSTOMER_ID, new BigDecimal("2.500000"))).thenReturn(1);
        when(customerDao.decreaseBalance(CUSTOMER_ID, BigDecimal.ZERO.setScale(6))).thenReturn(0);

        assertThat(customers.increaseBalance(CUSTOMER_ID, new BigDecimal("2.50000"))).isTrue();
        assertThat(customers.decreaseBalance(CUSTOMER_ID, BigDecimal.ZERO)).isFalse();

        verify(customerDao).increaseBalance(CUSTOMER_ID, new BigDecimal("2.500000"));
        verify(customerDao).decreaseBalance(CUSTOMER_ID, BigDecimal.ZERO.setScale(6));
    }

    @Test
    void balanceChangesRejectNegativeNullAndOverPrecisionAmountsBeforeCallingTheDao() {
        assertThatThrownBy(() -> customers.increaseBalance(CUSTOMER_ID, null))
                .isInstanceOf(InvalidArgumentException.class);
        assertThatThrownBy(() -> customers.increaseBalance(CUSTOMER_ID, new BigDecimal("-0.01")))
                .isInstanceOf(InvalidArgumentException.class);
        assertThatThrownBy(() -> customers.decreaseBalance(
                CUSTOMER_ID, new BigDecimal("1.0000001")))
                .isInstanceOf(InvalidArgumentException.class);

        verifyNoInteractions(customerDao);
    }

    @Test
    void adminBalanceAdditionLocksTheCustomerAndAppendsACompanyReward() {
        CustomerBo customer = customer();
        customer.setBalance(new BigDecimal("100.00"));
        doReturn(customer).when(customers).getCustomer(CUSTOMER_ID, true);
        when(customerDao.increaseBalance(CUSTOMER_ID, new BigDecimal("25.500000")))
                .thenReturn(1);
        when(customerLedgerService.append(any(CustomerLedgerBo.class))).thenReturn(true);

        customers.addBalance(balanceAdjustment("25.50000"));

        ArgumentCaptor<CustomerLedgerBo> ledger = ArgumentCaptor.forClass(CustomerLedgerBo.class);
        verify(customerLedgerService).append(ledger.capture());
        assertThat(ledger.getValue().getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(ledger.getValue().getAmount()).isEqualByComparingTo("25.50");
        assertThat(ledger.getValue().getDirection()).isEqualTo(LedgerDirection.INCOME);
        assertThat(ledger.getValue().getType()).isEqualTo(LedgerType.COMPANY_REWARD);
        assertThat(ledger.getValue().getRef()).matches("[0-9a-f]{32}");
        assertThat(ledger.getValue().getBalanceBefore()).isEqualByComparingTo("100.00");
        assertThat(ledger.getValue().getBalanceAfter()).isEqualByComparingTo("125.50");
    }

    @Test
    void adminBalanceAdjustmentAcceptsSeventeenIntegerDigits() {
        CustomerBo customer = customer();
        customer.setBalance(new BigDecimal("0.00"));
        BigDecimal maximumAmount = new BigDecimal("99999999999999999.990000");
        doReturn(customer).when(customers).getCustomer(CUSTOMER_ID, true);
        when(customerDao.increaseBalance(CUSTOMER_ID, maximumAmount)).thenReturn(1);
        when(customerLedgerService.append(any(CustomerLedgerBo.class))).thenReturn(true);

        customers.addBalance(balanceAdjustment("99999999999999999.99"));

        verify(customerDao).increaseBalance(CUSTOMER_ID, maximumAmount);
        verify(customerLedgerService).append(argThat(ledger ->
                ledger.getBalanceAfter().compareTo(maximumAmount) == 0));
    }

    @Test
    void adminBalanceDeductionAppendsAPenaltyAndRejectsInsufficientBalance() {
        CustomerBo customer = customer();
        customer.setBalance(new BigDecimal("100.00"));
        doReturn(customer).when(customers).getCustomer(CUSTOMER_ID, true);
        when(customerDao.decreaseBalance(CUSTOMER_ID, new BigDecimal("25.500000")))
                .thenReturn(1);
        when(customerLedgerService.append(any(CustomerLedgerBo.class))).thenReturn(true);

        customers.deductBalance(balanceAdjustment("25.50"));

        ArgumentCaptor<CustomerLedgerBo> ledger = ArgumentCaptor.forClass(CustomerLedgerBo.class);
        verify(customerLedgerService).append(ledger.capture());
        assertThat(ledger.getValue().getDirection()).isEqualTo(LedgerDirection.EXPENSE);
        assertThat(ledger.getValue().getType()).isEqualTo(LedgerType.PENALTY);
        assertThat(ledger.getValue().getBalanceBefore()).isEqualByComparingTo("100.00");
        assertThat(ledger.getValue().getBalanceAfter()).isEqualByComparingTo("74.50");

        customer.setBalance(new BigDecimal("20.00"));
        assertThatThrownBy(() -> customers.deductBalance(balanceAdjustment("25.50")))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The Customer balance is insufficient.");
        verify(customerDao, times(1))
                .decreaseBalance(CUSTOMER_ID, new BigDecimal("25.500000"));
        verify(customerLedgerService, times(1)).append(any(CustomerLedgerBo.class));
    }

    @Test
    void adminBalanceAdjustmentsRejectInvalidAmountsBeforeLockingTheCustomer() {
        assertThatThrownBy(() -> customers.addBalance(balanceAdjustment("0.00")))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a positive balance amount with at most 17 integer digits and at most two decimal places.");
        assertThatThrownBy(() -> customers.deductBalance(balanceAdjustment("1.001")))
                .isInstanceOf(InvalidArgumentException.class);
        assertThatThrownBy(() ->
                customers.addBalance(balanceAdjustment("999999999999999999.99")))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Enter a positive balance amount with at most 17 integer digits and at most two decimal places.");

        verify(customers, never()).getCustomer(any(), org.mockito.ArgumentMatchers.anyBoolean());
        verifyNoInteractions(customerDao, customerLedgerService);
    }

    @Test
    void registrationStopsAfterFiveInvitationCodeCollisions() {
        CustomerBo referrer = customer();
        referrer.setReferrerId(null);
        doReturn(null).when(customers)
                .getCustomerByPhone("234", "8051234567");
        doReturn(referrer).when(customers).getCustomerByInvitationCode("123456");
        doThrow(new DuplicateKeyException("invitation collision"))
                .when(customers).save(any(CustomerBo.class));
        when(userService.createUser()).thenReturn(99L);
        CustomerRegistrationDto registration = new CustomerRegistrationDto();
        registration.setDialCode("234");
        registration.setPhone("8051234567");
        registration.setPassword("Strong#456");
        registration.setInvitationCode("123456");

        assertThatThrownBy(() -> customers.register(registration))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage("Customer registration could not be completed.");

        verify(customers, times(5)).save(any(CustomerBo.class));
        verify(userService, never()).bindRole(any(), any());
        verify(teamCustomerService, never()).createRelationships(any(), any());
    }

    @Test
    void refreshAndLogoutDelegateToTheCustomerSessionManager() {
        when(customerSessions.resolveRefreshUserId("refresh")).thenReturn(USER_ID);
        doReturn(customer()).when(customers).getCustomerByUserId(USER_ID);
        when(customerSessions.refreshSession("refresh"))
                .thenReturn(SessionTokenPair.of("new-access", "refresh"));
        when(customerSessions.logout("refresh")).thenReturn(true);

        CustomerTokenVo token = customers.refresh("refresh");

        assertThat(token.getAccessToken()).isEqualTo("new-access");
        assertThat(token.getRefreshToken()).isEqualTo("refresh");
        customers.logout("refresh");
        verify(customerSessions).logout("refresh");
    }

    @Test
    void refreshAndLogoutRejectMissingOrInvalidRefreshTokens() {
        when(customerSessions.resolveRefreshUserId("invalid")).thenReturn(null);
        when(customerSessions.refreshSession("invalid")).thenReturn(null);
        when(customerSessions.logout("invalid")).thenReturn(false);

        assertThatThrownBy(() -> customers.refresh(" "))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Your login has expired. Please sign in again.");
        assertThatThrownBy(() -> customers.refresh("invalid"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Your login has expired. Please sign in again.");
        assertThatThrownBy(() -> customers.logout(null))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Unauthorized.");
        assertThatThrownBy(() -> customers.logout("invalid"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Unauthorized.");
    }

    @Test
    void getUserInfoReturnsOnlyCustomerContractFields() {
        CustomerBo customer = customer();
        String objectKey = "images/2026/08/05/customer.webp";
        customer.setAvatar(objectKey);
        customer.setPaymentPassword("payment-password-hash");
        when(customerContextService.findCurrentCustomer()).thenReturn(customer);
        RoleBo baseline = new RoleBo();
        baseline.setCode("customer");
        RoleBo extra = new RoleBo();
        extra.setCode("member");
        when(roleService.getRoles(USER_ID)).thenReturn(List.of(baseline, extra));

        CustomerInfoVo info = customers.getUserInfo();

        assertThat(info.getId()).isNull();
        assertThat(info.getUserId()).isNull();
        assertThat(info.getDialCode()).isEqualTo("234");
        assertThat(info.getPhone()).isEqualTo("8031234567");
        assertThat(info.getNickname()).isEqualTo("Customer");
        assertThat(info.getAvatar()).isEqualTo(objectKey);
        assertThat(info.getAvatarUrl()).isNull();
        assertThat(info.getInvitationCode()).isEqualTo("123456");
        assertThat(info.getPaymentPasswordSet()).isTrue();
        assertThat(info.getRoleCodes()).isNull();
        verify(presenceService).touch(customer);
    }

    private CustomerLoginDto login(String dialCode, String phone, String password) {
        CustomerLoginDto login = new CustomerLoginDto();
        login.setDialCode(dialCode);
        login.setPhone(phone);
        login.setPassword(password);
        return login;
    }

    private CustomerBalanceAdjustmentDto balanceAdjustment(String amount) {
        CustomerBalanceAdjustmentDto adjustment = new CustomerBalanceAdjustmentDto();
        adjustment.setCustomerId(CUSTOMER_ID);
        adjustment.setAmount(new BigDecimal(amount));
        return adjustment;
    }

    private CustomerBo customer() {
        CustomerBo customer = new CustomerBo();
        customer.setId(CUSTOMER_ID);
        customer.setUserId(USER_ID);
        customer.setCreateTime(Instant.parse("2026-01-02T03:04:05Z"));
        customer.setDialCode("234");
        customer.setPhone("8031234567");
        customer.setPassword(PASSWORD_ENCODER.encode("Strong#123"));
        customer.setNickname("Customer");
        customer.setInvitationCode("123456");
        customer.setStatus(true);
        return customer;
    }
}
