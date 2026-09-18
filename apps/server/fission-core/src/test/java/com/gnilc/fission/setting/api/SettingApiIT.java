package com.gnilc.fission.setting.api;

import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestSupport;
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

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static io.restassured.RestAssured.given;
import static com.gnilc.fission.admin.support.AdminApiTestConfiguration.grantDefaultAdminRoles;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.hamcrest.Matchers.equalTo;

/** 通过真实配置入口验证权限、整组更新和审计原子性，并发更新必须保持连续的前后值链。 */
@ApiTest
@Import({AdminApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(
        classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
class SettingApiIT extends AdminApiTestSupport {
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void grantSettingCapabilities() {
        grantDefaultAdminRoles(
                jdbc,
                "setting:customer-operations:manage",
                "setting:log:view");
    }

    @Test
    void authorizedAdminUpdatesRegSettingAndReadsItsAuditLog() {
        TokenPair pair = loginAsDefaultAdmin();

        given().header("Authorization", bearer(pair.getAccessToken()))
                .post("/api/setting/reg")
                .then().statusCode(200)
                .body("data.regGiftAmount", equalTo("0.00"))
                .body("data.normalRegistrationCountryCodes.size()", equalTo(0));

        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {"regGiftAmount":"25.555"}
                        """)
                .post("/api/setting/reg/update")
                .then().statusCode(200)
                .body("code", equalTo(10001));

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_setting_log", Integer.class)).isZero();

        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "regGiftAmount":"25.5",
                          "normalRegistrationCountryCodes":["us","NG","Us"]
                        }
                        """)
                .post("/api/setting/reg/update")
                .then().statusCode(200)
                .body("code", equalTo(0));

        given().header("Authorization", bearer(pair.getAccessToken()))
                .post("/api/setting/reg")
                .then().statusCode(200)
                .body("data.normalRegistrationCountryCodes[0]", equalTo("NG"))
                .body("data.normalRegistrationCountryCodes[1]", equalTo("US"));

        Long adminId = jdbc.queryForObject(
                "SELECT id FROM sys_admin WHERE username = 'admin' AND del = 0",
                Long.class);
        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "currentPage": 1,
                          "pageSize": 20,
                          "name": "REG_GIFT_AMOUNT",
                          "adminId": "%s"
                        }
                        """.formatted(adminId))
                .post("/api/setting/log/page")
                .then().statusCode(200)
                .body("data.totalCount", equalTo(1))
                .body("data.list[0].name", equalTo("REG_GIFT_AMOUNT"))
                .body("data.list[0].oldValue", equalTo("0.00"))
                .body("data.list[0].newValue", equalTo("25.50"))
                .body("data.list[0].adminId", equalTo(adminId.toString()));

        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "regGiftAmount":"25.50",
                          "normalRegistrationCountryCodes":["NG","US"]
                        }
                        """)
                .post("/api/setting/reg/update")
                .then().statusCode(200);

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_setting_log", Integer.class)).isEqualTo(2);
    }

    @Test
    void settingPageAndActionsEnforceIndependentBackendPermissions() {
        TokenPair pair = loginAsLimitedAdmin();

        given().header("Authorization", bearer(pair.getAccessToken()))
                .post("/api/setting/reg")
                .then().statusCode(403);
        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"regGiftAmount\":\"10.00\"}")
                .post("/api/setting/reg/update")
                .then().statusCode(403);
        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{}")
                .post("/api/setting/log/page")
                .then().statusCode(403);
    }

    @Test
    void customerSupportSettingsArePublicFreshAndAtomicallyAudited() {
        given().contentType(ContentType.JSON)
                .post("/api/content/customer-support")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.supportHours", equalTo("10:00 - 22:00"))
                .body("data.telegramBotLink", org.hamcrest.Matchers.nullValue())
                .body("data.telegramSupportLink", org.hamcrest.Matchers.nullValue())
                .body("data.telegramChannelLink", org.hamcrest.Matchers.nullValue());

        TokenPair pair = loginAsDefaultAdmin();
        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "telegramSupportLink": "https://t.me/NovumSupport",
                          "telegramChannelLink": "https://t.me/NovumChannel",
                          "telegramBotLink": "https://t.me/QualitySupportBot",
                          "supportHours": "  Daily 10:00 - 22:00  "
                        }
                        """)
                .post("/api/setting/customer-support/update")
                .then().statusCode(200)
                .body("code", equalTo(0));

        given().contentType(ContentType.JSON)
                .post("/api/content/customer-support")
                .then().statusCode(200)
                .body("data.telegramBotLink", equalTo("https://t.me/QualitySupportBot"))
                .body("data.telegramSupportLink", equalTo("https://t.me/NovumSupport"))
                .body("data.telegramChannelLink", equalTo("https://t.me/NovumChannel"))
                .body("data.supportHours", equalTo("  Daily 10:00 - 22:00  "));

        assertThat(jdbc.queryForList("""
                SELECT name, old_value, new_value
                  FROM nv_setting_log
                 WHERE name IN (
                    'TELEGRAM_SUPPORT_LINK', 'TELEGRAM_CHANNEL_LINK',
                    'TELEGRAM_BOT_LINK', 'SUPPORT_HOURS'
                 )
                 ORDER BY id
                """))
                .extracting(
                        row -> row.get("name"),
                        row -> row.get("old_value"),
                        row -> row.get("new_value"))
                .containsExactlyInAnyOrder(
                        tuple("TELEGRAM_SUPPORT_LINK", null, "https://t.me/NovumSupport"),
                        tuple("TELEGRAM_CHANNEL_LINK", null, "https://t.me/NovumChannel"),
                        tuple("TELEGRAM_BOT_LINK", null, "https://t.me/QualitySupportBot"),
                        tuple("SUPPORT_HOURS", "10:00 - 22:00", "  Daily 10:00 - 22:00  "));

        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "telegramSupportLink": null,
                          "telegramChannelLink": null,
                          "telegramBotLink": null,
                          "supportHours": "24 hours"
                        }
                        """)
                .post("/api/setting/customer-support/update")
                .then().statusCode(200)
                .body("code", equalTo(0));

        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_setting
                 WHERE name IN (
                    'TELEGRAM_SUPPORT_LINK', 'TELEGRAM_CHANNEL_LINK', 'TELEGRAM_BOT_LINK'
                 )
                """, Integer.class)).isZero();
        assertThat(jdbc.queryForList("""
                SELECT name, new_value
                  FROM nv_setting_log
                 WHERE name IN (
                    'TELEGRAM_SUPPORT_LINK', 'TELEGRAM_CHANNEL_LINK', 'TELEGRAM_BOT_LINK'
                 )
                   AND new_value IS NULL
                """)).hasSize(3);
    }

    @Test
    void invalidCustomerSupportLinkRollsBackTheWholeGroup() {
        TokenPair pair = loginAsDefaultAdmin();

        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "telegramSupportLink": "https://example.com/support",
                          "telegramChannelLink": "https://t.me/NovumChannel",
                          "supportHours": "Never persisted"
                        }
                        """)
                .post("/api/setting/customer-support/update")
                .then().statusCode(200)
                .body("code", equalTo(10001));

        assertThat(jdbc.queryForObject(
                "SELECT value FROM nv_setting WHERE name = 'SUPPORT_HOURS'",
                String.class)).isEqualTo("10:00 - 22:00");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM nv_setting_log
                 WHERE name IN (
                    'TELEGRAM_SUPPORT_LINK', 'TELEGRAM_CHANNEL_LINK', 'SUPPORT_HOURS'
                 )
                """, Integer.class)).isZero();
    }

    @Test
    void customerSupportAdministrationRequiresItsOwnRole() {
        TokenPair pair = loginAsLimitedAdmin();

        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{}")
                .post("/api/setting/customer-support/query")
                .then().statusCode(403);
        given().header("Authorization", bearer(pair.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "telegramSupportLink": null,
                          "telegramChannelLink": null,
                          "supportHours": "10:00 - 22:00"
                        }
                        """)
                .post("/api/setting/customer-support/update")
                .then().statusCode(403);
    }

    /** 让审计存储失败以证明配置与审计共用事务，不能仅成功修改配置值。 */
    @Test
    void settingValueRollsBackWhenItsAuditCannotBeStored() {
        TokenPair pair = loginAsDefaultAdmin();
        jdbc.update("""
                DELETE FROM nv_setting
                 WHERE name = 'NORMAL_REGISTRATION_COUNTRY_CODES'
                """);
        // 在真实数据库审计入口注入失败，才能检验配置写入与审计写入的回滚一致性。
        jdbc.execute("""
                CREATE TRIGGER nv_setting_test_reject_log
                BEFORE INSERT ON nv_setting_log
                FOR EACH ROW
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'forced Setting Log failure'
                """);
        try {
            given().header("Authorization", bearer(pair.getAccessToken()))
                    .contentType(ContentType.JSON)
                    .body("""
                            {
                              "regGiftAmount": "25.00",
                              "normalRegistrationCountryCodes": ["NG"]
                            }
                            """)
                    .post("/api/setting/reg/update")
                    .then().statusCode(500)
                    .body("code", equalTo(10000));

            assertThat(jdbc.queryForObject(
                    "SELECT value FROM nv_setting WHERE name = 'REG_GIFT_AMOUNT'",
                    String.class)).isEqualTo("0.00");
            assertThat(jdbc.queryForObject("""
                    SELECT COUNT(*)
                      FROM nv_setting
                     WHERE name = 'NORMAL_REGISTRATION_COUNTRY_CODES'
                    """, Integer.class)).isZero();
            assertThat(jdbc.queryForObject(
                    "SELECT COUNT(*) FROM nv_setting_log", Integer.class)).isZero();
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS nv_setting_test_reject_log");
        }
    }

    /** 不预设两个写入谁先提交，按日志顺序验证后一个旧值等于前一个新值且末值匹配当前配置。 */
    @Test
    void concurrentRegSettingUpdatesPreserveTheAuditChain() throws Exception {
        TokenPair pair = loginAsDefaultAdmin();
        String authorization = bearer(pair.getAccessToken());
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        jdbc.execute("""
                CREATE TRIGGER nv_setting_test_delay
                BEFORE UPDATE ON nv_setting
                FOR EACH ROW DO SLEEP(0.25)
                """);
        try {
            Future<Integer> first = executor.submit(
                    () -> updateRegSettingAfter(start, authorization, "10.00"));
            Future<Integer> second = executor.submit(
                    () -> updateRegSettingAfter(start, authorization, "20.00"));

            start.countDown();
            assertThat(List.of(first.get(), second.get())).containsOnly(200);

            List<Map<String, Object>> logs = jdbc.queryForList("""
                    SELECT old_value, new_value
                      FROM nv_setting_log
                     ORDER BY create_time, id
                    """);
            assertThat(logs).hasSize(2);
            assertThat(logs.get(0).get("old_value")).isEqualTo("0.00");
            assertThat(logs.get(1).get("old_value"))
                    .isEqualTo(logs.get(0).get("new_value"));
            assertThat(jdbc.queryForObject(
                    "SELECT value FROM nv_setting WHERE name = 'REG_GIFT_AMOUNT'",
                    String.class)).isEqualTo(logs.get(1).get("new_value"));
        } finally {
            executor.shutdownNow();
            jdbc.execute("DROP TRIGGER IF EXISTS nv_setting_test_delay");
        }
    }

    private int updateRegSettingAfter(
            CountDownLatch start,
            String authorization,
            String amount) throws InterruptedException {
        start.await();
        return given().header("Authorization", authorization)
                .contentType(ContentType.JSON)
                .body(Map.of("regGiftAmount", amount))
                .post("/api/setting/reg/update")
                .statusCode();
    }

}
