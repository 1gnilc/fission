package com.gnilc.fission.customer.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.common.config.LongNumberJacksonConfiguration;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.fission.customer.entity.vo.CustomerDetailVo;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.support.ControllerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Customer Administration 传输合同测试。 */
class CustomerAdministrationControllerTest {
    private final CustomerService customerService = mock(CustomerService.class);
    private final CustomerPaymentPasswordService paymentPasswordService =
            mock(CustomerPaymentPasswordService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        new LongNumberJacksonConfiguration().longNumberJacksonCustomizer().customize(builder);
        ObjectMapper objectMapper = builder.build();
        mvc = MockMvcBuilders.standaloneSetup(new CustomerAdministrationController(
                        customerService, paymentPasswordService))
                .setControllerAdvice(ControllerTestSupport.exceptionAdvice())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .build();
    }

    @Test
    void administrationRoutesUseDedicatedResponseAndWriteTypes() throws Exception {
        CustomerDetailVo customer = new CustomerDetailVo();
        customer.setId(7L);
        customer.setDailyEarningRateOverride(new java.math.BigDecimal("12.50"));
        when(customerService.getCustomerInfo(7L)).thenReturn(customer);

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

        verify(customerService).getCustomerInfo(7L);
        verify(customerService).updateDailyEarningRateOverride(argThat(dto ->
                Long.valueOf(7L).equals(dto.getCustomerId())
                        && "8.25".equals(dto.getDailyEarningRateOverride())));
        verify(customerService).replacePassword(argThat(dto ->
                Long.valueOf(7L).equals(dto.getCustomerId())
                        && "Replaced#456".equals(dto.getNewPassword())));
        verify(paymentPasswordService).resetPaymentPassword(argThat(dto ->
                Long.valueOf(7L).equals(dto.getCustomerId())));
        verify(customerService).updateStatus(argThat(dto ->
                Long.valueOf(7L).equals(dto.getCustomerId())
                        && Boolean.FALSE.equals(dto.getStatus())));
        verify(customerService).updateRealCustomer(argThat(dto ->
                Long.valueOf(7L).equals(dto.getCustomerId())
                        && Boolean.FALSE.equals(dto.getRealCustomer())));
        verify(customerService).addBalance(argThat(dto ->
                Long.valueOf(7L).equals(dto.getCustomerId())
                        && dto.getAmount().compareTo(new java.math.BigDecimal("25.50")) == 0));
        verify(customerService).deductBalance(argThat(dto ->
                Long.valueOf(7L).equals(dto.getCustomerId())
                        && dto.getAmount().compareTo(new java.math.BigDecimal("5.25")) == 0));
    }

    @Test
    void malformedAndBusinessInvalidRealCustomerUpdatesUseTheErrorEnvelope()
            throws Exception {
        mvc.perform(post("/customer/real-customer/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        org.mockito.Mockito.doThrow(new InvalidArgumentException("classification required"))
                .when(customerService).updateRealCustomer(any());
        mvc.perform(post("/customer/real-customer/update")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":7}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.error").value("classification required"));
    }
}
