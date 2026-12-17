package com.gnilc.fission.cashbonus.api;

import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestSupport;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.test.annotation.ApiTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static com.gnilc.fission.admin.support.AdminApiTestConfiguration.grantDefaultAdminRoles;
import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;

@ApiTest
@Import({AdminApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(classes = SystemTestApplication.class, initializers = SystemContainerContextInitializer.class)
class CashBonusApiIT extends AdminApiTestSupport {
    private static final String PHONE = "79000000084";
    private static final String SETTINGS = "/cash-bonus-admin/settings/update";
    private static final String CLAIM = "/cash-bonus/claim";
    private static final String JOIN = "/cash-bonus/join";
    private static final String PROGRESS = "/cash-bonus/progress";

    @Autowired private JdbcTemplate jdbc;
    private String admin;
    private String customer;
    private Long id;

    @BeforeEach
    void setUp() {
        jdbc.update("""
                DELETE ur FROM az_user_role ur JOIN az_role r ON ur.role_id = r.id
                 WHERE r.code = 'rbac:manager'
                """);
        grantDefaultAdminRoles(jdbc, "cash-bonus:manage");
        admin = bearer(loginAsDefaultAdmin().getAccessToken());
        var credentials = Map.of("dialCode", "234", "phone", PHONE, "password", "Strong#456");
        var registration = new HashMap<>(credentials);
        registration.put("invitationCode", "666888");
        given().contentType(ContentType.JSON).body(registration).post("/api/customer/register")
                .then().statusCode(200).body("code", equalTo(0));
        customer = bearer(given().contentType(ContentType.JSON).body(credentials).post("/api/customer/login")
                .then().statusCode(200).body("code", equalTo(0)).extract().path("data.accessToken"));
        id = jdbc.queryForObject("SELECT id FROM nv_customer WHERE phone = ?", Long.class, PHONE);
    }

    @Test
    void onlyTheOfferIsPublicAndAnEstimateNeverChangesTheLiveRules() {
        given().post("/api/cash-bonus/offer").then().statusCode(200).body("code", equalTo(0))
                .body("data.enabled", equalTo(false)).body("data.inviteCount", nullValue())
                .body("data.invitationCode", nullValue());
        given().post("/api" + PROGRESS).then().statusCode(403).body("code", equalTo(20003));
        post(customer, SETTINGS, rules()).then().statusCode(403);
        post(admin, "/setting/log/page", Map.of()).then().statusCode(403);
        ok(customer, JOIN).body("data.outcome", equalTo("CLOSED"));
        assertThat(count("nv_cash_bonus_participation")).isZero();

        qualify(2);
        var draft = rules();
        draft.put("inviteCount", 0);
        post(admin, SETTINGS, draft).then().statusCode(200).body("code", not(0));
        draft.put("inviteCount", 2);
        draft.put("finalInviteCount", 0);
        post(admin, SETTINGS, draft).then().statusCode(200).body("code", not(0));
        draft.put("finalInviteCount", 1.5);
        post(admin, SETTINGS, draft).then().statusCode(400).body("code", not(0));
        draft.put("finalInviteCount", 2);
        draft.put("rewardAmount", "10.25");
        ok(admin, "/cash-bonus-admin/estimate", draft).body("data.eligibleCustomerCount", equalTo(1))
                .body("data.estimatedAmount", equalTo("10.25"));
        ok(admin, "/cash-bonus-admin/settings").body("data.enabled", equalTo(false))
                .body("data.inviteCount", equalTo(20));
        ok(admin, SETTINGS, draft);
        ok(admin, SETTINGS, draft);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_setting_log WHERE name LIKE 'CASH_BONUS_%'", Integer.class)).isEqualTo(4);
        ok(customer, PROGRESS).body("data.status", equalTo("NEW")).body("data.progress", nullValue())
                .body("data.invitationCode", equalTo(jdbc.queryForObject(
                        "SELECT invitation_code FROM nv_customer WHERE id = ?", String.class, id)));
        ok(customer, JOIN).body("data.status", equalTo("READY"));
        ok(customer, JOIN).body("data.progress", equalTo(100));
        assertThat(count("nv_cash_bonus_participation")).isOne();
        assertThat(count("nv_cash_bonus_reward")).isZero();
        ok(admin, "/cash-bonus-admin/statistics", Map.of("timezone", "Africa/Lagos"))
                .body("data.participantCount", equalTo(1)).body("data.readyCount", equalTo(1));

        var zone = java.time.ZoneId.of("Africa/Lagos");
        Instant midnight = LocalDate.now(zone).atStartOfDay(zone).toInstant();
        jdbc.update("UPDATE nv_cash_bonus_participation SET create_time = ? WHERE customer_id = ?",
                java.sql.Timestamp.from(midnight), id);
        ok(admin, "/cash-bonus-admin/statistics", Map.of("timezone", zone.getId()))
                .body("data.todayParticipantCount", equalTo(1));
        jdbc.update("UPDATE nv_cash_bonus_participation SET create_time = ? WHERE customer_id = ?",
                java.sql.Timestamp.from(midnight.minusSeconds(1)), id);
        ok(admin, "/cash-bonus-admin/statistics", Map.of("timezone", zone.getId()))
                .body("data.todayParticipantCount", equalTo(0));
    }

    @Test
    void taskThreeCountsAllEligibleFriendsEvenWhenTaskTwoRequiresAHigherVipLevel() {
        qualify(1);
        friend(2, 1);
        var draft = rules();
        draft.put("inviteVipLevel", 5);
        draft.put("inviteCount", 2);
        draft.put("finalVipLevel", 1);
        draft.put("finalInviteCount", 4);
        ok(admin, "/cash-bonus-admin/estimate", draft).body("data.eligibleCustomerCount", equalTo(0));
        ok(admin, SETTINGS, draft);
        ok(admin, "/cash-bonus-admin/settings").body("data.inviteVipLevel", equalTo(5))
                .body("data.inviteCount", equalTo(2)).body("data.finalVipLevel", equalTo(1))
                .body("data.finalInviteCount", equalTo(4));
        ok(customer, JOIN).body("data.status", equalTo("INVITE")).body("data.qualifiedFriendCount", equalTo(1))
                .body("data.finalQualifiedFriendCount", nullValue());
        ok(customer, "/cash-bonus/friends/page").body("data.list[0].qualified", equalTo(false));
        ok(admin, "/cash-bonus-admin/participants/detail/" + id)
                .body("data.qualifiedFriendCount", equalTo(1)).body("data.finalQualifiedFriendCount", equalTo(2));
        ok(admin, "/cash-bonus-admin/participants/friends/page", Map.of("customerId", id))
                .body("data.list[0].qualified", equalTo(false)).body("data.list[0].finalQualified", equalTo(true));

        friend(3, 5);
        ok(customer, PROGRESS).body("data.status", equalTo("FINAL")).body("data.progress", equalTo(99))
                .body("data.qualifiedFriendCount", equalTo(2)).body("data.finalQualifiedFriendCount", equalTo(3));
        ok(customer, "/cash-bonus/friends/page").body("data.list[1].vipLevel", equalTo(1))
                .body("data.list[1].qualified", equalTo(true));
        friend(4, 1);
        friend(5, 1);
        String fingerprint = ok(customer, PROGRESS).body("data.status", equalTo("READY"))
                .body("data.progress", equalTo(100)).body("data.qualifiedFriendCount", equalTo(2))
                .body("data.finalQualifiedFriendCount", equalTo(5)).extract().path("data.settingsFingerprint");
        ok(customer, "/cash-bonus/friends/page").body("data.totalCount", equalTo(5))
                .body("data.list[0].vipLevel", equalTo(1)).body("data.list[0].qualified", equalTo(true));
        ok(admin, "/cash-bonus-admin/estimate", draft).body("data.eligibleCustomerCount", equalTo(1));
        ok(customer, CLAIM, Map.of("settingsFingerprint", fingerprint)).body("data.status", equalTo("PAID"));
    }

    @Test
    void onlyCurrentAndCompletedStepsAreVisibleAndDisabledFriendsStopCounting() {
        ok(admin, SETTINGS, rules());
        jdbc.update("UPDATE nv_customer SET balance = 10000, ever_deposited = 1 WHERE id = ?", id);
        ok(customer, JOIN).body("data.progress", equalTo(90)).body("data.inviteCount", nullValue());
        jdbc.update("UPDATE nv_customer SET vip_level = 1 WHERE id = ?", id);
        ok(customer, PROGRESS).body("data.progress", equalTo(95)).body("data.nextRequiredCount", equalTo(5));
        for (int i = 1; i <= 20; i++) {
            friend(i, i <= 4 ? 6 : 1);
            if (i % 5 == 4 || (i % 5 == 0 && i < 20)) {
                ok(customer, PROGRESS).body("data.progress", equalTo(95 + i / 5))
                        .body("data.nextRequiredCount", equalTo(5 - i % 5))
                        .body("data.finalInviteCount", nullValue());
            }
        }
        ok(customer, PROGRESS).body("data.status", equalTo("FINAL"))
                .body("data.finalQualifiedFriendCount", equalTo(4));
        jdbc.update("UPDATE nv_customer SET referral_tier = 'DIAMOND' WHERE id = ?", id);
        ok(customer, PROGRESS).body("data.progress", equalTo(99)).body("data.meetsReferralTier", equalTo(true));
        friend(21, 5);
        String fingerprint = ok(customer, PROGRESS).body("data.progress", equalTo(100))
                .extract().path("data.settingsFingerprint");
        jdbc.update("UPDATE nv_customer SET referral_tier = 'PLATINUM' WHERE id = ?", id);
        ok(customer, CLAIM, Map.of("settingsFingerprint", fingerprint)).body("data.outcome", equalTo("INELIGIBLE"))
                .body("data.progress", equalTo(99));
        jdbc.update("UPDATE nv_customer SET status = 0 WHERE referrer_id = ? ORDER BY id DESC LIMIT 2", id);
        ok(customer, PROGRESS).body("data.progress", equalTo(98)).body("data.finalInviteCount", nullValue());
        ok(customer, "/cash-bonus/friends/page", Map.of("pageSize", 1, "currentPage", 1))
                .body("data.totalCount", equalTo(19)).body("data.totalPage", equalTo(19))
                .body("data.list[0].enabled", equalTo(true))
                .body("data.list[0].phone", startsWith("+234 *")).body("data.list[0].qualified", equalTo(true))
                .body("data.list[0].customerId", nullValue()).body("data.list[0].finalQualified", nullValue());
        var filters = Map.of("status", "INVITE", "progress", 98, "vipLevel", 1, "phone", PHONE);
        for (String action : new String[]{"page", "export"}) {
            ok(admin, "/cash-bonus-admin/participants/" + action, filters)
                    .body("data.totalCount", equalTo(1)).body("data.list[0].qualifiedFriendCount", equalTo(19));
        }
        ok(admin, "/cash-bonus-admin/participants/detail/" + id).body("data.progress", equalTo(98));
        ok(admin, "/cash-bonus-admin/participants/friends/page", Map.of("customerId", id))
                .body("data.list[0].enabled", equalTo(false));
        assertThat(count("nv_cash_bonus_reward")).isZero();
    }

    @Test
    void changedRulesBlockStaleClaimsAndConcurrentRetriesReturnOnePermanentReceipt() throws Exception {
        var draft = rules();
        draft.put("inviteCount", 2);
        draft.put("finalInviteCount", 1);
        ok(admin, SETTINGS, draft);
        qualify(1);
        ok(customer, JOIN).body("data.progress", equalTo(97))
                .body("data.nextRequiredCount", equalTo(1)).body("data.nextProgress", equalTo(99));
        draft.put("enabled", false);
        ok(admin, SETTINGS, draft);
        friend(2, 6);
        ok(customer, CLAIM, Map.of()).body("data.outcome", equalTo("CLOSED"));
        draft.put("enabled", true);
        ok(admin, SETTINGS, draft);
        String previous = ok(customer, PROGRESS).body("data.status", equalTo("READY"))
                .extract().path("data.settingsFingerprint");
        draft.put("rewardAmount", "1200.35");
        ok(admin, SETTINGS, draft);
        ok(customer, CLAIM, Map.of("settingsFingerprint", previous)).body("data.outcome", equalTo("CHANGED"));
        assertThat(count("nv_cash_bonus_reward")).isZero();
        String fingerprint = ok(customer, PROGRESS).extract().path("data.settingsFingerprint");
        var request = Map.of("settingsFingerprint", fingerprint);
        BigDecimal before = balance();
        var pool = Executors.newFixedThreadPool(4);
        var start = new CountDownLatch(1);
        try {
            var attempts = IntStream.range(0, 4).mapToObj(i -> pool.submit(() -> {
                start.await();
                return ok(customer, CLAIM, request).body("data.status", equalTo("PAID"))
                        .extract().<String>path("data.ledgerId");
            })).toList();
            start.countDown();
            String ledgerId = attempts.get(0).get(15, TimeUnit.SECONDS);
            assertThat(ledgerId).isNotBlank();
            ok(customer, PROGRESS, Map.of("checkPayment", true))
                    .body("data.status", equalTo("PAID")).body("data.ledgerId", equalTo(ledgerId));
            for (var attempt : attempts) {
                assertThat(attempt.get(15, TimeUnit.SECONDS)).isEqualTo(ledgerId);
            }
            ok(admin, "/cash-bonus-admin/estimate", draft).body("data.eligibleCustomerCount", equalTo(0));
            draft.put("enabled", false);
            draft.put("rewardAmount", "800");
            ok(admin, SETTINGS, draft);
            ok(customer, CLAIM, request).body("data.ledgerId", equalTo(ledgerId))
                    .body("data.paidAmount", equalTo("1200.35")).body("data.enabled", equalTo(false));
            ok(admin, "/cash-bonus-admin/statistics", Map.of("timezone", "Africa/Lagos"))
                    .body("data.todayPaidAmount", equalTo("1200.35")).body("data.paidCount", equalTo(1));
            for (String action : new String[]{"page", "export"}) {
                ok(admin, "/cash-bonus-admin/rewards/" + action, Map.of("minAmount", "1200"))
                        .body("data.totalCount", equalTo(1)).body("data.list[0].ledgerId", equalTo(ledgerId));
            }
            ok(customer, "/customer-ledger/page", Map.of("type", "CASH_BONUS")).body("data.totalCount", equalTo(1));
        } finally {
            pool.shutdownNow();
        }
        assertThat(balance()).isEqualByComparingTo(before.add(new BigDecimal("1200.35")));
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_cash_bonus_reward r
                JOIN nv_customer_ledger l ON l.id = r.ledger_id AND l.customer_id = r.customer_id
                WHERE r.customer_id = ? AND l.type = 'CASH_BONUS' AND CAST(l.ref AS UNSIGNED) = r.id
                  AND l.amount = r.amount AND l.create_time = r.create_time
                """, Integer.class, id)).isOne();
    }

    @Test
    void aFailedLedgerInsertRollsBackTheRewardAndBalanceBeforeRetry() {
        var draft = rules();
        draft.put("inviteCount", 1);
        draft.put("finalInviteCount", 1);
        ok(admin, SETTINGS, draft);
        qualify(1);
        String fingerprint = ok(customer, JOIN).extract().path("data.settingsFingerprint");
        var request = Map.of("settingsFingerprint", fingerprint);
        BigDecimal before = balance();
        jdbc.execute("""
                CREATE TRIGGER fail_cash_bonus BEFORE INSERT ON nv_customer_ledger
                FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'test ledger unavailable'
                """);
        try {
            post(customer, CLAIM, request).then().statusCode(500).body("code", equalTo(10000));
            assertThat(balance()).isEqualByComparingTo(before);
            assertThat(count("nv_cash_bonus_reward")).isZero();
        } finally {
            jdbc.execute("DROP TRIGGER fail_cash_bonus");
        }
        ok(customer, PROGRESS, Map.of("checkPayment", true)).body("data.status", equalTo("READY"));
        ok(customer, CLAIM, request).body("data.status", equalTo("PAID"));
    }

    private BigDecimal balance() {
        return jdbc.queryForObject("SELECT balance FROM nv_customer WHERE id = ?", BigDecimal.class, id);
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private void qualify(int count) {
        jdbc.update("UPDATE nv_customer SET real_customer = 0, vip_level = 1, referral_tier = 'DIAMOND' WHERE id = ?", id);
        for (int i = 1; i <= count; i++) {
            friend(i, 5);
        }
    }

    private void friend(int number, int level) {
        jdbc.update("""
                INSERT INTO nv_customer(create_time, user_id, dial_code, phone, password, nickname,
                    invitation_code, referrer_id, reg_ip, vip_level, real_customer)
                VALUES (UTC_TIMESTAMP(6), ?, '234', ?, 'unused', 'friend', ?, ?, '127.0.0.1', ?, 0)
                """, 900000L + number, "791000000" + number, 880000 + number, id, level);
    }

    private Map<String, Object> rules() {
        return new HashMap<>(Map.of("enabled", true, "rewardAmount", "1000000.00", "requiredVipLevel", 1,
                "inviteVipLevel", 1, "inviteCount", 20, "requiredReferralTier", "DIAMOND",
                "finalVipLevel", 5, "finalInviteCount", 5));
    }

    private ValidatableResponse ok(String auth, String path) {
        return ok(auth, path, Map.of());
    }

    private ValidatableResponse ok(String auth, String path, Object body) {
        return post(auth, path, body).then().statusCode(200).body("code", equalTo(0));
    }

    private Response post(String auth, String path, Object body) {
        return given().header("Authorization", auth).contentType(ContentType.JSON).body(body).post("/api" + path);
    }
}
