package com.gnilc.fission.customer.controller;

import com.gnilc.common.exception.AuthenticationFailedException;
import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.common.exception.UnauthorizedException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.entity.dto.CustomerLoginDto;
import com.gnilc.fission.customer.entity.dto.CustomerPaymentPasswordChangeDto;
import com.gnilc.fission.customer.entity.vo.CustomerInfoVo;
import com.gnilc.fission.customer.entity.vo.CustomerTokenVo;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.image.service.ImageService;
import com.gnilc.fission.image.support.ObjectKeyToUrlProcessor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CustomerControllerTest {
    private final CustomerService service = mock(CustomerService.class);
    private final CustomerPaymentPasswordService paymentPasswordService =
            mock(CustomerPaymentPasswordService.class);
    private final ImageService imageService = mock(ImageService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        I18nMessageService i18nMessageService = new I18nMessageService(source, "en-US");
        mvc = MockMvcBuilders.standaloneSetup(
                new CustomerController(service, paymentPasswordService))
                .setControllerAdvice(
                        new RestExceptionHandlingConfiguration.RestExceptionControllerAdvice(i18nMessageService),
                        new ObjectKeyToUrlProcessor(imageService))
                .build();
    }

    @Test
    void registrationAndLoginUsePhoneIdentityContracts() throws Exception {
        when(service.login(any(CustomerLoginDto.class)))
                .thenReturn(CustomerTokenVo.of("access", "refresh"));
        doThrow(new AuthenticationFailedException("Incorrect phone number or password."))
                .when(service).login(argThat(dto -> dto != null && dto.getPhone() == null));

        mvc.perform(post("/customer/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "dialCode":"234",
                                  "phone":"8031234567",
                                  "password":"Strong#123",
                                  "invitationCode":"123456"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.accessToken").doesNotExist());

        mvc.perform(post("/customer/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "dialCode":"234",
                                  "phone":"8031234567",
                                  "password":"secret"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").value("access"));

        mvc.perform(post("/customer/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(20001))
                .andExpect(jsonPath("$.error").value("Incorrect phone number or password."));
    }

    @Test
    void refreshAndLogoutReturnHttp401ForInvalidRefreshTokens() throws Exception {
        when(service.refresh("good")).thenReturn(CustomerTokenVo.of("new", "good"));
        when(service.refresh(null)).thenThrow(new UnauthorizedException(
                "Your login has expired. Please sign in again."));
        doThrow(new UnauthorizedException("Unauthorized."))
                .when(service).logout(null);

        mvc.perform(post("/customer/refresh").header("X-Refresh-Token", "good"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").value("new"));
        mvc.perform(post("/customer/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(20002));
        mvc.perform(post("/customer/logout").header("X-Refresh-Token", "good"))
                .andExpect(status().isOk());
        mvc.perform(post("/customer/logout"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(20002));
    }

    @Test
    void userInfoReturnsTheCustomerContract() throws Exception {
        CustomerInfoVo customer = new CustomerInfoVo();
        customer.setId(7L);
        customer.setUserId(8L);
        customer.setDialCode("234");
        customer.setPhone("8031234567");
        customer.setNickname("Customer");
        customer.setAvatar("images/2026/08/05/customer.webp");
        customer.setRoleCodes(List.of("customer"));
        when(imageService.getUrl("images/2026/08/05/customer.webp"))
                .thenReturn("https://images.example.test/images/2026/08/05/customer.webp");
        when(service.getUserInfo()).thenReturn(customer);

        mvc.perform(get("/customer/user-info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").doesNotExist())
                .andExpect(jsonPath("$.data.dialCode").value("234"))
                .andExpect(jsonPath("$.data.phone").value("8031234567"))
                .andExpect(jsonPath("$.data.username").doesNotExist())
                .andExpect(jsonPath("$.data.avatar")
                        .value("images/2026/08/05/customer.webp"))
                .andExpect(jsonPath("$.data.avatarUrl")
                        .value("https://images.example.test/images/2026/08/05/customer.webp"))
                .andExpect(jsonPath("$.data.roleCodes").doesNotExist())
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.status").doesNotExist());
    }

    /** Customer 支付密码修改路由绑定独立操作 DTO。 */
    @Test
    void paymentPasswordUpdateUsesDedicatedChangeDto() throws Exception {
        mvc.perform(post("/customer/payment-password/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"123456","newPassword":"654321"}
                                """))
                .andExpect(status().isOk());

        verify(paymentPasswordService).changePaymentPassword(
                argThat((CustomerPaymentPasswordChangeDto dto) ->
                "123456".equals(dto.getCurrentPassword())
                        && "654321".equals(dto.getNewPassword())));
    }
}
