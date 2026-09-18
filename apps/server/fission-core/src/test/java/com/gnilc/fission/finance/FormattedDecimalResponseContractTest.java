package com.gnilc.fission.finance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.fission.customer.entity.vo.CustomerInfoVo;
import com.gnilc.fission.deposit.entity.vo.DepositVo;
import com.gnilc.fission.finance.entity.vo.CustomerLedgerSummaryVo;
import com.gnilc.fission.market.entity.vo.ProductVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalSummaryVo;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalConfigVo;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 验证金额、费率及集合元素的 JSON 十进制字符串契约，不通过序列化执行业务舍入。 */
class FormattedDecimalResponseContractTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void formatsAmountsAndRatesAsDecimalStrings()
            throws Exception {
        CustomerInfoVo customer = new CustomerInfoVo();
        customer.setBalance(new BigDecimal("100.000000"));
        customer.setDepositTotal(new BigDecimal("100.120000"));
        customer.setWithdrawTotal(new BigDecimal("0.000000"));
        ProductVo product = new ProductVo();
        product.setAmount(new BigDecimal("3000.100000"));
        product.setDailyEarningRate(new BigDecimal("1.00000"));

        JsonNode customerJson = objectMapper.valueToTree(customer);
        JsonNode productJson = objectMapper.valueToTree(product);
        assertThat(productJson.path("dailyEarningRate").isTextual()).isTrue();

        assertThat(customerJson.path("balance").asText()).isEqualTo("100.00");
        assertThat(customerJson.path("depositTotal").asText())
                .isEqualTo("100.12");
        assertThat(customerJson.path("withdrawTotal").asText())
                .isEqualTo("0.00");
        assertThat(productJson.path("amount").asText()).isEqualTo("3000.10");
        assertThat(productJson.path("dailyEarningRate").asText())
                .isEqualTo("1.00");
    }

    @Test
    void formatsDepositProjectionAmountsThroughTheSameJsonContract()
            throws Exception {
        DepositVo deposit = new DepositVo();
        deposit.setPrincipal(new BigDecimal("100.000000"));
        deposit.setGift(new BigDecimal("5.100000"));
        deposit.setPaidAmount(new BigDecimal("100.120000"));
        deposit.setCredit(new BigDecimal("105.220000"));

        JsonNode json = objectMapper.valueToTree(deposit);

        assertThat(json.path("principal").asText()).isEqualTo("100.00");
        assertThat(json.path("gift").asText()).isEqualTo("5.10");
        assertThat(json.path("paidAmount").asText()).isEqualTo("100.12");
        assertThat(json.path("credit").asText()).isEqualTo("105.22");
    }

    @Test
    void formatsLedgerAmountsAndBalanceEvidence() throws Exception {
        CustomerLedgerSummaryVo ledger = new CustomerLedgerSummaryVo();
        ledger.setAmount(new BigDecimal("12.500000"));
        ledger.setBalanceBefore(new BigDecimal("100.000000"));
        ledger.setBalanceAfter(new BigDecimal("112.500000"));

        JsonNode json = objectMapper.valueToTree(ledger);

        assertThat(json.path("amount").asText()).isEqualTo("12.50");
        assertThat(json.path("balanceBefore").asText()).isEqualTo("100.00");
        assertThat(json.path("balanceAfter").asText()).isEqualTo("112.50");
    }

    @Test
    void formatsWholeUnitWithdrawalAmountsWithTwoFractionDigits()
            throws Exception {
        WithdrawalSummaryVo withdrawal = new WithdrawalSummaryVo();
        withdrawal.setAmount(new BigDecimal("3000.000000"));
        withdrawal.setFee(new BigDecimal("750.000000"));
        withdrawal.setNetAmount(new BigDecimal("2250.000000"));

        JsonNode json = objectMapper.valueToTree(withdrawal);

        assertThat(json.path("amount").asText()).isEqualTo("3000.00");
        assertThat(json.path("fee").asText()).isEqualTo("750.00");
        assertThat(json.path("netAmount").asText()).isEqualTo("2250.00");
    }

    @Test
    void formatsDecimalElementsInsideResponseCollections() {
        WithdrawalConfigVo config = new WithdrawalConfigVo();
        config.setAmounts(List.of(
                new BigDecimal("1000.000000"),
                new BigDecimal("2000.000000")));

        JsonNode json = objectMapper.valueToTree(config);

        assertThat(json.path("amounts").get(0).asText()).isEqualTo("1000.00");
        assertThat(json.path("amounts").get(1).asText())
                .isEqualTo("2000.00");
    }
}
