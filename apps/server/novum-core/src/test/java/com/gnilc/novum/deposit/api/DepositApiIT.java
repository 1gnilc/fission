package com.gnilc.novum.deposit.api;

import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.novum.customer.support.CustomerApiTestConfiguration;
import com.gnilc.novum.support.SystemContainerContextInitializer;
import com.gnilc.novum.support.SystemTestApplication;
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

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

/** Customer Deposit 发起、回调和查询主流程 API 集成测试。 */
@ApiTest
@Import({CustomerApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(
        classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
@TestPropertySource(properties =
        "app.payment.callback-base-url=https://api.example.test")
class DepositApiIT extends ApiTestSupport {
    private static final String SECRET = "deposit-api-secret";

    @Autowired private JdbcTemplate jdbc;

    private HttpServer provider;

    @BeforeEach
    void configureCatalogAndProvider() throws Exception {
        provider = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        provider.createContext("/initiate", exchange -> {
            byte[] body = "{\"url\":\"https://pay.example.test/session\"}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getRequestBody().readAllBytes();
            exchange.getResponseHeaders().set(
                    "Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        provider.start();
        jdbc.update("""
                INSERT INTO nv_setting (name, value)
                VALUES ('PAYMENT_REDIRECT_ORIGINS', 'https://mobile.example.test')
                ON DUPLICATE KEY UPDATE value = VALUES(value)
                """);
        jdbc.update("""
                INSERT INTO nv_deposit_amount_option (create_time, amount, gift)
                VALUES (UTC_TIMESTAMP(6), 100.00, 5.00)
                """);
        jdbc.update("""
                INSERT INTO nv_deposit_channel (
                    del, create_time, title, name, gateway, code, secret,
                    min_amount, max_amount, status
                ) VALUES (0, UTC_TIMESTAMP(6), 'API Channel', 'API Channel', ?,
                          'MOCK', ?, 100.00, 1000.00, 1)
                """, providerUrl(), SECRET);
    }

    @AfterEach
    void stopProvider() {
        if (provider != null) {
            provider.stop(0);
        }
    }

    @Test
    void customerInitiatesAndCompletesDepositExactlyOnceThroughSignedCallback()
            throws Exception {
        String accessToken = login("8031234567", "Strong#123");
        Long channelId = jdbc.queryForObject(
                "SELECT id FROM nv_deposit_channel WHERE code = 'MOCK'",
                Long.class);

        given().header("Authorization", bearer(accessToken))
                .post("/api/deposit/catalog")
                .then().statusCode(200)
                .body("data.amounts[0].amount", equalTo("100.00"))
                .body("data.amounts[0].gift", equalTo("5.00"))
                .body("data.amounts[0].channels[0].id", equalTo(channelId.toString()))
                .body("data.amounts[0].channels[0].secret", nullValue())
                .body("data.amounts[0].channels[0].gateway", nullValue());

        Response initiation = given().header("Authorization", bearer(accessToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "amount", "100.00",
                        "channelId", channelId,
                        "redirectUrl", "https://mobile.example.test/fund"))
                .post("/api/deposit/initiate")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.status", equalTo("PENDING"))
                .body("data.payUrl", equalTo("https://pay.example.test/session"))
                .extract().response();
        String txnId = initiation.path("data.txnId");
        String callbackBody = """
                {"txnId":"%s","amount":"100.00","status":"SUCCESS"}
                """.formatted(txnId).stripTrailing();

        sendCallback(txnId, callbackBody).statusCode(200);
        sendCallback(txnId, callbackBody).statusCode(200);

        given().header("Authorization", bearer(accessToken))
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20))
                .post("/api/deposit/page")
                .then().statusCode(200)
                .body("data.totalCount", equalTo(1))
                .body("data.list[0].txnId", equalTo(txnId))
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
                "SELECT COUNT(*) FROM nv_payment_callback_log WHERE txn_id = ?",
                Integer.class,
                txnId)).isEqualTo(2);
        assertThat(jdbc.queryForList(
                "SELECT result FROM nv_payment_callback_log WHERE txn_id = ? ORDER BY id",
                String.class,
                txnId)).containsExactly("COMPLETED", "DUPLICATE");
        assertThat(jdbc.queryForList(
                "SELECT type FROM nv_customer_ledger WHERE ref = ? ORDER BY id",
                String.class,
                txnId)).containsExactly("DEPOSIT", "DEPOSIT_GIFT");
    }

    @Test
    void depositHistoryIsSessionIsolatedAndRejectsNoncanonicalRedirects() {
        String rootToken = login("8031234567", "Strong#123");
        Long channelId = jdbc.queryForObject(
                "SELECT id FROM nv_deposit_channel WHERE code = 'MOCK'",
                Long.class);

        given().header("Authorization", bearer(rootToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "amount", "100.00",
                        "channelId", channelId,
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

    private io.restassured.response.ValidatableResponse sendCallback(
            String txnId,
            String body) throws Exception {
        return given().contentType(ContentType.JSON)
                .header("X-Mock-Signature", signature(body))
                .body(body)
                .post("/api/payment/callback/{txnId}", txnId)
                .then();
    }

    private String signature(String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
    }

    private String providerUrl() {
        return "http://127.0.0.1:" + provider.getAddress().getPort() + "/initiate";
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
