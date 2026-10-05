package com.gnilc.fission.deposit.api;

import com.fasterxml.jackson.core.type.TypeReference;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.fission.customer.support.CustomerApiTestConfiguration;
import com.gnilc.fission.payment.strategy.provider.kakapay.KakaPaySigner;
import com.gnilc.fission.payment.strategy.provider.mchmd5.MchMd5Signer;
import com.gnilc.fission.payment.strategy.provider.shpay.ShPaySigner;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.fission.support.PaymentProviderTestHttpClient;
import com.gnilc.fission.utils.IdUtils;
import com.gnilc.test.annotation.ApiTest;
import com.gnilc.test.api.ApiTestSupport;
import com.sun.net.httpserver.HttpServer;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

import java.net.URI;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.math.BigDecimal;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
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
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

/** Customer Deposit 发起、NekPay Callback 和查询主流程 API 集成测试。 */
@ApiTest
@Import({CustomerApiTestConfiguration.class, RestExceptionHandlingConfiguration.class,
        PaymentProviderTestHttpClient.Configuration.class})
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
    @Autowired private PaymentProviderTestHttpClient providerHttp;
    @Autowired private MchMd5Signer signer;
    @Autowired private ShPaySigner shPaySigner;
    @Autowired private KakaPaySigner kakaPaySigner;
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
        providerHttp.routeTo(endpoint -> {
            String destination = endpoint.getScheme() + "://" + endpoint.getHost() + endpoint.getPath();
            String path = switch (destination) {
                case "https://api.nekpayment.com/pay/web", "https://api.watchglb.com/pay/web" -> "/collection";
                case "https://api.suppay.net/Api/Api/Create" -> "/suppay-collection";
                case "https://transapi.shpays.com/v1/trans/payIn" -> "/shpay-collection";
                case "https://global-api.dx-sys.top/merchantinterApi/GJpaymentController/payment" -> "/dxpay-collection";
                case "https://qualityintekk.nigeriaall.com/kk/api/v2/repay/init" -> "/allpay-collection";
                case "https://openapi.xingqiupay.com/openapi/payin/create" -> "/openapi/payin/create";
                case "https://openapi.xingqiupay.com/openapi/payin/channels" -> "/openapi/payin/channels";
                default -> throw new AssertionError("Unexpected Provider destination: " + destination);
            };
            return URI.create("http://127.0.0.1:" + provider.getAddress().getPort() + path
                    + (endpoint.getRawQuery() == null ? "" : "?" + endpoint.getRawQuery()));
        });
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
                    del, create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id, collection_secret, transfer_secret, enabled
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'NekPay API Channel', 'nekpay', ?, ?, ?, ?, ?, 1
                )
                """, PROVIDER_CHANNEL_CODE, PROVIDER_CHANNEL_CODE, MCH_ID, COLLECTION_SECRET, TRANSFER_SECRET);
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    del, create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id, collection_secret, transfer_secret, enabled
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'Suppay API Channel', 'suppay', ?, ?, ?, ?, ?, 1
                )
                """, SUPPAY_PROVIDER_CHANNEL_CODE, SUPPAY_PROVIDER_CHANNEL_CODE, MCH_ID, SUPPAY_COLLECTION_SECRET, "suppay-transfer-test-secret");
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    del, create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id, app_id, collection_secret, transfer_secret, enabled
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'SHPay API Channel', 'shpay', NULL, NULL, ?, ?, ?, ?, 1
                )
                """, SHPAY_MCH_ID, SHPAY_APP_ID, SHPAY_SECRET, "shpay-transfer-test-secret");
    }

    @AfterEach
    void stopProvider() {
        if (provider != null) {
            provider.stop(0);
        }
    }

    @ParameterizedTest
    @CsvSource({"nekpay,100.00,105.00,true", "nekpay,95.25,95.25,false", "nekpay,120.00,125.00,true",
            "watchpay,95.25,95.25,false", "watchpay,120.00,125.00,true"})
    void customerInitiatesAndCompletesDepositExactlyOnceThroughSignedCallback(
            String paymentProvider, String paidAmount, String credit, boolean giftApplied) {
        String accessToken = login("8031234567", "Strong#123");
        Long channelId = channelId();
        jdbc.update("UPDATE nv_payment_channel SET provider=? WHERE id=?", paymentProvider, channelId);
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
                .containsEntry("trade_amount", "100.00")
                .containsEntry("page_url", redirectUrl)
                .containsEntry("notify_url",
                        "https://api.example.test/provider-callback/collection/"
                                + transactionNo);
        if ("nekpay".equals(paymentProvider)) {
            assertThat(initiated).containsEntry("bank_code", "NGR044");
        } else {
            assertThat(initiated).doesNotContainKey("bank_code");
        }
        assertThat(signer.verify(
                initiated, COLLECTION_SECRET, initiated.get("sign"))).isTrue();

        Map<String, String> callback = collectionCallback(transactionNo, initiated);
        callback.put("amount", paidAmount);
        callback.put("sign", signer.sign(callback, COLLECTION_SECRET));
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
                .body("data.list[0].credit", equalTo(credit))
                .body("data.list[0].paidAmount", equalTo(paidAmount))
                .body("data.list[0].id", nullValue())
                .body("data.list[0].customerId", nullValue())
                .body("data.list[0].secret", nullValue());

        Long customerId = customerId("8031234567");
        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                java.math.BigDecimal.class,
                customerId)).isEqualByComparingTo(credit);
        assertThat(jdbc.queryForObject(
                "SELECT deposit_total FROM nv_customer WHERE id = ?",
                java.math.BigDecimal.class,
                customerId)).isEqualByComparingTo(paidAmount);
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
                depositId.toString())).containsExactlyElementsOf(
                        giftApplied ? List.of("DEPOSIT", "DEPOSIT_GIFT") : List.of("DEPOSIT"));
    }

    @Test
    void xingQiuPayDiscoversChannelAndCreditsLateSignedCallbackExactlyOnce() throws Exception {
        AtomicReference<String> discoveryNonce = new AtomicReference<>();
        provider.createContext("/openapi/payin/channels", exchange -> {
            discoveryNonce.set(exchange.getRequestHeaders().getFirst("X-Nonce"));
            assertThat(exchange.getRequestURI().getQuery()).isEqualTo("currency=NGN");
            byte[] body = objectMapper.writeValueAsBytes(Map.of("code", 0, "data", Map.of("total", 1,
                    "list", List.of(Map.of("channel_code", "live-discovered", "currency", "NGN", "usage_type", "payin")))));
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        provider.createContext("/openapi/payin/create", exchange -> {
            var request = objectMapper.readTree(exchange.getRequestBody());
            assertThat(request.path("channel_code").asText()).isEqualTo("live-discovered");
            assertThat(exchange.getRequestHeaders().getFirst("X-App-ID")).isEqualTo("app_test");
            assertThat(exchange.getRequestHeaders().getFirst("X-Nonce")).isNotEqualTo(discoveryNonce.get());
            byte[] body = objectMapper.writeValueAsBytes(Map.of("code", 0, "data", Map.of(
                    "trade_no", "XQ-API-1", "merchant_order_no", request.path("merchant_order_no").asText(),
                    "amount", "100", "currency", "NGN", "channel_code", "live-discovered",
                    "payment_url", "https://cashier.test/pay")));
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    create_time, title, provider, app_id, mch_id, collection_secret, transfer_secret
                )
                VALUES (
                    UTC_TIMESTAMP(6), 'XingQiuPay', 'xingqiupay', 'app_test', 'M-test', ?, ?
                )
                """, COLLECTION_SECRET, COLLECTION_SECRET);
        Long channelId = jdbc.queryForObject("SELECT id FROM nv_payment_channel WHERE provider='xingqiupay'", Long.class);
        String transactionNo = given().header("Authorization", bearer(login("8031234567", "Strong#123")))
                .contentType(ContentType.JSON).body(Map.of("amount", "100", "paymentChannelId", channelId,
                        "redirectUrl", "http://localhost:6088/#/fund/deposit?paymentReturn=1"))
                .post("/api/deposit/initiate").then().statusCode(200).body("code", equalTo(0))
                .body("data.checkoutUrl", equalTo("https://cashier.test/pay")).extract().path("data.transactionNo");
        // A later channel edit must not replace the callback verification secret frozen on the transaction.
        jdbc.update("UPDATE nv_payment_channel SET collection_secret='rotated-secret' WHERE id=?", channelId);
        for (int status : new int[]{3, 1, 1}) {
            String body = " \n" + new ObjectMapper().writeValueAsString(Map.of("trade_no", "XQ-API-1", "merchant_order_no", transactionNo,
                    "status", status, "amount", status == 1 ? "95.25" : "100", "order_amount", "100",
                    "currency", "NGN", "order_type", "payin", "timestamp", 1771585830L)) + "\n";
            String signature = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest((body + COLLECTION_SECRET + "1771585830").getBytes(StandardCharsets.UTF_8)));
            given().contentType(ContentType.JSON).header("X-Timestamp", "1771585830").header("X-Signature", signature)
                    .body(body).post("/api/provider-callback/collection/{no}", transactionNo)
                    .then().statusCode(200).body(equalTo("success"));
        }
        assertThat(jdbc.queryForObject("SELECT balance FROM nv_customer WHERE id=?", BigDecimal.class, customerId("8031234567")))
                .isEqualByComparingTo("95.25");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_payment_sub_transaction WHERE transaction_no=?", Integer.class, transactionNo))
                .isEqualTo(1);
        assertThat(jdbc.queryForList("SELECT result FROM nv_provider_callback_log WHERE transaction_no=? ORDER BY id", String.class, transactionNo))
                .containsExactly("RECORDED", "APPLIED", "DUPLICATE");
    }

    @ParameterizedTest
    @CsvSource({"95.25,95.25", "120.00,125.00"})
    void dxPayCreatesOrderAndCreditsSignedActualAmountOnce(String paidAmount, String creditedAmount) throws Exception {
        var dxSigner = new com.gnilc.fission.payment.strategy.provider.dxpay.DxPaySigner();
        provider.createContext("/dxpay-collection", exchange -> {
            Map<String, String> request = objectMapper.readValue(exchange.getRequestBody(), new TypeReference<>() {});
            assertThat(dxSigner.verify(request, COLLECTION_SECRET, request.get("sign"))).isTrue();
            assertThat(request).containsEntry("version", "V7").containsEntry("pay_type", "NGN201");
            byte[] body = objectMapper.writeValueAsBytes(Map.of("code", "0", "status", "0001",
                    "tran_flow", request.get("tran_flow"), "pay_serial_no", "DX-API-1", "amount", request.get("amount"),
                    "yul1", "https://cashier.test/dx#/NGN"));
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id, collection_secret, transfer_secret
                ) VALUES (UTC_TIMESTAMP(6), 'DxPay', 'dxpay', 'NGN201', 'NGN202', 'merchant', ?, ?)
                """, COLLECTION_SECRET, COLLECTION_SECRET);
        Long channelId = jdbc.queryForObject("SELECT id FROM nv_payment_channel WHERE provider='dxpay'", Long.class);
        String transactionNo = given().header("Authorization", bearer(login("8031234567", "Strong#123")))
                .contentType(ContentType.JSON).body(Map.of("amount", "100", "paymentChannelId", channelId,
                        "redirectUrl", "http://localhost:6088/#/fund/deposit?paymentReturn=1"))
                .post("/api/deposit/initiate").then().statusCode(200).body("code", equalTo(0))
                .body("data.checkoutUrl", equalTo("https://cashier.test/dx#/NGN")).extract().path("data.transactionNo");
        jdbc.update("UPDATE nv_payment_channel SET collection_secret='rotated-secret', collection_channel_code='NGN301', transfer_channel_code='NGN302' WHERE id=?", channelId);
        for (String status : List.of("0010", "0000", "0000")) {
            Map<String, String> callback = new LinkedHashMap<>(Map.of("status", status, "merchant_no", "merchant",
                    "tran_flow", transactionNo, "pay_serial_no", "DX-API-1", "amount", paidAmount));
            callback.put("sign", dxSigner.sign(callback, COLLECTION_SECRET));
            given().contentType(ContentType.JSON).body(callback)
                    .post("/api/provider-callback/collection/{no}", transactionNo)
                    .then().statusCode(200).body(equalTo("ok"));
        }
        assertThat(jdbc.queryForObject("SELECT provider_channel_code FROM nv_payment_transaction WHERE transaction_no=?",
                String.class, transactionNo)).isEqualTo("NGN201");
        Long customerId = customerId("8031234567");
        assertThat(jdbc.queryForObject("SELECT balance FROM nv_customer WHERE id=?", BigDecimal.class, customerId))
                .isEqualByComparingTo(creditedAmount);
        assertThat(jdbc.queryForObject("SELECT paid_amount FROM nv_deposit WHERE customer_id=?", BigDecimal.class, customerId))
                .isEqualByComparingTo(paidAmount);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_payment_sub_transaction WHERE transaction_no=?", Integer.class, transactionNo))
                .isEqualTo(1);
        assertThat(jdbc.queryForList("SELECT result FROM nv_provider_callback_log WHERE transaction_no=? ORDER BY id", String.class, transactionNo))
                .containsExactly("RECORDED", "APPLIED", "DUPLICATE");
    }

    @ParameterizedTest
    @CsvSource({"95.25,95.25", "120.00,125.00"})
    void allpayCreatesOrderAndCreditsSignedActualAmountOnce(String paidAmount, String creditedAmount) throws Exception {
        var allpaySigner = new com.gnilc.fission.payment.strategy.provider.allpay.AllpaySigner();
        provider.createContext("/allpay-collection", exchange -> {
            Map<String, String> request = objectMapper.readValue(exchange.getRequestBody(), new TypeReference<>() {});
            assertThat(allpaySigner.verify(request, COLLECTION_SECRET, request.get("sign"))).isTrue();
            assertThat(exchange.getRequestHeaders().getFirst("account")).isEqualTo("merchant");
            assertThat(request).doesNotContainKeys("account", "pay_type", "appId");
            byte[] body = objectMapper.writeValueAsBytes(Map.of("code", 0, "data", Map.of(
                    "transactionId", "ALL-API-1", "url", "https://cashier.test/allpay#/NGN?returnUrl=" + request.get("returnUrl"))));
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id, collection_secret, transfer_secret
                ) VALUES (UTC_TIMESTAMP(6), 'Allpay', 'allpay', NULL, NULL, 'merchant', ?, ?)
                """, COLLECTION_SECRET, COLLECTION_SECRET);
        Long channelId = jdbc.queryForObject("SELECT id FROM nv_payment_channel WHERE provider='allpay'", Long.class);
        String transactionNo = given().header("Authorization", bearer(login("8031234567", "Strong#123")))
                .contentType(ContentType.JSON).body(Map.of("amount", "100", "paymentChannelId", channelId,
                        "redirectUrl", "http://localhost:6088/#/fund/deposit?paymentReturn=1"))
                .post("/api/deposit/initiate").then().statusCode(200).body("code", equalTo(0))
                .body("data.checkoutUrl", equalTo("https://cashier.test/allpay#/NGN?returnUrl=http://localhost:6088/%23/fund/deposit?paymentReturn=1")).extract().path("data.transactionNo");
        assertThat(jdbc.queryForObject("SELECT checkout_url FROM nv_payment_transaction WHERE transaction_no=?",
                String.class, transactionNo)).isEqualTo("https://cashier.test/allpay#/NGN?returnUrl=http://localhost:6088/%23/fund/deposit?paymentReturn=1");
        assertThat(jdbc.queryForObject("SELECT status FROM nv_payment_transaction WHERE transaction_no=?",
                String.class, transactionNo)).isEqualTo("IN_PROGRESS");
        jdbc.update("UPDATE nv_payment_channel SET collection_secret='rotated-secret', mch_id='rotated-merchant' WHERE id=?", channelId);
        for (String status : List.of("2", "1", "1")) {
            Map<String, String> callback = new LinkedHashMap<>(Map.of("status", status, "account", "merchant",
                    "orderId", transactionNo, "transactionId", "ALL-API-1", "amount", paidAmount));
            callback.put("sign", allpaySigner.sign(callback, COLLECTION_SECRET));
            given().contentType(ContentType.JSON).body(callback)
                    .post("/api/provider-callback/collection/{no}", transactionNo)
                    .then().statusCode(200).body(equalTo("SUCCESS"));
        }
        assertThat(jdbc.queryForObject("SELECT provider_channel_code FROM nv_payment_transaction WHERE transaction_no=?",
                String.class, transactionNo)).isNull();
        Long customerId = customerId("8031234567");
        assertThat(jdbc.queryForObject("SELECT balance FROM nv_customer WHERE id=?", BigDecimal.class, customerId))
                .isEqualByComparingTo(creditedAmount);
        assertThat(jdbc.queryForObject("SELECT paid_amount FROM nv_deposit WHERE customer_id=?", BigDecimal.class, customerId))
                .isEqualByComparingTo(paidAmount);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_payment_sub_transaction WHERE transaction_no=?", Integer.class, transactionNo))
                .isEqualTo(1);
        assertThat(jdbc.queryForList("SELECT result FROM nv_provider_callback_log WHERE transaction_no=? ORDER BY id", String.class, transactionNo))
                .containsExactly("RECORDED", "APPLIED", "DUPLICATE");
    }

    @Test
    void kakaPayCallbackRoutesItsStoredSnapshotAndCreditsActualPaymentOnlyOnce() {
        Long customerId = customerId("8031234567");
        String transactionNo = IdUtils.generateTransactionNo();
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id, collection_secret, transfer_secret
                ) VALUES (
                    UTC_TIMESTAMP(6), 'KakaPay Callback Channel', 'kakapay', '15002', '15002', ?, ?, ?
                )
                """, MCH_ID, COLLECTION_SECRET, COLLECTION_SECRET);
        Long channelId = jdbc.queryForObject(
                "SELECT id FROM nv_payment_channel WHERE provider = 'kakapay'", Long.class);
        jdbc.update("""
                INSERT INTO nv_deposit (create_time, customer_id, principal, gift, status)
                VALUES (UTC_TIMESTAMP(6), ?, 100, 5, 'PENDING')
                """, customerId);
        Long depositId = jdbc.queryForObject(
                "SELECT id FROM nv_deposit WHERE customer_id = ?", Long.class, customerId);
        jdbc.update("""
                INSERT INTO nv_payment_transaction (
                    create_time, type, ref_id, operation, transaction_no, status, amount,
                    initiated_at, callback_url, payment_channel_id, channel_title, provider,
                    provider_channel_code, mch_id, endpoint, secret, provider_transaction_no
                ) VALUES (
                    UTC_TIMESTAMP(6), 'DEPOSIT', ?, 'COLLECTION', ?, 'IN_PROGRESS', 100,
                    UTC_TIMESTAMP(6), 'https://api.example.test/callback', ?, 'KakaPay Callback Channel',
                    'kakapay', '15002', ?, 'https://provider.example.test/kakapay', ?, 'KAKA-CB-1'
                )
                """, depositId, transactionNo, channelId, MCH_ID, COLLECTION_SECRET);
        Map<String, String> callback = new LinkedHashMap<>(Map.of(
                "merchantId", MCH_ID, "reference", transactionNo, "payMethod", "15002",
                "amount", "100.00", "realAmount", "95.25", "state", "success",
                "transactionId", "KAKA-CB-1"));
        callback.put("sign", kakaPaySigner.sign(callback, COLLECTION_SECRET));
        for (int delivery = 0; delivery < 2; delivery++) {
            given().contentType(ContentType.JSON).body(callback)
                    .post("/api/provider-callback/collection/{transactionNo}", transactionNo)
                    .then().statusCode(200).body(equalTo("ok"));
        }
        assertThat(jdbc.queryForObject("SELECT balance FROM nv_customer WHERE id = ?",
                BigDecimal.class, customerId)).isEqualByComparingTo("95.25");
        assertThat(jdbc.queryForObject("SELECT paid_amount FROM nv_deposit WHERE id = ?",
                BigDecimal.class, depositId)).isEqualByComparingTo("95.25");
        assertThat(jdbc.queryForObject("SELECT status FROM nv_deposit WHERE id = ?",
                String.class, depositId)).isEqualTo("PAID");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_payment_sub_transaction WHERE transaction_no = ?",
                Integer.class, transactionNo)).isEqualTo(1);
        assertThat(jdbc.queryForList("SELECT result FROM nv_provider_callback_log WHERE transaction_no = ? ORDER BY id",
                String.class, transactionNo)).containsExactly("APPLIED", "DUPLICATE");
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

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
