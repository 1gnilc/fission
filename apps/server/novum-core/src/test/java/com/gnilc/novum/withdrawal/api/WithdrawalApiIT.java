package com.gnilc.novum.withdrawal.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.novum.admin.support.AdminApiTestConfiguration;
import com.gnilc.novum.admin.support.AdminApiTestSupport;
import com.gnilc.novum.payment.strategy.nekpay.NekPaySigner;
import com.gnilc.novum.support.SystemContainerContextInitializer;
import com.gnilc.novum.support.SystemTestApplication;
import com.gnilc.test.annotation.ApiTest;
import com.sun.net.httpserver.HttpServer;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

/** Customer Withdrawal hold 与 Admin review 主流程 API 集成测试。 */
@ApiTest
@Import({AdminApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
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
    private static final String COLLECTION_SECRET = "collection-test-secret";
    private static final String TRANSFER_SECRET = "transfer-test-secret";
    private static final String PROVIDER_TRANSACTION_NO = "NEK-TRANSFER-1";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private NekPaySigner signer;
    @Autowired private ObjectMapper objectMapper;

    private final AtomicReference<Map<String, String>> transferRequest =
            new AtomicReference<>();
    private HttpServer provider;
    private String customerToken;
    private Long paymentBankId;
    private Long customerId;
    private Long accountId;

    @BeforeEach
    void configureCustomerAndAccount() throws Exception {
        startProvider();
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    del, create_time, title, provider, provider_channel_code, mch_id,
                    collection_endpoint, collection_secret,
                    transfer_endpoint, transfer_secret, enabled
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'NekPay API Channel', 'nekpay', ?, ?,
                    ?, ?, ?, ?, 1
                )
                """,
                PROVIDER_CHANNEL_CODE,
                MCH_ID,
                providerUrl("/collection"),
                COLLECTION_SECRET,
                providerUrl("/transfer"),
                TRANSFER_SECRET);
        customerToken = loginCustomer(CUSTOMER_PHONE, "Strong#123");
        customerId = jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE phone = ?",
                Long.class,
                CUSTOMER_PHONE);
        jdbc.update("UPDATE nv_customer SET balance = 2000.00 WHERE id = ?", customerId);
        jdbc.update("""
                UPDATE nv_setting
                   SET value = CASE name
                       WHEN 'WITHDRAWAL_FEE_RATE' THEN '1.00'
                       WHEN 'WITHDRAWAL_PROCESSING_START_TIME' THEN '00:00'
                       WHEN 'WITHDRAWAL_PROCESSING_END_TIME' THEN '23:59'
                       ELSE value
                   END
                 WHERE name IN (
                     'WITHDRAWAL_FEE_RATE',
                     'WITHDRAWAL_PROCESSING_START_TIME',
                     'WITHDRAWAL_PROCESSING_END_TIME'
                 )
                """);
        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of("newPassword", PAYMENT_PASSWORD))
                .post("/api/customer/payment-password/update")
                .then().statusCode(200).body("code", equalTo(0));

        Object paymentBankIdValue = given().header("Authorization", bearer(customerToken))
                .post("/api/payment-bank/enabled")
                .then().statusCode(200)
                .body("data.size()", org.hamcrest.Matchers.greaterThan(0))
                .body("data[0].provider", equalTo("nekpay"))
                .body("data[0].providerChannelCode", equalTo(PROVIDER_CHANNEL_CODE))
                .extract().path("data[0].id");
        paymentBankId = Long.valueOf(paymentBankIdValue.toString());
        Object accountIdValue = given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "accountHolder", "API Customer",
                        "accountNumber", "1000000099",
                        "paymentBankId", paymentBankId,
                        "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal-account/create")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .extract().path("data");
        accountId = Long.valueOf(accountIdValue.toString());
    }

    @AfterEach
    void stopProvider() {
        if (provider != null) {
            provider.stop(0);
        }
    }

    @Test
    void duplicateWithdrawalAccountUsesTheValidationErrorEnvelope() {
        given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "accountHolder", "API Customer",
                        "accountNumber", "1000000099",
                        "paymentBankId", paymentBankId,
                        "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal-account/create")
                .then().statusCode(200)
                .body("code", equalTo(10001))
                .body("error", equalTo("Withdrawal Account already exists."));

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_withdrawal_account "
                        + "WHERE payment_bank_id = ? AND account_number = ? AND del = 0",
                Integer.class,
                paymentBankId,
                "1000000099")).isEqualTo(1);
    }

    @Test
    void withdrawalMovesFromHoldThroughNekPayTransferCallbackToPaid() {
        given().header("Authorization", bearer(customerToken))
                .post("/api/withdrawal/config")
                .then().statusCode(200)
                .body("data.feeRate", equalTo("1.00"))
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
        Response initiation = given()
                .header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/withdrawal-admin/initiate-transfer/{id}", withdrawalId)
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.status", equalTo("ACCEPTED"))
                .extract().response();
        String transactionNo = initiation.path("data.transactionNo");
        Map<String, String> initiated = transferRequest.get();

        assertThat(initiated)
                .containsEntry("mch_id", MCH_ID)
                .containsEntry("mch_transferId", transactionNo)
                .containsEntry("transfer_amount", "990.00")
                .containsEntry("receive_name", "API Customer")
                .containsEntry("receive_account", "1000000099")
                .containsEntry("back_url",
                        "https://api.example.test/provider-callback/transfer/"
                                + transactionNo);
        assertThat(signer.verify(
                initiated, TRANSFER_SECRET, initiated.get("sign"))).isTrue();
        given().contentType(ContentType.URLENC)
                .formParams(transferCallback(transactionNo, initiated, "1"))
                .post("/api/provider-callback/transfer/{transactionNo}", transactionNo)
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

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("status", "PAID"))
                .post("/api/withdrawal-admin/page")
                .then().statusCode(200)
                .body("data.totalCount", equalTo(1))
                .body("data.list[0].customerId", equalTo(customerId.toString()))
                .body("data.list[0].accountNumber", equalTo("1000000099"))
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
                .post("/api/withdrawal-admin/initiate-transfer/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(10002));
        assertThat(jdbc.queryForObject(
                "SELECT withdraw_total FROM nv_customer WHERE id = ?",
                BigDecimal.class,
                customerId)).isEqualByComparingTo("1000.00");
    }

    @Test
    void failedTransferCallbackReleasesTheHoldAndRejectsAConflictingSuccess() {
        Long withdrawalId = submitWithdrawal();
        TokenPair admin = loginAsDefaultAdmin();
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/withdrawal-admin/approve/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(0));
        Response initiation = given()
                .header("Authorization", bearer(admin.getAccessToken()))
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
        given().contentType(ContentType.URLENC)
                .formParams(transferCallback(transactionNo, initiated, "1"))
                .post("/api/provider-callback/transfer/{transactionNo}", transactionNo)
                .then().statusCode(409).body(equalTo("failure"));

        assertThat(customerBalance()).isEqualByComparingTo("2000.00");
        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_withdrawal WHERE id = ?",
                String.class,
                withdrawalId)).isEqualTo("TRANSFER_FAILED");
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
                .containsExactly("APPLIED", "DUPLICATE", "OUTCOME_CONFLICT");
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
                .body(Map.of("reason", "Account could not receive funds"))
                .post("/api/withdrawal-admin/reject/{id}", withdrawalId)
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(customerBalance()).isEqualByComparingTo("2000.00");
        assertThat(jdbc.queryForList(
                "SELECT type FROM nv_customer_ledger WHERE customer_id = ? "
                        + "AND ref = ? ORDER BY id",
                String.class,
                customerId,
                withdrawalId.toString()))
                .containsExactly("WITHDRAWAL_HOLD", "WITHDRAWAL_RELEASE");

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
            Map<String, String> request = parseForm(
                    exchange.getRequestBody().readAllBytes());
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

    private Long submitWithdrawal() {
        Response response = given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "accountId", accountId,
                        "amount", "1000.00",
                        "paymentPassword", PAYMENT_PASSWORD))
                .post("/api/withdrawal/submit")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.status", equalTo("PENDING"))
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
