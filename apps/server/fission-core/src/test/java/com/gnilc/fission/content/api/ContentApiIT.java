package com.gnilc.fission.content.api;

import com.gnilc.common.exception.RestExceptionHandlingConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestConfiguration;
import com.gnilc.fission.admin.support.AdminApiTestSupport;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import com.gnilc.test.annotation.ApiTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static io.restassured.RestAssured.given;
import static com.gnilc.fission.admin.support.AdminApiTestConfiguration.grantDefaultAdminRoles;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

/** 经过真实内容入口验证多语言回退、从属记录事务、公告受众及跨请求启用和浏览量竞争。 */
@ApiTest
@Import({AdminApiTestConfiguration.class, RestExceptionHandlingConfiguration.class})
@ContextConfiguration(
        classes = SystemTestApplication.class,
        initializers = SystemContainerContextInitializer.class)
class ContentApiIT extends AdminApiTestSupport {
    private static final String COVER_KEY = "images/2026/08/14/cover.png";
    private static final String BODY_KEY = "images/2026/08/14/body.png";

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void grantContentCapabilities() {
        grantDefaultAdminRoles(
                jdbc,
                "content:banner:manage",
                "content:news:manage",
                "content:announcement:manage",
                "content:about-us:manage");
    }

    @Test
    void bannerLifecycleKeepsManagedImagesAndProducesStablePublicOrder() {
        TokenPair admin = loginAsDefaultAdmin();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"imageObjectKey\":\"images/missing.png\"}")
                .post("/api/banner/create")
                .then().statusCode(200).body("code", equalTo(10001));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_banner", Integer.class)).isZero();

        seedReadyImage(COVER_KEY);

        createBanner(admin, COVER_KEY);
        createBanner(admin, COVER_KEY);

