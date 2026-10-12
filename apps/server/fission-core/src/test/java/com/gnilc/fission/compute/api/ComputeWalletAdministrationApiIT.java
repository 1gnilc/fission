package com.gnilc.fission.compute.api;
import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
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
import org.springframework.test.context.ContextConfiguration;
import java.util.Map;
import static io.restassured.RestAssured.given;
import static com.gnilc.fission.admin.support.AdminApiTestConfiguration.grantDefaultAdminRoles;
import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.equalTo;
@ApiTest
@Import({AdminApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(classes = SystemTestApplication.class, initializers = SystemContainerContextInitializer.class)
class ComputeWalletAdministrationApiIT extends AdminApiTestSupport {
    @Autowired private JdbcTemplate jdbc;
    @Test
    void recordViewingAndRuleManagementRemainIndependentlyAuthorized() {
        grantDefaultAdminRoles(jdbc, "compute-wallet:record:view");
        TokenPair pair = loginAsDefaultAdmin();
        given().header("Authorization", bearer(pair.getAccessToken())).contentType(ContentType.JSON)
                .body(Map.of("currentPage", 1, "pageSize", 20)).post("/api/compute-wallet-admin/page")
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", bearer(pair.getAccessToken())).post("/api/compute-wallet-admin/settings")
                .then().statusCode(403);
        given().header("Authorization", bearer(pair.getAccessToken())).contentType(ContentType.JSON)
                .body(Map.of("earningTiers", java.util.List.of())).post("/api/compute-wallet-admin/settings/update")
                .then().statusCode(403);
    }
    @Test
    void computeWalletTierUpdatesAreCanonicalAuditedAndAllowRemovingEveryTier() {
        grantDefaultAdminRoles(jdbc, "compute-wallet:setting:manage", "setting:log:view");
        TokenPair pair = loginAsDefaultAdmin();
        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {"earningTiers":[{"minimumBalance":"200000","dailyEarningRate":"1.5"},{"minimumBalance":"0","dailyEarningRate":"2"}]}
                        """)
                .post("/api/compute-wallet-admin/settings/update")
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", bearer(pair.getAccessToken()))
                .post("/api/compute-wallet-admin/settings")
                .then().statusCode(200)
                .body("data.earningTiers[0].minimumBalance", equalTo("0.00"))
                .body("data.earningTiers[1].dailyEarningRate", equalTo("1.50"));
        assertThat(jdbc.queryForObject("SELECT old_value FROM nv_setting_log WHERE name = 'COMPUTE_WALLET_EARNING_TIERS'", String.class)).isEqualTo("[]");
        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON).body("{\"earningTiers\":[]}")
                .post("/api/compute-wallet-admin/settings/update")
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(jdbc.queryForObject("SELECT value FROM nv_setting WHERE name = 'COMPUTE_WALLET_EARNING_TIERS'", String.class)).isEqualTo("[]");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nv_setting_log WHERE name = 'COMPUTE_WALLET_EARNING_TIERS'", Integer.class)).isEqualTo(2);
        jdbc.update("INSERT INTO nv_setting_log (create_time, name, old_value, new_value, admin_id) VALUES (UTC_TIMESTAMP(6), 'COMPUTE_WALLET_EARNING_RATE', '0.00', '1.25', 1)");
        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(Map.of("name", "COMPUTE_WALLET_EARNING_RATE", "currentPage", 1, "pageSize", 20))
                .post("/api/setting/log/page")
                .then().statusCode(200).body("code", equalTo(0))
                .body("data.list[0].newValue", equalTo("1.25"));
    }

}
