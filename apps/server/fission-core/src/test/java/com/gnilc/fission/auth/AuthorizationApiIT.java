package com.gnilc.fission.auth;

import com.gnilc.fission.admin.support.AdminApiTestConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestSupport;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.test.annotation.ApiTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.ContextConfiguration;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

@ApiTest
@Import(AdminApiTestConfiguration.class)
@ContextConfiguration(
        classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
class AuthorizationApiIT extends AdminApiTestSupport {
    private static final String SECOND_ADMIN_USERNAME = "qi176531";
    private static final String SECOND_ADMIN_PASSWORD = "2VDx5wNHjyg";

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void anonymousProtectedRequestIsForbiddenWithLocalizedJsonContract() {
        given()
                .when()
                .get("/api/sys/admin/user-info")
                .then()
                .statusCode(403)
                .contentType("application/json;charset=UTF-8")
                .body("code", equalTo(20003))
                .body("error", equalTo("Access denied."));

        given()
                .header("Accept-Language", "zh-CN")
                .when()
                .get("/api/sys/admin/user-info")
                .then()
                .statusCode(403)
                .body("code", equalTo(20003))
                .body("error", equalTo("访问被拒绝。"));
    }

    @Test
    void authenticatedAdminReceivesRolesAndButtonAccessCodes() {
        TokenPair pair = loginAsDefaultAdmin();

        given()
                .header("Authorization", bearer(pair.getAccessToken()))
                .when()
                .get("/api/sys/admin/role-codes")
                .then()
                .statusCode(200)
                .body("data", hasItem("admin"))
                .body("data", hasItem("rbac:manager"))
                .body("data", not(hasItem("i18n:manager")))
                .body("data", not(hasItem("statistics:viewer")));
        given()
                .header("Authorization", bearer(pair.getAccessToken()))
                .when()
                .get("/api/sys/admin/menu/access-codes")
                .then()
                .statusCode(200)
                .body("data", hasItem("system:admin:create"))
                .body("data", hasItem("system:role:manage-permissions"))
                .body("data", not(hasItem("system:i18n-message:save")))
                .body("data", not(hasItem("customer:balance:add")))
                .body("data", not(hasItem("setting:customer-support:update")));
    }

    @Test
    void authenticatedUserWithoutRequiredPermissionIsForbidden() {
        TokenPair pair = loginAsLimitedAdmin();

        given()
                .header("Authorization", bearer(pair.getAccessToken()))
                .when()
                .get("/api/sys/admin/user-info")
                .then()
                .statusCode(403)
                .body("code", equalTo(20003));
        given()
                .header("Authorization", bearer(pair.getAccessToken()))
                .when()
                .get("/api/sys/admin/menu/routes")
                .then()
                .statusCode(403)
                .body("code", equalTo(20003));
    }

    @Test
    void roleChangesApplyTheBaselineRbacAndI18nPermissionMatrixImmediately() {
        TokenPair manager = loginAsDefaultAdmin();
        String managerAuth = bearer(manager.getAccessToken());
        String limitedAdminId = given()
                .header("Authorization", managerAuth)
                .contentType(ContentType.JSON)
                .body("{\"username\":\"limited\",\"currentPage\":1,\"pageSize\":10}")
                .post("/api/sys/admin/page")
                .then()
                .statusCode(200)
                .body("data.totalCount", equalTo(1))
                .extract()
                .jsonPath()
                .getString("data.list[0].id");

        replaceRoles(managerAuth, limitedAdminId, List.of());
        String limitedAuth = bearer(loginAsLimitedAdmin().getAccessToken());
        assertGetStatus(limitedAuth, "/api/sys/admin/user-info", 200);
        assertPostStatus(limitedAuth, "/api/sys/i18n-message/bundle/admin", 200);
        assertPostStatus(limitedAuth, "/api/sys/admin/page", 403);
        assertPostStatus(limitedAuth, "/api/authz/role/list", 403);
        assertPostStatus(limitedAuth, "/api/sys/i18n-message/page", 403);
        assertPostStatus(limitedAuth, "/api/sys/i18n-message/values/menu.dashboard.title", 403);

        replaceRoles(managerAuth, limitedAdminId, List.of("rbac:manager"));
        assertGetStatus(limitedAuth, "/api/sys/admin/user-info", 200);
        assertPostStatus(limitedAuth, "/api/sys/admin/page", 200);
        assertPostStatus(limitedAuth, "/api/authz/role/list", 200);
        assertPostStatus(limitedAuth, "/api/sys/i18n-message/values/menu.dashboard.title", 200);
        assertPostStatus(limitedAuth, "/api/sys/i18n-message/page", 403);
        assertPostStatus(limitedAuth, "/api/sys/i18n-message/remove/menu.dashboard.title", 403);

        replaceRoles(managerAuth, limitedAdminId, List.of("i18n:manager"));
        assertGetStatus(limitedAuth, "/api/sys/admin/user-info", 200);
        assertPostStatus(limitedAuth, "/api/sys/i18n-message/page", 200);
        assertPostStatus(limitedAuth, "/api/sys/i18n-message/categories", 200);
        assertPostStatus(limitedAuth, "/api/sys/admin/page", 403);
        assertPostStatus(limitedAuth, "/api/authz/role/list", 403);

        assertPostStatus(managerAuth, "/api/sys/admin/page", 200);
        assertPostStatus(managerAuth, "/api/authz/role/list", 200);
        assertPostStatus(managerAuth, "/api/sys/i18n-message/page", 403);
    }

    @Test
    void removingCustomerAccountRoleKeepsIndependentWithdrawalAccountAccess() {
        String managerAuth = bearer(loginAsDefaultAdmin().getAccessToken());
        String limitedAdminId = adminId(managerAuth, "limited");
        String secondAdminId = adminId(managerAuth, SECOND_ADMIN_USERNAME);
        replaceRoles(managerAuth, limitedAdminId,
                List.of("customer:account:manage", "customer:withdrawal-account:manage"));
        replaceRoles(managerAuth, secondAdminId, List.of("customer:account:manage"));
        String limitedAuth = bearer(loginAsLimitedAdmin().getAccessToken());
        String secondAdminAuth = bearer(loginAsAdmin(
                SECOND_ADMIN_USERNAME, SECOND_ADMIN_PASSWORD).getAccessToken());
        String customerId = given()
                .header("Authorization", limitedAuth)
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":10}")
                .post("/api/customer/page")
                .then()
                .statusCode(200)
                .body("code", equalTo(0))
                .extract()
                .jsonPath()
                .getString("data.list[0].id");
        given()
                .header("Authorization", limitedAuth)
                .contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId, "status", false))
                .post("/api/customer/status/update")
                .then()
                .statusCode(200)
                .body("code", equalTo(0));
        given()
                .header("Authorization", limitedAuth)
                .contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId, "agent", true))
                .post("/api/customer/agent/update")
                .then()
                .statusCode(200)
                .body("code", equalTo(0));

        assertPostStatus(secondAdminAuth, "/api/customer/page", 200);
        int roleGrantCount = jdbc.queryForObject("""
                SELECT COUNT(*)
                 FROM az_role_permission binding
                  JOIN az_role role ON role.id = binding.role_id
                 WHERE role.code IN (
                     'customer:account:manage',
                     'customer:withdrawal-account:manage'
                 )
                   AND binding.del = 0
                """, Integer.class);
        int roleMenuGrantCount = jdbc.queryForObject("""
                SELECT COUNT(*)
                 FROM az_role_menu binding
                  JOIN az_role role ON role.id = binding.role_id
                 WHERE role.code IN (
                     'customer:account:manage',
                     'customer:withdrawal-account:manage'
                 )
                   AND binding.del = 0
                """, Integer.class);
        int secondAdminBindingCount = activeRoleBindingCount(SECOND_ADMIN_USERNAME);
        int limitedBindingCount = activeRoleBindingCount("limited");

        replaceRoles(managerAuth, limitedAdminId,
                List.of("customer:withdrawal-account:manage"));

        assertPostStatus(limitedAuth, "/api/customer/page", 200);
        assertPostStatus(secondAdminAuth, "/api/customer/page", 200);
        given()
                .header("Authorization", limitedAuth)
                .contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId, "status", true))
                .post("/api/customer/status/update")
                .then()
                .statusCode(403)
                .body("code", equalTo(20003));
        given()
                .header("Authorization", limitedAuth)
                .contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId, "agent", false))
                .post("/api/customer/agent/update")
                .then()
                .statusCode(403)
                .body("code", equalTo(20003));
        assertThat(activeRoleBindingCount("limited")).isEqualTo(limitedBindingCount - 1);
        assertThat(activeRoleBindingCount(SECOND_ADMIN_USERNAME))
                .isEqualTo(secondAdminBindingCount);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                 FROM az_role_permission binding
                  JOIN az_role role ON role.id = binding.role_id
                 WHERE role.code IN (
                     'customer:account:manage',
                     'customer:withdrawal-account:manage'
                 )
                   AND binding.del = 0
                """, Integer.class)).isEqualTo(roleGrantCount);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                 FROM az_role_menu binding
                  JOIN az_role role ON role.id = binding.role_id
                 WHERE role.code IN (
                     'customer:account:manage',
                     'customer:withdrawal-account:manage'
                 )
                   AND binding.del = 0
                """, Integer.class)).isEqualTo(roleMenuGrantCount);
    }

    @Test
    void everyCustomerManagementRoleCanReadDescendantsButUnrelatedRoleCannot() {
        String managerAuth = bearer(loginAsDefaultAdmin().getAccessToken());
        String limitedAdminId = adminId(managerAuth, "limited");
        String limitedAuth = bearer(loginAsLimitedAdmin().getAccessToken());
        String customerId = jdbc.queryForObject("""
                SELECT CAST(id AS CHAR)
                  FROM nv_customer
                 WHERE phone = '8031234567'
                """, String.class);

        for (String roleCode : List.of(
                "customer:account:manage",
                "customer:balance-and-earning:manage",
                "customer:referral:manage",
                "customer:withdrawal-account:manage")) {
            replaceRoles(managerAuth, limitedAdminId, List.of(roleCode));
            assertDescendantNavigation(limitedAuth);
            given().header("Authorization", limitedAuth).contentType(ContentType.JSON)
                    .body(Map.of("customerId", customerId, "currentPage", 1, "pageSize", 20))
                    .post("/api/customer/team/page").then().statusCode(200)
                    .body("code", equalTo(0));
        }

        replaceRoles(managerAuth, limitedAdminId, List.of("statistics:viewer"));
        assertForbiddenPost(limitedAuth, "/api/customer/team/page");
        given().header("Authorization", limitedAuth).get("/api/sys/admin/menu/routes")
                .then().statusCode(200).body("data.name", not(hasItem("Customer")));
    }

    @Test
    void descendantNavigationAndApiGrantsComposeAcrossCustomRoles() {
        String managerAuth = bearer(loginAsDefaultAdmin().getAccessToken());
        String limitedId = adminId(managerAuth, "limited");
        String limitedAuth = bearer(loginAsLimitedAdmin().getAccessToken());
        String customerId = jdbc.queryForObject(
                "SELECT CAST(id AS CHAR) FROM nv_customer WHERE phone='8031234567'", String.class);
        jdbc.update("""
                INSERT INTO az_role (del,create_time,code,name,built_in)
                VALUES (0,UTC_TIMESTAMP(6),'custom:customer-navigation','Customer navigation',0),
                       (0,UTC_TIMESTAMP(6),'custom:customer-read','Customer read',0)
                """);
        jdbc.update("""
                INSERT INTO az_role_menu (del,create_time,role_id,menu_id)
                SELECT 0,UTC_TIMESTAMP(6),role.id,menu.id FROM az_role role
                JOIN az_menu menu ON menu.name IN ('Customer','CustomerList') AND menu.del=0
                WHERE role.code='custom:customer-navigation'
                """);
        jdbc.update("""
                INSERT INTO az_role_permission (del,create_time,role_id,permission_id)
                SELECT 0,UTC_TIMESTAMP(6),role.id,permission.id FROM az_role role
                JOIN az_permission permission ON permission.code IN (
                    'POST:/customer/page','POST:/customer/team/page')
                    AND permission.del=0
                WHERE role.code='custom:customer-read'
                """);
        new ResourceDatabasePopulator(
                new ClassPathResource(
                        "sql/schema/upgrade/customer/2026-10-18-customer-descendants.sql"))
                .execute(Objects.requireNonNull(jdbc.getDataSource()));

        replaceRoles(managerAuth, limitedId, List.of("custom:customer-navigation"));
        assertDescendantNavigation(limitedAuth);
        assertForbiddenPost(limitedAuth, "/api/customer/team/page");
        replaceRoles(managerAuth, limitedId, List.of("custom:customer-read"));
        given().header("Authorization", limitedAuth).get("/api/sys/admin/menu/routes")
                .then().statusCode(200).body("data.name", not(hasItem("Customer")));
        given().header("Authorization", limitedAuth).contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId)).post("/api/customer/team/page")
                .then().statusCode(200).body("code", equalTo(0));
        replaceRoles(managerAuth, limitedId,
                List.of("custom:customer-navigation", "custom:customer-read"));
        assertDescendantNavigation(limitedAuth);
        given().header("Authorization", limitedAuth).contentType(ContentType.JSON)
                .body(Map.of("customerId", customerId)).post("/api/customer/team/page")
                .then().statusCode(200).body("code", equalTo(0));
        given().contentType(ContentType.JSON).body(Map.of("customerId", customerId))
                .post("/api/customer/team/page").then().statusCode(403)
                .body("code", equalTo(20003));
    }

    private void assertDescendantNavigation(String auth) {
        given().header("Authorization", auth).get("/api/sys/admin/menu/routes")
                .then().statusCode(200).body("code", equalTo(0))
                .body("data.find { it.name == 'Customer' }.children.name", hasItem("CustomerTeamMembers"))
                .body("data.find { it.name == 'Customer' }.children.find { it.name == 'CustomerTeamMembers' }.path",
                        equalTo("/customer/:customerId/team"))
                .body("data.find { it.name == 'Customer' }.children.find { it.name == 'CustomerTeamMembers' }.meta.hideInMenu",
                        equalTo(true));
    }

    @Test
    void withdrawalAccountCapabilityProvidesOnlyItsCompleteExistingWorkflow() {
        String managerAuth = bearer(loginAsDefaultAdmin().getAccessToken());
        String limitedAdminId = adminId(managerAuth, "limited");
        replaceRoles(managerAuth, limitedAdminId,
                List.of("customer:withdrawal-account:manage"));
        String limitedAuth = bearer(loginAsLimitedAdmin().getAccessToken());
        long paymentBankId = seedPaymentBank();
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    del, create_time, title, provider, collection_channel_code, transfer_channel_code,
                    mch_id, collection_secret, transfer_secret, enabled
                ) VALUES (
                    0, UTC_TIMESTAMP(6), 'Withdrawal Account Channel', 'nekpay', '520', '520',
                    'test-merchant', 'collection-test-secret', 'transfer-test-secret', 1
                )
                """);
        String customerId = given()
                .header("Authorization", limitedAuth)
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":10}")
                .post("/api/customer/page")
                .then()
                .statusCode(200)
                .body("code", equalTo(0))
                .body("data.list", notNullValue())
                .extract()
                .jsonPath()
                .getString("data.list[0].id");

        given()
                .header("Authorization", limitedAuth)
                .get("/api/customer/info/{id}", customerId)
                .then()
                .statusCode(200)
                .body("code", equalTo(0))
                .body("data.id", equalTo(customerId));
        given()
                .header("Authorization", limitedAuth)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "currentPage", 1,
                        "pageSize", 10,
                        "customerId", customerId))
                .post("/api/customer/team/page")
                .then()
                .statusCode(200)
                .body("code", equalTo(0))
                .body("data.list", notNullValue());
        given()
                .header("Authorization", limitedAuth)
                .post("/api/customer/withdrawal-account/{customerId}", customerId)
                .then()
                .statusCode(200)
                .body("code", equalTo(0))
                .body("data", nullValue());
        given()
                .header("Authorization", limitedAuth)
                .post("/api/payment-bank/list")
                .then()
                .statusCode(200)
                .body("code", equalTo(0))
                .body("data[0].providerBankCodes[0].provider", equalTo("nekpay"))
                .body("data[0].providerBankCodes[0].bankCode", equalTo("NGR044"));
        given()
                .header("Authorization", limitedAuth)
                .get("/api/sys/admin/menu/routes")
                .then()
                .statusCode(200)
                .body("code", equalTo(0))
                .body("data.name", hasItem("Customer"))
                .body("data.name", not(hasItem("Finance")));
        given()
                .header("Authorization", limitedAuth)
                .get("/api/sys/admin/menu/access-codes")
                .then()
                .statusCode(200)
                .body("code", equalTo(0))
                .body("data", hasItem("customer:withdrawal-account:manage"))
                .body("data", not(hasItem("finance:payment-bank:create")))
                .body("data", not(hasItem("finance:payment-bank:update")))
                .body("data", not(hasItem("finance:payment-bank:import")))
                .body("data", not(hasItem("finance:payment-bank:synchronize")));

        saveWithdrawalAccount(
                limitedAuth, customerId, paymentBankId, "Amina Bello", "AB1234");
        saveWithdrawalAccount(
                limitedAuth, customerId, paymentBankId, "Amina Bello", "AB5678");
        given()
                .header("Authorization", limitedAuth)
                .post("/api/customer/withdrawal-account/{customerId}", customerId)
                .then()
                .statusCode(200)
                .body("code", equalTo(0))
                .body("data.accountNumber", equalTo("AB5678"));

        List<String> forbiddenPaths = List.of(
                "/api/payment-bank/page",
                "/api/payment-bank/create",
                "/api/payment-bank/update/1",
                "/api/payment-bank/import",
                "/api/payment-bank/synchronize",
                "/api/customer/password/replace",
                "/api/customer/payment-password/reset",
                "/api/customer/status/update",
                "/api/customer/agent/update",
                "/api/customer/balance/add",
                "/api/customer/balance/deduct",
                "/api/customer-referral-tier/update/" + customerId,
                "/api/customer-referral-tier/automatic/" + customerId,
                "/api/customer/real-customer/update",
                "/api/customer/daily-earning-rate/update");
        forbiddenPaths.forEach(path -> assertForbiddenPost(limitedAuth, path));
    }

    @Test
    void moduleRolesAuthorizeCompleteResourcesWithoutAdjacentManagement() {
        String managerAuth = bearer(loginAsDefaultAdmin().getAccessToken());
        String limitedAdminId = adminId(managerAuth, "limited");
        String limitedAuth = bearer(loginAsLimitedAdmin().getAccessToken());
        long bannerId = seedBanner();

        replaceRoles(managerAuth, limitedAdminId, List.of("content:banner:manage"));
        assertBannerPageData(limitedAuth);
        given()
                .header("Authorization", limitedAuth)
                .contentType(ContentType.JSON)
                .body(Map.of("imageObjectKey", "images/authz-banner.png", "sort", 2))
                .post("/api/banner/update/{id}", bannerId)
                .then()
                .statusCode(200)
                .body("code", equalTo(0));
        assertThat(jdbc.queryForObject(
                "SELECT sort FROM nv_banner WHERE id = ?", Integer.class, bannerId))
                .isEqualTo(2);
        assertSuccessfulMutation(limitedAuth, "/api/banner/enable/" + bannerId);
        assertThat(jdbc.queryForObject(
                "SELECT enabled FROM nv_banner WHERE id = ?", Integer.class, bannerId))
                .isEqualTo(1);
        assertSuccessfulMutation(limitedAuth, "/api/banner/disable/" + bannerId);
        assertThat(jdbc.queryForObject(
                "SELECT enabled FROM nv_banner WHERE id = ?", Integer.class, bannerId))
                .isZero();
        assertSuccessfulMutation(limitedAuth, "/api/banner/remove/" + bannerId);
        assertThat(jdbc.queryForObject(
                "SELECT del FROM nv_banner WHERE id = ?", Integer.class, bannerId))
                .isEqualTo(1);
        assertForbiddenPost(limitedAuth, "/api/news/page");

        long paymentBankId = seedPaymentBank();
        replaceRoles(managerAuth, limitedAdminId, List.of("finance:payment-bank:manage"));
        given()
                .header("Authorization", limitedAuth)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "name", "Access Bank Updated",
                        "providerBankCodes", List.of(Map.of(
                                "provider", "nekpay",
                                "bankCode", "NGR045")),
                        "enabled", false))
                .post("/api/payment-bank/update/{id}", paymentBankId)
                .then()
                .statusCode(200)
                .body("code", equalTo(0));
        given()
                .header("Authorization", limitedAuth)
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 10))
                .post("/api/payment-bank/page")
                .then()
                .statusCode(200)
                .body("code", equalTo(0))
                .body("data.list[0].enabled", equalTo(false));
        assertThat(jdbc.queryForMap(
                "SELECT name, enabled FROM nv_payment_bank WHERE id = ?", paymentBankId))
                .containsEntry("name", "Access Bank Updated")
                .containsEntry("enabled", false);
        assertForbiddenPost(limitedAuth, "/api/payment-channel/list");

        long productId = seedProduct();
        long categoryId = jdbc.queryForObject(
                "SELECT category_id FROM nv_product WHERE id = ?", Long.class, productId);
        replaceRoles(managerAuth, limitedAdminId, List.of("market:product:manage"));
        given()
                .header("Authorization", limitedAuth)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "id", productId,
                        "categoryId", categoryId,
                        "name", "Authorization Product",
                        "image", "images/authz-product.png",
                        "periodDays", 30,
                        "amount", "100.00",
                        "dailyEarningRate", "1.00",
                        "priority", 1,
                        "status", "DISABLED"))
                .post("/api/market/product/update")
                .then()
                .statusCode(200)
                .body("code", equalTo(0));
        given()
                .header("Authorization", limitedAuth)
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 10))
                .post("/api/market/product/page")
                .then()
                .statusCode(200)
                .body("code", equalTo(0))
                .body("data.list[0].status", equalTo("DISABLED"));
        assertThat(jdbc.queryForObject(
                "SELECT status FROM nv_product WHERE id = ?", String.class, productId))
                .isEqualTo("DISABLED");
        assertSuccessfulMutation(limitedAuth, "/api/market/product/remove/" + productId);
        assertForbiddenPost(limitedAuth, "/api/market/category/create");
        assertForbiddenPost(limitedAuth, "/api/market/category/update");
        assertForbiddenPost(limitedAuth, "/api/market/category/remove/" + categoryId);
    }

    @Test
    void namespacedBearerParsingRejectsWrongTokenTypesAndMalformedValues() {
        TokenPair pair = loginAsDefaultAdmin();

        given()
                .header("Authorization", "bearer  " + pair.getAccessToken())
                .get("/api/sys/admin/user-info")
                .then()
                .statusCode(200)
                .body("code", equalTo(0));

        given()
                .header("Authorization", bearer(pair.getRefreshToken()))
                .get("/api/sys/admin/user-info")
                .then()
                .statusCode(401)
                .contentType("application/json;charset=UTF-8")
                .body("code", equalTo(20002))
                .body("data", equalTo(null))
                .body("error", equalTo("The access token is invalid or has expired."))
                .body("message", equalTo("The access token is invalid or has expired."));

        given()
                .header("Authorization", "Bearer sys_admin.not-a-number.value")
                .get("/api/sys/admin/user-info")
                .then()
                .statusCode(401)
                .contentType("application/json;charset=UTF-8")
                .body("code", equalTo(20002))
                .body("data", equalTo(null))
                .body("error", equalTo("The access token is invalid or has expired."))
                .body("message", equalTo("The access token is invalid or has expired."));

        given()
                .header("Authorization", bearer(pair.getAccessToken()) + " trailing")
                .get("/api/sys/admin/user-info")
                .then()
                .statusCode(401)
                .contentType("application/json;charset=UTF-8")
                .body("code", equalTo(20002))
                .body("data", equalTo(null))
                .body("error", equalTo("The access token is invalid or has expired."))
                .body("message", equalTo("The access token is invalid or has expired."));
    }

    @Test
    void anonymousAndLimitedUsersCannotUpdateCurrentAdministratorProfile() {
        given()
                .contentType("application/json")
                .body("{\"nickname\":\"Anonymous\"}")
                .when()
                .post("/api/sys/admin/user-info/update")
                .then()
                .statusCode(403)
                .body("code", equalTo(20003));

        TokenPair pair = loginAsLimitedAdmin();
        given()
                .header("Authorization", bearer(pair.getAccessToken()))
                .contentType("application/json")
                .body("{\"nickname\":\"Limited\"}")
                .when()
                .post("/api/sys/admin/user-info/update")
                .then()
                .statusCode(403)
                .body("code", equalTo(20003));
    }

    @Test
    void anonymousAndLimitedUsersCannotUpdateCurrentAdministratorPassword() {
        String request = "{\"oldPassword\":\"123456\",\"newPassword\":\"Changed#456\"}";
        given()
                .contentType("application/json")
                .body(request)
                .post("/api/sys/admin/password/update")
                .then()
                .statusCode(403)
                .body("code", equalTo(20003));

        TokenPair pair = loginAsLimitedAdmin();
        given()
                .header("Authorization", bearer(pair.getAccessToken()))
                .contentType("application/json")
                .body(request)
                .post("/api/sys/admin/password/update")
                .then()
                .statusCode(403)
                .body("code", equalTo(20003));
    }

    @Test
    void revokedNamespacedAccessTokenReturns401BeforeAuthorization() {
        TokenPair pair = loginAsDefaultAdmin();
        given().header("X-Refresh-Token", pair.getRefreshToken())
                .post("/api/sys/admin/logout")
                .then().statusCode(200);

        given()
                .header("Authorization", bearer(pair.getAccessToken()))
                .when()
                .get("/api/sys/admin/user-info")
                .then()
                .statusCode(401)
                .contentType("application/json;charset=UTF-8")
                .body("code", equalTo(20002))
                .body("data", equalTo(null))
                .body("error", equalTo("The access token is invalid or has expired."))
                .body("message", equalTo("The access token is invalid or has expired."));
    }

    private void replaceRoles(String managerAuth, String adminId, List<String> roleCodes) {
        given()
                .header("Authorization", managerAuth)
                .contentType(ContentType.JSON)
                .body(Map.of("id", adminId, "roleCodes", roleCodes))
                .post("/api/sys/admin/roles/save")
                .then()
                .statusCode(200)
                .body("code", equalTo(0));
    }

    private String adminId(String managerAuth, String username) {
        return given()
                .header("Authorization", managerAuth)
                .contentType(ContentType.JSON)
                .body(Map.of("username", username, "currentPage", 1, "pageSize", 10))
                .post("/api/sys/admin/page")
                .then()
                .statusCode(200)
                .body("data.totalCount", equalTo(1))
                .extract()
                .jsonPath()
                .getString("data.list[0].id");
    }

    private int activeRoleBindingCount(String username) {
        return jdbc.queryForObject("""
                SELECT COUNT(*)
                  FROM az_user_role binding
                  JOIN sys_admin admin ON admin.user_id = binding.user_id
                 WHERE admin.username = ?
                   AND binding.del = 0
                """, Integer.class, username);
    }

    private long seedPaymentBank() {
        jdbc.update("""
                INSERT INTO nv_payment_bank (
                    del, create_time, update_time, name, symbol, enabled
                ) VALUES (
                    0, UTC_TIMESTAMP(6), NULL, 'Access Bank', 'ACCESSBANK', 1
                )
                """);
        Long paymentBankId = jdbc.queryForObject(
                "SELECT id FROM nv_payment_bank WHERE symbol = 'ACCESSBANK'",
                Long.class);
        jdbc.update("""
                INSERT INTO nv_payment_provider_bank_code (
                    create_time, update_time, payment_bank_id, provider, bank_code
                ) VALUES (
                    UTC_TIMESTAMP(6), NULL, ?, 'nekpay', 'NGR044'
                )
                """, paymentBankId);
        return paymentBankId;
    }

    private void saveWithdrawalAccount(String auth,
                                       String customerId,
                                       long paymentBankId,
                                       String accountHolder,
                                       String accountNumber) {
        given()
                .header("Authorization", auth)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "customerId", customerId,
                        "paymentBankId", paymentBankId,
                        "accountHolder", accountHolder,
                        "accountNumber", accountNumber,
                        "dialCode", "234",
                        "phone", "8098765432"))
                .post("/api/customer/withdrawal-account/save")
                .then()
                .statusCode(200)
                .body("code", equalTo(0))
                .body("data.accountNumber", equalTo(accountNumber));
    }

    private long seedBanner() {
        seedReadyImage("images/authz-banner.png");
        jdbc.update("""
                INSERT INTO nv_banner (
                    del, create_time, update_time, image_object_key, sort, enabled
                ) VALUES (
                    0, UTC_TIMESTAMP(6), NULL, 'images/authz-banner.png', 1, 0
                )
                """);
        return jdbc.queryForObject(
                "SELECT id FROM nv_banner WHERE image_object_key = 'images/authz-banner.png'",
                Long.class);
    }

    private long seedProduct() {
        seedReadyImage("images/authz-product.png");
        jdbc.update("""
                INSERT INTO nv_product_category (
                    del, create_time, update_time, name, code
                ) VALUES (
                    0, UTC_TIMESTAMP(6), NULL, 'Authorization Category', 'AUTHORIZATION'
                )
                """);
        Long categoryId = jdbc.queryForObject(
                "SELECT id FROM nv_product_category WHERE code = 'AUTHORIZATION'",
                Long.class);
        jdbc.update("""
                INSERT INTO nv_product (
                    del, create_time, update_time, category_id, name, image,
                    period_days, amount, daily_earning_rate, priority, status
                ) VALUES (
                    0, UTC_TIMESTAMP(6), NULL, ?, 'Authorization Product',
                    'images/authz-product.png', 30, 100.00, 1.00, 1, 'ENABLED'
                )
                """, categoryId);
        return jdbc.queryForObject(
                "SELECT id FROM nv_product WHERE name = 'Authorization Product'",
                Long.class);
    }

    private void seedReadyImage(String objectKey) {
        jdbc.update("""
                INSERT INTO sys_image (
                    del, create_time, update_time, object_key,
                    content_type, content_length, status, expires_at
                ) VALUES (
                    0, UTC_TIMESTAMP(6), NULL, ?,
                    'image/png', 128, 'READY', NULL
                )
                """, objectKey);
    }

    private void assertBannerPageData(String auth) {
        given()
                .header("Authorization", auth)
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 10))
                .post("/api/banner/page")
                .then()
                .statusCode(200)
                .body("code", equalTo(0))
                .body("data.list", notNullValue());
    }

    private void assertSuccessfulMutation(String auth, String path) {
        given()
                .header("Authorization", auth)
                .post(path)
                .then()
                .statusCode(200)
                .body("code", equalTo(0));
    }

    private void assertForbiddenPost(String auth, String path) {
        given()
                .header("Authorization", auth)
                .contentType(ContentType.JSON)
                .body("{}")
                .post(path)
                .then()
                .statusCode(403)
                .body("code", equalTo(20003))
                .body("data", nullValue());
    }

    private void assertGetStatus(String auth, String path, int status) {
        given()
                .header("Authorization", auth)
                .get(path)
                .then()
                .statusCode(status)
                .body("code", equalTo(status == 200 ? 0 : 20003))
                .body("data", status == 200 ? notNullValue() : nullValue());
    }

    private void assertPostStatus(String auth, String path, int status) {
        given()
                .header("Authorization", auth)
                .contentType(ContentType.JSON)
                .body("{}")
                .post(path)
                .then()
                .statusCode(status)
                .body("code", equalTo(status == 200 ? 0 : 20003))
                .body("data", status == 200 ? notNullValue() : nullValue());
    }
}