        Response page = given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":20}")
                .post("/api/banner/page");
        page.then().statusCode(200)
                .body("data.totalCount", equalTo(2))
                .body("data.list[0].sort", equalTo(99))
                .body("data.list[0].enabled", equalTo(false));
        String firstId = page.path("data.list[0].id");
        String secondId = page.path("data.list[1].id");

        updateBanner(admin, firstId, COVER_KEY, 2);
        updateBanner(admin, secondId, COVER_KEY, 2);
        setBannerEnabled(admin, secondId, true);
        setBannerEnabled(admin, firstId, true);

        given().contentType(ContentType.JSON)
                .post("/api/banner/enabled/list")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data", hasSize(2))
                .body("data[0].id", equalTo(firstId))
                .body("data[1].id", equalTo(secondId))
                .body("data[0].imageObjectKey", nullValue())
                .body("data[0].imageUrl", equalTo("https://images.example.test/" + COVER_KEY));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/banner/remove/" + firstId)
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_image WHERE object_key = ? AND del = 0",
                Integer.class,
                COVER_KEY)).isEqualTo(1);
    }

    @Test
    void newsPreservesSafeHtmlSelectsLocaleAndCountsEveryPublicDetailRead() {
        seedReadyImage(COVER_KEY);
        seedReadyImage(BODY_KEY);
        TokenPair admin = loginAsDefaultAdmin();
        String body = "<p><strong>Exact body</strong></p><img data-object-key=\""
                + BODY_KEY + "\">";

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(newsBody(body))
                .post("/api/news/create")
                .then().statusCode(200).body("code", equalTo(0));

        Response page = given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":20,\"title\":\"Labarai\"}")
                .post("/api/news/page");
        page.then().statusCode(200)
                .body("code", equalTo(0))
                .body("data.currentPage", equalTo(1))
                .body("data.pageSize", equalTo(20))
                .body("data.totalPage", equalTo(1))
                .body("data.totalCount", equalTo(1))
                .body("data.list", hasSize(1))
                .body("data.list[0].coverImageObjectKey", equalTo(COVER_KEY))
                .body("data.list[0].coverImageUrl",
                        equalTo("https://images.example.test/" + COVER_KEY))
                .body("data.list[0].publicationTime", equalTo("2026-08-01T10:15:30Z"))
                .body("data.list[0].createTime", notNullValue())
                .body("data.list[0].updateTime", nullValue())
                .body("data.list[0].enabled", equalTo(false))
                .body("data.list[0].viewCount", equalTo("0"))
                .body("data.list[0].variants.locale", contains("en-US", "ha-NG"))
                .body("data.list[0].variants[0].title", equalTo(" English title "))
                .body("data.list[0].variants[0].body", equalTo(
                        "<p><strong>Exact body</strong></p><img data-object-key=\""
                                + BODY_KEY + "\" src=\"https://images.example.test/"
                                + BODY_KEY + "\">"));
        String newsId = page.path("data.list[0].id");
        assertThat(jdbc.queryForObject(
                "SELECT body FROM nv_news_variant WHERE news_id = ? AND locale = 'en-US'",
                String.class,
                Long.valueOf(newsId))).isEqualTo(body);
        assertThat(jdbc.queryForObject(
                "SELECT title FROM nv_news_variant WHERE news_id = ? AND locale = 'en-US'",
                String.class,
                Long.valueOf(newsId))).isEqualTo(" English title ");

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/news/enable/" + newsId)
                .then().statusCode(200).body("code", equalTo(0));

        given().header("Accept-Language", "ha-NG")
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":10}")
                .post("/api/news/enabled/page")
                .then().statusCode(200)
                .body("data.list[0].title", equalTo("Labarai"))
                .body("data.list[0].coverImageObjectKey", nullValue())
                .body("data.list[0].publicationTime", equalTo("2026-08-01T10:15:30Z"));

        given().header("Accept-Language", "zh-CN")
                .post("/api/news/enabled/detail/" + newsId)
                .then().statusCode(200)
                .body("data.title", equalTo(" English title "))
                .body("data.author", equalTo("Quality Integration"))
                .body("data.coverImageObjectKey", nullValue())
                .body("data.body", equalTo("<p><strong>Exact body</strong></p><img data-object-key=\""
                        + BODY_KEY + "\" src=\"https://images.example.test/" + BODY_KEY + "\">"))
                .body("data.viewCount", equalTo("1"));
        given().header("Accept-Language", "en-US")
                .post("/api/news/enabled/detail/" + newsId)
                .then().statusCode(200)
                .body("data.viewCount", equalTo("2"));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"viewCount\":25}")
                .post("/api/news/view-count/" + newsId)
                .then().statusCode(200).body("code", equalTo(0));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/news/disable/" + newsId)
                .then().statusCode(200).body("code", equalTo(0));
        given().post("/api/news/enabled/detail/" + newsId)
                .then().statusCode(200)
                .body("code", equalTo(10002));
    }

    @Test
    void unsafeNewsHtmlIsRejectedWithoutCreatingNews() {
        seedReadyImage(COVER_KEY);
        TokenPair admin = loginAsDefaultAdmin();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(newsBody("<p>Safe text</p><script>alert(1)</script>"))
                .post("/api/news/create")
                .then().statusCode(200).body("code", equalTo(10001));

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_news", Integer.class)).isZero();
    }

    @Test
    void aboutUsStartsEmptyAndUpdatesLocalizedRichTextInPlace() {
        TokenPair admin = loginAsDefaultAdmin();

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/about-us/info")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data", hasSize(0));
        given().header("Accept-Language", "en-US")
                .post("/api/about-us/current")
                .then().statusCode(200)
                .body("code", equalTo(0))
                .body("data", nullValue());

        seedReadyImage(BODY_KEY);
        String englishBody = "<p> Exact About Us body </p><img data-object-key=\""
                + BODY_KEY + "\">";
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "variants": [
                            {"locale":"en-US","body":"%s"},
                            {"locale":"ha-NG","body":"<p>Game da mu</p>"}
                          ]
                        }
                        """.formatted(englishBody.replace("\"", "\\\"")))
                .post("/api/about-us/update")
                .then().statusCode(200).body("code", equalTo(0));

        assertThat(jdbc.queryForObject(
                "SELECT body FROM nv_about_us_variant WHERE locale = 'en-US'",
                String.class)).isEqualTo(englishBody);
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/about-us/info")
                .then().statusCode(200)
                .body("data", hasSize(2))
                .body("data[0].locale", equalTo("en-US"))
                .body("data[0].body", equalTo(
                        "<p> Exact About Us body </p><img data-object-key=\""
                                + BODY_KEY + "\" src=\"https://images.example.test/"
                                + BODY_KEY + "\">"));
        given().header("Accept-Language", "ha-NG")
                .post("/api/about-us/current")
                .then().statusCode(200)
                .body("data.body", equalTo("<p>Game da mu</p>"));
        given().header("Accept-Language", "yo-NG")
                .post("/api/about-us/current")
                .then().statusCode(200)
                .body("data.body", equalTo(
                        "<p> Exact About Us body </p><img data-object-key=\""
                                + BODY_KEY + "\" src=\"https://images.example.test/"
                                + BODY_KEY + "\">"));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "variants": [
                            {"locale":"en-US","body":"<p>Replacement About Us body</p>"}
                          ]
                        }
                        """)
                .post("/api/about-us/update")
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(jdbc.queryForList(
                "SELECT locale FROM nv_about_us_variant ORDER BY locale",
                String.class)).containsExactly("en-US");
        assertThat(jdbc.queryForObject(
                "SELECT body FROM nv_about_us_variant WHERE locale = 'en-US'",
                String.class)).isEqualTo("<p>Replacement About Us body</p>");
    }

    /** 注入后续批量写入失败，核对此前删除的语言版本被事务恢复，不能留下半组内容。 */
    @Test
    void aboutUsBatchFailureRollsBackRemovedVariants() {
        TokenPair admin = loginAsDefaultAdmin();
        jdbc.update("""
                INSERT INTO nv_about_us_variant (locale, body)
                VALUES ('en-US', '<p>Original About Us body</p>')
                """);
        jdbc.execute("""
                CREATE TRIGGER test_about_us_variant_insert_failure
                BEFORE INSERT ON nv_about_us_variant
                FOR EACH ROW
                SIGNAL SQLSTATE '45000'
                    SET MESSAGE_TEXT = 'Forced About Us insert failure'
                """);

        Response response;
        try {
            response = given().header("Authorization", bearer(admin.getAccessToken()))
                    .header("Accept-Language", "en-US")
                    .contentType(ContentType.JSON)
                    .body("""
                            {
                              "variants": [
                                {"locale":"en-US","body":"<p>Replacement body</p>"}
                              ]
                            }
                            """)
                    .post("/api/about-us/update");
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS test_about_us_variant_insert_failure");
        }

        response.then().statusCode(500)
                .body("code", equalTo(10000))
                .body("error", equalTo("An unexpected error occurred."));
        assertThat(jdbc.queryForList(
                "SELECT body FROM nv_about_us_variant ORDER BY locale",
                String.class)).containsExactly("<p>Original About Us body</p>");
    }

    @Test
    void applicableAnnouncementsIncludeEveryEnabledRecordInPublicationOrder() {
        seedReadyImage(BODY_KEY);
        TokenPair admin = loginAsDefaultAdmin();
        createAnnouncement(admin, "First announcement", "Sanarwa ta farko");
        createAnnouncement(admin, "Second announcement", "Sanarwa ta biyu");

        Response page = given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":20}")
                .post("/api/announcement/page");
        page.then().statusCode(200).body("data.totalCount", equalTo(2));
        String firstId = page.path("data.list[0].id");
        String secondId = page.path("data.list[1].id");

        assertThat(jdbc.queryForObject(
                "SELECT update_time IS NULL FROM nv_announcement WHERE id = ?",
                Boolean.class,
                Long.valueOf(firstId))).isTrue();
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(announcementBody("Updated announcement", "Sabunta sanarwa")
                        .replace(
                                "<p> Exact announcement body </p>",
                                "<p> Exact announcement body </p><img data-object-key=\\\""
                                        + BODY_KEY + "\\\">"))
                .post("/api/announcement/update/" + firstId)
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(jdbc.queryForObject(
                "SELECT update_time IS NOT NULL FROM nv_announcement WHERE id = ?",
                Boolean.class,
                Long.valueOf(firstId))).isTrue();
        assertThat(jdbc.queryForObject(
                "SELECT body FROM nv_announcement_variant"
                        + " WHERE announcement_id = ? AND locale = 'en-US'",
                String.class,
                Long.valueOf(firstId))).isEqualTo(
                        "<p> Exact announcement body </p><img data-object-key=\""
                                + BODY_KEY + "\">");

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "variants": [
                            {"locale":"en-US","title":"Replacement","body":"<p>Body</p>"},
                            {"locale":"ha-NG","title":"   ","body":"<p>Body</p>"}
                          ]
                        }
                        """)
                .post("/api/announcement/update/" + firstId)
                .then().statusCode(200).body("code", equalTo(10001));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/announcement/enable/" + firstId)
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/announcement/enable/" + secondId)
                .then().statusCode(200).body("code", equalTo(0));

        given().header("Accept-Language", "ha-NG")
                .post("/api/announcement/applicable/list")
                .then().statusCode(200)
                .body("data", hasSize(2))
                .body("data[0].title", equalTo("Sanarwa ta biyu"))
                .body("data[1].title", equalTo("Sabunta sanarwa"));
        given().header("Accept-Language", "yo-NG")
                .post("/api/announcement/applicable/list")
                .then().statusCode(200)
                .body("data", hasSize(2))
                .body("data[0].title", equalTo("Second announcement"))
                .body("data[1].title", equalTo("Updated announcement"))
                .body("data[1].body", equalTo(
                        "<p> Exact announcement body </p><img data-object-key=\""
                                + BODY_KEY + "\" src=\"https://images.example.test/"
                                + BODY_KEY + "\">"));
    }

    /** 多个请求共同争用启用名额；业务拒绝是允许结果，但最终成功数及数据库启用总数必须为十。 */
    @Test
    void concurrentBannerEnablesCannotExceedTen() throws Exception {
        seedReadyImage(COVER_KEY);
        TokenPair admin = loginAsDefaultAdmin();
        for (int index = 0; index < 11; index++) {
            createBanner(admin, COVER_KEY);
        }
        Response page = given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":20}")
                .post("/api/banner/page");
        List<String> ids = page.path("data.list.id");

        List<Integer> codes = enableConcurrently(admin, ids, "/api/banner/enable/");

        assertThat(codes).containsOnly(0, 10002);
        assertThat(codes.stream().filter(code -> code == 0)).hasSize(10);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_banner WHERE enabled = 1 AND del = 0",
                Integer.class)).isEqualTo(10);
    }

    @Test
    void applicableAnnouncementsPrioritizeEveryMatchingTargetedRecord() {
        TokenPair admin = loginAsDefaultAdmin();
        Long customerId = jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE dial_code = '234' AND phone = '80666888'",
                Long.class);
        createAnnouncement(admin, "First global", "Global na farko");
        Long firstGlobalId = jdbc.queryForObject(
                "SELECT MAX(id) FROM nv_announcement", Long.class);
        createAnnouncement(admin, "Second global", "Global na biyu");
        Long secondGlobalId = jdbc.queryForObject(
                "SELECT MAX(id) FROM nv_announcement", Long.class);
        createAnnouncement(
                admin,
                "First targeted",
                "Targeted na farko",
                "SPECIFIC_CUSTOMERS",
                List.of(customerId));
        Long firstTargetedId = jdbc.queryForObject(
                "SELECT MAX(id) FROM nv_announcement", Long.class);
        createAnnouncement(
                admin,
                "Second targeted",
                "Targeted na biyu",
                "SPECIFIC_CUSTOMERS",
                List.of(customerId));
        Long secondTargetedId = jdbc.queryForObject(
                "SELECT MAX(id) FROM nv_announcement", Long.class);

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":20}")
                .post("/api/announcement/page")
                .then().statusCode(200)
                .body("data.list[0].scope", equalTo("ALL_CUSTOMERS"))
                .body("data.list[0].recipientCount", equalTo(0))
                .body("data.list[2].scope", equalTo("SPECIFIC_CUSTOMERS"))
                .body("data.list[2].recipientCount", equalTo(1));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/announcement/info/" + firstTargetedId)
                .then().statusCode(200)
                .body("data.scope", equalTo("SPECIFIC_CUSTOMERS"))
                .body("data.recipients", hasSize(1))
                .body("data.recipients[0].dialCode", equalTo("234"))
                .body("data.recipients[0].phone", equalTo("80666888"));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/announcement/enable/" + firstGlobalId)
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/announcement/enable/" + firstTargetedId)
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/announcement/enable/" + secondGlobalId)
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/announcement/enable/" + secondTargetedId)
                .then().statusCode(200).body("code", equalTo(0));

        given().post("/api/announcement/applicable/list")
                .then().statusCode(200)
                .body("data", hasSize(2))
                .body("data.id", contains(
                        String.valueOf(secondGlobalId),
                        String.valueOf(firstGlobalId)))
                .body("data.title", contains("Second global", "First global"));
        String customerAccessToken = loginAsDefaultCustomer();
        given().header("Authorization", bearer(customerAccessToken))
                .post("/api/announcement/applicable/list")
                .then().statusCode(200)
                .body("data", hasSize(4))
                .body("data.id", contains(
                        String.valueOf(secondTargetedId),
                        String.valueOf(firstTargetedId),
                        String.valueOf(secondGlobalId),
                        String.valueOf(firstGlobalId)))
                .body("data.title", contains(
                        "Second targeted", "First targeted",
                        "Second global", "First global"));
        String nonRecipientAccessToken = loginCustomer(
                "234", "8031234567", "Strong#123");
        given().header("Authorization", bearer(nonRecipientAccessToken))
                .post("/api/announcement/applicable/list")
                .then().statusCode(200)
                .body("data.id", contains(
                        String.valueOf(secondGlobalId),
                        String.valueOf(firstGlobalId)));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/announcement/disable/" + secondTargetedId)
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", bearer(customerAccessToken))
                .post("/api/announcement/applicable/list")
                .then().statusCode(200)
                .body("data.id", contains(
                        String.valueOf(firstTargetedId),
                        String.valueOf(secondGlobalId),
                        String.valueOf(firstGlobalId)));
    }

    @Test
    void announcementValidatesScopeAndOneToOneThousandRecipients() {
        TokenPair admin = loginAsDefaultAdmin();
        String missingScope = announcementBody("Missing scope", "Babu scope")
                .replace("\"scope\": \"ALL_CUSTOMERS\",", "");
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(missingScope)
                .post("/api/announcement/create")
                .then().statusCode(200).body("code", equalTo(10001));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(announcementBody(
                        "No recipients", "Babu recipients", "SPECIFIC_CUSTOMERS", List.of()))
                .post("/api/announcement/create")
                .then().statusCode(200).body("code", equalTo(10001));

        List<Long> customerIds = seedCustomers(1_000, "7", 700_000);
        createAnnouncement(
                admin,
                "One thousand recipients",
                "Recipients dubu daya",
                "SPECIFIC_CUSTOMERS",
                customerIds);
        Long announcementId = jdbc.queryForObject(
                "SELECT MAX(id) FROM nv_announcement", Long.class);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_announcement_recipient WHERE announcement_id = ?",
                Integer.class,
                announcementId)).isEqualTo(1_000);

        List<Long> tooManyCustomerIds = new ArrayList<>(customerIds);
        tooManyCustomerIds.add(jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE phone = '80666888'", Long.class));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(announcementBody(
                        "Too many", "Sun yi yawa", "SPECIFIC_CUSTOMERS", tooManyCustomerIds))
                .post("/api/announcement/create")
                .then().statusCode(200).body("code", equalTo(10001));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_announcement", Integer.class)).isEqualTo(1);

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/announcement/enable/" + announcementId)
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(announcementBody(
                        "Changed scope", "Scope ya canza",
                        "ALL_CUSTOMERS", List.of()))
                .post("/api/announcement/update/" + announcementId)
                .then().statusCode(200).body("code", equalTo(10002));
        assertThat(jdbc.queryForObject(
                "SELECT scope FROM nv_announcement WHERE id = ?",
                String.class,
                announcementId)).isEqualTo("SPECIFIC_CUSTOMERS");

        Long replacementCustomerId = jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE phone = '8031234567'", Long.class);
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(announcementBody(
                        "Updated recipients", "An sabunta recipients",
                        "SPECIFIC_CUSTOMERS", List.of(replacementCustomerId)))
                .post("/api/announcement/update/" + announcementId)
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(jdbc.queryForList(
                "SELECT customer_id FROM nv_announcement_recipient WHERE announcement_id = ?",
                Long.class,
                announcementId)).containsExactly(replacementCustomerId);
    }

    @Test
    void announcementRecipientBatchFailureRollsBackOwnedChanges() {
        TokenPair admin = loginAsDefaultAdmin();
        List<Long> customers = seedCustomers(2, "6099", 720_000);
        createAnnouncement(
                admin,
                "Original recipient set",
                "Asalin masu karɓa",
                "SPECIFIC_CUSTOMERS",
                List.of(customers.get(0)));
        Long announcementId = jdbc.queryForObject(
                "SELECT MAX(id) FROM nv_announcement", Long.class);
        jdbc.execute("""
                CREATE TRIGGER test_announcement_recipient_insert_failure
                BEFORE INSERT ON nv_announcement_recipient
                FOR EACH ROW
                BEGIN
                    IF NEW.customer_id = %d THEN
                        SIGNAL SQLSTATE '45000'
                            SET MESSAGE_TEXT = 'Forced Announcement Recipient insert failure';
                    END IF;
                END
                """.formatted(customers.get(1)));

        Response response;
        try {
            response = given().header("Authorization", bearer(admin.getAccessToken()))
                    .header("Accept-Language", "en-US")
                    .contentType(ContentType.JSON)
                    .body(announcementBody(
                            "Replacement recipient set",
                            "Sabbin masu karɓa",
                            "SPECIFIC_CUSTOMERS",
                            List.of(customers.get(1))))
                    .post("/api/announcement/update/" + announcementId);
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS test_announcement_recipient_insert_failure");
        }

        response.then().statusCode(500)
                .body("code", equalTo(10000))
                .body("error", equalTo("An unexpected error occurred."));
        assertThat(jdbc.queryForList(
                """
                        SELECT customer_id
                          FROM nv_announcement_recipient
                         WHERE announcement_id = ?
                         ORDER BY customer_id
                        """,
                Long.class,
                announcementId)).containsExactly(customers.get(0));
        assertThat(jdbc.queryForObject(
                """
                        SELECT title
                          FROM nv_announcement_variant
                         WHERE announcement_id = ? AND locale = 'en-US'
                        """,
                String.class,
                announcementId)).isEqualTo("Original recipient set");
    }

    @Test
    void publicationTimeChangesOnlyAfterARealEnableTransition() {
        TokenPair admin = loginAsDefaultAdmin();
        createAnnouncement(admin, "Publication lifecycle", "Tsarin wallafawa");
        Long announcementId = jdbc.queryForObject(
                "SELECT MAX(id) FROM nv_announcement", Long.class);

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":20}")
                .post("/api/announcement/page")
                .then().statusCode(200)
                .body("data.list[0].publishedAt", nullValue());

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/announcement/enable/" + announcementId)
                .then().statusCode(200).body("code", equalTo(0));
        Timestamp firstPublicationTime = jdbc.queryForObject(
                "SELECT published_at FROM nv_announcement WHERE id = ?",
                Timestamp.class,
                announcementId);

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(announcementBody("Edited while enabled", "An gyara"))
                .post("/api/announcement/update/" + announcementId)
                .then().statusCode(200).body("code", equalTo(0));
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/announcement/enable/" + announcementId)
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(jdbc.queryForObject(
                "SELECT published_at FROM nv_announcement WHERE id = ?",
                Timestamp.class,
                announcementId)).isEqualTo(firstPublicationTime);

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/announcement/disable/" + announcementId)
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(jdbc.queryForObject(
                "SELECT published_at FROM nv_announcement WHERE id = ?",
                Timestamp.class,
                announcementId)).isEqualTo(firstPublicationTime);

        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/announcement/enable/" + announcementId)
                .then().statusCode(200).body("code", equalTo(0));
        assertThat(jdbc.queryForObject(
                "SELECT published_at FROM nv_announcement WHERE id = ?",
                Timestamp.class,
                announcementId)).isAfter(firstPublicationTime);
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":20}")
                .post("/api/announcement/page")
                .then().statusCode(200)
                .body("data.list[0].publishedAt", notNullValue());
    }

    @Test
    void recipientSearchRequiresDialCodeAndFourDigitsAndReturnsTwentyMinimalPrefixMatches() {
        TokenPair admin = loginAsDefaultAdmin();
        seedCustomers(45, "8051", 710_000);

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"phonePrefix\":\"8051\"}")
                .post("/api/announcement/recipient/search")
                .then().statusCode(200).body("code", equalTo(10001));

        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"dialCode\":\"234\",\"phonePrefix\":\"805\"}")
                .post("/api/announcement/recipient/search")
                .then().statusCode(200).body("code", equalTo(10001));

        Response response = given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"dialCode\":\"234\",\"phonePrefix\":\"8051\"}")
                .post("/api/announcement/recipient/search");
        response.then().statusCode(200)
                .body("code", equalTo(0))
                .body("data", hasSize(20));
        List<Map<String, Object>> matches = response.path("data");
        assertThat(matches).allSatisfy(match -> {
            assertThat(match).containsOnlyKeys("id", "dialCode", "phone");
            assertThat(match.get("dialCode")).isEqualTo("234");
            assertThat((String) match.get("phone")).startsWith("8051");
        });
    }

    @Test
    void concurrentAnnouncementEnablesAllowEveryScopeRecord() throws Exception {
        TokenPair admin = loginAsDefaultAdmin();
        createAnnouncement(admin, "First", "Na farko");
        createAnnouncement(admin, "Second", "Na biyu");
        Long customerId = jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE phone = '80666888'", Long.class);
        createAnnouncement(
                admin, "First targeted", "Na farko targeted",
                "SPECIFIC_CUSTOMERS", List.of(customerId));
        createAnnouncement(
                admin, "Second targeted", "Na biyu targeted",
                "SPECIFIC_CUSTOMERS", List.of(customerId));
        Response page = given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":20}")
                .post("/api/announcement/page");
        List<String> allCustomerIds = page.path(
                "data.list.findAll { it.scope == 'ALL_CUSTOMERS' }.id");
        List<String> targetedIds = page.path(
                "data.list.findAll { it.scope == 'SPECIFIC_CUSTOMERS' }.id");

        List<Integer> allCustomerCodes = enableConcurrently(
                admin,
                allCustomerIds,
                "/api/announcement/enable/");
        List<Integer> targetedCodes = enableConcurrently(
                admin,
                targetedIds,
                "/api/announcement/enable/");

        assertThat(allCustomerCodes).containsOnly(0).hasSize(2);
        assertThat(targetedCodes).containsOnly(0).hasSize(2);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_announcement"
                        + " WHERE scope = 'ALL_CUSTOMERS' AND enabled = 1 AND del = 0",
                Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_announcement"
                        + " WHERE scope = 'SPECIFIC_CUSTOMERS' AND enabled = 1 AND del = 0",
                Integer.class)).isEqualTo(2);
    }

    /** 不固定竞争赢家；修改可成功或因启用后禁止改范围而拒绝，最终启用范围与收件人必须一致。 */
    @Test
    void concurrentEnableAndScopeChangePreserveAValidEnabledAnnouncement() throws Exception {
        TokenPair admin = loginAsDefaultAdmin();
        Long customerId = jdbc.queryForObject(
                "SELECT id FROM nv_customer WHERE phone = '80666888'", Long.class);
        createAnnouncement(
                admin,
                "Concurrent targeted",
                "Concurrent targeted Hausa",
                "SPECIFIC_CUSTOMERS",
                List.of(customerId));
        Long announcementId = jdbc.queryForObject(
                "SELECT MAX(id) FROM nv_announcement", Long.class);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CyclicBarrier barrier = new CyclicBarrier(2);
        try {
            Future<Integer> enableCode = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return given().header("Authorization", bearer(admin.getAccessToken()))
                        .post("/api/announcement/enable/" + announcementId)
                        .then().statusCode(200)
                        .extract().path("code");
            });
            Future<Integer> updateCode = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return given().header("Authorization", bearer(admin.getAccessToken()))
                        .contentType(ContentType.JSON)
                        .body(announcementBody(
                                "Concurrent global",
                                "Concurrent global Hausa",
                                "ALL_CUSTOMERS",
                                List.of()))
                        .post("/api/announcement/update/" + announcementId)
                        .then().statusCode(200)
                        .extract().path("code");
            });

            assertThat(enableCode.get(20, TimeUnit.SECONDS)).isEqualTo(0);
            assertThat(updateCode.get(20, TimeUnit.SECONDS)).isIn(0, 10002);
        } finally {
            executor.shutdownNow();
        }

        String scope = jdbc.queryForObject(
                "SELECT scope FROM nv_announcement WHERE id = ?",
                String.class,
                announcementId);
        Boolean enabled = jdbc.queryForObject(
                "SELECT enabled FROM nv_announcement WHERE id = ?",
                Boolean.class,
                announcementId);
        int recipientCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_announcement_recipient WHERE announcement_id = ?",
                Integer.class,
                announcementId);
        assertThat(enabled).isTrue();
        if ("SPECIFIC_CUSTOMERS".equals(scope)) {
            assertThat(recipientCount).isEqualTo(1);
        } else {
            assertThat(scope).isEqualTo("ALL_CUSTOMERS");
            assertThat(recipientCount).isZero();
        }
    }

    /** 并发详情查询各自得到独立递增值，同时验证总浏览量，防止只检验最终总数漏掉响应重复值。 */
    @Test
    void concurrentNewsDetailReadsReturnUniqueIncrementedViewCounts() throws Exception {
        seedReadyImage(COVER_KEY);
        TokenPair admin = loginAsDefaultAdmin();
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(newsBody("<p>Body</p>"))
                .post("/api/news/create")
                .then().statusCode(200).body("code", equalTo(0));
        String newsId = given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"currentPage\":1,\"pageSize\":20}")
                .post("/api/news/page")
                .then().statusCode(200)
                .extract().path("data.list[0].id");
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/news/enable/" + newsId)
                .then().statusCode(200).body("code", equalTo(0));

        int requestCount = 8;
        ExecutorService executor = Executors.newFixedThreadPool(requestCount);
        CyclicBarrier barrier = new CyclicBarrier(requestCount);
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (int index = 0; index < requestCount; index++) {
                futures.add(executor.submit(() -> {
                    barrier.await(10, TimeUnit.SECONDS);
                    return given()
                            .post("/api/news/enabled/detail/" + newsId)
                            .then()
                            .statusCode(200)
                            .body("code", equalTo(0))
                            .extract()
                            .path("data.viewCount");
                }));
            }

            List<String> viewCounts = new ArrayList<>();
            for (Future<String> future : futures) {
                viewCounts.add(future.get(20, TimeUnit.SECONDS));
            }
            assertThat(viewCounts).containsExactlyInAnyOrder(
                    "1", "2", "3", "4", "5", "6", "7", "8");
            assertThat(jdbc.queryForObject(
                    "SELECT view_count FROM nv_news WHERE id = ?",
                    Long.class,
                    Long.valueOf(newsId))).isEqualTo(8L);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void ordinaryAdminCannotMutateEditorialContent() {
        seedReadyImage(COVER_KEY);
        TokenPair limited = loginAsLimitedAdmin();

        given().header("Authorization", bearer(limited.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"imageObjectKey\":\"" + COVER_KEY + "\"}")
                .post("/api/banner/create")
                .then().statusCode(403);
        given().header("Authorization", bearer(limited.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(newsBody("<p>Body</p>"))
                .post("/api/news/create")
                .then().statusCode(403);
        given().header("Authorization", bearer(limited.getAccessToken()))
                .post("/api/about-us/info")
                .then().statusCode(403);
        given().header("Authorization", bearer(limited.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"dialCode\":\"234\",\"phonePrefix\":\"8051\"}")
                .post("/api/announcement/recipient/search")
                .then().statusCode(403);
    }

    /** 只预置已确认图片元数据，让内容场景聚焦对象键引用而不重复执行外部上传流程。 */
    private void seedReadyImage(String objectKey) {
        jdbc.update("""
                INSERT INTO sys_image (
                    del, create_time, update_time, object_key,
                    content_type, content_length, status, expires_at
                ) VALUES (0, UTC_TIMESTAMP(6), NULL, ?, 'image/png', 128, 'READY', NULL)
                """, objectKey);
    }

    private List<Integer> enableConcurrently(
            TokenPair admin,
            List<String> ids,
            String routePrefix) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(ids.size());
        CyclicBarrier barrier = new CyclicBarrier(ids.size());
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            for (String id : ids) {
                futures.add(executor.submit(() -> {
                    barrier.await(10, TimeUnit.SECONDS);
                    return given()
                            .header("Authorization", bearer(admin.getAccessToken()))
                            .post(routePrefix + id)
                            .then()
                            .statusCode(200)
                            .extract()
                            .path("code");
                }));
            }
            List<Integer> codes = new ArrayList<>();
            for (Future<Integer> future : futures) {
                codes.add(future.get(20, TimeUnit.SECONDS));
            }
            return codes;
        } finally {
            executor.shutdownNow();
        }
    }

    private void createBanner(TokenPair admin, String objectKey) {
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"imageObjectKey\":\"" + objectKey + "\",\"sort\":99}")
                .post("/api/banner/create")
                .then().statusCode(200).body("code", equalTo(0));
    }

    private void updateBanner(TokenPair admin, String id, String objectKey, int sort) {
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body("{\"imageObjectKey\":\"" + objectKey + "\",\"sort\":" + sort + "}")
                .post("/api/banner/update/" + id)
                .then().statusCode(200).body("code", equalTo(0));
    }

    private void setBannerEnabled(TokenPair admin, String id, boolean enabled) {
        given().header("Authorization", bearer(admin.getAccessToken()))
                .post("/api/banner/" + (enabled ? "enable/" : "disable/") + id)
                .then().statusCode(200).body("code", equalTo(0));
    }

    private void createAnnouncement(TokenPair admin, String englishTitle, String hausaTitle) {
        createAnnouncement(
                admin, englishTitle, hausaTitle, "ALL_CUSTOMERS", List.of());
    }

    private void createAnnouncement(
            TokenPair admin,
            String englishTitle,
            String hausaTitle,
            String scope,
            List<Long> recipientIds) {
        given().header("Authorization", bearer(admin.getAccessToken()))
                .contentType(ContentType.JSON)
                .body(announcementBody(englishTitle, hausaTitle, scope, recipientIds))
                .post("/api/announcement/create")
                .then().statusCode(200).body("code", equalTo(0));
    }

    private String announcementBody(String englishTitle, String hausaTitle) {
        return announcementBody(
                englishTitle, hausaTitle, "ALL_CUSTOMERS", List.of());
    }

    private String announcementBody(
            String englishTitle,
            String hausaTitle,
            String scope,
            List<Long> recipientIds) {
        return """
                {
                  "scope": "%s",
                  "recipientIds": %s,
                  "variants": [
                    {"locale":"en-US","title":"%s","body":"<p> Exact announcement body </p>"},
                    {"locale":"ha-NG","title":"%s","body":"<p> Exact Hausa body </p>"}
                  ]
                }
                """.formatted(scope, recipientIds, englishTitle, hausaTitle);
    }

    private String loginAsDefaultCustomer() {
        return loginCustomer("234", "80666888", "aA80666888..");
    }

    private String loginCustomer(String dialCode, String phone, String password) {
        return given().contentType(ContentType.JSON)
                .body("""
                        {
                          "dialCode": "%s",
                          "phone": "%s",
                          "password": "%s"
                        }
                        """.formatted(dialCode, phone, password))
                .post("/api/customer/login")
                .then().statusCode(200).body("code", equalTo(0))
                .extract().path("data.accessToken");
    }

    private List<Long> seedCustomers(int count, String phonePrefix, int invitationBase) {
        List<Object[]> rows = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            rows.add(new Object[]{
                    2_000_000L + invitationBase + index,
                    index % 2 == 0 ? "234" : "1",
                    phonePrefix + String.format("%010d", index),
                    phonePrefix + index,
                    index % 2,
                    String.valueOf(invitationBase + index)
            });
        }
        jdbc.batchUpdate("""
                INSERT INTO nv_customer (
                    del, create_time, update_time, user_id, dial_code, phone,
                    password, nickname, status, invitation_code, referrer_id,
                    reg_ip, reg_country_code, reg_region, reg_city
                ) VALUES (
                    0, UTC_TIMESTAMP(6), NULL, ?, ?, ?,
                    'unused-test-hash', ?, ?, ?, NULL,
                    '127.0.0.1', 'unknown', 'unknown', 'unknown'
                )
                """, rows);
        return jdbc.queryForList(
                "SELECT id FROM nv_customer WHERE phone LIKE ? ORDER BY id",
                Long.class,
                phonePrefix + "%");
    }

    private String newsBody(String body) {
        return """
                {
                  "coverImageObjectKey": "%s",
                  "publicationTime": "2026-08-01T10:15:30Z",
                  "variants": [
                    {"locale":"en-US","title":" English title ","body":"%s"},
                    {"locale":"ha-NG","title":"Labarai","body":"<p>Jikin labari</p>"}
                  ]
                }
                """.formatted(COVER_KEY, body.replace("\"", "\\\""));
    }
}
