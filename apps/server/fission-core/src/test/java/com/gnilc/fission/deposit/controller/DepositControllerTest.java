package com.gnilc.fission.deposit.controller;

import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import com.gnilc.fission.deposit.entity.vo.DepositCatalogVo;
import com.gnilc.fission.deposit.entity.vo.DepositContinueVo;
import com.gnilc.fission.deposit.entity.vo.DepositDetailVo;
import com.gnilc.fission.deposit.entity.vo.DepositInitiateVo;
import com.gnilc.fission.deposit.entity.vo.DepositSummaryVo;
import com.gnilc.fission.deposit.entity.vo.DepositVo;
import com.gnilc.fission.deposit.service.DepositCatalogService;
import com.gnilc.fission.deposit.service.DepositService;
import com.gnilc.fission.payment.service.PaymentQueryService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DepositControllerTest {
    private final DepositCatalogService catalog = mock(DepositCatalogService.class);
    private final DepositService deposits = mock(DepositService.class);
    private MockMvc mvc;
    private static final String TRANSACTION_NO = "PT20260814010203004000000";
    private final PaymentQueryService queries = mock(PaymentQueryService.class);

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new DepositController(catalog, deposits, queries)).build();
    }

    @Test
    void catalogReturnsOnlyCustomerFacingAmountAndChannelFields() throws Exception {
        DepositCatalogVo.Channel channel = new DepositCatalogVo.Channel();
        channel.setId(11L);
        channel.setTitle("Mobile Pay");
        DepositCatalogVo.Amount amount = new DepositCatalogVo.Amount();
        amount.setAmount(new BigDecimal("3000.000000"));
        amount.setGift(new BigDecimal("200.000000"));
        amount.setChannels(List.of(channel));
        DepositCatalogVo response = new DepositCatalogVo();
        response.setAmounts(List.of(amount));
        when(catalog.getCatalog()).thenReturn(response);

        mvc.perform(post("/deposit/catalog"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.amounts[0].amount").value("3000.00"))
                .andExpect(jsonPath("$.data.amounts[0].channels[0].title")
                        .value("Mobile Pay"))
                .andExpect(jsonPath("$.data.amounts[0].channels[0].secret")
                        .doesNotExist());

        verify(catalog).getCatalog();
    }

    @Test
    void initiateDelegatesTheCustomerInputAndReturnsThePaymentResult() throws Exception {
        DepositInitiateVo result = new DepositInitiateVo();
        result.setTransactionNo("PT20260814010203004000000");
        result.setStatus(DepositStatus.PENDING);
        result.setCheckoutUrl("https://provider.test/pay/7");
        when(deposits.initiate(any())).thenReturn(result);

        mvc.perform(post("/deposit/initiate")
                        .contentType("application/json")
                        .content("""
                                {"amount":"3000.00","paymentChannelId":9,
                                 "redirectUrl":"https://mobile.example.test/fund/deposit"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.transactionNo")
                        .value("PT20260814010203004000000"))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.checkoutUrl")
                        .value("https://provider.test/pay/7"));

        verify(deposits).initiate(org.mockito.ArgumentMatchers.argThat(dto ->
                "3000.00".equals(dto.getAmount())
                        && dto.getPaymentChannelId() == 9L
                        && dto.getRedirectUrl().startsWith("https://mobile.example.test")));
    }

    @Test
    void historyDetailAndContinueUseTransactionIdWithoutProviderDiagnostics() throws Exception {
        DepositSummaryVo item = new DepositSummaryVo();
        item.setTransactionNo("PT20260814010203004000000");
        item.setPrincipal(new BigDecimal("3000.000000"));
        item.setStatus(DepositStatus.PENDING);
        item.setCanContinue(true);
        when(deposits.getSummaryPage(any())).thenReturn(new PageResult<>(List.of(item), 1, 10, 1));
        when(deposits.getSummary(item.getTransactionNo())).thenReturn(item);
        DepositContinueVo continueResult = new DepositContinueVo();
        continueResult.setCheckoutUrl("https://provider.test/pay/7");
        when(deposits.continuePayment(item.getTransactionNo())).thenReturn(continueResult);

        mvc.perform(post("/deposit/page")
                        .contentType("application/json")
                        .content("{\"status\":\"PENDING\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].transactionNo")
                        .value(item.getTransactionNo()))
                .andExpect(jsonPath("$.data.list[0].checkoutUrl").doesNotExist());
        mvc.perform(post("/deposit/info/{transactionNo}", item.getTransactionNo()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.canContinue").value(true))
                .andExpect(jsonPath("$.data.gateway").doesNotExist());
        mvc.perform(post("/deposit/continue/{transactionNo}", item.getTransactionNo()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.checkoutUrl")
                        .value("https://provider.test/pay/7"));
    }

    @Test
    void depositQueriesAndCompletionReturnTheirContracts() throws Exception {
        DepositVo row = new DepositVo();
        row.setTransactionNo(TRANSACTION_NO);
        when(deposits.getPage(any()))
                .thenReturn(new PageResult<>(List.of(row), 1, 10, 1));
        DepositDetailVo detail = new DepositDetailVo();
        detail.setTransactionNo(TRANSACTION_NO);
        detail.setPaymentTransactionId(9L);
        when(deposits.getDetail(TRANSACTION_NO)).thenReturn(detail);
        mvc.perform(post("/deposit-admin/page")
                        .contentType("application/json").content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].transactionNo")
                        .value(TRANSACTION_NO));
        mvc.perform(post("/deposit-admin/info/{transactionNo}", TRANSACTION_NO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentTransactionId").value(9))
                .andExpect(jsonPath("$.data.mchId").doesNotExist())
                .andExpect(jsonPath("$.data.endpoint").doesNotExist())
                .andExpect(jsonPath("$.data.secret").doesNotExist());
        mvc.perform(post("/deposit-admin/complete/{transactionNo}", TRANSACTION_NO)
                        .contentType("application/json")
                        .content("{\"providerAmount\":\"100.123456\","
                                + "\"reason\":\"Bank confirmation\"}"))
                .andExpect(status().isOk());
        verify(deposits).complete(
                org.mockito.ArgumentMatchers.eq(TRANSACTION_NO), any());
    }
}
