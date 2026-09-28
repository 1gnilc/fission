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
import com.gnilc.fission.lottery.service.LotteryNumberGenerator;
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
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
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

import static org.junit.jupiter.api.Assertions.assertAll;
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
    @Autowired private javax.sql.DataSource dataSource;
    @Autowired private LotteryScheduler scheduler;
    @Autowired private LotterySettlementService settlement;
    @MockBean private Clock clock;
    @MockBean private TaskScheduler taskScheduler;
    @SpyBean private MyMetaObjectHandler timestamps;
    @SpyBean private LotteryNumberGenerator numberGenerator;

    @BeforeEach
    void controlTime() {
        // Match DATETIME(6) precision so database round-trips preserve the controlled time.
        when(clock.instant()).thenReturn(Instant.parse("2026-09-28T00:00:00.123456Z"));
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
    }

    @Test
    void customerQueriesExposeTheWorkTimezoneWithoutChangingRoundInstants() {
        grantDefaultAdminRoles(jdbc, "lottery:manage", "setting:customer-operations:manage");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        register("79000000083", "666888");
        String customer = customerAuth("79000000083");
        Instant start = Instant.parse("2026-09-27T22:00:00Z");
        Instant draw = Instant.parse("2026-09-27T23:00:00Z");
        Instant previousDraw = start.minusSeconds(3600);
        when(clock.instant()).thenReturn(start);
        String current = post(admin, "/lottery-admin/create", round("TZ-CURRENT", start, draw))
                .then().body("code", equalTo(0)).extract().path("data");
        String previous = post(admin, "/lottery-admin/create",
                round("TZ-PREVIOUS", start.minusSeconds(7200), previousDraw))
                .then().body("code", equalTo(0)).extract().path("data");
        post(admin, "/lottery-admin/enable/" + current, Map.of()).then().body("code", equalTo(0));
        post(admin, "/lottery-admin/enable/" + previous, Map.of()).then().body("code", equalTo(0));
        // Stored query facts; this test exercises time-zone projection, not participation or settlement.
        jdbc.update("UPDATE nv_lottery_round SET progress_status = 'SETTLED', settled_at = ? WHERE id = ?",
                java.sql.Timestamp.from(previousDraw), previous);
        jdbc.update("""
                INSERT INTO nv_lottery_number
                    (id, number, round_id, customer_id, source_customer_id, source_payment_id, create_time)
                VALUES (9904001, '9904001', ?, ?, 9904002, 9904003, ?)
                """, previous, customerId("79000000083"), java.sql.Timestamp.from(previousDraw.minusSeconds(60)));
        for (String timeZone : List.of("Africa/Lagos", "America/New_York")) {
            post(admin, "/setting/work/update", Map.of("timeZone", timeZone, "allowedWeekdays", List.of()))
                    .then().statusCode(200).body("code", equalTo(0));
            post(customer, "/lottery/current", Map.of()).then().statusCode(200).body("code", equalTo(0))
                    .body("data.timeZone", equalTo(timeZone)).body("data.drawTime", equalTo(draw.toString()));
            post(customer, "/lottery/published", Map.of()).then().statusCode(200).body("code", equalTo(0))
                    .body("data.timeZone", equalTo(timeZone)).body("data.drawTime", equalTo(previousDraw.toString()));
            post(customer, "/lottery/my-entry/page", Map.of()).then().statusCode(200).body("code", equalTo(0))
                    .body("data.list[0].timeZone", equalTo(timeZone))
                    .body("data.list[0].drawTime", equalTo(previousDraw.toString()));
        }
        post(admin, "/lottery-admin/disable/" + current, Map.of()).then().body("code", equalTo(0));
        post(customer, "/lottery/current", Map.of()).then().body("data", nullValue());
        post(customer, "/lottery/my-entry/page", Map.of("number", "9904001")).then()
                .body("data.list[0].timeZone", equalTo("America/New_York"))
                .body("data.list[0].drawTime", equalTo(previousDraw.toString()));
    }

    @Test
    void numberUpgradePreservesIssuedNumbersAndWinnerReferences() {
        grantDefaultAdminRoles(jdbc, "lottery:manage");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        Instant start = clock.instant();
        String id = post(admin, "/lottery-admin/create", round("LEGACY-NUMBERS", start, start.plusSeconds(60)))
                .then().body("code", equalTo(0)).extract().path("data");
        jdbc.execute("ALTER TABLE nv_lottery_number DROP INDEX uk_lottery_number_round_number, DROP COLUMN number");
        jdbc.update("""
                INSERT INTO nv_lottery_number (id, round_id, dial_code, phone, create_time)
                VALUES (9906001, ?, '234', '8000000001', ?)
                """, id, java.sql.Timestamp.from(start));
        jdbc.update("INSERT INTO nv_lottery_winner (id, round_id, tier, number_id) VALUES (9906002, ?, 1, 9906001)", id);
        new ResourceDatabasePopulator(new ClassPathResource("sql/schema/upgrade/2026-09-28-lottery-number.sql"))
                .execute(dataSource);
        post(admin, "/lottery-admin/info/" + id, Map.of()).then().body("code", equalTo(0))
                .body("data.winners[0].id", equalTo("9906002"))
                .body("data.winners[0].number", equalTo("9906001"));
        assertThat(jdbc.queryForObject("SELECT number_id FROM nv_lottery_winner WHERE id = 9906002", Long.class))
                .isEqualTo(9906001L);
    }

    @Test
    void numberCollisionsRetryWithinTheRoundAndAllowTheSameNumberInAnotherRound() {
        grantDefaultAdminRoles(jdbc, "lottery:manage", "finance:deposit:process");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        register("79000000071", "666888");
        Long referrerId = customerId("79000000071");
        String invitation = jdbc.queryForObject("SELECT invitation_code FROM nv_customer WHERE id = ?", String.class, referrerId);
        register("79000000072", invitation);
        Instant start = clock.instant();
        String first = post(admin, "/lottery-admin/create", round("NUMBERS-1", start, start.plusSeconds(3600)))
                .then().body("code", equalTo(0)).extract().path("data");
        String second = post(admin, "/lottery-admin/create", round("NUMBERS-2", start.plusSeconds(3600), start.plusSeconds(7200)))
                .then().body("code", equalTo(0)).extract().path("data");
        post(admin, "/lottery-admin/enable/" + first, Map.of()).then().body("code", equalTo(0));
        scheduler.advance();
        // The random source supplies candidates; the real allocator and MySQL enforce uniqueness.
        when(numberGenerator.generate()).thenReturn("A1B2C3", "A1B2C3", "D4E5F6", "A1B2C3");
        var virtual = Map.of("tier", 1, "dialCode", "234", "phone", "8001234567");
        post(admin, "/lottery-admin/winners/" + first, Map.of("winners", List.of(virtual)))
                .then().body("code", equalTo(0));
        complete(admin, pendingDeposit(customerId("79000000072")));
        post(admin, "/lottery-admin/numbers/" + first, Map.of("customerId", referrerId))
                .then().body("code", equalTo(0)).body("data.list[0].number", equalTo("D4E5F6"));
        post(admin, "/lottery-admin/winners/" + second, Map.of("winners", List.of(virtual)))
                .then().body("code", equalTo(0));
        for (String roundId : List.of(first, second)) {
            post(admin, "/lottery-admin/info/" + roundId, Map.of()).then()
                    .body("data.winners[0].number", equalTo("A1B2C3"));
        }
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO nv_lottery_number (round_id, number, dial_code, phone, create_time)
                VALUES (?, 'A1B2C3', '234', '8001234568', ?)
                """, first, java.sql.Timestamp.from(start)))
                .isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
        String winnerId = post(admin, "/lottery-admin/info/" + first, Map.of())
                .then().extract().path("data.winners[0].id");
        post(admin, "/lottery-admin/winners/" + first, Map.of("winners", List.of(
                Map.of("id", winnerId, "tier", 2, "number", "A1B2C3", "dialCode", "234", "phone", "8001234568"))))
                .then().body("code", equalTo(0));
        post(admin, "/lottery-admin/info/" + first, Map.of()).then()
                .body("data.winners[0].number", equalTo("A1B2C3")).body("data.winners[0].tier", equalTo(2));
        org.mockito.Mockito.clearInvocations(numberGenerator);
        post(admin, "/lottery-admin/winners/" + first, Map.of("winners", List.of(virtual)))
                .then().body("code", not(0));
        org.mockito.Mockito.verify(numberGenerator, org.mockito.Mockito.times(10)).generate();
        post(admin, "/lottery-admin/info/" + first, Map.of()).then()
                .body("data.winners[0].number", equalTo("A1B2C3")).body("data.winners[0].tier", equalTo(2));
        post(admin, "/lottery-admin/winners/" + first, Map.of("winners", List.of()))
                .then().body("code", equalTo(0));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_lottery_number WHERE round_id = ? AND number = 'A1B2C3'", Integer.class, first)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_lottery_number WHERE round_id = ? AND number = 'A1B2C3'", Integer.class, second)).isEqualTo(1);
    }

    @Test
    void roundCodesRemainStringsAndMustBeUniqueOnCreateAndUpdate() {
        grantDefaultAdminRoles(jdbc, "lottery:manage");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        Instant start = clock.instant().plusSeconds(3600);
        var first = round("0001-A", start, start.plusSeconds(60));
        String id = post(admin, "/lottery-admin/create", first).then()
                .body("code", equalTo(0)).extract().path("data");
        post(admin, "/lottery-admin/update/" + id, first).then().body("code", equalTo(0));
        post(admin, "/lottery-admin/page", Map.of("code", "0001-A")).then()
                .body("data.totalCount", equalTo(1)).body("data.list[0].code", equalTo("0001-A"));
        var duplicate = round("0001-A", start.plusSeconds(60), start.plusSeconds(120));
        post(admin, "/lottery-admin/create", duplicate).then().body("code", not(0))
                .body("error", equalTo("This round code is already in use. Choose another code."));
        String second = post(admin, "/lottery-admin/create",
                round("0002-A", start.plusSeconds(60), start.plusSeconds(120)))
                .then().body("code", equalTo(0)).extract().path("data");
        post(admin, "/lottery-admin/update/" + second, duplicate).then().body("code", not(0))
                .body("error", equalTo("This round code is already in use. Choose another code."));
        post(admin, "/lottery-admin/info/" + second, Map.of()).then().body("data.code", equalTo("0002-A"));
        for (String invalid : List.of("", " ", " 01", "01 ", "x".repeat(101))) {
            post(admin, "/lottery-admin/create", round(invalid, start.plusSeconds(120), start.plusSeconds(180)))
                    .then().body("code", not(0))
                    .body("error", equalTo("Enter a round code of 1 to 100 characters without boundary whitespace."));
        }
    }

    @Test
    void roundCodeUpgradePreservesRoundReferencesAndReplacesOldNames() {
        grantDefaultAdminRoles(jdbc, "lottery:manage");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        Instant start = clock.instant().plusSeconds(3600);
        String first = post(admin, "/lottery-admin/create", round("OLD-1", start, start.plusSeconds(60)))
                .then().body("code", equalTo(0)).extract().path("data");
        String second = post(admin, "/lottery-admin/create", round("OLD-2", start.plusSeconds(60), start.plusSeconds(120)))
                .then().body("code", equalTo(0)).extract().path("data");
        // Reconstruct the previous schema, where duplicate display names were allowed.
        jdbc.execute("ALTER TABLE nv_lottery_round DROP INDEX uk_lottery_round_code, CHANGE COLUMN code name varchar(100) NOT NULL");
        jdbc.update("UPDATE nv_lottery_round SET name = 'Same legacy name'");
        new ResourceDatabasePopulator(new ClassPathResource("sql/schema/upgrade/2026-09-27-lottery-round-code.sql"))
                .execute(dataSource);
        for (String id : List.of(first, second)) {
            post(admin, "/lottery-admin/info/" + id, Map.of()).then()
                    .body("data.id", equalTo(id)).body("data.code", equalTo(id)).body("data.prizes", hasSize(10));
        }
        assertThatThrownBy(() -> jdbc.update("UPDATE nv_lottery_round SET code = ? WHERE id = ?", first, second))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'nv_lottery_round' AND column_name = 'name'", Integer.class))
                .isZero();
    }

    @Test
    void customerEntryQueriesFilterPublishedResultsAndKeepNumberOwnership() {
        grantDefaultAdminRoles(jdbc, "lottery:manage");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        register("79000000081", "666888");
        register("79000000082", "666888");
        Long owner = customerId("79000000081");
        Long other = customerId("79000000082");
        String customer = customerAuth("79000000081");
        Instant now = clock.instant();
        String pending = post(admin, "/lottery-admin/create",
                round("Pending query fixture", now.minusSeconds(60), now.plusSeconds(3600)))
                .then().body("code", equalTo(0)).extract().path("data");
        String settled = post(admin, "/lottery-admin/create",
                round("Settled query fixture", now.minusSeconds(7200), now.minusSeconds(3600)))
                .then().body("code", equalTo(0)).extract().path("data");

        // Query fixtures supply stored outcomes; settlement is exercised by its own transaction tests.
        jdbc.update("UPDATE nv_lottery_round SET progress_status = 'SETTLED', settled_at = ? WHERE id = ?",
                java.sql.Timestamp.from(now.minusSeconds(3600)), settled);
        for (int index = 1; index <= 5; index++) {
            jdbc.update("""
                    INSERT INTO nv_lottery_number
                        (id, number, round_id, customer_id, source_customer_id, source_payment_id, create_time)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, 9901000L + index, index == 1 || index == 3 ? "A1B2C3" : String.valueOf(9901000L + index), index == 1 ? pending : settled, index == 4 ? other : owner,
                    9902000L + index, 9903000L + index, java.sql.Timestamp.from(now.minusSeconds(index == 1 ? 30 : 5400)));
        }
        jdbc.update("INSERT INTO nv_lottery_winner (round_id, tier, number_id) VALUES (?, 1, 9901001)", pending);
        jdbc.update("INSERT INTO nv_lottery_winner (round_id, tier, number_id, amount) VALUES (?, 1, 9901003, 123.45)", settled);
        jdbc.update("INSERT INTO nv_lottery_winner (round_id, tier, number_id, amount) VALUES (?, 2, 9901005, 67.89)", settled);

        post(customer, "/lottery/my-entry/page", Map.of("roundId", settled, "number", "A1B2C3"))
                .then().body("code", equalTo(0)).body("data.totalCount", equalTo(1))
                .body("data.list[0].number", equalTo("A1B2C3")).body("data.list[0].amount", equalTo("123.45"));
        post(customer, "/lottery/my-entry/page", Map.of("roundId", pending, "number", "A1B2C3"))
                .then().body("code", equalTo(0)).body("data.totalCount", equalTo(1))
                .body("data.list[0].roundId", equalTo(pending)).body("data.list[0].tier", nullValue());
        post(customer, "/lottery/my-entry/page", Map.of("number", "9901004", "customerId", other))
                .then().body("code", equalTo(0)).body("data.totalCount", equalTo(0));
        post(customer, "/lottery/my-entry/page", Map.of("result", "PENDING"))
                .then().body("data.totalCount", equalTo(1)).body("data.list[0].number", equalTo("A1B2C3"))
                .body("data.list[0].tier", nullValue()).body("data.list[0].amount", nullValue());
        for (String result : List.of("WON", "NOT_WON")) {
            post(customer, "/lottery/my-entry/page", Map.of("roundId", pending, "result", result))
                    .then().body("data.totalCount", equalTo(0));
        }
        post(customer, "/lottery/my-entry/page", Map.of("result", "WON", "currentPage", 2, "pageSize", 1))
                .then().body("data.totalCount", equalTo(2)).body("data.list", hasSize(1))
                .body("data.list[0].number", equalTo("A1B2C3")).body("data.list[0].amount", equalTo("123.45"));
        post(customer, "/lottery/my-entry/page", Map.of("result", "NOT_WON"))
                .then().body("data.totalCount", equalTo(1)).body("data.list[0].number", equalTo("9901002"))
                .body("data.list[0].amount", nullValue());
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
        Instant firstAcceptanceTime = clock.instant();
        String roundId = post(admin, "/lottery-admin/create", round("Concurrent first payment", firstAcceptanceTime.minusSeconds(60), firstAcceptanceTime.plusSeconds(60)))
                .then().body("code", equalTo(0)).extract().path("data");
        post(admin, "/lottery-admin/enable/" + roundId, Map.of()).then().body("code", equalTo(0));
        scheduler.advance();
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
            when(clock.instant()).thenReturn(firstAcceptanceTime.plusSeconds(120));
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
                    .then().body("code", equalTo(0)).body("data.totalCount", equalTo(1));
            Long firstAcceptance = jdbc.queryForObject("SELECT id FROM nv_payment_sub_transaction WHERE transaction_no = ?",
                    Long.class, firstPayment);
            assertThat(jdbc.queryForObject("SELECT source_payment_id FROM nv_lottery_number WHERE round_id = ? AND customer_id = ?",
                    Long.class, roundId, referrerId)).isEqualTo(firstAcceptance);
        } finally {
            releaseFirst.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void participationFollowsSchedulerStatusRatherThanScheduledTimes() {
        grantDefaultAdminRoles(jdbc, "lottery:manage", "finance:deposit:process");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        register("79000000051", "666888");
        Long referrer = customerId("79000000051");
        String invitation = jdbc.queryForObject("SELECT invitation_code FROM nv_customer WHERE id = ?", String.class, referrer);
        String customer = customerAuth("79000000051");
        Instant start = clock.instant().plusSeconds(60);
        Instant draw = start.plusSeconds(60);
        String id = post(admin, "/lottery-admin/create", round("Status participation", start, draw))
                .then().body("code", equalTo(0)).extract().path("data");
        String next = post(admin, "/lottery-admin/create", round("Following round", draw, draw.plusSeconds(3600)))
                .then().body("code", equalTo(0)).extract().path("data");
        post(admin, "/lottery-admin/enable/" + id, Map.of()).then().body("code", equalTo(0));
        post(admin, "/lottery-admin/enable/" + next, Map.of()).then().body("code", equalTo(0));

        doAnswer(invocation -> {
            invocation.callRealMethod();
            MetaObject meta = invocation.getArgument(0);
            if (meta.getOriginalObject() instanceof PaymentSubTransactionBo payment) {
                payment.setCreateTime(clock.instant());
            }
            return null;
        }).when(timestamps).insertFill(any(MetaObject.class));

        when(clock.instant()).thenReturn(start.plusSeconds(1));
        register("79000000060", invitation);
        complete(admin, pendingDeposit(customerId("79000000060")));
        post(customer, "/lottery/my-entry/page", Map.of("roundId", id)).then().body("data.totalCount", equalTo(0));
        scheduler.advance();
        register("79000000061", invitation);
        complete(admin, pendingDeposit(customerId("79000000061")));
        post(customer, "/lottery/my-entry/page", Map.of("roundId", id)).then().body("data.totalCount", equalTo(1));

        when(clock.instant()).thenReturn(draw.plusSeconds(1));
        scheduler.advance();
        given().contentType(ContentType.JSON).body("{}").post("/api/lottery/current")
                .then().body("data.id", equalTo(id)).body("data.progressStatus", equalTo("IN_PROGRESS"));
        register("79000000062", invitation);
        complete(admin, pendingDeposit(customerId("79000000062")));
        post(customer, "/lottery/my-entry/page", Map.of("roundId", id)).then().body("data.totalCount", equalTo(2));
        post(customer, "/lottery/my-entry/page", Map.of("roundId", next)).then().body("data.totalCount", equalTo(0));

        configureVirtualWinners(admin, id);
        scheduler.advance();
        given().contentType(ContentType.JSON).body("{}").post("/api/lottery/current")
                .then().body("data.id", equalTo(next)).body("data.progressStatus", equalTo("IN_PROGRESS"));
        register("79000000063", invitation);
        complete(admin, pendingDeposit(customerId("79000000063")));
        post(customer, "/lottery/my-entry/page", Map.of("roundId", id)).then().body("data.totalCount", equalTo(2));
        post(customer, "/lottery/my-entry/page", Map.of("roundId", next)).then().body("data.totalCount", equalTo(1));
    }

    @Test
    void lotteryRoleDoesNotAccessWorkSettings() {
        grantDefaultAdminRoles(jdbc, "lottery:manage");
        String auth = bearer(loginAsDefaultAdmin().getAccessToken());
        post(auth, "/setting/work", Map.of()).then().statusCode(403);
        post(auth, "/setting/work/update", Map.of("timeZone", "Africa/Accra", "allowedWeekdays", List.of()))
                .then().statusCode(403);
    }

    @Test
    void operatorCreatesTenPrizesAndRejectsOverlappingRounds() {
        grantDefaultAdminRoles(jdbc, "lottery:manage");
        String auth = bearer(loginAsDefaultAdmin().getAccessToken());
        Instant start = clock.instant().plusSeconds(3600);
        Map<String, Object> request = round("First round", start, start.plusSeconds(3600));
        String id = post(auth, "/lottery-admin/create", request)
                .then().statusCode(200).body("code", equalTo(0))
                .extract().path("data");
        post(auth, "/lottery-admin/info/" + id, Map.of())
                .then().statusCode(200).body("code", equalTo(0))
                .body("data.code", equalTo("First round"))
                .body("data.progressStatus", equalTo("NOT_STARTED"))
                .body("data.activityStatus", equalTo("DISABLED"))
                .body("data.prizes", hasSize(10))
                .body("data.prizes[0].amount", equalTo("100.00"));
        post(auth, "/lottery-admin/create", round("Overlapping round", start, start.plusSeconds(3600)))
                .then().statusCode(200).body("code", not(0))
                .body("error", equalTo("Lottery round schedules cannot overlap."));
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
        Instant now = clock.instant();
        String roundId = post(admin, "/lottery-admin/create", round("First payments", now, now.plusSeconds(3600)))
                .then().statusCode(200).body("code", equalTo(0)).extract().path("data");
        post(admin, "/lottery-admin/enable/" + roundId, Map.of()).then().body("code", equalTo(0));
        String firstPayment = pendingDeposit(customerId("79000000002"));
        scheduler.advance();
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
        Instant now = clock.instant();
        String id = post(admin, "/lottery-admin/create", round("Selected numbers", now.minusSeconds(60), now.plusSeconds(3600)))
                .then().body("code", equalTo(0)).extract().path("data");
        post(admin, "/lottery-admin/enable/" + id, Map.of()).then().body("code", equalTo(0));
        scheduler.advance();
        complete(admin, pendingDeposit(customerId("79000000012")));
        String number = post(customer, "/lottery/my-entry/page", Map.of("roundId", id))
                .then().body("code", equalTo(0)).extract().path("data.list[0].number");
        assertThat(number).matches("(?=.*[A-Z])(?=.*[0-9])[A-Z0-9]{6}");
        Map<String, Object> real = Map.of("tier", 1, "customerId", referrerId, "number", number);
        Map<String, Object> virtual = Map.of("tier", 2, "dialCode", "234", "phone", "8001234567");
        post(admin, "/lottery-admin/winners/" + id, Map.of("winners", List.of(real, virtual)))
                .then().statusCode(200).body("code", equalTo(0));
        List<String> selectedNumbers = post(admin, "/lottery-admin/info/" + id, Map.of())
                .then().body("data.winners", hasSize(2)).extract().path("data.winners.number");
        assertThat(selectedNumbers).doesNotHaveDuplicates()
                .allSatisfy(value -> assertThat(value).matches("(?=.*[A-Z])(?=.*[0-9])[A-Z0-9]{6}"));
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
    void overdueRoundCanCompleteConfigurationBeforeSettlement() {
        grantDefaultAdminRoles(jdbc, "lottery:manage", "finance:deposit:process");
        String admin = bearer(loginAsDefaultAdmin().getAccessToken());
        register("79000000091", "666888");
        Long referrer = customerId("79000000091");
        String invitation = jdbc.queryForObject("SELECT invitation_code FROM nv_customer WHERE id = ?", String.class, referrer);
        register("79000000092", invitation);
        String customer = customerAuth("79000000091");
        Instant now = clock.instant();
        Instant draw = now.plusSeconds(60);
        Map<String, Object> configuration = new java.util.HashMap<>(round("LATE-CONFIG", now.minusSeconds(60), draw));
        String id = post(admin, "/lottery-admin/create", configuration)
                .then().body("code", equalTo(0)).extract().path("data");
        post(admin, "/lottery-admin/enable/" + id, Map.of()).then().body("code", equalTo(0));
        scheduler.advance();
        complete(admin, pendingDeposit(customerId("79000000092")));
        String number = post(customer, "/lottery/my-entry/page", Map.of("roundId", id))
                .then().body("code", equalTo(0)).extract().path("data.list[0].number");
        List<Map<String, Object>> winners = new ArrayList<>();
        winners.add(Map.of("tier", 1, "customerId", referrer, "number", number));
        post(admin, "/lottery-admin/winners/" + id, Map.of("winners", winners))
                .then().body("code", equalTo(0));
        String balanceBefore = given().header("Authorization", customer).get("/api/customer/user-info")
                .then().body("code", equalTo(0)).extract().path("data.balance");

        when(clock.instant()).thenReturn(draw.plusSeconds(1));
        scheduler.advance();
        post(admin, "/lottery-admin/info/" + id, Map.of()).then()
                .body("data.progressStatus", equalTo("IN_PROGRESS")).body("data.winners", hasSize(1));
        post(customer, "/customer-ledger/page", Map.of("type", "LOTTERY_REWARD"))
                .then().body("data.totalCount", equalTo(0));
        given().contentType(ContentType.JSON).body("{}").post("/api/lottery/published")
                .then().body("data", nullValue());

        given().contentType(ContentType.JSON).body("{}").post("/api/lottery/current")
                .then().body("data.id", equalTo(id)).body("data.progressStatus", equalTo("IN_PROGRESS"));
        post(customer, "/lottery/my-entry/page", Map.of("history", true)).then().body("data.totalCount", equalTo(0));
        post(customer, "/lottery/my-entry/page", Map.of("result", "PENDING"))
                .then().body("data.totalCount", equalTo(1));

        configuration.put("prizes", IntStream.rangeClosed(1, 10).mapToObj(tier ->
                Map.of("tier", tier, "slotCount", 1, "amount", "125.00")).toList());
        for (int tier = 2; tier <= 10; tier++) {
            winners.add(Map.of("tier", tier, "dialCode", "234", "phone", "900123456" + tier));
        }
        Response update = post(admin, "/lottery-admin/update/" + id, configuration);
        Response selection = post(admin, "/lottery-admin/winners/" + id, Map.of("winners", winners));
        assertAll(
                () -> update.then().statusCode(200).body("code", equalTo(0)),
                () -> selection.then().statusCode(200).body("code", equalTo(0)));
        scheduler.advance();
        post(admin, "/lottery-admin/info/" + id, Map.of()).then().body("data.progressStatus", equalTo("SETTLED"));
        String balanceAfter = given().header("Authorization", customer).get("/api/customer/user-info")
                .then().body("code", equalTo(0)).extract().path("data.balance");
        assertThat(new BigDecimal(balanceAfter).subtract(new BigDecimal(balanceBefore))).isEqualByComparingTo("125.00");
        post(customer, "/lottery/my-entry/page", Map.of("history", true))
                .then().body("data.totalCount", equalTo(1));
        given().contentType(ContentType.JSON).body("{}").post("/api/lottery/published")
                .then().body("data.id", equalTo(id)).body("data.winners", hasSize(10));
        post(admin, "/lottery-admin/update/" + id, configuration).then().body("code", not(0));
        post(admin, "/lottery-admin/winners/" + id, Map.of("winners", winners)).then().body("code", not(0));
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
        Long failingWinner = jdbc.queryForObject("SELECT w.id FROM nv_lottery_winner w JOIN nv_lottery_number n ON n.id = w.number_id WHERE n.round_id = ? AND n.number = ?", Long.class, id, numbers.get(0));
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

    private Map<String, Object> round(String code, Instant start, Instant draw) {
        List<Map<String, Object>> prizes = IntStream.rangeClosed(1, 10)
                .mapToObj(tier -> Map.<String, Object>of("tier", tier, "slotCount", 1, "amount", "100.00"))
                .toList();
        return Map.of("code", code, "startTime", start.toString(), "drawTime", draw.toString(),
                "virtualEntryCount", "25", "prizes", prizes);
    }

    private Response post(String auth, String path, Object body) {
        return given().header("Authorization", auth).contentType(ContentType.JSON)
                .body(body).post("/api" + path);
    }
}
