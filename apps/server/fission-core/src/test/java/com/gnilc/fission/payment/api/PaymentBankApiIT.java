package com.gnilc.fission.payment.api;

import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestSupport;
import com.gnilc.fission.payment.entity.dto.PaymentChannelDto;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.test.annotation.ApiTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import static com.gnilc.fission.admin.support.AdminApiTestConfiguration.grantDefaultAdminRoles;
import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

@ApiTest
@Import({AdminApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(
        classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
class PaymentBankApiIT extends AdminApiTestSupport {
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PaymentChannelService channels;
    @Autowired
    private com.gnilc.fission.payment.service.PaymentBankService banks;
    @org.springframework.boot.test.mock.mockito.MockBean
    private com.gnilc.fission.payment.http.PaymentProviderHttpClient providerHttp;

    @BeforeEach
    void grantPaymentBankImportCapability() {
        grantDefaultAdminRoles(jdbc, "finance:payment-bank:manage");
    }

    @Test
    @org.junit.jupiter.api.extension.ExtendWith(org.springframework.boot.test.system.OutputCaptureExtension.class)
    void synchronizationUsesOnlyTheFirstEligibleChannelPerProvider(
            org.springframework.boot.test.system.CapturedOutput output) throws Exception {
        TokenPair admin = loginAsDefaultAdmin();
        synchronize(admin).body("data.succeededCount", equalTo(0)).body("data.failedCount", equalTo(0));
        createBankQueryChannel("101", 1, true, true);
        createBankQueryChannel("102", 10, true, true);
        createBankQueryChannel("103", 10, true, true);
        createBankQueryChannel("104", 20, false, true);
        createBankQueryChannel("105", 30, true, false);
        org.mockito.Mockito.when(providerHttp.get(org.mockito.ArgumentMatchers.any(java.net.URI.class)))
                .thenReturn(providerResponse("{\"success\":true,\"result\":[{\"bankCode\":\"001\",\"bankName\":\"Bank\"}]}"));
        synchronize(admin).body("data.succeededCount", equalTo(1)).body("data.failedCount", equalTo(0));
        assertThat(output.getOut()).contains(
                "Skipping bank list synchronization because the Provider is unsupported or the query secret is empty:",
                "unsupported=false, secretEmpty=true");
        assertThat(output.getOut()).doesNotContain("test-secret");
        org.mockito.Mockito.verify(providerHttp).get(org.mockito.ArgumentMatchers.argThat(
                uri -> uri.getPath().equals("/v1/trans/payBanks") && uri.getQuery().contains("appId=102")));
        org.mockito.Mockito.verifyNoMoreInteractions(providerHttp);
        assertThat(jdbc.queryForList("SELECT bank_code FROM nv_payment_provider_bank_code", String.class))
                .containsExactly("001");

        org.mockito.Mockito.clearInvocations(providerHttp);
        org.mockito.Mockito.when(providerHttp.get(org.mockito.ArgumentMatchers.any(java.net.URI.class)))
                .thenReturn(providerResponse("{\"success\":false,\"result\":[]}"));
        synchronize(admin).body("data.succeededCount", equalTo(0)).body("data.failedCount", equalTo(1));
        assertThat(output.getOut()).contains("stage=QUERY", "SHPay bank list response is invalid");
        org.mockito.Mockito.verify(providerHttp).get(org.mockito.ArgumentMatchers.argThat(
                uri -> uri.getPath().equals("/v1/trans/payBanks")));
        org.mockito.Mockito.verifyNoMoreInteractions(providerHttp);
        assertThat(jdbc.queryForList("SELECT bank_code FROM nv_payment_provider_bank_code", String.class))
                .containsExactly("001");
    }

    @Test
    void synchronizationNormalizesNamesAndPreservesOpaqueCodesAndExistingChoices() throws Exception {
        TokenPair admin = loginAsDefaultAdmin();
        importBatch(admin, "normal", "xingqiupay", """
                [{"name":"Hope PSB","bankCode":"HopePSB"},
                 {"name":"Ours Microfinance Bank","bankCode":"retired-code"},
                 {"name":"Retired Bank","bankCode":"retired-bank"}]
                """).body("code", equalTo(0));
        importBatch(admin, "normal", "shpay", """
                [{"name":"Hope PSB","bankCode":"OTHER"}]
                """).body("code", equalTo(0));
        Long hopeId = jdbc.queryForObject("SELECT id FROM nv_payment_bank WHERE symbol='HOPEPSB'", Long.class);
        jdbc.update("UPDATE nv_payment_bank SET enabled=0 WHERE id=?", hopeId);
        createXingQiuSynchronizationSource();
        var rows = new com.fasterxml.jackson.databind.ObjectMapper().readTree("""
                [{"bank_name":"BOLD MICROFINANCE BANK","bank_code":"BOLD MICROFINANCE BANK"},
                 {"bank_name":"Bold  MICROFINANCE BANK","bank_code":"Bold  MICROFINANCE BANK"},
                 {"bank_name":"Hope PSB","bank_code":"Hope PSB"},
                 {"bank_name":"HopePSB","bank_code":"HopePSB"},
                 {"bank_name":"Ours  MICROFINANCE BANK","bank_code":"Ours  MICROFINANCE BANK"},
                 {"bank_name":"Ours MICROFINANCE BANK","bank_code":"Ours MICROFINANCE BANK"},
                 {"bank_name":"Providus Bank ","bank_code":"Providus Bank "},
                 {"bank_name":"Safetrust Mortgage Bank Limited ","bank_code":"Safetrust Mortgage Bank Limited "}]
                """);
        mockXingQiuBankRows(rows);
        synchronize(admin).body("data.succeededCount", equalTo(1)).body("data.failedCount", equalTo(0));
        var codes = jdbc.queryForList("SELECT bank_code FROM nv_payment_provider_bank_code WHERE provider='xingqiupay' ORDER BY bank_code", String.class);
        assertThat(codes).containsExactlyInAnyOrder("BOLD MICROFINANCE BANK", "HopePSB", "Ours  MICROFINANCE BANK",
                "Providus Bank ", "Safetrust Mortgage Bank Limited ");
        assertThat(jdbc.queryForObject("SELECT name FROM nv_payment_bank WHERE symbol='PROVIDUSBANK'", String.class)).isEqualTo("Providus Bank");
        assertThat(jdbc.queryForObject("SELECT id FROM nv_payment_bank WHERE symbol='HOPEPSB'", Long.class)).isEqualTo(hopeId);
        assertThat(jdbc.queryForObject("SELECT enabled FROM nv_payment_bank WHERE id=?", Boolean.class, hopeId)).isFalse();
        assertThat(jdbc.queryForObject("SELECT bank_code FROM nv_payment_provider_bank_code WHERE provider='shpay'", String.class)).isEqualTo("OTHER");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_payment_bank WHERE symbol='RETIREDBANK'", Integer.class)).isEqualTo(1);
        // A changed response order must not replace a still-supported choice.
        var reversed = new com.fasterxml.jackson.databind.ObjectMapper().createArrayNode();
        for (int i = rows.size() - 1; i >= 0; i--) reversed.add(rows.get(i));
        mockXingQiuBankRows(reversed);
        synchronize(admin).body("data.succeededCount", equalTo(1));
        assertThat(jdbc.queryForList("SELECT bank_code FROM nv_payment_provider_bank_code WHERE provider='xingqiupay' ORDER BY bank_code", String.class)).isEqualTo(codes);
        // Manual input keeps its own strict validation even after synchronization supports opaque codes.
        importBatch(admin, "normal", "xingqiupay", """
                [{"name":"Providus Bank ","bankCode":"Providus Bank "}]
                """).body("code", equalTo(10001));
        importBatch(admin, "normal", "xingqiupay", """
                [{"name":"Providus Bank","bankCode":"Providus Bank "}]
                """).body("code", equalTo(10001));
    }

    @Test
    @org.junit.jupiter.api.extension.ExtendWith(org.springframework.boot.test.system.OutputCaptureExtension.class)
    void synchronizationReportsImportRowAndQueryStageWithoutLeakingProviderErrors(
            org.springframework.boot.test.system.CapturedOutput output) throws Exception {
        createXingQiuSynchronizationSource();
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        mockXingQiuBankRows(mapper.readTree("""
                [{"bank_name":"Original Bank","bank_code":"001"}]
                """));
        assertThat(banks.synchronizeBanks().getSucceededCount()).isEqualTo(1);
        var original = jdbc.queryForList("SELECT * FROM nv_payment_provider_bank_code ORDER BY id");
        mockXingQiuBankRows(mapper.readTree("""
                [{"bank_name":"One Bank","bank_code":"same-code"},
                 {"bank_name":"Other Bank","bank_code":"same-code"}]
                """));
        assertThat(banks.synchronizeBanks().getFailedCount()).isEqualTo(1);
        assertThat(jdbc.queryForList("SELECT * FROM nv_payment_provider_bank_code ORDER BY id")).isEqualTo(original);
        assertThat(output.getOut()).contains("stage=IMPORT", "row 2 reuses a Bank Code", "validateSynchronizedRows");
        org.mockito.Mockito.doReturn(providerResponse("{\"code\":40004,\"message\":\"do-not-log-provider-payload test-secret\",\"data\":null}"))
                .when(providerHttp).get(org.mockito.ArgumentMatchers.any(java.net.URI.class), org.mockito.ArgumentMatchers.anyMap());
        assertThat(banks.synchronizeBanks().getFailedCount()).isEqualTo(1);
        assertThat(output.getOut()).contains("stage=QUERY", "CHANNEL_DISCOVERY", "QUERY_REJECTED_40004", "ProtocolException");
        assertThat(output.getOut()).doesNotContain("do-not-log-provider-payload", "test-secret");
        assertThat(jdbc.queryForList("SELECT * FROM nv_payment_provider_bank_code ORDER BY id")).isEqualTo(original);
    }

    private void createXingQiuSynchronizationSource() {
        PaymentChannelDto channel = new PaymentChannelDto();
        channel.setTitle("XingQiu bank query");
        channel.setProvider(PaymentProvider.XINGQIUPAY);
        channel.setMchId("merchant-test");
        channel.setAppId("app_test");
        channel.setCollectionSecret("test-secret");
        channel.setTransferSecret("test-secret");
        channel.setBankListQuerySecret("test-secret");
        channel.setPriority(0);
        channel.setEnabled(true);
        channels.create(channel);
    }

    private void mockXingQiuBankRows(com.fasterxml.jackson.databind.JsonNode rows) throws Exception {
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        org.mockito.Mockito.doAnswer(invocation -> {
                    java.net.URI uri = invocation.getArgument(0);
                    if (uri.getPath().endsWith("/payout/channels")) {
                        return providerResponse("{\"code\":0,\"data\":{\"total\":1,\"list\":[{\"channel_code\":\"ngn_bank_01\",\"currency\":\"NGN\",\"usage_type\":\"payout\"}]}}");
                    }
                    assertThat(uri.getPath()).endsWith("/payout/banks");
                    assertThat(uri.getQuery()).isEqualTo("channel_code=ngn_bank_01");
                    return providerResponse(mapper.writeValueAsString(java.util.Map.of("code", 0,
                            "data", java.util.Map.of("currency", "NGN", "total", rows.size(), "list", rows))));
                }).when(providerHttp).get(org.mockito.ArgumentMatchers.any(java.net.URI.class), org.mockito.ArgumentMatchers.anyMap());
    }

    private io.restassured.response.ValidatableResponse synchronize(TokenPair admin) {
        return given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/payment-bank/synchronize").then().statusCode(200).body("code", equalTo(0));
    }

    private void createBankQueryChannel(String appId, int priority, boolean enabled, boolean queryEnabled) {
        PaymentChannelDto channel = new PaymentChannelDto();
        channel.setTitle("Bank query " + appId);
        channel.setProvider(PaymentProvider.SHPAY);
        channel.setMchId("123");
        channel.setAppId(appId);
        channel.setCollectionSecret("test-secret");
        channel.setTransferSecret("test-secret");
        channel.setBankListQuerySecret(queryEnabled ? "test-secret" : null);
        channel.setPriority(priority);
        channel.setEnabled(enabled);
        channels.create(channel);
    }

    @Test
    void manualOverwriteWaitsForInFlightBankListQuery() throws Exception {
        createSynchronizationSource();
        java.util.concurrent.CountDownLatch fetching = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch releaseResponse = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch manualStarted = new java.util.concurrent.CountDownLatch(1);
        org.mockito.Mockito.when(providerHttp.get(org.mockito.ArgumentMatchers.any(java.net.URI.class)))
                .thenAnswer(invocation -> {
                    fetching.countDown();
                    if (!releaseResponse.await(10, java.util.concurrent.TimeUnit.SECONDS)) {
                        throw new IllegalStateException("test response was not released");
                    }
                    return providerResponse("{\"success\":true,\"result\":[{\"bankCode\":\"OLD\",\"bankName\":\"Bank\"}]}");
                });
        java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var synchronization = executor.submit(() -> banks.synchronizeBanks());
            assertThat(fetching.await(10, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
            var manual = executor.submit(() -> {
                manualStarted.countDown();
                var batch = new com.gnilc.fission.payment.entity.dto.PaymentBankImportDto();
                batch.setProvider(com.gnilc.fission.payment.entity.enums.PaymentProvider.SHPAY);
                batch.setMode(com.gnilc.fission.payment.entity.enums.PaymentBankImportMode.OVERWRITE);
                var row = new com.gnilc.fission.payment.entity.dto.PaymentBankImportRowDto();
                row.setName("Bank");
                row.setBankCode("NEW");
                batch.setBanks(java.util.List.of(row));
                return banks.importBanks(batch);
            });
            assertThat(manualStarted.await(10, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
            org.assertj.core.api.Assertions.assertThatThrownBy(
                    () -> manual.get(200, java.util.concurrent.TimeUnit.MILLISECONDS))
                    .isInstanceOf(java.util.concurrent.TimeoutException.class);
            releaseResponse.countDown();
            synchronization.get(10, java.util.concurrent.TimeUnit.SECONDS);
            manual.get(10, java.util.concurrent.TimeUnit.SECONDS);
            assertThat(jdbc.queryForList("SELECT bank_code FROM nv_payment_provider_bank_code", String.class))
                    .containsExactly("NEW");
        } finally {
            releaseResponse.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(10, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void scheduledServiceUsesConfiguredEnabledSourceAndTheSameAtomicOverwrite() throws Exception {
        TokenPair admin = loginAsDefaultAdmin();
        importBatch(admin, "normal", "shpay", """
                [{"name":"Access Bank","bankCode":"001"},{"name":"Old Bank","bankCode":"002"}]
                """).body("code", equalTo(0));
        Long bankId = jdbc.queryForObject("SELECT id FROM nv_payment_bank WHERE symbol='ACCESSBANK'", Long.class);
        createSynchronizationSource();
        org.mockito.Mockito.when(providerHttp.get(org.mockito.ArgumentMatchers.any(java.net.URI.class)))
                .thenReturn(providerResponse(
                        "{\"success\":true,\"result\":[{\"bankCode\":\"009\",\"bankName\":\"ACCESS BANK\"}]}"));
        banks.synchronizeBanks();
        assertThat(jdbc.queryForList("SELECT bank_code FROM nv_payment_provider_bank_code", String.class))
                .containsExactly("009");
        assertThat(jdbc.queryForObject("SELECT id FROM nv_payment_bank WHERE symbol='ACCESSBANK'", Long.class)).isEqualTo(bankId);
        org.mockito.Mockito.when(providerHttp.get(org.mockito.ArgumentMatchers.any(java.net.URI.class)))
                .thenReturn(providerResponse(
                        "{\"success\":true,\"result\":[]}"));
        banks.synchronizeBanks();
        assertThat(jdbc.queryForList("SELECT bank_code FROM nv_payment_provider_bank_code", String.class))
                .containsExactly("009");
        org.mockito.Mockito.when(providerHttp.get(org.mockito.ArgumentMatchers.any(java.net.URI.class)))
                .thenReturn(providerResponse(
                        "{\"success\":false,\"result\":[]}"));
        banks.synchronizeBanks();
        assertThat(jdbc.queryForList("SELECT bank_code FROM nv_payment_provider_bank_code", String.class))
                .containsExactly("009");
        org.mockito.Mockito.clearInvocations(providerHttp);
        jdbc.update("UPDATE nv_payment_channel SET enabled=0 WHERE title='Bank source'");
        banks.synchronizeBanks();
        org.mockito.Mockito.verifyNoInteractions(providerHttp);
    }

    @Test
    void overwriteRetainsBankIdentityAndOtherProvidersAndRollsBackWriteFailure() {
        TokenPair admin = loginAsDefaultAdmin();
        importBatch(admin, "normal", "suppay", """
                [{"name":"Access Bank","bankCode":"001"},{"name":"Old Bank","bankCode":"002"}]
                """).body("code", equalTo(0));
        importBatch(admin, "normal", "nekpay", """
                [{"name":"Access Bank","bankCode":"NGR001"}]
                """).body("code", equalTo(0));
        Long bankId = jdbc.queryForObject("SELECT id FROM nv_payment_bank WHERE symbol='ACCESSBANK'", Long.class);
        jdbc.update("UPDATE nv_payment_bank SET enabled=0 WHERE id=?", bankId);
        importBatch(admin, "overwrite", "suppay", """
                [{"name":"ACCESS BANK","bankCode":"009"}]
                """).body("code", equalTo(0));
        assertThat(jdbc.queryForObject("SELECT id FROM nv_payment_bank WHERE symbol='ACCESSBANK'", Long.class)).isEqualTo(bankId);
        assertThat(jdbc.queryForObject("SELECT name FROM nv_payment_bank WHERE id=?", String.class, bankId)).isEqualTo("Access Bank");
        assertThat(jdbc.queryForObject("SELECT enabled FROM nv_payment_bank WHERE id=?", Boolean.class, bankId)).isFalse();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_payment_bank", Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForList("SELECT bank_code FROM nv_payment_provider_bank_code ORDER BY bank_code", String.class))
                .containsExactly("009", "NGR001");
        importBatch(admin, "overwrite", "suppay", "[]").body("code", equalTo(10001));
        // Inject a database failure after DELETE and an earlier successful INSERT.
        jdbc.execute("""
                CREATE TRIGGER reject_test_bank_code BEFORE INSERT ON nv_payment_provider_bank_code
                FOR EACH ROW BEGIN
                  IF NEW.bank_code = 'FAIL' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'test failure'; END IF;
                END
                """);
        try {
            importBatch(admin, "overwrite", "suppay", """
                    [{"name":"New Bank","bankCode":"010"},{"name":"Access Bank","bankCode":"FAIL"}]
                    """).body("code", org.hamcrest.Matchers.not(equalTo(0)));
        } finally {
            jdbc.execute("DROP TRIGGER reject_test_bank_code");
        }
        assertThat(jdbc.queryForList("SELECT bank_code FROM nv_payment_provider_bank_code ORDER BY bank_code", String.class))
                .containsExactly("009", "NGR001");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_payment_bank", Integer.class)).isEqualTo(2);
    }

    private void createSynchronizationSource() {
        jdbc.update("""
                INSERT INTO nv_payment_channel
                (
                    del, create_time, title, provider, mch_id, app_id, collection_secret, transfer_secret, bank_list_query_secret, enabled
                )
                VALUES (
                    0, UTC_TIMESTAMP(6), 'Bank source', 'shpay', '123', '456', 'test-secret', 'test-secret', 'test-secret', 1
                )
                """);
    }

    private com.gnilc.fission.payment.http.ProviderHttpResponse providerResponse(String body) throws Exception {
        return com.gnilc.fission.payment.http.ProviderHttpResponse.fromBytes(
                200, body.getBytes(java.nio.charset.StandardCharsets.UTF_8), "application/json");
    }

    private io.restassured.response.ValidatableResponse importBatch(
            TokenPair admin, String mode, String provider, String banks) {
        return given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"provider\":\"" + provider + "\",\"mode\":\"" + mode + "\",\"banks\":" + banks + "}")
                .post("/api/payment-bank/import").then();
    }

    @Test
    void importMergesBySymbolAndPreservesExistingBankPresentation() {
        TokenPair admin = loginAsDefaultAdmin();
        String invalidBatch = """
                {
                  "provider":"suppay",
                  "banks":[
                    {"name":"Access Bank","bankCode":"044"},
                    {"name":"","bankCode":"011"}
                  ]
                }
                """;

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(invalidBatch)
                .post("/api/payment-bank/import")
                .then().statusCode(200)
                .body("code", equalTo(10001))
                .body("message", equalTo(
                        "Enter a valid Bank Name for import row 2."));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_payment_bank", Integer.class))
                .isZero();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "provider":"suppay",
                          "banks":[
                            {"name":"Patrick   Gold","bankCode":"044"},
                            {"name":"PATRICK GOLD","bankCode":"044"},
                            {"name":"First Bank","bankCode":"011"}
                          ]
                        }
                        """)
                .post("/api/payment-bank/import")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.createdCount", equalTo(2))
                .body("data.mergedCount", equalTo(0))
                .body("data.unchangedCount", equalTo(0));
        jdbc.update("""
                UPDATE nv_payment_bank
                   SET enabled = 0
                 WHERE symbol = 'PATRICKGOLD'
                """);

        String nekPayBatch = """
                {
                  "provider":"nekpay",
                  "banks":[
                    {"name":"patrick gold","bankCode":"NGR044"},
                    {"name":"First Bank","bankCode":"NGR011"}
                  ]
                }
                """;
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(nekPayBatch)
                .post("/api/payment-bank/import")
                .then().statusCode(200)
                .body("data.createdCount", equalTo(0))
                .body("data.mergedCount", equalTo(2))
                .body("data.unchangedCount", equalTo(0));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(nekPayBatch)
                .post("/api/payment-bank/import")
                .then().statusCode(200)
                .body("data.createdCount", equalTo(0))
                .body("data.mergedCount", equalTo(0))
                .body("data.unchangedCount", equalTo(2));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {"currentPage":1,"pageSize":1,"name":"Patrick"}
                        """)
                .post("/api/payment-bank/page")
                .then().statusCode(200)
                .body("data.totalCount", equalTo(1))
                .body("data.list[0].name", equalTo("Patrick   Gold"))
                .body("data.list[0].enabled", equalTo(false))
                .body("data.list[0].providerBankCodes"
                                + ".find { it.provider == 'suppay' }"
                                + ".bankCode",
                        equalTo("044"))
                .body("data.list[0].providerBankCodes"
                                + ".find { it.provider == 'nekpay' }"
                                + ".bankCode",
                        equalTo("NGR044"));
    }

    @Test
    void importRejectsConflictingCodesAtomically() {
        TokenPair admin = loginAsDefaultAdmin();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "provider":"suppay",
                          "banks":[
                            {"name":"Patrick Gold","bankCode":"044"},
                            {"name":"PATRICK   GOLD","bankCode":"999"}
                          ]
                        }
                        """)
                .post("/api/payment-bank/import")
                .then().statusCode(200)
                .body("code", equalTo(10001))
                .body("message", equalTo(
                        "Payment Bank Import row 2 conflicts with another Bank Name mapping."));

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_payment_bank", Integer.class))
                .isZero();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_payment_provider_bank_code",
                Integer.class)).isZero();
    }
}
