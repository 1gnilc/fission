package com.gnilc.fission.deposit.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.fission.customer.support.CustomerApiTestConfiguration;
import com.gnilc.fission.payment.strategy.mchmd5.MchMd5Signer;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.test.annotation.ApiTest;
import com.gnilc.test.api.ApiTestSupport;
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

/** Customer Deposit 发起、NekPay Callback 和查询主流程 API 集成测试。 */
@ApiTest
@Import({CustomerApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(
        classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
@TestPropertySource(properties =
        "app.payment.callback-base-url=https://api.example.test")
class DepositApiIT extends ApiTestSupport {
    private static final String MCH_ID = "test-merchant";
    private static final String PROVIDER_CHANNEL_CODE = "520";
    private static final String COLLECTION_SECRET = "collection-test-secret";
    private static final String TRANSFER_SECRET = "transfer-test-secret";
    private static final String PROVIDER_TRANSACTION_NO = "NEK-COLLECTION-1";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private MchMd5Signer signer;
    @Autowired private ObjectMapper objectMapper;

    private final AtomicReference<Map<String, String>> collectionRequest =
            new AtomicReference<>();
    private HttpServer provider;

    @BeforeEach
    void configureCatalogAndProvider() throws Exception {
        provider = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        provider.createContext("/collection", exchange -> {
            Map<String, String> request = parseForm(
                    exchange.getRequestBody().readAllBytes());
            collectionRequest.set(request);
            Map<String, String> response = new LinkedHashMap<>();
            response.put("respCode", "SUCCESS");
            response.put("tradeResult", "1");
            response.put("mchId", request.get("mch_id"));
            response.put("mchOrderNo", request.get("mch_order_no"));
            response.put("oriAmount", request.get("trade_amount"));
            response.put("tradeAmount", request.get("trade_amount"));
            response.put("orderDate", request.get("order_date"));
            response.put("orderNo", PROVIDER_TRANSACTION_NO);
            response.put(
                    "payInfo",
                    "https://pay.example.test/session#/NGN_TRANSFER");
            response.put("signType", "MD5");
            response.put("sign", signer.sign(response, COLLECTION_SECRET));
            byte[] body = objectMapper.writeValueAsBytes(response);
            exchange.getResponseHeaders().set(
                    "Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        provider.start();
        jdbc.update("""
                INSERT INTO nv_setting (name, value)
                VALUES ('PAYMENT_REDIRECT_ORIGINS', 'http://localhost:6088')
                ON DUPLICATE KEY UPDATE value = VALUES(value)
                """);
        jdbc.update("""
                INSERT INTO nv_deposit_amount_option (create_time, amount, gift)
                VALUES (UTC_TIMESTAMP(6), 100.00, 5.00)
                """);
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
    }

    @AfterEach
    void stopProvider() {
        if (provider != null) {
            provider.stop(0);
        }
    }

    @Test
    void customerInitiatesAndCompletesDepositExactlyOnceThroughSignedCallback() {
        String accessToken = login("8031234567", "Strong#123");
        Long channelId = channelId();
        String redirectUrl =
                "http://localhost:6088/#/fund/deposit?paymentReturn=1";

        given().header("Authorization", bearer(accessToken))
                .post("/api/deposit/catalog")
                .then().statusCode(200)
                .body("data.amounts[0].amount", equalTo("100.00"))
                .body("data.amounts[0].gift", equalTo("5.00"))
                .body("data.amounts[0].channels[0].id", equalTo(channelId.toString()))
                .body("data.amounts[0].channels[0].secret", nullValue())
                .body("data.amounts[0].channels[0].collectionEndpoint", nullValue());

        Response initiation = given().header("Authorization", bearer(accessToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "amount", "100.00",
                        "paymentChannelId", channelId,
                        "redirectUrl", redirectUrl))
                .post("/api/deposit/initiate")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.status", equalTo("PENDING"))
                .body("data.checkoutUrl", equalTo(
                        "https://pay.example.test/session#/NGN_TRANSFER"))
                .extract().response();
        String transactionNo = initiation.path("data.transactionNo");
        Map<String, String> initiated = collectionRequest.get();

        assertThat(initiated)
                .containsEntry("mch_id", MCH_ID)
                .containsEntry("mch_order_no", transactionNo)
                .containsEntry("pay_type", PROVIDER_CHANNEL_CODE)
                .containsEntry("bank_code", "NGR044")
                .containsEntry("trade_amount", "100.00")
                .containsEntry("page_url", redirectUrl)
                .containsEntry("notify_url",
                        "https://api.example.test/provider-callback/collection/"
                                + transactionNo);
        assertThat(signer.verify(
                initiated, COLLECTION_SECRET, initiated.get("sign"))).isTrue();

        Map<String, String> callback = collectionCallback(transactionNo, initiated);
        sendGetCallback(transactionNo, callback)
                .statusCode(200).body(equalTo("success"));
        sendCallback(transactionNo, callback).statusCode(200).body(equalTo("success"));

        given().header("Authorization", bearer(accessToken))
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20))
                .post("/api/deposit/page")
                .then().statusCode(200)
                .body("data.totalCount", equalTo(1))
                .body("data.list[0].transactionNo", equalTo(transactionNo))
                .body("data.list[0].status", equalTo("PAID"))
                .body("data.list[0].credit", equalTo("105.00"))
                .body("data.list[0].id", nullValue())
                .body("data.list[0].customerId", nullValue())
                .body("data.list[0].secret", nullValue());

        Long customerId = customerId("8031234567");
        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                java.math.BigDecimal.class,
                customerId)).isEqualByComparingTo("105.00");
        assertThat(jdbc.queryForObject(
                "SELECT deposit_total FROM nv_customer WHERE id = ?",
                java.math.BigDecimal.class,
                customerId)).isEqualByComparingTo("100.00");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_provider_callback_log WHERE transaction_no = ?",
                Integer.class,
                transactionNo)).isEqualTo(2);
        assertThat(jdbc.queryForList(
                "SELECT result FROM nv_provider_callback_log "
                        + "WHERE transaction_no = ? ORDER BY id",
                String.class,
                transactionNo)).containsExactly("APPLIED", "DUPLICATE");
        assertThat(jdbc.queryForList(
                "SELECT type FROM nv_customer_ledger WHERE ref = ? ORDER BY id",
                String.class,
                transactionNo)).containsExactly("DEPOSIT", "DEPOSIT_GIFT");
    }

    @Test
    void depositHistoryIsSessionIsolatedAndRejectsNoncanonicalRedirects() {
        String rootToken = login("8031234567", "Strong#123");
        Long channelId = channelId();

        given().header("Authorization", bearer(rootToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "amount", "100.00",
                        "paymentChannelId", channelId,
                        "redirectUrl", " https://mobile.example.test/fund"))
                .post("/api/deposit/initiate")
                .then().statusCode(200)
                .body("code", equalTo(10001));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_deposit", Integer.class)).isZero();

        register("8051000010", "123456");
        String otherToken = login("8051000010", "Strong#456");
        given().header("Authorization", bearer(otherToken))
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20))
                .post("/api/deposit/page")
                .then().statusCode(200)
                .body("data.totalCount", equalTo(0))
                .body("data.list", equalTo(java.util.List.of()));
    }

    private Map<String, String> collectionCallback(
            String transactionNo,
            Map<String, String> initiated) {
        Map<String, String> callback = new LinkedHashMap<>();
        callback.put("tradeResult", "1");
        callback.put("mchId", MCH_ID);
        callback.put("mchOrderNo", transactionNo);
        callback.put("oriAmount", "100.00");
        callback.put("amount", "100.00");
        callback.put("orderDate", initiated.get("order_date"));
        callback.put("orderNo", PROVIDER_TRANSACTION_NO);
        callback.put("signType", "MD5");
        callback.put("sign", signer.sign(callback, COLLECTION_SECRET));
        return callback;
    }

    private io.restassured.response.ValidatableResponse sendCallback(
            String transactionNo,
            Map<String, String> fields) {
        return given().contentType(ContentType.URLENC)
                .formParams(fields)
                .post("/api/provider-callback/collection/{transactionNo}", transactionNo)
                .then();
    }

    private io.restassured.response.ValidatableResponse sendGetCallback(
            String transactionNo,
            Map<String, String> fields) {
        return given().queryParams(fields)
                .get("/api/provider-callback/collection/{transactionNo}", transactionNo)
                .then();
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

    private Long channelId() {
        return jdbc.queryForObject(
                "SELECT id FROM nv_payment_channel WHERE title = 'NekPay API Channel'",
                Long.class);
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

    private String login(String phone, String password) {
        return given().contentType(ContentType.JSON)
                .body(Map.of(
                        "dialCode", "234",
                        "phone", phone,
                        "password", password))
                .post("/api/customer/login")
                .then().statusCode(200).body("code", equalTo(0))
                .extract().path("data.accessToken");
    }

    private Long customerId(String phone) {
        return jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE phone = ?", Long.class, phone);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
