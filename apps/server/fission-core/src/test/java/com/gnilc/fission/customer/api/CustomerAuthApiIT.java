package com.gnilc.fission.customer.api;

import com.gnilc.auth.authz.rbac.provider.cache.PermissionCacheService;
import com.gnilc.auth.authz.rbac.service.UserRoleService;
import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.fission.customer.support.CustomerApiTestConfiguration;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.test.annotation.ApiTest;
import com.gnilc.test.api.ApiTestSupport;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import lombok.Data;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

@ApiTest
@Import({CustomerApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(
        classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
class CustomerAuthApiIT extends ApiTestSupport {
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PermissionCacheService permissionCache;
    @Autowired
    private UserRoleService userRoleService;

    @Test
    void registrationAndSessionLifecycleUsePhoneIdentityAcrossTheRealStack() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "dialCode": "234",
                          "phone": "08035550101",
                          "password": "Strong#456",
                          "invitationCode": "123456"
                        }
                        """)
                .post("/api/customer/register")
                .then()
                .statusCode(200)
                .body("code", equalTo(0))
                .body("data", nullValue())
                .body("accessToken", nullValue())
                .body("refreshToken", nullValue());

        Long customerId = jdbc.queryForObject("""
                SELECT id
                  FROM nv_customer
                 WHERE dial_code = '234' AND phone = '08035550101'
                """, Long.class);
        Long inviterId = jdbc.queryForObject("""
                SELECT id
                  FROM nv_customer
                 WHERE invitation_code = '123456'
                """, Long.class);
        Map<String, Object> customer = jdbc.queryForMap("""
                SELECT password, nickname, invitation_code, referrer_id,
                       reg_ip, reg_country_code, reg_region, reg_city, auto_tier
                  FROM nv_customer
                 WHERE id = ?
                """, customerId);
        String passwordHash = customer.get("password").toString();
        assertThat(passwordHash).startsWith("$2");
        assertThat(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder()
                .matches("Strong#456", passwordHash)).isTrue();
        assertThat(customer)
                .containsEntry("nickname", "08035550101")
                .containsEntry("referrer_id", inviterId)
                .containsEntry("reg_ip", "203.0.113.7")
                .containsEntry("reg_country_code", "NG")
                .containsEntry("reg_region", "Lagos")
                .containsEntry("reg_city", "Lagos")
                .containsEntry("auto_tier", false);
        assertThat(customer.get("invitation_code").toString())
                .matches("\\d{6}")
                .isNotEqualTo("000000")
                .isNotEqualTo("123456");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM nv_team_customer
                 WHERE customer_id = ?
                   AND team_customer_id = ?
                   AND level = 1
                """, Integer.class, inviterId, customerId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_user_role binding
                  JOIN az_role role ON role.id = binding.role_id
                  JOIN nv_customer customer ON customer.user_id = binding.user_id
                 WHERE customer.id = ?
                   AND role.code = 'customer'
                   AND binding.del = 0
                """, Integer.class, customerId)).isEqualTo(1);

        TokenPair pair = loginCustomer("234", "08035550101", "Strong#456");
        given()
                .header("Authorization", bearer(pair.getAccessToken()))
                .get("/api/customer/user-info")
                .then()
                .statusCode(200)
                .body("code", equalTo(0))
                .body("data.dialCode", equalTo("234"))
                .body("data.phone", equalTo("08035550101"))
                .body("data.nickname", equalTo("08035550101"))
                .body("data.invitationCode", equalTo(customer.get("invitation_code")))
                .body("data.username", nullValue())
                .body("data.avatar", nullValue())
                .body("data.roleCodes", nullValue())
                .body("data.password", nullValue())
                .body("data.homePath", nullValue());

        String newAccessToken = given()
                .header("X-Refresh-Token", pair.getRefreshToken())
                .post("/api/customer/refresh")
                .then()
                .statusCode(200)
                .body("data.refreshToken", equalTo(pair.getRefreshToken()))
                .body("data.accessToken", not(equalTo(pair.getAccessToken())))
                .extract().path("data.accessToken");

        given().header("Authorization", bearer(pair.getAccessToken()))
                .get("/api/customer/user-info").then().statusCode(401);
        given().header("Authorization", bearer(newAccessToken))
                .get("/api/customer/user-info").then().statusCode(200);

        given().header("X-Refresh-Token", pair.getRefreshToken())
                .post("/api/customer/logout").then().statusCode(200);
        given().header("Authorization", bearer(newAccessToken))
                .get("/api/customer/user-info").then().statusCode(401);
        given().header("X-Refresh-Token", pair.getRefreshToken())
                .post("/api/customer/refresh").then().statusCode(401);
        given().header("X-Refresh-Token", pair.getRefreshToken())
                .post("/api/customer/logout")
                .then().statusCode(401)
                .body("code", equalTo(20002))
                .body("error", equalTo("Unauthorized."));
    }

    @Test
    void invalidCredentialsAndRefreshTokensKeepTheCustomerFailureBoundary() {
        given().contentType(ContentType.JSON)
                .body(Map.of(
                        "dialCode", "234",
                        "phone", "8031234567",
                        "password", "wrong"))
                .post("/api/customer/login")
                .then().statusCode(200)
                .body("code", equalTo(20001))
                .body("error", equalTo("Incorrect phone number or password."));

        given().header("Accept-Language", "zh-CN")
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "dialCode", "234",
                        "phone", "8051234567",
                        "password", "Strong#123"))
                .post("/api/customer/login")
                .then().statusCode(200)
                .body("code", equalTo(20001))
                .body("error", equalTo("手机号或密码错误。"));

        jdbc.update("""
                UPDATE nv_customer
                   SET status = 0
                 WHERE dial_code = '234' AND phone = '8031234567'
                """);
        given().contentType(ContentType.JSON)
                .body(Map.of(
                        "dialCode", "234",
                        "phone", "8031234567",
                        "password", "Strong#123"))
                .post("/api/customer/login")
                .then().statusCode(200)
                .body("code", equalTo(10002))
                .body("error", equalTo("This Customer account is disabled."));

        given().post("/api/customer/refresh")
                .then().statusCode(401).body("code", equalTo(20002));
        given().header("X-Refresh-Token", "sys_admin.7.value")
                .post("/api/customer/refresh")
                .then().statusCode(401).body("code", equalTo(20002));
        given().header("Accept-Language", "zh-CN")
                .post("/api/customer/logout")
                .then().statusCode(401)
                .body("code", equalTo(20002))
                .body("error", equalTo("未认证。"));
        given().header("Authorization", "Bearer customer.7.invalid")
                .get("/api/customer/user-info")
                .then().statusCode(401);
    }

    @Test
    void registrationFailuresReturnStableLocalizedErrorsWithoutWritingState() {
        int customerCount = count("nv_customer");
        int userCount = count("az_user");

        register("44", "0207960018", "Strong#456", "123456", null)
                .statusCode(200)
                .body("code", equalTo(10001))
                .body("error", equalTo("Phone number must contain digits only."));
        register("234", " 8051234567 ", "Strong#456", "123456", null)
                .statusCode(200)
                .body("code", equalTo(10001))
                .body("error", equalTo("Phone number must contain digits only."));
        register("234", "8051234567", "password", "123456", null)
                .statusCode(200)
                .body("code", equalTo(10001));
        register("234", "8051234567", "Strong#456", "000000", null)
                .statusCode(200)
                .body("code", equalTo(10001))
                .body("error", equalTo(
                        "Invitation Code must contain six digits and cannot be 000000."));
        register("234", "8051234567", "Strong#456", " 123456 ", null)
                .statusCode(200)
                .body("code", equalTo(10001))
                .body("error", equalTo(
                        "Invitation Code must contain six digits and cannot be 000000."));
        register("234", "8051234567", "Strong#456", "654321", "zh-CN")
                .statusCode(200)
                .body("code", equalTo(10001))
                .body("error", equalTo("邀请码无效。"));
        register("234", "8031234567", "Strong#456", "123456", null)
                .statusCode(200)
                .body("code", equalTo(10002))
                .body("error", equalTo("A Customer with this phone identity already exists."));

        jdbc.update("UPDATE nv_customer SET status = 0 WHERE invitation_code = '123456'");
        register("234", "8051234567", "Strong#456", "123456", null)
                .statusCode(200)
                .body("code", equalTo(10002))
                .body("error", equalTo(
                        "The Customer who owns this Invitation Code is disabled."));

        assertThat(count("nv_customer")).isEqualTo(customerCount);
        assertThat(count("az_user")).isEqualTo(userCount);
        assertThat(count("nv_team_customer")).isZero();
    }

    @Test
    void registrationDerivesExactlyThreeTeamCustomerLevelsFromImmutableReferrers() {
        Long rootId = customerId("8031234567");
        register("234", "8051234561", "Strong#456", "123456", null)
                .statusCode(200).body("code", equalTo(0));
        Long levelTwoId = customerId("8051234561");
        String levelTwoCode = invitationCode(levelTwoId);
        register("234", "8051234562", "Strong#456", levelTwoCode, null)
                .statusCode(200).body("code", equalTo(0));
        Long levelOneId = customerId("8051234562");
        String levelOneCode = invitationCode(levelOneId);
        register("234", "8051234563", "Strong#456", levelOneCode, null)
                .statusCode(200).body("code", equalTo(0));
        Long referredId = customerId("8051234563");

        assertThat(jdbc.queryForList("""
                SELECT customer_id, level
                  FROM nv_team_customer
                 WHERE team_customer_id = ?
                 ORDER BY level
                """, referredId))
                .containsExactly(
                        Map.of("customer_id", levelOneId, "level", 1),
                        Map.of("customer_id", levelTwoId, "level", 2),
                        Map.of("customer_id", rootId, "level", 3));
    }

    @Test
    void concurrentPhoneIdentityRegistrationPersistsOnlyOneCustomer() throws Exception {
        int customerCount = count("nv_customer");
        int userCount = count("az_user");
        int teamCustomerCount = count("nv_team_customer");
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Response> first = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return registerResponse(
                        "234", "8051234566", "Strong#456", "123456", null);
            });
            Future<Response> second = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return registerResponse(
                        "234", "8051234566", "Strong#456", "123456", null);
            });

            start.countDown();
            List<Response> responses = List.of(
                    first.get(30, TimeUnit.SECONDS),
                    second.get(30, TimeUnit.SECONDS));

            assertThat(responses).extracting(response -> response.<Integer>path("code"))
                    .satisfiesExactlyInAnyOrder(
                            code -> assertThat(code).isZero(),
                            code -> assertThat(code).isIn(10000, 10002));
            assertThat(count("nv_customer")).isEqualTo(customerCount + 1);
            assertThat(count("az_user")).isEqualTo(userCount + 1);
            assertThat(count("nv_team_customer")).isEqualTo(teamCustomerCount + 1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void registrationRejectsReferralCyclesAndRollsBackEveryWriteFailure() {
        Long rootId = customerId("8031234567");
        register("234", "8051234571", "Strong#456", "123456", null)
                .statusCode(200).body("code", equalTo(0));
        Long childId = customerId("8051234571");
        register("234", "8051234572", "Strong#456", invitationCode(childId), null)
                .statusCode(200).body("code", equalTo(0));
        Long grandchildId = customerId("8051234572");
        jdbc.update("""
                UPDATE nv_customer
                   SET referrer_id = ?
                 WHERE id = ?
                """, grandchildId, rootId);
        int customerCount = count("nv_customer");
        int userCount = count("az_user");
        int teamCustomerCount = count("nv_team_customer");

        register("234", "8051234573", "Strong#456", invitationCode(grandchildId), null)
                .statusCode(200)
                .body("code", equalTo(10002))
                .body("error", equalTo(
                        "The Invitation Code belongs to an invalid referral chain."));
        assertThat(count("nv_customer")).isEqualTo(customerCount);
        assertThat(count("az_user")).isEqualTo(userCount);
        assertThat(count("nv_team_customer")).isEqualTo(teamCustomerCount);

        jdbc.update("UPDATE nv_customer SET referrer_id = NULL WHERE id = ?", rootId);
        jdbc.update("UPDATE az_role SET del = 1 WHERE code = 'customer'");
        register("234", "8051234574", "Strong#456", "123456", null)
                .statusCode(500)
                .body("code", equalTo(10000));

        assertThat(count("nv_customer")).isEqualTo(customerCount);
        assertThat(count("az_user")).isEqualTo(userCount);
        assertThat(count("nv_team_customer")).isEqualTo(teamCustomerCount);
    }

    @Test
    void registrationCreditsTheCurrentGiftOnceAndSkipsZeroGiftLedgerEntries() {
        jdbc.update("""
                UPDATE nv_setting
                   SET value = '18.75'
                 WHERE name = 'REG_GIFT_AMOUNT'
                """);

        register("234", "8051234581", "Strong#456", "123456", null)
                .statusCode(200).body("code", equalTo(0));
        Long creditedCustomerId = customerId("8051234581");

        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                BigDecimal.class,
                creditedCustomerId)).isEqualByComparingTo("18.75");
        Map<String, Object> giftLedger = jdbc.queryForMap("""
                SELECT amount, direction, type, ref,
                       balance_before, balance_after
                  FROM nv_customer_ledger
                 WHERE customer_id = ?
                """, creditedCustomerId);
        assertThat(giftLedger)
                .containsEntry("direction", "INCOME")
                .containsEntry("type", "REGISTRATION_GIFT")
                .containsEntry("ref", creditedCustomerId.toString());
        assertThat((BigDecimal) giftLedger.get("amount"))
                .isEqualByComparingTo("18.75");
        assertThat((BigDecimal) giftLedger.get("balance_before"))
                .isEqualByComparingTo("0.00");
        assertThat((BigDecimal) giftLedger.get("balance_after"))
                .isEqualByComparingTo("18.75");

        jdbc.update("""
                UPDATE nv_setting
                   SET value = '0.00'
                 WHERE name = 'REG_GIFT_AMOUNT'
                """);
        register("234", "8051234582", "Strong#456", "123456", null)
                .statusCode(200).body("code", equalTo(0));
        Long zeroGiftCustomerId = customerId("8051234582");
        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                BigDecimal.class,
                zeroGiftCustomerId)).isEqualByComparingTo("0.00");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM nv_customer_ledger
                 WHERE customer_id = ?
                """, Integer.class, zeroGiftCustomerId)).isZero();
    }

    @Test
    void ledgerFailureRollsBackTheCompleteRegistrationTransaction() {
        jdbc.update("""
                UPDATE nv_setting
                   SET value = '12.00'
                 WHERE name = 'REG_GIFT_AMOUNT'
                """);
        int customerCount = count("nv_customer");
        int userCount = count("az_user");
        int relationshipCount = count("nv_team_customer");
        int ledgerCount = count("nv_customer_ledger");
        jdbc.execute("""
                CREATE TRIGGER nv_test_ledger_insert_reject
                BEFORE INSERT ON nv_customer_ledger
                FOR EACH ROW
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'test ledger failure'
                """);
        try {
            register("234", "8051234583", "Strong#456", "123456", null)
                    .statusCode(500)
                    .body("code", equalTo(10000));
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS nv_test_ledger_insert_reject");
        }

        assertThat(count("nv_customer")).isEqualTo(customerCount);
        assertThat(count("az_user")).isEqualTo(userCount);
        assertThat(count("nv_team_customer")).isEqualTo(relationshipCount);
        assertThat(count("nv_customer_ledger")).isEqualTo(ledgerCount);
    }

    @Test
    void explicitGlobalRbacGrantAppliesToTheCustomerPrincipal() {
        Long userId = customerUserId();
        Long adminRoleId = roleId("admin");
        userRoleService.bindRole(userId, adminRoleId);
        permissionCache.resetAll();
        TokenPair pair = loginCustomer("234", "8031234567", "Strong#123");

        given().header("Authorization", bearer(pair.getAccessToken()))
                .get("/api/sys/admin/role-codes")
                .then().statusCode(200)
                .body("data", containsInAnyOrder("admin", "customer"));
    }

    private TokenPair loginCustomer(String dialCode, String phone, String password) {
        Response response = given().contentType(ContentType.JSON)
                .body(Map.of(
                        "dialCode", dialCode,
                        "phone", phone,
                        "password", password))
                .post("/api/customer/login")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .extract().response();
        String accessToken = response.path("data.accessToken");
        String refreshToken = response.path("data.refreshToken");
        org.assertj.core.api.Assertions.assertThat(accessToken).startsWith("customer.");
        org.assertj.core.api.Assertions.assertThat(refreshToken).startsWith("customer.");
        return new TokenPair(accessToken, refreshToken);
    }

    private Long customerUserId() {
        return jdbc.queryForObject(
                """
                        SELECT user_id
                          FROM nv_customer
                         WHERE dial_code = '234'
                           AND phone = '8031234567'
                           AND del = 0
                        """, Long.class);
    }

    private io.restassured.response.ValidatableResponse register(
            String dialCode,
            String phone,
            String password,
            String invitationCode,
            String locale) {
        return registerResponse(dialCode, phone, password, invitationCode, locale).then();
    }

    private Response registerResponse(
            String dialCode,
            String phone,
            String password,
            String invitationCode,
            String locale) {
        var request = given().contentType(ContentType.JSON);
        if (locale != null) {
            request.header("Accept-Language", locale);
        }
        return request.body(Map.of(
                        "dialCode", dialCode,
                        "phone", phone,
                        "password", password,
                        "invitationCode", invitationCode))
                .post("/api/customer/register");
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private Long customerId(String phone) {
        return jdbc.queryForObject("""
                SELECT id
                  FROM nv_customer
                 WHERE dial_code = '234' AND phone = ?
                """, Long.class, phone);
    }

    private String invitationCode(Long customerId) {
        return jdbc.queryForObject(
                "SELECT invitation_code FROM nv_customer WHERE id = ?",
                String.class,
                customerId);
    }

    private Long roleId(String code) {
        return jdbc.queryForObject(
                "select id from az_role where code = ? and del = 0", Long.class, code);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    @Data
    private static final class TokenPair {
        private final String accessToken;
        private final String refreshToken;
    }
}
