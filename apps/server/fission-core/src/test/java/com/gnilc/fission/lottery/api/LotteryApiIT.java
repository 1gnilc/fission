package com.gnilc.fission.lottery.api;

import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.common.config.MyMetaObjectHandler;
import com.gnilc.fission.payment.entity.bo.PaymentSubTransactionBo;
import com.gnilc.fission.admin.support.AdminApiTestConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestSupport;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.fission.utils.IdUtils;
import com.gnilc.fission.lottery.service.LotteryScheduler;
import com.gnilc.fission.lottery.service.LotterySettlementService;
import com.gnilc.test.annotation.ApiTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.time.Instant;
import java.time.Clock;
import java.time.ZoneOffset;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeoutException;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.ArgumentMatchers.any;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static com.gnilc.fission.admin.support.AdminApiTestConfiguration.grantDefaultAdminRoles;

@ApiTest
@Import({AdminApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
class LotteryApiIT extends AdminApiTestSupport {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private LotteryScheduler scheduler;
    @Autowired private LotterySettlementService settlement;
    @MockBean private Clock clock;
    @MockBean private TaskScheduler taskScheduler;
    @SpyBean private MyMetaObjectHandler timestamps;

    @BeforeEach
    void controlTime() {
        when(clock.instant()).thenReturn(Instant.now());
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
    }

    @Test
    void publicResultsAreAbsentBeforeAnyRoundSettles() {
        given().contentType(ContentType.JSON).body("{}")
                .post("/api/lottery/published")
                .then().statusCode(200).body("code", equalTo(0))
                .body("data", nullValue());
    }

    @Test
    void prizeInputKeepsTwoEffectiveDecimalsWithoutRounding() {
        grantDefaultAdminRoles(jdbc, "lottery:manage");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        Instant start = clock.instant().plusSeconds(3600);
        var input = new java.util.HashMap<>(round("Reward precision", start, start.plusSeconds(3600)));
        input.put("prizes", IntStream.rangeClosed(1, 10).mapToObj(tier ->
                Map.of("tier", tier, "slotCount", 1, "amount", "100.001")).toList());
        post(admin, "/lottery-admin/create", input).then().statusCode(200).body("code", not(0));
        input.put("prizes", IntStream.rangeClosed(1, 10).mapToObj(tier ->
                Map.of("tier", tier, "slotCount", 1, "amount", "100.010000")).toList());
        String id = post(admin, "/lottery-admin/create", input).then().statusCode(200).body("code", equalTo(0)).extract().path("data");
        post(admin, "/lottery-admin/info/" + id, Map.of()).then().body("data.prizes[0].amount", equalTo("100.01"));
    }

    @Test
    void concurrentPaymentsCannotLetALaterAcceptanceReplaceTheFirst() throws Exception {
        grantDefaultAdminRoles(jdbc, "lottery:manage", "finance:deposit:process");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        register("79000000041", "666888");
        Long referrerId = customerId("79000000041");
        String invitation = jdbc.queryForObject("SELECT invitation_code FROM nv_customer WHERE id = ?", String.class, referrerId);
        register("79000000042", invitation);
        String customer = customerAuth("79000000041");
        Long depositor = customerId("79000000042");
        String firstPayment = pendingDeposit(depositor);
        String secondPayment = pendingDeposit(depositor);
        Instant beforeStart = clock.instant();
        String roundId = post(admin, "/lottery-admin/create", round("Concurrent first payment", beforeStart.plusSeconds(60), beforeStart.plusSeconds(3600)))
                .then().body("code", equalTo(0)).extract().path("data");
        post(admin, "/lottery-admin/enable/" + roundId, Map.of()).then().body("code", equalTo(0));
        CountDownLatch sampledFirstTime = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        // Supply time and scheduling at the timestamp adapter; payment application and SQL remain real.
        doAnswer(invocation -> {
            invocation.callRealMethod();
            MetaObject meta = invocation.getArgument(0);
            if (meta.getOriginalObject() instanceof PaymentSubTransactionBo payment) {
                payment.setCreateTime(clock.instant());
                if (firstPayment.equals(payment.getTransactionNo())) {
                    sampledFirstTime.countDown();
                    if (!releaseFirst.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out releasing first payment");
                }
            }
            return null;
        }).when(timestamps).insertFill(any(MetaObject.class));
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> complete(admin, firstPayment));
            assertThat(sampledFirstTime.await(5, TimeUnit.SECONDS)).isTrue();
            when(clock.instant()).thenReturn(beforeStart.plusSeconds(120));
            var second = executor.submit(() -> complete(admin, secondPayment));
            try {
                second.get(2, TimeUnit.SECONDS);
            } catch (TimeoutException expectedWhileCustomerIsLocked) {
                assertThat(first.isDone()).isFalse();
            } finally {
                releaseFirst.countDown();
            }
            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);
            post(customer, "/lottery/my-entry/page", Map.of("roundId", roundId))
                    .then().body("code", equalTo(0)).body("data.totalCount", equalTo(0));
        } finally {
            releaseFirst.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void participationIncludesStartButExcludesDrawUsingTheAcceptedPaymentInstant() {
        grantDefaultAdminRoles(jdbc, "lottery:manage", "finance:deposit:process");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        register("79000000051", "666888");
        Long referrer = customerId("79000000051");
        String invitation = jdbc.queryForObject("SELECT invitation_code FROM nv_customer WHERE id = ?", String.class, referrer);
        String customer = customerAuth("79000000051");
        Instant start = clock.instant().plusSeconds(60).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        Instant draw = start.plusSeconds(60);
        String id = post(admin, "/lottery-admin/create", round("Exact participation bounds", start, draw))
                .then().body("code", equalTo(0)).extract().path("data");
        post(admin, "/lottery-admin/enable/" + id, Map.of()).then().body("code", equalTo(0));
        doAnswer(invocation -> {
            invocation.callRealMethod();
            MetaObject meta = invocation.getArgument(0);
            if (meta.getOriginalObject() instanceof PaymentSubTransactionBo payment) {
                payment.setCreateTime(clock.instant());
            }
            return null;
        }).when(timestamps).insertFill(any(MetaObject.class));
        Instant[] times = { start.minusNanos(1000), start, draw.minusNanos(1000), draw };
        int[] expectedCounts = { 0, 1, 2, 2 };
        for (int index = 0; index < times.length; index++) {
            String phone = "7900000006" + index;
            register(phone, invitation);
            when(clock.instant()).thenReturn(times[index]);
            complete(admin, pendingDeposit(customerId(phone)));
            post(customer, "/lottery/my-entry/page", Map.of("roundId", id))
                    .then().body("code", equalTo(0)).body("data.totalCount", equalTo(expectedCounts[index]));
        }
    }

    @Test
    void operatorCreatesTenPrizesAndRejectsOverlappingRounds() {
        grantDefaultAdminRoles(jdbc, "lottery:manage");
        String auth = bearer(loginAsDefaultAdmin().getAccessToken());
        Instant start = Instant.now().plusSeconds(3600);
        Map<String, Object> request = round("First round", start, start.plusSeconds(3600));
        String id = post(auth, "/lottery-admin/create", request)
                .then().statusCode(200).body("code", equalTo(0))
                .extract().path("data");
        post(auth, "/lottery-admin/info/" + id, Map.of())
                .then().statusCode(200).body("code", equalTo(0))
                .body("data.name", equalTo("First round"))
                .body("data.progressStatus", equalTo("NOT_STARTED"))
                .body("data.activityStatus", equalTo("DISABLED"))
                .body("data.prizes", hasSize(10))
                .body("data.prizes[0].amount", equalTo("100.00"));
        post(auth, "/lottery-admin/create", request)
                .then().statusCode(200).body("code", not(0));
        post(bearer(loginAsLimitedAdmin().getAccessToken()), "/lottery-admin/page", Map.of())
                .then().statusCode(403);
    }

    @Test
    void firstPaymentsGrantOnlyTheDirectReferrerOneNumberPerNewCustomer() {
        grantDefaultAdminRoles(jdbc, "lottery:manage", "finance:deposit:process");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        register("79000000001", "666888");
        Long referrerId = customerId("79000000001");
        String invitation = jdbc.queryForObject("SELECT invitation_code FROM nv_customer WHERE id = ?", String.class, referrerId);
        register("79000000002", invitation);
        register("79000000003", invitation);
        String referrer = customerAuth("79000000001");
        Instant now = Instant.now();
        String roundId = post(admin, "/lottery-admin/create", round("First payments", now, now.plusSeconds(3600)))
                .then().statusCode(200).body("code", equalTo(0)).extract().path("data");
        post(admin, "/lottery-admin/enable/" + roundId, Map.of()).then().body("code", equalTo(0));
        String firstPayment = pendingDeposit(customerId("79000000002"));
        complete(admin, firstPayment);
        complete(admin, firstPayment);
        complete(admin, pendingDeposit(customerId("79000000002")));
        complete(admin, pendingDeposit(customerId("79000000003")));
        post(referrer, "/lottery/my-entry/page", Map.of("roundId", roundId))
                .then().statusCode(200).body("code", equalTo(0))
                .body("data.totalCount", equalTo(2))
                .body("data.list", hasSize(2))
                .body("data.list[0].roundId", equalTo(roundId));
        post(customerAuth("79000000002"), "/lottery/my-entry/page", Map.of("roundId", roundId, "customerId", referrerId))
                .then().statusCode(200).body("code", equalTo(0)).body("data.totalCount", equalTo(0));
    }

    private void register(String phone, String invitation) {
        given().contentType(ContentType.JSON).body(Map.of("dialCode", "234", "phone", phone,
                        "password", "Strong#456", "invitationCode", invitation))
                .post("/api/customer/register").then().statusCode(200).body("code", equalTo(0));
    }

    @Test
    void selectedNumbersBelongToTheirCustomerAndVirtualWinnersDoNotAddEntries() {
        grantDefaultAdminRoles(jdbc, "lottery:manage", "finance:deposit:process");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        register("79000000011", "666888");
        Long referrerId = customerId("79000000011");
        String invitation = jdbc.queryForObject("SELECT invitation_code FROM nv_customer WHERE id = ?", String.class, referrerId);
        register("79000000012", invitation);
        String customer = customerAuth("79000000011");
        Instant now = Instant.now();
        String id = post(admin, "/lottery-admin/create", round("Selected numbers", now.minusSeconds(60), now.plusSeconds(3600)))
                .then().body("code", equalTo(0)).extract().path("data");
        post(admin, "/lottery-admin/enable/" + id, Map.of()).then().body("code", equalTo(0));
        complete(admin, pendingDeposit(customerId("79000000012")));
        String number = post(customer, "/lottery/my-entry/page", Map.of("roundId", id))
                .then().body("code", equalTo(0)).extract().path("data.list[0].number");
        Map<String, Object> real = Map.of("tier", 1, "customerId", referrerId, "number", number);
        Map<String, Object> virtual = Map.of("tier", 2, "dialCode", "234", "phone", "8001234567");
        post(admin, "/lottery-admin/winners/" + id, Map.of("winners", List.of(real, virtual)))
                .then().statusCode(200).body("code", equalTo(0));
        post(admin, "/lottery-admin/info/" + id, Map.of()).then().body("data.winners", hasSize(2));
        given().contentType(ContentType.JSON).body("{}").post("/api/lottery/current")
                .then().body("code", equalTo(0)).body("data.entryCount", equalTo("26"));
        post(admin, "/lottery-admin/winners/" + id, Map.of("winners", List.of(real,
                        Map.of("tier", 2, "customerId", referrerId, "number", number))))
                .then().statusCode(200).body("code", not(0));
        post(admin, "/lottery-admin/winners/" + id, Map.of("winners", List.of(
                        Map.of("tier", 1, "customerId", customerId("79000000012"), "number", number))))
                .then().statusCode(200).body("code", not(0));
        given().contentType(ContentType.JSON).body("{}").post("/api/lottery/published")
                .then().body("code", equalTo(0)).body("data", nullValue());
    }

    @Test
    void scheduledDrawSettlesAtomicallyAndConcurrentRepeatsCannotPayAgain() throws Exception {
        grantDefaultAdminRoles(jdbc, "lottery:manage", "finance:deposit:process");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        register("79000000021", "666888");
        Long referrerId = customerId("79000000021");
        String invitation = jdbc.queryForObject("SELECT invitation_code FROM nv_customer WHERE id = ?", String.class, referrerId);
        register("79000000022", invitation);
        register("79000000023", invitation);
        String customer = customerAuth("79000000021");
        Instant now = clock.instant();
        Instant draw = now.plusSeconds(3600);
        Map<String, Object> configuration = new java.util.HashMap<>(round("Two winning numbers", now.minusSeconds(60), draw));
        configuration.put("prizes", IntStream.rangeClosed(1, 10).mapToObj(tier ->
                Map.of("tier", tier, "slotCount", tier == 1 ? 2 : 1, "amount", "100.00")).toList());
        String id = post(admin, "/lottery-admin/create", configuration).then().body("code", equalTo(0)).extract().path("data");
        post(admin, "/lottery-admin/enable/" + id, Map.of()).then().body("code", equalTo(0));
        scheduler.advance();
        complete(admin, pendingDeposit(customerId("79000000022")));
        complete(admin, pendingDeposit(customerId("79000000023")));
        List<String> numbers = post(customer, "/lottery/my-entry/page", Map.of("roundId", id))
                .then().body("code", equalTo(0)).extract().path("data.list.number");
        List<Map<String, Object>> winners = new ArrayList<>();
        numbers.forEach(number -> winners.add(Map.of("tier", 1, "customerId", referrerId, "number", number)));
        for (int tier = 2; tier <= 10; tier++) {
            winners.add(Map.of("tier", tier, "dialCode", "234", "phone", "800123456" + tier));
        }
        post(admin, "/lottery-admin/winners/" + id, Map.of("winners", winners)).then().body("code", equalTo(0));
        post(customer, "/lottery/my-entry/page", Map.of("roundId", id)).then()
                .body("data.list[0].tier", nullValue()).body("data.list[0].amount", nullValue());
        String balanceBefore = given().header("Authorization", customer).get("/api/customer/user-info")
                .then().body("code", equalTo(0)).extract().path("data.balance");
        when(clock.instant()).thenReturn(draw);
        Long failingWinner = jdbc.queryForObject("SELECT id FROM nv_lottery_winner WHERE number_id = ?", Long.class, numbers.get(0));
        jdbc.execute("""
                CREATE TRIGGER lottery_reward_failure BEFORE INSERT ON nv_customer_ledger FOR EACH ROW
                BEGIN
                    IF NEW.type = 'LOTTERY_REWARD' AND NEW.ref = '%s' THEN
                        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Test ledger failure';
                    END IF;
                END
                """.formatted(failingWinner));
        try {
            assertThatThrownBy(() -> settlement.advance(Long.valueOf(id))).isInstanceOf(RuntimeException.class);
            post(admin, "/lottery-admin/info/" + id, Map.of()).then().body("data.progressStatus", equalTo("IN_PROGRESS"));
            post(customer, "/customer-ledger/page", Map.of("type", "LOTTERY_REWARD"))
                    .then().body("data.totalCount", equalTo(0));
            given().header("Authorization", customer).get("/api/customer/user-info")
                    .then().body("data.balance", equalTo(balanceBefore));
        } finally {
            jdbc.execute("DROP TRIGGER lottery_reward_failure");
        }
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> settlement.advance(Long.valueOf(id)));
            var second = executor.submit(() -> settlement.advance(Long.valueOf(id)));
            first.get(15, TimeUnit.SECONDS);
            second.get(15, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }
        scheduler.advance();
        post(admin, "/lottery-admin/info/" + id, Map.of()).then().body("data.progressStatus", equalTo("SETTLED"));
        String balanceAfter = given().header("Authorization", customer).get("/api/customer/user-info")
                .then().body("code", equalTo(0)).extract().path("data.balance");
        assertThat(new BigDecimal(balanceAfter).subtract(new BigDecimal(balanceBefore))).isEqualByComparingTo("200.00");
        post(customer, "/customer-ledger/page", Map.of("type", "LOTTERY_REWARD"))
                .then().body("code", equalTo(0)).body("data.totalCount", equalTo(2));
        post(customer, "/lottery/my-entry/page", Map.of("history", true)).then()
                .body("data.totalCount", equalTo(2)).body("data.list[0].tier", equalTo(1))
                .body("data.list[0].amount", equalTo("100.00"));
        given().contentType(ContentType.JSON).body("{}").post("/api/lottery/published").then()
                .body("code", equalTo(0)).body("data.id", equalTo(id)).body("data.winners", hasSize(11))
                .body("data.winners[0].phone", equalTo("+234 *******0021"));
        post(admin, "/lottery-admin/winners/" + id, Map.of("winners", winners)).then().body("code", not(0));
    }

    @Test
    void disablementPausesProgressAndNeverBackfillsMissedFirstPayments() {
        grantDefaultAdminRoles(jdbc, "lottery:manage", "finance:deposit:process");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        register("79000000031", "666888");
        Long referrer = customerId("79000000031");
        String invitation = jdbc.queryForObject("SELECT invitation_code FROM nv_customer WHERE id = ?", String.class, referrer);
        register("79000000032", invitation);
        register("79000000033", invitation);
        String customer = customerAuth("79000000031");
        Instant now = clock.instant();
        Instant draw = now.plusSeconds(3600);
        String id = post(admin, "/lottery-admin/create", round("Disabled qualification", now.minusSeconds(60), draw))
                .then().body("code", equalTo(0)).extract().path("data");
        configureVirtualWinners(admin, id);
        scheduler.advance();
        post(admin, "/lottery-admin/info/" + id, Map.of()).then().body("data.progressStatus", equalTo("NOT_STARTED"));
        complete(admin, pendingDeposit(customerId("79000000032")));
        post(admin, "/lottery-admin/enable/" + id, Map.of()).then().body("code", equalTo(0));
        scheduler.advance();
        complete(admin, pendingDeposit(customerId("79000000032")));
        complete(admin, pendingDeposit(customerId("79000000033")));
        post(customer, "/lottery/my-entry/page", Map.of("roundId", id)).then().body("data.totalCount", equalTo(1));
        post(admin, "/lottery-admin/disable/" + id, Map.of()).then().body("code", equalTo(0));
        when(clock.instant()).thenReturn(draw.plusSeconds(60));
        scheduler.advance();
        post(admin, "/lottery-admin/info/" + id, Map.of()).then().body("data.progressStatus", equalTo("IN_PROGRESS"));
        post(admin, "/lottery-admin/enable/" + id, Map.of()).then().body("code", equalTo(0));
        scheduler.advance();
        post(admin, "/lottery-admin/info/" + id, Map.of()).then().body("data.progressStatus", equalTo("SETTLED"));
        post(customer, "/lottery/my-entry/page", Map.of("history", true)).then().body("data.totalCount", equalTo(1));
    }

    @Test
    void latestScheduledDrawWinsPublicationAndDisablingItDoesNotFallBack() {
        grantDefaultAdminRoles(jdbc, "lottery:manage");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        Instant now = clock.instant();
        String old = post(admin, "/lottery-admin/create", round("Older round", now, now.plusSeconds(60)))
                .then().body("code", equalTo(0)).extract().path("data");
        String latest = post(admin, "/lottery-admin/create", round("Latest round", now.plusSeconds(60), now.plusSeconds(120)))
                .then().body("code", equalTo(0)).extract().path("data");
        configureVirtualWinners(admin, old);
        configureVirtualWinners(admin, latest);
        post(admin, "/lottery-admin/enable/" + latest, Map.of()).then().body("code", equalTo(0));
        when(clock.instant()).thenReturn(now.plusSeconds(121));
        scheduler.advance();
        post(admin, "/lottery-admin/enable/" + old, Map.of()).then().body("code", equalTo(0));
        scheduler.advance();
        given().contentType(ContentType.JSON).body("{}").post("/api/lottery/published")
                .then().body("data.id", equalTo(latest));
        post(admin, "/lottery-admin/disable/" + latest, Map.of()).then().body("code", equalTo(0));
        given().contentType(ContentType.JSON).body("{}").post("/api/lottery/published")
                .then().body("data", nullValue());
    }

    private void configureVirtualWinners(String admin, String id) {
        var winners = IntStream.rangeClosed(1, 10).mapToObj(tier ->
                Map.of("tier", tier, "dialCode", "234", "phone", "900123456" + tier)).toList();
        post(admin, "/lottery-admin/winners/" + id, Map.of("winners", winners)).then().body("code", equalTo(0));
    }

    private String customerAuth(String phone) {
        String token = given().contentType(ContentType.JSON)
                .body(Map.of("dialCode", "234", "phone", phone, "password", "Strong#456"))
                .post("/api/customer/login").then().statusCode(200).body("code", equalTo(0))
                .extract().path("data.accessToken");
        return bearer(token);
    }

    private Long customerId(String phone) {
        return jdbc.queryForObject("SELECT id FROM nv_customer WHERE phone = ?", Long.class, phone);
    }

    private void complete(String admin, String transactionNo) {
        post(admin, "/deposit-admin/complete/" + transactionNo, Map.of("amount", "100.00", "reason", "Confirmed test collection"))
                .then().statusCode(200).body("code", equalTo(0));
    }

    private String pendingDeposit(Long customerId) {
        jdbc.update("""
                INSERT INTO nv_payment_channel (create_time, title, provider, collection_channel_code, transfer_channel_code, mch_id, collection_secret, transfer_secret)
                SELECT UTC_TIMESTAMP(6), 'Lottery test channel', 'nekpay', '520', '520', 'test-merchant', 'test-secret', 'test-secret'
                WHERE NOT EXISTS (SELECT 1 FROM nv_payment_channel WHERE title = 'Lottery test channel')
                """);
        Long channelId = jdbc.queryForObject("SELECT id FROM nv_payment_channel WHERE title = 'Lottery test channel'", Long.class);
        jdbc.update("INSERT INTO nv_deposit (create_time, customer_id, principal, gift, status) VALUES (UTC_TIMESTAMP(6), ?, 100, 0, 'PENDING')", customerId);
        Long depositId = jdbc.queryForObject("SELECT MAX(id) FROM nv_deposit WHERE customer_id = ?", Long.class, customerId);
        String transactionNo = IdUtils.generateTransactionNo();
        jdbc.update("""
                INSERT INTO nv_payment_transaction (create_time, type, ref_id, operation, transaction_no, status, amount,
                    initiated_at, callback_url, payment_channel_id, channel_title, provider, provider_channel_code, mch_id, endpoint, secret)
                VALUES (UTC_TIMESTAMP(6), 'DEPOSIT', ?, 'COLLECTION', ?, 'IN_PROGRESS', 100,
                    UTC_TIMESTAMP(6), 'https://api.example.test/callback', ?, 'Lottery test channel', 'nekpay', '520',
                    'test-merchant', 'https://provider.example.test/collection', 'test-secret')
                """, depositId, transactionNo, channelId);
        return transactionNo;
    }

    private Map<String, Object> round(String name, Instant start, Instant draw) {
        List<Map<String, Object>> prizes = IntStream.rangeClosed(1, 10)
                .mapToObj(tier -> Map.<String, Object>of("tier", tier, "slotCount", 1, "amount", "100.00"))
                .toList();
        return Map.of("name", name, "startTime", start.toString(), "drawTime", draw.toString(),
                "virtualEntryCount", "25", "prizes", prizes);
    }

    private Response post(String auth, String path, Object body) {
        return given().header("Authorization", auth).contentType(ContentType.JSON)
                .body(body).post("/api" + path);
    }
}
