package com.gnilc.fission.customer.api;

import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestSupport;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.test.annotation.ApiTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import lombok.Value;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ContextConfiguration;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static com.gnilc.fission.admin.support.AdminApiTestConfiguration.grantDefaultAdminRoles;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.notNullValue;

@ApiTest
@Import({AdminApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(
        classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
class CustomerManagementApiIT extends AdminApiTestSupport {
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private StringRedisTemplate redis;

    @BeforeEach
    void grantCustomerManagementCapabilities() {
        grantDefaultAdminRoles(
                jdbc,
                "customer:account:manage",
                "customer:balance-and-earning:manage",
                "customer:referral:manage");
    }

    @Test
    void customerFiltersCombineDepositFactAndInclusiveRegistrationAndActiveRanges() {
        TokenPair admin = loginAsDefaultAdmin();
        Long id = customerId();
        jdbc.update("UPDATE nv_customer SET create_time = '2026-08-10 10:00:00', "
                + "active_time = '2026-08-11 12:00:00', ever_deposited = 1, balance = 0 WHERE id = ?", id);
        Map<String, Object> query = new java.util.HashMap<>(Map.of(
                "currentPage", 1, "pageSize", 20, "phone", "8031234567",
                "everDeposited", true,
                "createTimeFrom", "2026-08-10T10:00:00Z", "createTimeTo", "2026-08-10T10:00:00Z",
                "activeTimeFrom", "2026-08-11T12:00:00Z", "activeTimeTo", "2026-08-11T12:00:00Z"));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON).body(query).post("/api/customer/page")
                .then().statusCode(200).body("code", equalTo(0))
                .body("data.totalCount", equalTo(1)).body("data.list[0].everDeposited", equalTo(true));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .get("/api/customer/info/{id}", id).then().statusCode(200)
                .body("data.everDeposited", equalTo(true));
        for (var boundary : Map.of(
                "createTimeFrom", "2026-08-10T10:00:01Z",
                "createTimeTo", "2026-08-10T09:59:59Z",
                "activeTimeFrom", "2026-08-11T12:00:01Z",
                "activeTimeTo", "2026-08-11T11:59:59Z").entrySet()) {
            var outside = new java.util.HashMap<>(query);
            outside.put(boundary.getKey(), boundary.getValue());
            String opposite = boundary.getKey().endsWith("From")
                    ? boundary.getKey().replace("From", "To") : boundary.getKey().replace("To", "From");
            outside.remove(opposite);
            given().header("Authorization", bearer(admin.getAccessToken()))
                    .contentType(ContentType.JSON).body(outside).post("/api/customer/page")
                    .then().body("code", equalTo(0)).body("data.totalCount", equalTo(0));
        }
        query.put("everDeposited", false);
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON).body(query).post("/api/customer/page")
                .then().body("data.totalCount", equalTo(0));
        query.remove("everDeposited");
        jdbc.update("UPDATE nv_customer SET active_time = NULL WHERE id = ?", id);
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON).body(query).post("/api/customer/page")
                .then().body("data.totalCount", equalTo(0));
        query.remove("activeTimeFrom"); query.remove("activeTimeTo");
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON).body(query).post("/api/customer/page")
                .then().body("data.totalCount", equalTo(1));
        query.put("createTimeFrom", "2026-08-12T00:00:00Z");
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON).body(query).post("/api/customer/page")
                .then().body("code", equalTo(10001));
    }

    @Test
    void authorizedAdminReadsCustomerListAndNetworkDetailWithoutCredentials() {
        TokenPair admin = loginAsDefaultAdmin();
        Long customerId = customerId();
        jdbc.update("""
                UPDATE nv_customer
                   SET active_ip = '198.51.100.8',
                       active_country_code = 'NG',
                       active_region = 'Abuja',
                       active_city = 'Abuja'
                 WHERE id = ?
                """, customerId);
        redis.opsForValue().set(
                "customer:online:" + customerId,
                customerId.toString(),
                Duration.ofMinutes(15));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {"currentPage":1,"pageSize":20,"phone":"8031234567"}
                        """)
                .post("/api/customer/page")
                .then().statusCode(200)
                .body("data.totalCount", equalTo(1))
                .body("data.list[0].id", equalTo(customerId.toString()))
                .body("data.list[0].phone", equalTo("8031234567"))
                .body("data.list[0].balance", equalTo("0.00"))
                .body("data.list[0].depositTotal", equalTo("0.00"))
                .body("data.list[0].withdrawTotal", equalTo("0.00"))
                .body("data.list[0].online", equalTo(true))
                .body("data.list[0].qualifiedCount", equalTo("0"))
                .body("data.list[0].referralTier", equalTo("REGULAR"))
                .body("data.list[0].autoTier", equalTo(false))
                .body("data.list[0].regIp", equalTo("127.0.0.1"))
                .body("data.list[0].activeIp", equalTo("198.51.100.8"))
                .body("data.list[0].activeCountryCode", equalTo("NG"))
                .body("data.list[0].activeRegion", equalTo("Abuja"))
                .body("data.list[0].activeCity", equalTo("Abuja"))
                .body("data.list[0].password", nullValue())
                .body("data.list[0].userId", nullValue())
                .body("data.list[0].referrerId", nullValue());

        given().header("Authorization", bearer(admin.getAccessToken()))
                .get("/api/customer/info/{id}", customerId)
                .then().statusCode(200)
                .body("data.id", equalTo(customerId.toString()))
                .body("data.regIp", equalTo("127.0.0.1"))
                .body("data.activeIp", equalTo("198.51.100.8"))
                .body("data.activeCountryCode", equalTo("NG"))
                .body("data.activeRegion", equalTo("Abuja"))
                .body("data.activeCity", equalTo("Abuja"))
                .body("data.online", equalTo(true))
                .body("data.paymentPasswordSet", equalTo(false))
                .body("data.paymentPassword", nullValue())
                .body("data.password", nullValue())
                .body("data.userId", nullValue());
    }

    @Test
    void authorizedAdminReadsMinimalTeamInfoWithoutChangingCustomerDetail() {
        TokenPair admin = loginAsDefaultAdmin();
        Long customerId = customerId();

        Map<String, Object> teamInfo = given()
                .header("Authorization", bearer(admin.getAccessToken()))
                .get("/api/customer/team-info/{id}", customerId)
                .then().statusCode(200)
                .extract().path("data");

        assertThat(teamInfo).containsOnlyKeys(
                "invitationCode",
                "referralTier",
                "autoTier",
                "qualifiedCount",
                "directRegistrationCount",
                "level1TeamCount",
                "level1EverDepositedCustomerCount",
                "level2TeamCount",
                "level2EverDepositedCustomerCount",
                "level3TeamCount",
                "level3EverDepositedCustomerCount");
        assertThat(teamInfo)
                .containsEntry("qualifiedCount", "0")
                .containsEntry("directRegistrationCount", "0")
                .containsEntry("level1TeamCount", "0")
                .containsEntry("level1EverDepositedCustomerCount", "0")
                .containsEntry("level2TeamCount", "0")
                .containsEntry("level2EverDepositedCustomerCount", "0")
                .containsEntry("level3TeamCount", "0")
                .containsEntry("level3EverDepositedCustomerCount", "0");

        Map<String, Object> detail = given()
                .header("Authorization", bearer(admin.getAccessToken()))
                .get("/api/customer/info/{id}", customerId)
                .then().statusCode(200)
                .extract().path("data");

        assertThat(detail).containsKeys("id", "level1TeamCount", "level2TeamCount",
                "level3TeamCount");
        assertThat(detail).doesNotContainKeys(
                "level1EverDepositedCustomerCount",
                "level2EverDepositedCustomerCount",
                "level3EverDepositedCustomerCount");
    }

    @Test
    void manualReferralTierUpdatePersistsAndAppearsInCustomerReads() {
        TokenPair admin = loginAsDefaultAdmin();
        Long customerId = customerId();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("tier", "PLATINUM"))
                .post("/api/customer-referral-tier/update/{customerId}", customerId)
                .then().statusCode(200)
                .body("code", equalTo(0));

        Map<String, Object> stored = jdbc.queryForMap("""
                SELECT referral_tier, auto_tier
                  FROM nv_customer
                 WHERE id = ?
                """, customerId);
        assertThat(stored).containsEntry("referral_tier", "PLATINUM")
                .containsEntry("auto_tier", false);

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20, "phone", "8031234567"))
                .post("/api/customer/page")
                .then().statusCode(200)
                .body("data.list[0].referralTier", equalTo("PLATINUM"))
                .body("data.list[0].autoTier", equalTo(false));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .get("/api/customer/info/{id}", customerId)
                .then().statusCode(200)
                .body("data.referralTier", equalTo("PLATINUM"))
                .body("data.autoTier", equalTo(false));
    }

    @Test
    void agentClassificationIsIndependentAndRequiresCustomerAccountManagement() {
        TokenPair admin = loginAsDefaultAdmin();
        Long customerId = customerId();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId, "agent", true))
                .post("/api/customer/agent/update")
                .then().statusCode(200).body("code", equalTo(0));

        assertThat(jdbc.queryForMap("""
                SELECT agent, real_customer
                  FROM nv_customer
                 WHERE id = ?
                """, customerId))
                .containsEntry("agent", true)
                .containsEntry("real_customer", true);
        given().header("Authorization", bearer(admin.getAccessToken()))
                .get("/api/customer/info/{id}", customerId)
                .then().statusCode(200)
                .body("data.agent", equalTo(true))
                .body("data.realCustomer", equalTo(true));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId))
                .post("/api/customer/agent/update")
                .then().statusCode(200).body("code", equalTo(10001));
    }

    @Test
    void customerRowsExposePersistentActivityAndEachMembersDirectReferrerPhone() {
        Long rootId = customerId();
        registerCustomer("8051234591", "123456");
        Long levelOneId = customerId("8051234591");
        registerCustomer("8051234592", invitationCode(levelOneId));
        Long levelTwoId = customerId("8051234592");
        assertThat(jdbc.queryForObject(
                "SELECT agent FROM nv_customer WHERE id = ?",
                Boolean.class,
                levelTwoId)).isFalse();

        String customerToken = loginCustomer("8051234592", "Strong#456")
                .getAccessToken();
        given().header("Authorization", bearer(customerToken))
                .get("/api/customer/user-info")
                .then().statusCode(200).body("code", equalTo(0));
        redis.delete("customer:online:" + levelTwoId);

        TokenPair admin = loginAsDefaultAdmin();
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "currentPage", 1,
                        "pageSize", 20,
                        "phone", "8051234592"))
                .post("/api/customer/page")
                .then().statusCode(200)
                .body("data.list[0].online", equalTo(false))
                .body("data.list[0].activeTime", notNullValue())
                .body("data.list[0].referrerDialCode", equalTo("234"))
                .body("data.list[0].referrerPhone", equalTo("8051234591"));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "currentPage", 1,
                        "customerId", rootId,
                        "level", 2,
                        "pageSize", 20))
                .post("/api/customer/team/page")
                .then().statusCode(200)
                .body("data.list[0].id", equalTo(levelTwoId.toString()))
                .body("data.list[0].referrerDialCode", equalTo("234"))
                .body("data.list[0].referrerPhone", equalTo("8051234591"));
    }

    @Test
    void customerAdministrationEndpointsRejectAnAdminWithoutDomainPermission() {
        TokenPair admin = loginAsLimitedAdmin();
        Long customerId = customerId();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{}")
                .post("/api/customer/page")
                .then().statusCode(403);
        given().header("Authorization", bearer(admin.getAccessToken()))
                .get("/api/customer/info/{id}", customerId)
                .then().statusCode(403);
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId, "newPassword", "Replaced#456"))
                .post("/api/customer/password/replace")
                .then().statusCode(403);
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId, "status", false))
                .post("/api/customer/status/update")
                .then().statusCode(403);
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId, "agent", true))
                .post("/api/customer/agent/update")
                .then().statusCode(403);
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId))
                .post("/api/customer/payment-password/reset")
                .then().statusCode(403);
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId, "amount", "25.50"))
                .post("/api/customer/balance/add")
                .then().statusCode(403);
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId, "amount", "5.25"))
                .post("/api/customer/balance/deduct")
                .then().statusCode(403);
    }

    @Test
    void balanceAdjustmentsCreateCompanyRewardAndPenaltyLedgerEntries() {
        TokenPair admin = loginAsDefaultAdmin();
        Long customerId = customerId();

        adjustBalance(admin, customerId, "add", "25.50")
                .body("code", equalTo(0));
        adjustBalance(admin, customerId, "deduct", "5.25")
                .body("code", equalTo(0));

        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                java.math.BigDecimal.class,
                customerId)).isEqualByComparingTo("20.25");
        List<Map<String, Object>> ledgerEntries = jdbc.queryForList("""
                SELECT type, direction, amount, balance_before, balance_after
                  FROM nv_customer_ledger
                 WHERE customer_id = ?
                 ORDER BY id
                """, customerId);
        assertThat(ledgerEntries).hasSize(2);
        assertThat(ledgerEntries.get(0))
                .containsEntry("type", "COMPANY_REWARD")
                .containsEntry("direction", "INCOME");
        assertThat((java.math.BigDecimal) ledgerEntries.get(0).get("amount"))
                .isEqualByComparingTo("25.50");
        assertThat((java.math.BigDecimal) ledgerEntries.get(0).get("balance_before"))
                .isEqualByComparingTo("0.00");
        assertThat((java.math.BigDecimal) ledgerEntries.get(0).get("balance_after"))
                .isEqualByComparingTo("25.50");
        assertThat(ledgerEntries.get(1))
                .containsEntry("type", "PENALTY")
                .containsEntry("direction", "EXPENSE");
        assertThat((java.math.BigDecimal) ledgerEntries.get(1).get("amount"))
                .isEqualByComparingTo("5.25");
        assertThat((java.math.BigDecimal) ledgerEntries.get(1).get("balance_before"))
                .isEqualByComparingTo("25.50");
        assertThat((java.math.BigDecimal) ledgerEntries.get(1).get("balance_after"))
                .isEqualByComparingTo("20.25");

        adjustBalance(admin, customerId, "deduct", "30.00")
                .body("code", equalTo(10002))
                .body("error", equalTo("The Customer balance is insufficient."));
        assertThat(jdbc.queryForObject(
                "SELECT balance FROM nv_customer WHERE id = ?",
                java.math.BigDecimal.class,
                customerId)).isEqualByComparingTo("20.25");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_ledger WHERE customer_id = ?",
                Integer.class,
                customerId)).isEqualTo(2);
    }

    @Test
    void credentialReplacementCommitsAHashAndKeepsEveryCustomerSession() {
        CustomerTokens first = loginCustomer("Strong#123");
        CustomerTokens second = loginCustomer("Strong#123");
        TokenPair admin = loginAsDefaultAdmin();
        String previousHash = passwordHash();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "customerId", customerId(),
                        "newPassword", "Replaced#456"))
                .post("/api/customer/password/replace")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data", nullValue())
                .body("newPassword", nullValue());

        String currentHash = passwordHash();
        assertThat(currentHash).isNotEqualTo(previousHash);
        assertThat(new BCryptPasswordEncoder().matches("Replaced#456", currentHash)).isTrue();
        assertSessionRemainsValid(first);
        assertSessionRemainsValid(second);
        loginCustomerResponse("Strong#123").then()
                .statusCode(200).body("code", equalTo(20001));
        loginCustomerResponse("Replaced#456").then()
                .statusCode(200).body("code", equalTo(0));
    }

    /** Admin 重置支付密码为 null，清理共享锁并恢复首次设置语义。 */
    @Test
    void paymentPasswordResetClearsHashAndRedisStateWithoutRevokingSessions() {
        CustomerTokens customer = loginCustomer("Strong#123");
        TokenPair admin = loginAsDefaultAdmin();
        Long customerId = customerId();
        jdbc.update("UPDATE nv_customer SET payment_password = ? WHERE id = ?",
                new BCryptPasswordEncoder().encode("123456"), customerId);
        redis.opsForValue().set(
                "customer:payment-password:failure:" + customerId,
                "4",
                Duration.ofMinutes(30));
        redis.opsForValue().set(
                "customer:payment-password:lock:" + customerId,
                "1",
                Duration.ofMinutes(30));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId))
                .post("/api/customer/payment-password/reset")
                .then().statusCode(200).body("code", equalTo(0));

        assertThat(paymentPasswordHash()).isNull();
        assertThat(redis.hasKey("customer:payment-password:failure:" + customerId)).isFalse();
        assertThat(redis.hasKey("customer:payment-password:lock:" + customerId)).isFalse();

        given().header("Authorization", bearer(customer.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("newPassword", "654321"))
                .post("/api/customer/payment-password/update")
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(new BCryptPasswordEncoder().matches(
                "654321", paymentPasswordHash())).isTrue();
        assertSessionRemainsValid(customer);
    }

    @Test
    void statusChangeDisablesAccessAndReenableDoesNotRestoreOldSessions() {
        CustomerTokens customer = loginCustomer("Strong#123");
        TokenPair admin = loginAsDefaultAdmin();
        Long customerId = customerId();

        updateStatus(admin, customerId, false)
                .body("code", equalTo(0));
        assertRevoked(customer);
        loginCustomerResponse("Strong#123").then()
                .statusCode(200)
                .body("code", equalTo(10002))
                .body("error", equalTo("This Customer account is disabled."));

        updateStatus(admin, customerId, true)
                .body("code", equalTo(0));
        assertRevoked(customer);
        loginCustomerResponse("Strong#123").then()
                .statusCode(200).body("code", equalTo(0));
    }

    @Test
    void refreshAndAuthenticatedRequestsRecheckDisabledStatus() {
        CustomerTokens customer = loginCustomer("Strong#123");
        jdbc.update("UPDATE nv_customer SET status = 0 WHERE id = ?", customerId());

        given().header("X-Refresh-Token", customer.getRefreshToken())
                .post("/api/customer/refresh")
                .then().statusCode(200)
                .body("code", equalTo(10002));
        given().header("Authorization", bearer(customer.getAccessToken()))
                .get("/api/customer/user-info")
                .then().statusCode(401);
    }

    private io.restassured.response.ValidatableResponse updateStatus(
            TokenPair admin,
            Long customerId,
            boolean status) {
        return given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId, "status", status))
                .post("/api/customer/status/update")
                .then().statusCode(200);
    }

    private io.restassured.response.ValidatableResponse adjustBalance(
            TokenPair admin,
            Long customerId,
            String operation,
            String amount) {
        return given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId, "amount", amount))
                .post("/api/customer/balance/{operation}", operation)
                .then().statusCode(200);
    }

    private void assertRevoked(CustomerTokens customer) {
        given().header("Authorization", bearer(customer.getAccessToken()))
                .get("/api/customer/user-info")
                .then().statusCode(401);
        given().header("X-Refresh-Token", customer.getRefreshToken())
                .post("/api/customer/refresh")
                .then().statusCode(401);
    }

    private void assertSessionRemainsValid(CustomerTokens customer) {
        given().header("Authorization", bearer(customer.getAccessToken()))
                .get("/api/customer/user-info")
                .then().statusCode(200)
                .body("code", equalTo(0));
        given().header("X-Refresh-Token", customer.getRefreshToken())
                .post("/api/customer/refresh")
                .then().statusCode(200)
                .body("code", equalTo(0));
    }

    private CustomerTokens loginCustomer(String password) {
        return loginCustomer("8031234567", password);
    }

    private CustomerTokens loginCustomer(String phone, String password) {
        Response response = given().contentType(ContentType.JSON)
                .body(Map.of(
                        "dialCode", "234",
                        "phone", phone,
                        "password", password))
                .post("/api/customer/login");
        response.then().statusCode(200).body("code", equalTo(0));
        return new CustomerTokens(
                response.path("data.accessToken"),
                response.path("data.refreshToken"));
    }

    private Response loginCustomerResponse(String password) {
        return given().contentType(ContentType.JSON)
                .body(Map.of(
                        "dialCode", "234",
                        "phone", "8031234567",
                        "password", password))
                .post("/api/customer/login");
    }

    private Long customerId() {
        return jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE phone = '8031234567'",
                Long.class);
    }

    private Long customerId(String phone) {
        return jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE phone = ?",
                Long.class,
                phone);
    }

    private String invitationCode(Long customerId) {
        return jdbc.queryForObject(
                "SELECT invitation_code FROM nv_customer WHERE id = ?",
                String.class,
                customerId);
    }

    private void registerCustomer(String phone, String invitationCode) {
        given().contentType(ContentType.JSON)
                .body(Map.of(
                        "dialCode", "234",
                        "phone", phone,
                        "password", "Strong#456",
                        "invitationCode", invitationCode))
                .post("/api/customer/register")
                .then().statusCode(200).body("code", equalTo(0));
    }

    private String passwordHash() {
        return jdbc.queryForObject(
                "SELECT password FROM nv_customer WHERE phone = '8031234567'",
                String.class);
    }

    /** 查询当前测试 Customer 支付密码哈希。 */
    private String paymentPasswordHash() {
        return jdbc.queryForObject(
                "SELECT payment_password FROM nv_customer WHERE phone = '8031234567'",
                String.class);
    }

    @Value
    private static class CustomerTokens {
        String accessToken;
        String refreshToken;
    }
}
