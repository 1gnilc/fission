package com.gnilc.fission.deposit.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestSupport;
import com.gnilc.fission.customer.support.CustomerApiTestConfiguration;
import com.gnilc.fission.payment.strategy.provider.mchmd5.MchMd5Signer;
import com.gnilc.fission.payment.strategy.provider.shpay.ShPaySigner;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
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

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static io.restassured.RestAssured.given;
import static com.gnilc.fission.admin.support.AdminApiTestConfiguration.grantDefaultAdminRoles;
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
/** 使用隔离数据库与本地 Provider 桩验证充值请求、真实签名回调、逐笔入账及投递幂等。 */
class DepositApiIT extends AdminApiTestSupport {
    private static final String MCH_ID = "test-merchant";
    private static final String PROVIDER_CHANNEL_CODE = "520";
    private static final String COLLECTION_SECRET = "collection-test-secret";
    private static final String TRANSFER_SECRET = "transfer-test-secret";
    private static final String PROVIDER_TRANSACTION_NO = "NEK-COLLECTION-1";
    private static final String SUPPAY_PROVIDER_CHANNEL_CODE = "2001";
    private static final String SUPPAY_COLLECTION_SECRET =
            "suppay-collection-test-secret";
    private static final String SUPPAY_PROVIDER_TRANSACTION_NO =
            "SUP-COLLECTION-1";
    private static final String SHPAY_MCH_ID = "6292584686667904";
    private static final String SHPAY_APP_ID = "6293704266165152";
    private static final String SHPAY_SECRET = "shpay-collection-test-secret";
    private static final String SHPAY_PROVIDER_TRANSACTION_NO = "SHPAY-COLLECTION-1";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private MchMd5Signer signer;
    @Autowired private ShPaySigner shPaySigner;
    @Autowired private ObjectMapper objectMapper;

    private final AtomicReference<Map<String, String>> collectionRequest =
            new AtomicReference<>();
    private final AtomicReference<Map<String, String>> suppayCollectionRequest =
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
        provider.createContext("/suppay-collection", exchange -> {
            Map<String, String> request = parseForm(
                    exchange.getRequestBody().readAllBytes());
            suppayCollectionRequest.set(request);
            Map<String, String> response = new LinkedHashMap<>();
            response.put("code", "SUCCESS");
            response.put("msg", "success");
            response.put("mch_id", request.get("mch_id"));
            response.put("payCode", request.get("payCode"));
            response.put("orderNo", request.get("orderNo"));
            response.put("amount", request.get("amount"));
            response.put("orderDate", "2026-08-25 00:00:00");
            response.put("ptOrderNo", SUPPAY_PROVIDER_TRANSACTION_NO);
            response.put("tradeResult", null);
            response.put(
                    "payInfo",
                    "https://pay.example.test/suppay-session#/NGN_TRANSFER");
            response.put("sign", signer.sign(
                    response,
                    SUPPAY_COLLECTION_SECRET,
                    Set.of("tradeResult")));
            byte[] body = objectMapper.writeValueAsBytes(response);
            exchange.getResponseHeaders().set(
                    "Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        provider.createContext("/shpay-collection", exchange -> {
            @SuppressWarnings("unchecked")
            Map<String, Object> request = objectMapper.readValue(
                    exchange.getRequestBody(), Map.class);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("transNo", SHPAY_PROVIDER_TRANSACTION_NO);
            result.put("outTradeNo", request.get("outTradeNo"));
            result.put(
                    "link",
                    "https://pay.example.test/shpay-session#/NGN_TRANSFER");
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("result", result);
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
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    del, create_time, title, provider, provider_channel_code, mch_id,
                    collection_endpoint, collection_secret,
                    transfer_endpoint, transfer_secret, enabled
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'Suppay API Channel', 'suppay', ?, ?,
                    ?, ?, ?, ?, 1
                )
                """,
                SUPPAY_PROVIDER_CHANNEL_CODE,
                MCH_ID,
                providerUrl("/suppay-collection"),
                SUPPAY_COLLECTION_SECRET,
                providerUrl("/suppay-transfer"),
                "suppay-transfer-test-secret");
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    del, create_time, title, provider, provider_channel_code,
                    mch_id, app_id, collection_endpoint, collection_secret,
                    transfer_endpoint, transfer_secret, enabled
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'SHPay API Channel', 'shpay', NULL,
                    ?, ?, ?, ?, ?, ?, 1
                )
                """,
                SHPAY_MCH_ID,
                SHPAY_APP_ID,
                providerUrl("/shpay-collection"),
                SHPAY_SECRET,
                providerUrl("/shpay-transfer"),
                "shpay-transfer-test-secret");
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
        Long depositId = jdbc.queryForObject(
                "SELECT ref_id FROM nv_payment_transaction WHERE transaction_no = ?",
                Long.class,
                transactionNo);
        assertThat(jdbc.queryForList(
                "SELECT type FROM nv_customer_ledger WHERE ref = ? ORDER BY id",
                String.class,
                depositId.toString())).containsExactly("DEPOSIT", "DEPOSIT_GIFT");
    }

