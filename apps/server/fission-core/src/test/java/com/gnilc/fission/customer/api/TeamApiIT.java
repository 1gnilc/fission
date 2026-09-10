package com.gnilc.fission.customer.api;

import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.fission.customer.support.CustomerApiTestConfiguration;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.test.annotation.ApiTest;
import com.gnilc.test.api.ApiTestSupport;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

@ApiTest
@Import({CustomerApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(
        classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
class TeamApiIT extends ApiTestSupport {
    @Autowired
    private JdbcTemplate jdbc;

    private Long rootId;
    private Long levelOneId;
    private Long levelTwoId;
    private Long levelThreeId;
    private Long secondLevelOneId;

    @BeforeEach
    void createThreeLevelTeam() {
        rootId = customerId("8031234567");
        register("8051234581", "123456");
        levelOneId = customerId("8051234581");
        register("8051234582", invitationCode(levelOneId));
        levelTwoId = customerId("8051234582");
        register("8051234583", invitationCode(levelTwoId));
        levelThreeId = customerId("8051234583");
        register("8051234584", "123456");
        secondLevelOneId = customerId("8051234584");

        jdbc.update("""
                UPDATE nv_customer
                   SET nickname = CASE id
                       WHEN ? THEN '😀Alpha'
                       WHEN ? THEN 'Bravo'
                       WHEN ? THEN 'Charlie'
                       WHEN ? THEN 'Z'
                   END,
                       create_time = CASE
                           WHEN id IN (?, ?) THEN '2026-08-01 12:00:00.000000'
                           ELSE create_time
                       END
                 WHERE id IN (?, ?, ?, ?)
                """,
                levelOneId, levelTwoId, levelThreeId, secondLevelOneId,
                levelOneId, secondLevelOneId,
                levelOneId, levelTwoId, levelThreeId, secondLevelOneId);
        jdbc.update("""
                UPDATE nv_team_customer
                   SET qualified = 1
                 WHERE customer_id = ?
                   AND team_customer_id = ?
                   AND level = 1
                """, rootId, levelOneId);
    }

    @Test
    void overviewDerivesDistinctLevelAndQualificationCountsFromClosure() {
        String accessToken = login("8031234567", "Strong#123");

        given().header("Authorization", bearer(accessToken))
                .contentType(ContentType.JSON)
                .body(Map.of("timezoneOffsetMinutes", 480))
                .post("/api/team-customer/overview")
                .then().statusCode(200)
                .body("data.directRegistrationCount", equalTo("2"))
                .body("data.qualifiedDirectReferralCount", equalTo("1"))
                .body("data.totalTeamSize", equalTo("4"))
                .body("data.level1Count", equalTo("2"))
                .body("data.level2Count", equalTo("1"))
                .body("data.level3Count", equalTo("1"))
                .body("data.everDepositedCustomerCount", equalTo("0"))
                .body("data.todayNewEverDepositedCustomerCount", equalTo("0"))
                .body("data", not(hasKey("depositCustomerCount")))
                .body("data", not(hasKey("todayValidSize")))
                .body("data.invitationCode", equalTo("123456"))
                .body("data.referralTier", equalTo("REGULAR"))
                .body("data.autoTier", equalTo(false));
    }

    @Test
    void membersUseRepositoryPaginationStableOrderAndBackendMasking() {
        jdbc.update("UPDATE nv_customer SET avatar = ? WHERE id = ?",
                "images/team-member.png", secondLevelOneId);
        String accessToken = login("8031234567", "Strong#123");

        given().header("Authorization", bearer(accessToken))
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 1, "level", 1))
                .post("/api/team-customer/page")
                .then().statusCode(200)
                .body("data.totalCount", equalTo(2))
                .body("data.list.size()", equalTo(1))
                .body("data.list[0].nickname", equalTo("*"))
                .body("data.list[0].avatarObjectKey", equalTo("images/team-member.png"))
                .body("data.list[0].avatarUrl", equalTo("https://images.example.test/images/team-member.png"))
                .body("data.list[0].phone", equalTo("+234 ******4584"))
                .body("data.list[0].qualified", equalTo(false))
                .body("data.list[0].id", nullValue())
                .body("data.list[0].dialCode", nullValue())
                .body("data.list[0].customerId", nullValue());

        given().header("Authorization", bearer(accessToken))
                .contentType(ContentType.JSON)
                .body(Map.of("currentPage", 2, "pageSize", 1, "level", 1))
                .post("/api/team-customer/page")
                .then().statusCode(200)
                .body("data.list[0].nickname", equalTo("😀*****"))
                .body("data.list[0].phone", equalTo("+234 ******4581"))
                .body("data.list[0].qualified", equalTo(true));

        given().header("Authorization", bearer(accessToken))
                .contentType(ContentType.JSON)
                .body(Map.of("level", 2))
                .post("/api/team-customer/page")
                .then().statusCode(200)
                .body("data.list[0].nickname", equalTo("B****"))
                .body("data.list[0].qualified", nullValue())
                .body("data.list[0].phone", equalTo("+234 ******4582"));
    }

    @Test
    void memberOwnershipComesOnlyFromTheAuthenticatedCustomer() {
        String levelOneAccessToken = login("8051234581", "Strong#456");

        given().header("Authorization", bearer(levelOneAccessToken))
                .contentType(ContentType.JSON)
                .body(Map.of("timezoneOffsetMinutes", 480))
                .post("/api/team-customer/overview")
                .then().statusCode(200)
                .body("data.directRegistrationCount", equalTo("1"))
                .body("data.totalTeamSize", equalTo("2"))
                .body("data.level1Count", equalTo("1"))
                .body("data.level2Count", equalTo("1"))
                .body("data.level3Count", equalTo("0"));

        var rows = given().header("Authorization", bearer(levelOneAccessToken))
                .contentType(ContentType.JSON)
                .body(Map.of("level", 1))
                .post("/api/team-customer/page")
                .then().statusCode(200)
                .body("data.totalCount", equalTo(1))
                .extract().<Map<String, Object>>path("data.list[0]");
        assertThat(rows.values()).doesNotContain("Z", "8051234584", secondLevelOneId);
    }

    @Test
    void membersRejectEveryLevelOutsideOneToThree() {
        String accessToken = login("8031234567", "Strong#123");
        for (int level : new int[]{0, 4}) {
            given().header("Authorization", bearer(accessToken))
                    .contentType(ContentType.JSON)
                    .body(Map.of("level", level))
                    .post("/api/team-customer/page")
                    .then().statusCode(200)
                    .body("code", equalTo(10001))
                    .body("error", equalTo("Team level must be 1, 2, or 3."));
        }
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
        Response response = given().contentType(ContentType.JSON)
                .body(Map.of(
                        "dialCode", "234",
                        "phone", phone,
                        "password", password))
                .post("/api/customer/login")
                .then().statusCode(200).body("code", equalTo(0))
                .extract().response();
        return response.path("data.accessToken");
    }

    private Long customerId(String phone) {
        return jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE phone = ?", Long.class, phone);
    }

    private String invitationCode(Long customerId) {
        return jdbc.queryForObject(
                "SELECT invitation_code FROM nv_customer WHERE id = ?",
                String.class,
                customerId);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
