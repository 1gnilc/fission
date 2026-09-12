package com.gnilc.fission.customer.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.common.config.LongNumberJacksonConfiguration;
import com.gnilc.fission.customer.entity.dto.CustomerLoginDto;
import com.gnilc.fission.customer.entity.dto.CustomerPaymentPasswordChangeDto;
import com.gnilc.fission.customer.entity.vo.CustomerDetailVo;
import com.gnilc.fission.customer.entity.vo.CustomerInfoVo;
import com.gnilc.fission.customer.entity.vo.CustomerTokenVo;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.image.service.ImageService;
import com.gnilc.fission.image.support.ObjectKeyToUrlProcessor;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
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
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        new LongNumberJacksonConfiguration().longNumberJacksonCustomizer().customize(builder);
        ObjectMapper objectMapper = builder.build();
        mvc = MockMvcBuilders.standaloneSetup(new CustomerController(service, paymentPasswordService))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .setControllerAdvice(new ObjectKeyToUrlProcessor(imageService))
                .build();
    }

    @Test
    void registrationAndLoginUsePhoneIdentityContracts() throws Exception {
        when(service.login(any(CustomerLoginDto.class)))
                .thenReturn(CustomerTokenVo.of("access", "refresh"));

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
    }

    @Test
    void refreshAndLogoutUseTheRefreshTokenHeader() throws Exception {
        when(service.refresh("good")).thenReturn(CustomerTokenVo.of("new", "good"));

        mvc.perform(post("/customer/refresh").header("X-Refresh-Token", "good"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").value("new"));
        mvc.perform(post("/customer/logout").header("X-Refresh-Token", "good"))
                .andExpect(status().isOk());
        verify(service).logout("good");
    }

    @Test
    void userInfoReturnsTheCustomerContract() throws Exception {
        CustomerInfoVo customer = new CustomerInfoVo();
        customer.setId(7L);
        customer.setUserId(8L);
        customer.setDialCode("234");
        customer.setPhone("8031234567");
        customer.setNickname("Customer");
        customer.setAvatarObjectKey("images/2026/08/05/customer.webp");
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
                .andExpect(jsonPath("$.data.avatarObjectKey")
                        .value("images/2026/08/05/customer.webp"))
                .andExpect(jsonPath("$.data.avatarUrl")
                        .value("https://images.example.test/images/2026/08/05/customer.webp"))
                .andExpect(jsonPath("$.data.roleCodes").doesNotExist())
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.status").doesNotExist());
    }

    @Test
    void missingRateOverrideRemainsExplicitNullWhileOptionalFieldsAreOmitted() throws Exception {
        CustomerDetailVo customer = new CustomerDetailVo();
        customer.setId(7L);
        when(service.getCustomerInfo(7L)).thenReturn(customer);

        mvc.perform(get("/customer/info/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dailyEarningRateOverride").hasJsonPath())
                .andExpect(jsonPath("$.data.dailyEarningRateOverride").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.data.email").doesNotHaveJsonPath());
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

    @Test
    void selectedCustomerOperationsUseTheirResponseAndWriteContracts() throws Exception {
        CustomerDetailVo customer = new CustomerDetailVo();
        customer.setId(7L);
        customer.setDailyEarningRateOverride(new java.math.BigDecimal("12.5"));
        when(service.getCustomerInfo(7L)).thenReturn(customer);

        mvc.perform(get("/customer/info/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("7"))
                .andExpect(jsonPath("$.data.dailyEarningRateOverride").value("12.50"));
        mvc.perform(post("/customer/daily-earning-rate/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":7,"dailyEarningRateOverride":"8.25"}
                                """))
                .andExpect(status().isOk());
        mvc.perform(post("/customer/password/replace")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":7,"newPassword":"Replaced#456"}
                                """))
                .andExpect(status().isOk());
        mvc.perform(post("/customer/payment-password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":7}"))
                .andExpect(status().isOk());
        mvc.perform(post("/customer/status/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":7,\"status\":false}"))
                .andExpect(status().isOk());
        mvc.perform(post("/customer/real-customer/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":7,\"realCustomer\":false}"))
                .andExpect(status().isOk());
        mvc.perform(post("/customer/balance/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":7,\"amount\":\"25.50\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/customer/balance/deduct")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":7,\"amount\":\"5.25\"}"))
                .andExpect(status().isOk());

        verify(service).getCustomerInfo(7L);
        verify(service).updateDailyEarningRateOverride(argThat(dto ->
                Long.valueOf(7L).equals(dto.getCustomerId())
                        && "8.25".equals(dto.getDailyEarningRateOverride())));
        verify(service).replacePassword(argThat(dto ->
                Long.valueOf(7L).equals(dto.getCustomerId())
                        && "Replaced#456".equals(dto.getNewPassword())));
        verify(paymentPasswordService).resetPaymentPassword(argThat(dto ->
                Long.valueOf(7L).equals(dto.getCustomerId())));
        verify(service).updateStatus(argThat(dto ->
                Long.valueOf(7L).equals(dto.getCustomerId())
                        && Boolean.FALSE.equals(dto.getStatus())));
        verify(service).updateRealCustomer(argThat(dto ->
                Long.valueOf(7L).equals(dto.getCustomerId())
                        && Boolean.FALSE.equals(dto.getRealCustomer())));
        verify(service).addBalance(argThat(dto ->
                Long.valueOf(7L).equals(dto.getCustomerId())
                        && dto.getAmount().compareTo(new java.math.BigDecimal("25.50")) == 0));
        verify(service).deductBalance(argThat(dto ->
                Long.valueOf(7L).equals(dto.getCustomerId())
                        && dto.getAmount().compareTo(new java.math.BigDecimal("5.25")) == 0));
    }
}