    @Test
    void customerCompletesSuppayDepositThroughRegisteredStrategyAndPostFormCallback() {
        String accessToken = login("8031234567", "Strong#123");
        Long channelId = suppayChannelId();

        Response initiation = given().header("Authorization", bearer(accessToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "amount", "3000.00",
                        "paymentChannelId", channelId,
                        "redirectUrl",
                        "http://localhost:6088/#/fund/deposit?paymentReturn=1"))
                .post("/api/deposit/initiate")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.status", equalTo("PENDING"))
                .body("data.checkoutUrl", equalTo(
                        "https://pay.example.test/suppay-session#/NGN_TRANSFER"))
                .extract().response();
        String transactionNo = initiation.path("data.transactionNo");
        Map<String, String> initiated = suppayCollectionRequest.get();

        assertThat(initiated)
                .containsEntry("mch_id", MCH_ID)
                .containsEntry("orderNo", transactionNo)
                .containsEntry("payCode", SUPPAY_PROVIDER_CHANNEL_CODE)
                .containsEntry("amount", "3000")
                .doesNotContainKeys("sign_type", "signType");
        assertThat(signer.verify(
                initiated,
                SUPPAY_COLLECTION_SECRET,
                initiated.get("sign"))).isTrue();

        Map<String, String> callback = new LinkedHashMap<>();
        callback.put("OrderNo", transactionNo);
        callback.put("mch_id", MCH_ID);
        callback.put("orderAmount", "3,000.00");
        callback.put("orderDate", "2026-08-25 00:00:00");
        callback.put("ptOrderNo", SUPPAY_PROVIDER_TRANSACTION_NO);
        callback.put("tradeResult", "1");
        callback.put("sign", signer.sign(
                callback, SUPPAY_COLLECTION_SECRET));

        sendCallback(transactionNo, callback)
                .statusCode(200).body(equalTo("success"));

        given().header("Authorization", bearer(accessToken))
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20))
                .post("/api/deposit/page")
                .then().statusCode(200)
                .body("data.totalCount", equalTo(1))
                .body("data.list[0].transactionNo", equalTo(transactionNo))
                .body("data.list[0].status", equalTo("PAID"))
                .body("data.list[0].credit", equalTo("3000.00"));
        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                java.math.BigDecimal.class,
                customerId("8031234567"))).isEqualByComparingTo("3000.00");
        assertThat(jdbc.queryForObject(
                "SELECT result FROM nv_provider_callback_log "
                        + "WHERE transaction_no = ?",
                String.class,
                transactionNo)).isEqualTo("APPLIED");
    }

    /** 先收 INITIAL，再并发两笔不同 REPEAT 跨过本金门槛；重送其中一笔只增加投递日志，不重复入账或赠金。 */
    @Test
    void concurrentShpayPaymentsAccumulateAndAwardGiftOnce() throws Exception {
        String accessToken = login("8031234567", "Strong#123");
        Response initiation = given().header("Authorization", bearer(accessToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "amount", "100.00",
                        "paymentChannelId", shpayChannelId(),
                        "redirectUrl",
                        "http://localhost:6088/#/fund/deposit?paymentReturn=1"))
                .post("/api/deposit/initiate")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.status", equalTo("PENDING"))
                .extract().response();
        String transactionNo = initiation.path("data.transactionNo");

        Map<String, String> initial = shpayCallback(
                transactionNo, "PAYMENT-REFERENCE-1", "transAmt", "40.1234");
        sendShpayCallback(transactionNo, initial)
                .statusCode(200).body(equalTo("SUCCESS"));
        // 两笔金额相同但 reference 不同的付款应各入账一次；随后重送一笔，用于区分并发付款与重复投递。
        Map<String, String> firstRepeat = shpayCallback(
                transactionNo, "PAYMENT-REFERENCE-2", "paymentAmount", "29.9383");
        Map<String, String> secondRepeat = shpayCallback(
                transactionNo, "PAYMENT-REFERENCE-3", "paymentAmount", "29.9383");
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService callbacks = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> firstStatus = callbacks.submit(() -> {
                start.await();
                return sendShpayCallback(transactionNo, firstRepeat)
                        .extract().statusCode();
            });
            Future<Integer> secondStatus = callbacks.submit(() -> {
                start.await();
                return sendShpayCallback(transactionNo, secondRepeat)
                        .extract().statusCode();
            });
            start.countDown();
            assertThat(firstStatus.get(10, TimeUnit.SECONDS)).isEqualTo(200);
            assertThat(secondStatus.get(10, TimeUnit.SECONDS)).isEqualTo(200);
        } finally {
            callbacks.shutdownNow();
        }
        sendShpayCallback(transactionNo, firstRepeat)
                .statusCode(200).body(equalTo("SUCCESS"));

        given().header("Authorization", bearer(accessToken))
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20))
                .post("/api/deposit/page")
                .then().statusCode(200)
                .body("data.list[0].status", equalTo("PAID"))
                .body("data.list[0].paidAmount", equalTo("100.00"))
                .body("data.list[0].credit", equalTo("105.00"));
        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                BigDecimal.class,
                customerId("8031234567"))).isEqualByComparingTo("105.000000");
        assertThat(jdbc.queryForList("""
                SELECT payment_type
                FROM nv_payment_sub_transaction
                WHERE transaction_no = ?
                ORDER BY id
                """, String.class, transactionNo))
                .containsExactly("INITIAL", "REPEAT", "REPEAT");
        assertThat(jdbc.queryForList("""
                SELECT result
                FROM nv_provider_callback_log
                WHERE transaction_no = ?
                ORDER BY id
                """, String.class, transactionNo))
                .containsExactly(
                        "APPLIED", "APPLIED", "APPLIED", "DUPLICATE");
        Long depositId = jdbc.queryForObject(
                "SELECT ref_id FROM nv_payment_transaction WHERE transaction_no = ?",
                Long.class,
                transactionNo);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM nv_customer_ledger
                WHERE ref = ? AND type = 'DEPOSIT_GIFT'
                """, Integer.class, depositId.toString())).isEqualTo(1);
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

    @Test
    void manualCompletionUsesAuditedPaymentApplication() {
        String customerToken = login("8031234567", "Strong#123");
        String transactionNo = given().header("Authorization", bearer(customerToken))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "amount", "100.00",
                        "paymentChannelId", channelId(),
                        "redirectUrl", "http://localhost:6088/#/fund/deposit"))
                .post("/api/deposit/initiate")
                .then().statusCode(200).body("code", equalTo(0))
                .extract().path("data.transactionNo");
        grantDefaultAdminRoles(jdbc, "finance:deposit:view", "finance:deposit:process");
        TokenPair admin = loginAsDefaultAdmin();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("providerAmount", "100.123456", "reason", "Verified payment"))
                .post("/api/deposit-admin/complete/{transactionNo}", transactionNo)
                .then().statusCode(200).body("code", equalTo(0));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/deposit-admin/info/{transactionNo}", transactionNo)
                .then().statusCode(200).body("code", equalTo(0))
                .body("data.status", equalTo("PAID"))
                .body("data.source", equalTo("ADMIN"))
                .body("data.paidAmount", equalTo("100.12"))
                .body("data.credit", equalTo("105.12"))
                .body("data.completionReason", equalTo("Verified payment"));
        given().header("Authorization", bearer(customerToken))
                .post("/api/deposit/info/{transactionNo}", transactionNo)
                .then().statusCode(200)
                .body("data.canContinue", equalTo(false))
                .body("data.completionReason", nullValue());
        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                BigDecimal.class, customerId("8031234567")))
                .isEqualByComparingTo("105.12");
        assertThat(jdbc.queryForObject(
                "SELECT payment_type FROM nv_payment_sub_transaction WHERE transaction_no = ?",
                String.class, transactionNo)).isEqualTo("INITIAL");
        Long operatorId = jdbc.queryForObject(
                "SELECT user_id FROM sys_admin WHERE username = 'admin' AND del = 0",
                Long.class);
        assertThat(jdbc.queryForObject(
                "SELECT completion_admin_id FROM nv_payment_transaction WHERE transaction_no = ?",
                Long.class, transactionNo)).isEqualTo(operatorId);
    }


    /** 正数原始付款 0.0049 可入账为 0.00；仍保留首次成功事实，同时断言没有零金额流水。 */
    @Test
    void subCentCollectionKeepsSuccessAndQualificationWithoutMoneyMovement() throws Exception {
        register("8051000020", "123456");
        String token = login("8051000020", "Strong#456");
        Long customer = customerId("8051000020");
        Long referrer = customerId("8031234567");
        Long beforeQualified = jdbc.queryForObject("SELECT qualified_count FROM nv_customer WHERE id = ?", Long.class, referrer);
        String transactionNo = given().header("Authorization", bearer(token))
                .contentType(ContentType.JSON)
                .body(Map.of("amount", "100.00", "paymentChannelId", shpayChannelId(),
                        "redirectUrl", "http://localhost:6088/#/fund/deposit"))
                .post("/api/deposit/initiate").then().statusCode(200).body("code", equalTo(0))
                .extract().path("data.transactionNo");
        Map<String, String> payment = shpayCallback(transactionNo, "ZERO-POSTING", "transAmt", "0.0049");
        sendShpayCallback(transactionNo, payment).statusCode(200).body(equalTo("SUCCESS"));
        sendShpayCallback(transactionNo, payment).statusCode(200).body(equalTo("SUCCESS"));
        sendShpayCallback(transactionNo, shpayCallback(transactionNo, "ZERO-POSTING", "transAmt", "0.0048"))
                .statusCode(409).body(equalTo("FAIL"));
        assertThat(jdbc.queryForObject("SELECT provider_amount FROM nv_payment_sub_transaction WHERE transaction_no = ?",
                BigDecimal.class, transactionNo)).isEqualByComparingTo("0.0049");
        assertThat(jdbc.queryForObject("SELECT amount FROM nv_payment_sub_transaction WHERE transaction_no = ?",
                BigDecimal.class, transactionNo)).isEqualByComparingTo("0.00");
        assertThat(jdbc.queryForObject("SELECT status FROM nv_payment_transaction WHERE transaction_no = ?",
                String.class, transactionNo)).isEqualTo("COMPLETED");
        assertThat(jdbc.queryForObject("SELECT balance FROM nv_customer WHERE id = ?",
                BigDecimal.class, customer)).isEqualByComparingTo("0.00");
        assertThat(jdbc.queryForObject("SELECT deposit_total FROM nv_customer WHERE id = ?",
                BigDecimal.class, customer)).isEqualByComparingTo("0.00");
        assertThat(jdbc.queryForObject("SELECT ever_deposited FROM nv_customer WHERE id = ?",
                Boolean.class, customer)).isTrue();
        assertThat(jdbc.queryForObject("SELECT qualified_count FROM nv_customer WHERE id = ?",
                Long.class, referrer)).isEqualTo(beforeQualified + 1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_customer_ledger",
                Integer.class)).isZero();
        given().header("Authorization", bearer(token)).post("/api/deposit/info/{transactionNo}", transactionNo)
                .then().statusCode(200).body("data.status", equalTo("PAID"))
                .body("data.paidAmount", equalTo("0.00"));
    }

    @Test
    void collectionRoundingControlsGiftAndReferralBases() throws Exception {
        register("8051000021", "123456");
        jdbc.update("UPDATE nv_setting SET value = '5.00' WHERE name = 'REFERRAL_LEVEL_REWARD_L1_RATE'");
        String token = login("8051000021", "Strong#456");
        String transactionNo = given().header("Authorization", bearer(token))
                .contentType(ContentType.JSON)
                .body(Map.of("amount", "100.00", "paymentChannelId", shpayChannelId(),
                        "redirectUrl", "http://localhost:6088/#/fund/deposit"))
                .post("/api/deposit/initiate").then().statusCode(200).body("code", equalTo(0))
                .extract().path("data.transactionNo");
        sendShpayCallback(transactionNo, shpayCallback(transactionNo, "ROUNDED-INITIAL", "transAmt", "99.9950"))
                .statusCode(200).body(equalTo("SUCCESS"));
        assertThat(jdbc.queryForObject("SELECT balance FROM nv_customer WHERE id = ?",
                BigDecimal.class, customerId("8051000021"))).isEqualByComparingTo("105.00");
        sendShpayCallback(transactionNo, shpayCallback(transactionNo, "ROUNDED-REPEAT", "paymentAmount", "100.0950"))
                .statusCode(200).body(equalTo("SUCCESS"));
        assertThat(jdbc.queryForObject("SELECT deposit_total FROM nv_customer WHERE id = ?",
                BigDecimal.class, customerId("8051000021"))).isEqualByComparingTo("200.10");
        assertThat(jdbc.queryForList("SELECT amount FROM nv_customer_ledger WHERE type = 'REFERRAL_LEVEL_REWARD' ORDER BY id",
                BigDecimal.class)).usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .containsExactly(new BigDecimal("5.00"), new BigDecimal("5.01"));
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

    private io.restassured.response.ValidatableResponse sendShpayCallback(
            String transactionNo,
            Map<String, String> fields) {
        return given().contentType(ContentType.JSON)
                .body(fields)
                .post("/api/provider-callback/collection/{transactionNo}", transactionNo)
                .then();
    }

    private Map<String, String> shpayCallback(
            String transactionNo,
            String reference,
            String amountField,
            String amount) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("completionTime", "2026-08-26 01:02:03");
        fields.put("event", "PAYIN");
        fields.put("outTradeNo", transactionNo);
        fields.put("paymentTransNo", "PAYMENT-" + reference);
        fields.put("reference", reference);
        fields.put(amountField, amount);
        fields.put("transNo", SHPAY_PROVIDER_TRANSACTION_NO);
        fields.put("transStatus", "SUCCESS");
        Map<String, String> signedFields = new LinkedHashMap<>();
        signedFields.put("event", fields.get("event"));
        signedFields.put("outTradeNo", fields.get("outTradeNo"));
        signedFields.put("transNo", fields.get("transNo"));
        signedFields.put("transStatus", fields.get("transStatus"));
        signedFields.put("transAmt", fields.get("transAmt"));
        signedFields.put("completionTime", fields.get("completionTime"));
        fields.put("sign", shPaySigner.sign(signedFields, SHPAY_SECRET));
        return fields;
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

    private Long suppayChannelId() {
        return jdbc.queryForObject(
                "SELECT id FROM nv_payment_channel WHERE title = 'Suppay API Channel'",
                Long.class);
    }

    private Long shpayChannelId() {
        return jdbc.queryForObject(
                "SELECT id FROM nv_payment_channel WHERE title = 'SHPay API Channel'",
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

}
