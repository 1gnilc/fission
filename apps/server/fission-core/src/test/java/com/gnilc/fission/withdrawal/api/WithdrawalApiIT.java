package com.gnilc.fission.withdrawal.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestSupport;
import com.gnilc.fission.payment.strategy.provider.mchmd5.MchMd5Signer;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.fission.support.PaymentProviderTestHttpClient;
import com.gnilc.test.annotation.ApiTest;
import com.sun.net.httpserver.HttpServer;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.net.URI;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static com.gnilc.fission.admin.support.AdminApiTestConfiguration.grantDefaultAdminRoles;
import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.doReturn;

@ApiTest
@Import({AdminApiTestConfiguration.class, RestExceptionHandlingConfiguration.class,
        PaymentProviderTestHttpClient.Configuration.class})
@ContextConfiguration(
        classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
@TestPropertySource(properties =
        "app.payment.callback-base-url=https://api.example.test")
class WithdrawalApiIT extends AdminApiTestSupport {
    private static final String CUSTOMER_PHONE = "8031234567";
    private static final String PAYMENT_PASSWORD = "123456";
    private static final String MCH_ID = "test-merchant";
    private static final String PROVIDER_CHANNEL_CODE = "520";
    private static final String PROVIDER_BANK_CODE = "NGR044";
    private static final String COLLECTION_SECRET = "collection-test-secret";
    private static final String TRANSFER_SECRET = "transfer-test-secret";
    private static final String PROVIDER_TRANSACTION_NO = "NEK-TRANSFER-1";

    @SpyBean private Clock clock;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PaymentProviderTestHttpClient providerHttp;
    @Autowired private MchMd5Signer signer;
    @Autowired private ObjectMapper objectMapper;

    private final AtomicReference<Map<String, String>> transferRequest =
            new AtomicReference<>();
    private final AtomicReference<byte[]> providerRequestBody =
            new AtomicReference<>();
    private HttpServer provider;
    private String customerToken;
    private Long paymentBankId;
    private Long paymentChannelId;
    private Long otherPaymentChannelId;
    private Long customerId;

    @BeforeEach
    void configureCustomerAndAccount() throws Exception {
        grantDefaultAdminRoles(
                jdbc,
                "finance:withdrawal:review",
                "finance:withdrawal:execute",
                "setting:payment-withdrawal:manage");
        startProvider();
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    del, create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id, collection_secret, transfer_secret, enabled
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'NekPay API Channel', 'nekpay', ?, ?, ?, ?, ?, 1
                )
                """, PROVIDER_CHANNEL_CODE, PROVIDER_CHANNEL_CODE, MCH_ID, COLLECTION_SECRET, TRANSFER_SECRET);
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    del, create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id, collection_secret, transfer_secret, enabled
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'Other NekPay Channel', 'nekpay', '523', '523', ?, ?, ?, 1
                )
                """, MCH_ID, COLLECTION_SECRET, TRANSFER_SECRET);
        paymentChannelId = jdbc.queryForObject(
                "SELECT id FROM nv_payment_channel WHERE title = ?",
                Long.class,
                "NekPay API Channel");
        otherPaymentChannelId = jdbc.queryForObject(
                "SELECT id FROM nv_payment_channel WHERE title = ?",
                Long.class,
                "Other NekPay Channel");
        paymentBankId = insertPaymentBank(
                "Access Bank", "ACCESSBANK", PROVIDER_BANK_CODE);
        customerToken = loginCustomer(CUSTOMER_PHONE, "Strong#123");
        customerId = jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE phone = ?",
                Long.class,
                CUSTOMER_PHONE);
        jdbc.update("""
                UPDATE nv_customer
                   SET balance = 2000.00,
                       ever_purchased_product = 1
                 WHERE id = ?
                """, customerId);
        jdbc.update("""
                UPDATE nv_setting
                   SET value = CASE name
                       WHEN 'WITHDRAWAL_FEE_RATE' THEN '1.00'
                       WHEN 'WITHDRAWAL_SUBMISSION_WINDOW_ENABLED' THEN 'false'
                       ELSE value
                   END
                 WHERE name IN (
                     'WITHDRAWAL_FEE_RATE',
                     'WITHDRAWAL_SUBMISSION_WINDOW_ENABLED'
                 )
                """);
        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of("newPassword", PAYMENT_PASSWORD))
                .post("/api/customer/payment-password/update")
                .then().statusCode(200).body("code", equalTo(0));

        Object paymentBankIdValue = given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20))
                .post("/api/payment-bank/enabled/page")
                .then().statusCode(200)
                .body("data.list.size()", org.hamcrest.Matchers.greaterThan(0))
                .body("data.list[0].name", equalTo("Access Bank"))
                .body("data.list[0].symbol", nullValue())
                .body("data.list[0].providerBankCodes", nullValue())
                .extract().path("data.list[0].id");
        assertThat(Long.valueOf(paymentBankIdValue.toString()))
                .isEqualTo(paymentBankId);
        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "accountHolder", "API Customer",
                        "dialCode", "234",
                        "phone", "8098765432",
                        "accountNumber", "1000000099",
                        "paymentBankId", paymentBankId,
                        "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal-account/bind")
                .then().statusCode(200)
                .body("code", equalTo(0));
    }

    @AfterEach
    void stopProvider() {
        if (provider != null) {
            provider.stop(0);
        }
    }

    @Test
    void removingLastCodeExplainsUnavailableAccountAndRejectsNewWithdrawalWithoutHold() {
        jdbc.update("DELETE FROM nv_payment_provider_bank_code WHERE payment_bank_id=?", paymentBankId);
        String reason = "The bank linked to your withdrawal account currently does not support withdrawals. Contact your account manager to update the account.";
        given().header("Authorization", bearer(customerToken))
                .post("/api/withdrawal-account/query").then().statusCode(200)
                .body("data.bankName", equalTo("Access Bank"))
                .body("data.available", equalTo(false))
                .body("data.unavailableReason", equalTo(reason));
        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON).body(Map.of("currentPage", 1, "pageSize", 20))
                .post("/api/payment-bank/enabled/page").then().statusCode(200)
                .body("data.totalCount", equalTo(0));
        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of("amount", "1000", "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal/submit").then().statusCode(200)
                .body("code", equalTo(10002)).body("message", equalTo(reason));
        assertThat(customerBalance()).isEqualByComparingTo("2000.00");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_withdrawal", Integer.class)).isZero();
        // Exercise the real binding boundary with the same unsupported bank.
        jdbc.update("DELETE FROM nv_withdrawal_account WHERE customer_id=?", customerId);
        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of("accountHolder", "API Customer", "dialCode", "234", "phone", "8098765432",
                        "accountNumber", "1000000099", "paymentBankId", paymentBankId,
                        "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal-account/bind").then().statusCode(200)
                .body("code", equalTo(10002))
                .body("message", equalTo("The selected bank currently does not support withdrawals. Select another bank."));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_withdrawal_account", Integer.class)).isZero();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void noEnabledCompatibleChannelRejectsSubmissionWithoutHoldingBalance(
            boolean unrelatedChannelEnabled) {
        jdbc.update("UPDATE nv_payment_channel SET enabled=0");
        if (unrelatedChannelEnabled) {
            jdbc.update("UPDATE nv_payment_channel SET provider='watchpay', enabled=1 WHERE id=?",
                    otherPaymentChannelId);
        }
        String reason = "The bank linked to your withdrawal account currently does not support withdrawals. Contact your account manager to update the account.";
        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of("amount", "1000", "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal/submit").then().statusCode(200)
                .body("code", equalTo(10002)).body("message", equalTo(reason));
        assertThat(customerBalance()).isEqualByComparingTo("2000.00");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_withdrawal", Integer.class)).isZero();
        given().header("Authorization", bearer(customerToken))
                .post("/api/withdrawal-account/query").then().statusCode(200)
                .body("data.available", equalTo(false))
                .body("data.unavailableReason", equalTo(reason));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void noEnabledCompatibleChannelRejectsBinding(boolean unrelatedChannelEnabled) {
        jdbc.update("UPDATE nv_payment_channel SET enabled=0");
        if (unrelatedChannelEnabled) {
            jdbc.update("UPDATE nv_payment_channel SET provider='watchpay', enabled=1 WHERE id=?",
                    otherPaymentChannelId);
        }
        jdbc.update("DELETE FROM nv_withdrawal_account WHERE customer_id=?", customerId);
        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of("accountHolder", "API Customer", "dialCode", "234", "phone", "8098765432",
                        "accountNumber", "1000000099", "paymentBankId", paymentBankId,
                        "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal-account/bind").then().statusCode(200)
                .body("code", equalTo(10002))
                .body("message", equalTo("The selected bank currently does not support withdrawals. Select another bank."));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_withdrawal_account", Integer.class)).isZero();
        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON).body(Map.of("currentPage", 1, "pageSize", 20))
                .post("/api/payment-bank/enabled/page").then().statusCode(200)
                .body("data.totalCount", equalTo(0));
    }

    @Test
    void oneCompatibleEnabledChannelAllowsBindingAndWithdrawal() {
        jdbc.update("UPDATE nv_payment_channel SET enabled=0 WHERE id=?", otherPaymentChannelId);
        jdbc.update("DELETE FROM nv_withdrawal_account WHERE customer_id=?", customerId);
        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of("accountHolder", "API Customer", "dialCode", "234", "phone", "8098765432",
                        "accountNumber", "1000000099", "paymentBankId", paymentBankId,
                        "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal-account/bind").then().statusCode(200)
                .body("code", equalTo(0));
        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of("amount", "1000", "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal/submit").then().statusCode(200)
                .body("code", equalTo(0));
        assertThat(customerBalance()).isEqualByComparingTo("1000.00");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_withdrawal", Integer.class)).isEqualTo(1);
    }

    @Test
    void adminWithdrawalReadsReflectCurrentCompatibleEnabledChannelsWithoutChangingTheHold() {
        long withdrawalId = given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of("amount", "1000", "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal/submit").then().statusCode(200)
                .body("code", equalTo(0)).extract().jsonPath().getLong("data.id");
        String auth = bearer(loginAsDefaultAdmin().getAccessToken());
        given().header("Authorization", auth)
                .post("/api/withdrawal-admin/approve/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(0));

        for (int step = 0; step < 4; step++) {
            if (step == 1) jdbc.update("UPDATE nv_payment_channel SET enabled=0");
            if (step == 2) jdbc.update(
                    "UPDATE nv_payment_channel SET provider='watchpay', enabled=1 WHERE id=?",
                    otherPaymentChannelId);
            if (step == 3) jdbc.update(
                    "UPDATE nv_payment_channel SET enabled=1 WHERE id=?", paymentChannelId);
            boolean available = step == 0 || step == 3;
            given().header("Authorization", auth).contentType(ContentType.JSON)
                    .body(Map.of("currentPage", 1, "pageSize", 20))
                    .post("/api/withdrawal-admin/page").then().statusCode(200)
                    .body("code", equalTo(0))
                    .body("data.list[0].transferChannelAvailable", equalTo(available))
                    .body("data.list[0].status", equalTo("APPROVED"));
            given().header("Authorization", auth)
                    .post("/api/withdrawal-admin/info/{id}", withdrawalId)
                    .then().statusCode(200).body("code", equalTo(0))
                    .body("data.transferChannelAvailable", equalTo(available));
        }
        assertThat(customerBalance()).isEqualByComparingTo("1000.00");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_payment_transaction", Integer.class)).isZero();
    }

    @Test
    void customerCannotReplaceABoundWithdrawalAccount() {
        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "accountHolder", "API Customer",
                        "dialCode", "234",
                        "phone", "8098765432",
                        "accountNumber", "2000000099",
                        "paymentBankId", paymentBankId,
                        "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal-account/bind")
                .then().statusCode(200)
                .body("code", equalTo(10002));

        given().header("Authorization", bearer(customerToken))
                .post("/api/withdrawal-account/query")
                .then().statusCode(200)
                .body("data.accountNumber", equalTo("1000000099"))
                .body("data.dialCode", equalTo("234"))
                .body("data.phone", equalTo("8098765432"))
                .body("data.paymentBankId", equalTo(paymentBankId.toString()))
                .body("data.bankName", equalTo("Access Bank"));
    }

    @Test
    void fractionalWithdrawalAmountIsRejectedBeforeHoldingBalance() {
        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "amount", "1000.01",
                        "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal/submit")
                .then().statusCode(200)
                .body("code", equalTo(10001));

        assertThat(customerBalance()).isEqualByComparingTo("2000.00");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_withdrawal WHERE customer_id = ?",
                Integer.class,
                customerId)).isZero();
    }

    @Test
    void pendingCountIncludesOnlyReviewAndTransferInProgressWithdrawals() {
        jdbc.update("""
                INSERT INTO nv_withdrawal (
                    create_time, customer_id, payment_bank_id,
                    account_holder, account_number, bank_name,
                    amount, fee, net_amount, status, termination_reason
                ) VALUES
                    (UTC_TIMESTAMP(6), ?, ?, 'API Customer', '1000000099',
                     'Access Bank', 1000.00, 10.00, 990.00, 'PENDING', NULL),
                    (UTC_TIMESTAMP(6), ?, ?, 'API Customer', '1000000099',
                     'Access Bank', 1000.00, 10.00, 990.00, 'APPROVED', NULL),
                    (UTC_TIMESTAMP(6), ?, ?, 'API Customer', '1000000099',
                     'Access Bank', 1000.00, 10.00, 990.00,
                     'TRANSFER_INITIATING', NULL),
                    (UTC_TIMESTAMP(6), ?, ?, 'API Customer', '1000000099',
                     'Access Bank', 1000.00, 10.00, 990.00, 'TRANSFERRING', NULL),
                    (UTC_TIMESTAMP(6), ?, ?, 'API Customer', '1000000099',
                     'Access Bank', 1000.00, 10.00, 990.00,
                     'TRANSFER_RETRY_PENDING', NULL),
                    (UTC_TIMESTAMP(6), ?, ?, 'API Customer', '1000000099',
                     'Access Bank', 1000.00, 10.00, 990.00, 'REJECTED', NULL),
                    (UTC_TIMESTAMP(6), ?, ?, 'API Customer', '1000000099',
                     'Access Bank', 1000.00, 10.00, 990.00, 'PAID', NULL),
                    (UTC_TIMESTAMP(6), ?, ?, 'API Customer', '1000000099',
                     'Access Bank', 1000.00, 10.00, 990.00,
                     'TRANSFER_FAILED', 'Test termination')
                """,
                customerId, paymentBankId,
                customerId, paymentBankId,
                customerId, paymentBankId,
                customerId, paymentBankId,
                customerId, paymentBankId,
                customerId, paymentBankId,
                customerId, paymentBankId,
                customerId, paymentBankId);
        TokenPair admin = loginAsDefaultAdmin();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .post("/api/withdrawal-admin/pending-count")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.count", equalTo("5"));

        TokenPair limited = loginAsLimitedAdmin();
        given().header("Authorization", bearer(limited.getAccessToken()))
                .contentType(ContentType.JSON)
                .post("/api/withdrawal-admin/pending-count")
                .then().statusCode(403);
    }

    @Test
    void anExpiredProductPurchaseStillQualifiesTheCustomerToWithdraw() {
        jdbc.update("""
                UPDATE nv_customer
                   SET ever_purchased_product = 0
                 WHERE id = ?
                """, customerId);

        given().header("Authorization", bearer(customerToken))
                .header("Accept-Language", "zh-CN")
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "amount", "1000.00",
                        "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal/submit")
                .then().statusCode(200)
                .body("code", equalTo(10002))
                .body("error", equalTo("购买收益产品后才能提现。"));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_withdrawal WHERE customer_id = ?",
                Integer.class,
                customerId)).isZero();

        Long productId = insertProductForWithdrawalEligibility();
        Object orderId = given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "productId", productId,
                        "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/market/order/purchase")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .extract().path("data.id");
        jdbc.update("""
                UPDATE nv_customer_product_order
                   SET start_time = UTC_TIMESTAMP(6) - INTERVAL 2 DAY,
                       end_time = UTC_TIMESTAMP(6) - INTERVAL 1 DAY
                 WHERE id = ?
                """, Long.valueOf(orderId.toString()));

        submitWithdrawal();
    }

    @Test
    void withdrawalMovesFromHoldThroughNekPayTransferCallbackToPaid() {
        given().header("Authorization", bearer(customerToken))
                .post("/api/withdrawal/config")
                .then().statusCode(200)
                .body("data.feeRate", equalTo("1.00"))
                .body("data.submissionAllowed", equalTo(true))
                .body("data.amounts[0]", equalTo("1000.00"));

        Long withdrawalId = submitWithdrawal();
        assertThat(customerBalance()).isEqualByComparingTo("1000.00");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_ledger WHERE customer_id = ? "
                        + "AND type = 'WITHDRAWAL_HOLD' AND ref = ?",
                Integer.class,
                customerId,
                withdrawalId.toString())).isEqualTo(1);

        TokenPair admin = loginAsDefaultAdmin();
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/withdrawal-admin/approve/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("remark", "Bank transfer confirmed"))
                .post("/api/withdrawal-admin/remark/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/withdrawal-admin/transfer-channels/{id}", withdrawalId)
                .then().statusCode(200)
                .body("data.size()", equalTo(2))
                .body("data[0].id", equalTo(paymentChannelId.toString()))
                .body("data[1].id", equalTo(otherPaymentChannelId.toString()));
        Response initiation = given()
                .header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("paymentChannelId", otherPaymentChannelId))
                .post("/api/withdrawal-admin/initiate-transfer/{id}", withdrawalId)
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.providerTransactionNo",
                        equalTo("NEK-TRANSFER-1"))
                .extract().response();
        String transactionNo = initiation.path("data.transactionNo");
        Map<String, String> initiated = transferRequest.get();

        assertThat(initiated)
                .containsEntry("mch_id", MCH_ID)
                .containsEntry("mch_transferId", transactionNo)
                .containsEntry("transfer_amount", "990")
                .containsEntry("bank_code", PROVIDER_BANK_CODE)
                .containsEntry("receive_name", "API Customer")
                .containsEntry("receive_account", "1000000099")
                .containsEntry("back_url",
                        "https://api.example.test/provider-callback/transfer/"
                                + transactionNo);
        assertThat(signer.verify(
                initiated, TRANSFER_SECRET, initiated.get("sign"))).isTrue();
        Long paymentTransactionId = jdbc.queryForObject("""
                SELECT id FROM nv_payment_transaction
                 WHERE type = 'WITHDRAWAL' AND ref_id = ?
                """, Long.class, withdrawalId);
        assertThat(jdbc.queryForObject("""
                SELECT provider_bank_code FROM nv_payment_transaction
                 WHERE id = ?
                """, String.class, paymentTransactionId))
                .isEqualTo(PROVIDER_BANK_CODE);
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/payment-transaction/data/{id}", paymentTransactionId)
                .then().statusCode(200)
                .header("Cache-Control",
                        "no-store, no-cache, must-revalidate, max-age=0")
                .body("data.requestData", equalTo(
                        new String(
                                providerRequestBody.get(),
                                StandardCharsets.UTF_8)))
                .body("data.requestData", org.hamcrest.Matchers.containsString(
                        "receive_account=1000000099"))
                .body("data.requestData", org.hamcrest.Matchers.containsString(
                        "sign="))
                .body("data.responseData", org.hamcrest.Matchers.containsString(
                        "\"respCode\":\"SUCCESS\""));
        given().queryParams(transferCallback(transactionNo, initiated, "1"))
                .get("/api/provider-callback/transfer/{transactionNo}", transactionNo)
                .then().statusCode(200).body(equalTo("success"));

        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20))
                .post("/api/withdrawal/page")
                .then().statusCode(200)
                .body("data.totalCount", equalTo(1))
                .body("data.list[0].id", equalTo(withdrawalId.toString()))
                .body("data.list[0].amount", equalTo("1000.00"))
                .body("data.list[0].fee", equalTo("10.00"))
                .body("data.list[0].netAmount", equalTo("990.00"))
                .body("data.list[0].status", equalTo("PAID"))
                .body("data.list[0].remark", nullValue());

        jdbc.update("""
                INSERT INTO nv_withdrawal (
                    create_time, customer_id, payment_bank_id,
                    account_holder, account_number, bank_name,
                    amount, fee, net_amount, status
                ) VALUES
                    (UTC_TIMESTAMP(6) - INTERVAL 3 SECOND, ?, ?,
                     'API Customer', '1000000099', 'Access Bank',
                     1000.00, 10.00, 990.00, 'PENDING'),
                    (UTC_TIMESTAMP(6) - INTERVAL 2 SECOND, ?, ?,
                     'API Customer', '1000000099', 'Access Bank',
                     1000.00, 10.00, 990.00, 'APPROVED')
                """, customerId, paymentBankId, customerId, paymentBankId);

        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "currentPage", 1,
                        "pageSize", 20,
                        "statuses", List.of("PENDING", "APPROVED")))
                .post("/api/withdrawal/page")
                .then().statusCode(200)
                .body("data.totalCount", equalTo(2))
                .body("data.list.status", containsInAnyOrder(
                        "PENDING", "APPROVED"));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("status", "PAID"))
                .post("/api/withdrawal-admin/page")
                .then().statusCode(200)
                .body("data.totalCount", equalTo(1))
                .body("data.list[0].customerId", equalTo(customerId.toString()))
                .body("data.list[0].accountNumber", equalTo("1000000099"))
                .body("data.list[0].recipientDialCode", equalTo("234"))
                .body("data.list[0].recipientPhone", equalTo("8098765432"))
                .body("data.list[0].remark", equalTo("Bank transfer confirmed"))
                .body("data.list[0].errorMsg", nullValue());
        assertThat(customerBalance()).isEqualByComparingTo("1000.00");
        assertThat(jdbc.queryForObject(
                "SELECT withdraw_total FROM nv_customer WHERE id = ?",
                BigDecimal.class,
                customerId)).isEqualByComparingTo("1000.00");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_provider_callback_log
                 WHERE transaction_no = ? AND result = 'APPLIED'
                """, Integer.class, transactionNo)).isEqualTo(1);

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("paymentChannelId", paymentChannelId))
                .post("/api/withdrawal-admin/initiate-transfer/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(10002));
        assertThat(jdbc.queryForObject(
                "SELECT withdraw_total FROM nv_customer WHERE id = ?",
                BigDecimal.class,
                customerId)).isEqualByComparingTo("1000.00");
    }

    @Test
    void failedAttemptCanBeReplacedAndOnlyAdminTerminationReleasesTheHold() {
        Long withdrawalId = submitWithdrawal();
        TokenPair admin = loginAsDefaultAdmin();
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/withdrawal-admin/approve/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(0));
        Response initiation = given()
                .header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("paymentChannelId", paymentChannelId))
                .post("/api/withdrawal-admin/initiate-transfer/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(0))
                .extract().response();
        String transactionNo = initiation.path("data.transactionNo");
        Map<String, String> initiated = transferRequest.get();
        Map<String, String> failed = transferCallback(
                transactionNo, initiated, "2");

        given().contentType(ContentType.URLENC).formParams(failed)
                .post("/api/provider-callback/transfer/{transactionNo}", transactionNo)
                .then().statusCode(200).body(equalTo("success"));
        given().contentType(ContentType.URLENC).formParams(failed)
                .post("/api/provider-callback/transfer/{transactionNo}", transactionNo)
                .then().statusCode(200).body(equalTo("success"));
        assertThat(customerBalance()).isEqualByComparingTo("1000.00");
        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_withdrawal WHERE id = ?",
                String.class,
                withdrawalId)).isEqualTo("TRANSFER_RETRY_PENDING");
        given().header("Authorization", bearer(customerToken)).contentType(ContentType.JSON)
                .body(Map.of("amount", "1000", "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal/submit").then().statusCode(200).body("code", equalTo(10002));
        assertThat(customerBalance()).isEqualByComparingTo("1000");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_withdrawal WHERE customer_id = ?",
                Integer.class, customerId)).isEqualTo(1);
        assertThat(jdbc.queryForList(
                "SELECT type FROM nv_customer_ledger WHERE customer_id = ? "
                        + "AND ref = ? ORDER BY id",
                String.class,
                customerId,
                withdrawalId.toString()))
                .containsExactly("WITHDRAWAL_HOLD");

        Long fallbackPaymentBankId = insertPaymentBank(
                "Fallback Bank", "FALLBACKBANK", "999");
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "paymentBankId", fallbackPaymentBankId,
                        "accountHolder", "Fallback Recipient",
                        "dialCode", "234",
                        "phone", "8076543210",
                        "accountNumber", "2000000099",
                        "reason", "Use the externally verified fallback account"))
                .post("/api/withdrawal-admin/recipient/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM nv_withdrawal_recipient_change_log
                 WHERE withdrawal_id = ?
                   AND before_payment_bank_id = ?
                   AND after_payment_bank_id = ?
                   AND before_account_number = '1000000099'
                   AND after_account_number = '2000000099'
                   AND before_dial_code = '234' AND before_phone = '8098765432'
                   AND after_dial_code = '234' AND after_phone = '8076543210'
                """, Integer.class, withdrawalId, paymentBankId,
                fallbackPaymentBankId)).isEqualTo(1);

        Response nextInitiation = given()
                .header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("paymentChannelId", otherPaymentChannelId))
                .post("/api/withdrawal-admin/initiate-transfer/{id}", withdrawalId)
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.providerTransactionNo",
                        equalTo("NEK-TRANSFER-1"))
                .extract().response();
        String nextTransactionNo = nextInitiation.path("data.transactionNo");
        Map<String, String> nextInitiated = transferRequest.get();
        assertThat(nextTransactionNo).isNotEqualTo(transactionNo);
        assertThat(nextInitiated)
                .containsEntry("bank_code", "999")
                .containsEntry("receive_name", "Fallback Recipient")
                .containsEntry("receive_account", "2000000099");

        given().contentType(ContentType.URLENC)
                .formParams(transferCallback(transactionNo, initiated, "1"))
                .post("/api/provider-callback/transfer/{transactionNo}", transactionNo)
                .then().statusCode(409).body(equalTo("failure"));
        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_withdrawal WHERE id = ?",
                String.class,
                withdrawalId)).isEqualTo("TRANSFERRING");

        given().contentType(ContentType.URLENC)
                .formParams(transferCallback(
                        nextTransactionNo, nextInitiated, "2"))
                .post("/api/provider-callback/transfer/{transactionNo}",
                        nextTransactionNo)
                .then().statusCode(200).body(equalTo("success"));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("reason", "No further transfer route is available"))
                .post("/api/withdrawal-admin/terminate-transfer/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(0));

        assertThat(customerBalance()).isEqualByComparingTo("2000.00");
        assertThat(jdbc.queryForMap("""
                SELECT status, termination_reason
                  FROM nv_withdrawal
                 WHERE id = ?
                """, withdrawalId))
                .containsEntry("status", "TRANSFER_FAILED")
                .containsEntry(
                        "termination_reason",
                        "No further transfer route is available");
        assertThat(jdbc.queryForList(
                "SELECT type FROM nv_customer_ledger WHERE customer_id = ? "
                        + "AND ref = ? ORDER BY id",
                String.class,
                customerId,
                withdrawalId.toString()))
                .containsExactly("WITHDRAWAL_HOLD", "WITHDRAWAL_RELEASE");
        assertThat(jdbc.queryForList("""
                SELECT result FROM nv_provider_callback_log
                 WHERE transaction_no = ? ORDER BY id
                """, String.class, transactionNo))
                .containsExactly("APPLIED", "DUPLICATE", "CONFLICT");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_payment_transaction
                 WHERE type = 'WITHDRAWAL' AND ref_id = ?
                """, Integer.class, withdrawalId)).isEqualTo(2);
        assertThat(submitWithdrawal()).isNotEqualTo(withdrawalId);
    }

    @Test
    void rejectionReleasesTheHoldOnceAndCustomerQueriesRemainSessionIsolated() {
        Long withdrawalId = submitWithdrawal();
        TokenPair admin = loginAsDefaultAdmin();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("reason", " Noncanonical reason"))
                .post("/api/withdrawal-admin/reject/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(10001));
        assertThat(customerBalance()).isEqualByComparingTo("1000.00");

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"reason\":null}")
                .post("/api/withdrawal-admin/reject/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(customerBalance()).isEqualByComparingTo("2000.00");
        assertThat(jdbc.queryForMap("""
                SELECT status, rejection_reason, review_time
                  FROM nv_withdrawal
                 WHERE id = ?
                """, withdrawalId))
                .containsEntry("status", "REJECTED")
                .containsEntry("rejection_reason", null);
        assertThat(jdbc.queryForList(
                "SELECT type FROM nv_customer_ledger WHERE customer_id = ? "
                        + "AND ref = ? ORDER BY id",
                String.class,
                customerId,
                withdrawalId.toString()))
                .containsExactly("WITHDRAWAL_HOLD", "WITHDRAWAL_RELEASE");

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"reason\":null}")
                .post("/api/withdrawal-admin/reject/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(10002));
        assertThat(customerBalance()).isEqualByComparingTo("2000.00");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_ledger WHERE customer_id = ? AND ref = ?",
                Integer.class,
                customerId,
                withdrawalId.toString())).isEqualTo(2);

        register("8051000020", "123456");
        String otherToken = loginCustomer("8051000020", "Strong#456");
        given().header("Authorization", bearer(otherToken))
                .post("/api/withdrawal/info/{id}", withdrawalId)
                .then().statusCode(200)
                .body("code", equalTo(10002));
    }

    private void startProvider() throws Exception {
        provider = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        provider.createContext("/transfer", exchange -> {
            byte[] requestBody = exchange.getRequestBody().readAllBytes();
            providerRequestBody.set(requestBody);
            Map<String, String> request = parseForm(requestBody);
            transferRequest.set(request);
            Map<String, String> response = new LinkedHashMap<>();
            response.put("respCode", "SUCCESS");
            response.put("mchId", request.get("mch_id"));
            response.put("merTransferId", request.get("mch_transferId"));
            response.put("transferAmount", request.get("transfer_amount"));
            response.put("applyDate", request.get("apply_date"));
            response.put("tradeResult", "0");
            response.put("tradeNo", PROVIDER_TRANSACTION_NO);
            response.put("signType", "MD5");
            response.put("sign", signer.sign(response, TRANSFER_SECRET));
            byte[] body = objectMapper.writeValueAsBytes(response);
            exchange.getResponseHeaders().set(
                    "Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        provider.start();
        providerHttp.routeTo(endpoint -> {
            if (!endpoint.equals(URI.create("https://api.nekpayment.com/pay/transfer"))) {
                throw new AssertionError("Unexpected Transfer destination");
            }
            return URI.create(providerUrl("/transfer"));
        });
    }

    private Map<String, String> transferCallback(
            String transactionNo,
            Map<String, String> initiated,
            String tradeResult) {
        Map<String, String> callback = new LinkedHashMap<>();
        callback.put("respCode", "SUCCESS");
        callback.put("version", "1.0");
        callback.put("merNo", MCH_ID);
        callback.put("merTransferId", transactionNo);
        callback.put("transferAmount", "990.00");
        callback.put("applyDate", initiated.get("apply_date"));
        callback.put("tradeNo", PROVIDER_TRANSACTION_NO);
        callback.put("tradeResult", tradeResult);
        callback.put("signType", "MD5");
        callback.put("sign", signer.sign(callback, TRANSFER_SECRET));
        return callback;
    }

    private Map<String, String> parseForm(byte[] body) {
        Map<String, String> fields = new LinkedHashMap<>();
        String value = new String(body, StandardCharsets.UTF_8);
        for (String pair : value.split("&")) {
            String[] parts = pair.split("=", 2);
            String name = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
            String fieldValue = parts.length == 2
                    ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                    : "";
            fields.put(name, fieldValue);
        }
        return fields;
    }

    private String providerUrl(String path) {
        return "http://127.0.0.1:" + provider.getAddress().getPort() + path;
    }

    private Long insertPaymentBank(
            String name,
            String symbol,
            String providerBankCode) {
        jdbc.update("""
                INSERT INTO nv_payment_bank (
                    del, create_time, name, symbol, enabled
                ) VALUES (0, UTC_TIMESTAMP(6), ?, ?, 1)
                """, name, symbol);
        Long bankId = jdbc.queryForObject(
                "SELECT id FROM nv_payment_bank WHERE symbol = ?",
                Long.class,
                symbol);
        jdbc.update("""
                INSERT INTO nv_payment_provider_bank_code (
                    create_time, payment_bank_id, provider, bank_code
                ) VALUES (UTC_TIMESTAMP(6), ?, 'nekpay', ?)
                """, bankId, providerBankCode);
        return bankId;
    }

    private Long insertProductForWithdrawalEligibility() {
        jdbc.update("""
                INSERT INTO nv_product_category (
                    del, create_time, name, code
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'Withdrawal Eligibility',
                    'WITHDRAWAL_ELIGIBILITY'
                )
                """);
        Long categoryId = jdbc.queryForObject("""
                SELECT id
                  FROM nv_product_category
                 WHERE code = 'WITHDRAWAL_ELIGIBILITY'
                """, Long.class);
        jdbc.update("""
                INSERT INTO nv_product (
                    del, create_time, category_id, name, image,
                    period_days, amount, daily_earning_rate, priority, status
                ) VALUES (
                    0, UTC_TIMESTAMP(6), ?, 'Withdrawal Eligibility Product',
                    'images/withdrawal-eligibility.png', 1, 100.00,
                    1.00, 1, 'ENABLED'
                )
                """, categoryId);
        return jdbc.queryForObject("""
                SELECT id
                  FROM nv_product
                 WHERE name = 'Withdrawal Eligibility Product'
                """, Long.class);
    }

    @Test
    void dailyLimitRejectsAnExtraApplicationAndRejectionRestoresAllowance() {
        Long first = submitWithdrawal();
        given().header("Authorization", bearer(customerToken))
                .header("Accept-Language", "zh-CN")
                .contentType(ContentType.JSON)
                .body(Map.of("amount", "1000", "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal/submit")
                .then().statusCode(200).body("code", equalTo(10002))
                .body("message", equalTo("每日提现次数已达到上限"));
        assertThat(customerBalance()).isEqualByComparingTo("1000");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_withdrawal WHERE customer_id = ?",
                Integer.class, customerId)).isEqualTo(1);
        TokenPair admin = loginAsDefaultAdmin();
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON).body("{}")
                .post("/api/withdrawal-admin/reject/{id}", first)
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(submitWithdrawal()).isNotEqualTo(first);
        assertThat(customerBalance()).isEqualByComparingTo("1000");
    }

    @Test
    void concurrentSubmissionsCannotExceedTheDailyAllowance() throws Exception {
        jdbc.update("UPDATE nv_customer SET balance = 10000 WHERE id = ?", customerId);
        var executor = Executors.newFixedThreadPool(4);
        var ready = new CountDownLatch(4);
        var start = new CountDownLatch(1);
        try {
            var requests = new java.util.ArrayList<java.util.concurrent.Future<Integer>>();
            for (int i = 0; i < 4; i++) {
                requests.add(executor.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Start timed out");
                    return given().header("Authorization", bearer(customerToken))
                            .contentType(ContentType.JSON)
                            .body(Map.of("amount", "1000", "paymentPassword", PAYMENT_PASSWORD))
                            .post("/api/withdrawal/submit").then().statusCode(200)
                            .extract().path("code");
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            var codes = new java.util.ArrayList<Integer>();
            for (var request : requests) codes.add(request.get(30, TimeUnit.SECONDS));
            assertThat(codes).containsExactlyInAnyOrder(0, 10002, 10002, 10002);
            assertThat(customerBalance()).isEqualByComparingTo("9000");
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_withdrawal WHERE customer_id = ?",
                    Integer.class, customerId)).isEqualTo(1);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void updatedLimitsApplyToExistingDailyUsageAndSubmissionDayUsesConfiguredTimezone() {
        jdbc.update("UPDATE nv_customer SET balance = 10000 WHERE id = ?", customerId);
        TokenPair admin = loginAsDefaultAdmin();
        Map<String, Object> settings = given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/setting/withdrawal").then().statusCode(200)
                .body("data.dailyLimit", equalTo("1")).extract().path("data");
        for (String invalid : List.of("0", "-1", "1.5", "")) {
            settings.put("dailyLimit", invalid);
            given().header("Authorization", bearer(admin.getAccessToken()))
                    .contentType(ContentType.JSON).body(settings)
                    .post("/api/setting/withdrawal/update").then().statusCode(200)
                    .body("code", equalTo(10001));
        }
        Long first = submitWithdrawal();
        settings.put("dailyLimit", "3");
        settings.put("submissionTimeZone", "Pacific/Kiritimati");
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON).body(settings)
                .post("/api/setting/withdrawal/update").then().statusCode(200).body("code", equalTo(0));
        submitWithdrawal();
        submitWithdrawal();
        settings.put("dailyLimit", "1");
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON).body(settings)
                .post("/api/setting/withdrawal/update").then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", bearer(customerToken)).contentType(ContentType.JSON)
                .body(Map.of("amount", "1000", "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal/submit").then().statusCode(200).body("code", equalTo(10002));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_setting_log WHERE name = 'WITHDRAWAL_DAILY_LIMIT'",
                Integer.class)).isEqualTo(2);
        var zone = ZoneId.of("Pacific/Kiritimati");
        var dayStart = Instant.now().atZone(zone).toLocalDate().atStartOfDay(zone).toInstant();
        jdbc.update("UPDATE nv_withdrawal SET create_time = ? WHERE customer_id = ?",
                Timestamp.from(dayStart.minusSeconds(1)), customerId);
        Long today = submitWithdrawal();
        assertThat(today).isNotEqualTo(first);
        assertThat(customerBalance()).isEqualByComparingTo("6000");
    }

    @Test
    void dailyAllowanceIncludesLocalMidnightAndExcludesNextMidnightAcrossDst() {
        doReturn(Instant.parse("2026-03-08T16:00:00Z")).when(clock).instant();
        jdbc.update("UPDATE nv_customer SET balance = 10000 WHERE id = ?", customerId);
        jdbc.update("UPDATE nv_setting SET value = 'America/New_York' WHERE name = 'WITHDRAWAL_SUBMISSION_TIME_ZONE'");
        Long first = submitWithdrawal();
        // March 8 in New York is 23 hours: 05:00Z through March 9 04:00Z.
        jdbc.update("UPDATE nv_withdrawal SET create_time = '2026-03-08 05:00:00' WHERE id = ?", first);
        given().header("Authorization", bearer(customerToken)).contentType(ContentType.JSON)
                .body(Map.of("amount", "1000", "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal/submit").then().body("code", equalTo(10002));
        jdbc.update("UPDATE nv_withdrawal SET create_time = '2026-03-09 04:00:00' WHERE id = ?", first);
        Long today = submitWithdrawal();
        jdbc.update("UPDATE nv_withdrawal SET create_time = '2026-03-09 03:59:59' WHERE id = ?", today);
        given().header("Authorization", bearer(customerToken)).contentType(ContentType.JSON)
                .body(Map.of("amount", "1000", "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal/submit").then().body("code", equalTo(10002));
        assertThat(customerBalance()).isEqualByComparingTo("8000");
    }

    private Long submitWithdrawal() {
        Response response = given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "amount", "1000.00",
                        "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal/submit")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.status", equalTo("PENDING"))
                .body("data.paymentBankId", equalTo(paymentBankId.toString()))
                .body("data.bankName", equalTo("Access Bank"))
                .body("data.amount", equalTo("1000.00"))
                .body("data.fee", equalTo("10.00"))
                .body("data.netAmount", equalTo("990.00"))
                .extract().response();
        Object withdrawalId = response.path("data.id");
        return Long.valueOf(withdrawalId.toString());
    }

    private BigDecimal customerBalance() {
        return jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                BigDecimal.class,
                customerId);
    }

    private void register(String phone, String invitationCode) {
        given().contentType(ContentType.JSON)
                .body(Map.of(
                        "dialCode", "234",
                        "phone", phone,
                        "password", "Strong#456",
                        "invitationCode", invitationCode))
                .post("/api/customer/register")
                .then().statusCode(200).body("code", equalTo(0));
    }

    private String loginCustomer(String phone, String password) {
        return given().contentType(ContentType.JSON)
                .body(Map.of(
                        "dialCode", "234",
                        "phone", phone,
                        "password", password))
                .post("/api/customer/login")
                .then().statusCode(200).body("code", equalTo(0))
                .extract().path("data.accessToken");
    }
}
